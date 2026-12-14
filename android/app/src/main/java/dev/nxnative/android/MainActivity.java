package dev.nxnative.android;

import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.DocumentsContract;
import android.provider.Settings;
import android.util.Log;
import android.widget.Toast;

import androidx.activity.ComponentActivity;
import androidx.activity.EdgeToEdge;
import androidx.activity.SystemBarStyle;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import dev.nxnative.android.ui.PeanutsUiHandle;
import dev.nxnative.android.ui.PeanutsUiHost;
import dev.nxnative.android.ui.screens.LauncherActions;
import dev.peanuts.GameReturn;
import dev.peanuts.PeanutsPrefs;
import dev.peanuts.Screens;
import dev.peanuts.build.BuildListener;
import dev.peanuts.build.BuildPipeline;
import dev.peanuts.build.BuildRequest;
import dev.peanuts.build.ImporterPort;
import dev.peanuts.build.ModdedBuild;
import dev.peanuts.mods.ModRuntime;
import dev.peanuts.mods.ModStore;

/**
 * Single-game ComponentActivity shell for the generic Jetpack Compose UI.
 * Handles the 6 setup steps (Files Access, Prod Keys, Firmware, Game/Update/DLC Folders),
 * Setup & Build via BuildPipeline, GameActivity launch via Screens, ModdedBuild safety gate, and AdbControl.
 */
public class MainActivity extends ComponentActivity implements LauncherActions {
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private PeanutsUiHandle uiHandle;

    private volatile boolean building = false;
    private volatile File selectedGameFolder;
    private volatile File selectedUpdateFolder;
    private volatile File selectedDlcFolder;

    private final ActivityResultLauncher<String[]> pickProdKeys = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(),
            uri -> {
                if (uri != null) installKeysAsync(uri);
            }
    );

    private final ActivityResultLauncher<String[]> pickFirmwareZip = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(),
            uri -> {
                if (uri != null) installFirmwareAsync(uri);
            }
    );

    private final ActivityResultLauncher<Uri> pickGameFolder = registerForActivityResult(
            new ActivityResultContracts.OpenDocumentTree(),
            uri -> handleFolderPick(uri, "game")
    );

    private final ActivityResultLauncher<Uri> pickUpdateFolder = registerForActivityResult(
            new ActivityResultContracts.OpenDocumentTree(),
            uri -> handleFolderPick(uri, "update")
    );

    private final ActivityResultLauncher<Uri> pickDlcFolder = registerForActivityResult(
            new ActivityResultContracts.OpenDocumentTree(),
            uri -> handleFolderPick(uri, "dlc")
    );

    private final ActivityResultLauncher<String[]> pickDriverZip = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(),
            uri -> {
                if (uri == null) return;
                GpuDriver.picked(this, uri);
                if (uiHandle != null) uiHandle.requestRefresh();
            }
    );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        EdgeToEdge.enable(
                this,
                SystemBarStyle.dark(Color.TRANSPARENT),
                SystemBarStyle.dark(Color.TRANSPARENT)
        );
        super.onCreate(savedInstanceState);

        uiHandle = PeanutsUiHost.attach(this, this);
        handleIncomingIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIncomingIntent(intent);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (uiHandle != null) uiHandle.requestRefresh();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        io.shutdownNow();
    }

    // ---- LauncherActions ----

    @Override
    public void onAllowFilesAccess() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                Intent i = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                        Uri.parse("package:" + getPackageName()));
                startActivity(i);
            } catch (Exception e) {
                startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));
            }
        }
    }

    @Override
    public void onSelectProdKeys() {
        pickProdKeys.launch(new String[]{"*/*"});
    }

    @Override
    public void onSelectFirmware() {
        pickFirmwareZip.launch(new String[]{
                "application/zip",
                "application/x-zip-compressed",
                "application/octet-stream",
                "*/*"
        });
    }

    @Override
    public void onSelectGameFolder() {
        if (!hasAllFilesAccess()) {
            onAllowFilesAccess();
            return;
        }
        pickGameFolder.launch(null);
    }

    @Override
    public void onSelectUpdateFolder() {
        if (!hasAllFilesAccess()) {
            onAllowFilesAccess();
            return;
        }
        pickUpdateFolder.launch(null);
    }

    @Override
    public void onSelectDlcFolder() {
        if (!hasAllFilesAccess()) {
            onAllowFilesAccess();
            return;
        }
        pickDlcFolder.launch(null);
    }

    @Override
    public void onSetupAndBuild() {
        startSetupAndBuild();
    }

    @Override
    public void onPlayGame(String titleId, String name, String gameDir, String packDir) {
        launchGame(new Game(titleId, name, gameDir, packDir));
    }

    @Override
    public void onInstallDriverZip() {
        pickDriverZip.launch(new String[]{
                "application/zip",
                "application/x-zip-compressed",
                "application/octet-stream"
        });
    }

    // ---- Setup Handlers (off main thread) ----

    private boolean hasAllFilesAccess() {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.R || Environment.isExternalStorageManager();
    }

    private void installKeysAsync(Uri uri) {
        io.execute(() -> {
            try {
                File dst = PeanutsPrefs.keysFile(this);
                if (dst.getParentFile() != null) dst.getParentFile().mkdirs();
                copyUriToFile(uri, dst);
                boolean ok = ImporterPort.ensureKeys(this);
                String err = ok ? null : ImporterPort.get().lastError();
                runOnUiThread(() -> {
                    if (uiHandle != null) {
                        uiHandle.setBuildProgress(
                                false,
                                false,
                                0,
                                ok ? "prod.keys verified." : "Keys check failed: " + (err != null ? err : "invalid keys"),
                                !ok
                        );
                        uiHandle.requestRefresh();
                    }
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    if (uiHandle != null) {
                        uiHandle.setBuildProgress(false, false, 0, "Failed to save prod.keys: " + e.getMessage(), true);
                    }
                });
            }
        });
    }

    private void installFirmwareAsync(Uri uri) {
        io.execute(() -> {
            if (!ImporterPort.ensureKeys(this)) {
                runOnUiThread(() -> {
                    if (uiHandle != null) {
                        uiHandle.setBuildProgress(false, false, 0, "Select prod.keys before installing firmware.", true);
                    }
                });
                return;
            }
            runOnUiThread(() -> {
                if (uiHandle != null) uiHandle.setBuildProgress(true, true, 0, "Extracting firmware shared fonts...", false);
            });
            File tmp = null;
            try {
                String local = PathUtil.documentToPath(uri);
                File fwFile = (local != null && new File(local).isFile() && new File(local).canRead())
                        ? new File(local) : null;
                if (fwFile == null) {
                    tmp = new File(getCacheDir(), "firmware-import.zip");
                    copyUriToFile(uri, tmp);
                    fwFile = tmp;
                }
                File out = PeanutsPrefs.fontsDir(this);
                out.mkdirs();
                ImporterPort imp = ImporterPort.get();
                int r = imp.firmwareFonts(fwFile.getPath(), out.getPath());
                String err = imp.lastError();
                if (r == 0) PeanutsPrefs.firmwareRead(this, 3);
                runOnUiThread(() -> {
                    if (uiHandle != null) {
                        uiHandle.setBuildProgress(
                                false,
                                false,
                                r == 0 ? 100 : 0,
                                r == 0 ? "Firmware shared fonts installed." : "Firmware failed: " + (err != null ? err : "code " + r),
                                r != 0
                        );
                        uiHandle.requestRefresh();
                    }
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    if (uiHandle != null) uiHandle.setBuildProgress(false, false, 0, "Firmware error: " + e.getMessage(), true);
                });
            } finally {
                if (tmp != null) tmp.delete();
            }
        });
    }

    private void handleFolderPick(Uri treeUri, String kind) {
        if (treeUri == null) return;
        try {
            getContentResolver().takePersistableUriPermission(
                    treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            );
        } catch (SecurityException ignored) {}

        File dir = resolveTreePath(treeUri);
        if (dir == null || !dir.isDirectory()) {
            Toast.makeText(this, "Could not resolve folder path on shared storage.", Toast.LENGTH_LONG).show();
            return;
        }

        io.execute(() -> {
            if ("game".equals(kind)) {
                selectedGameFolder = dir;
                File found = findFirstGameFile(dir, true);
                String summary = found != null
                        ? found.getName() + " (" + dir.getName() + ")"
                        : dir.getPath();
                runOnUiThread(() -> {
                    if (uiHandle != null) uiHandle.setGameFolder(dir.getPath(), summary);
                });
            } else if ("update".equals(kind)) {
                selectedUpdateFolder = dir;
                File found = findFirstGameFile(dir, false);
                String summary = found != null
                        ? found.getName()
                        : "No NSP/XCI found in " + dir.getName();
                runOnUiThread(() -> {
                    if (uiHandle != null) uiHandle.setUpdateFolder(dir.getPath(), summary);
                });
            } else if ("dlc".equals(kind)) {
                selectedDlcFolder = dir;
                List<File> dlcs = findAllDlcFiles(dir);
                String summary = dlcs.isEmpty()
                        ? "No DLC files found in " + dir.getName()
                        : dlcs.size() + " DLC file(s) in " + dir.getName();
                runOnUiThread(() -> {
                    if (uiHandle != null) uiHandle.setDlcFolder(dir.getPath(), summary, dlcs.size());
                });
            }
        });
    }

    private void startSetupAndBuild() {
        if (building || BuildPipeline.running() != 0) return;
        if (!hasAllFilesAccess()) {
            onAllowFilesAccess();
            return;
        }
        File gameFolder = selectedGameFolder;
        if (gameFolder == null || !gameFolder.exists()) {
            Toast.makeText(this, "Select Game Folder first.", Toast.LENGTH_SHORT).show();
            return;
        }

        building = true;
        if (uiHandle != null) uiHandle.setBuildProgress(true, true, 0, "Inspecting selected folders...", false);

        final File updateFolder = selectedUpdateFolder;
        final File dlcFolder = selectedDlcFolder;

        io.execute(() -> {
            try {
                File baseInput = findFirstGameFile(gameFolder, true);
                if (baseInput == null) baseInput = gameFolder;

                boolean isNup = baseInput.isFile() && baseInput.getName().toLowerCase(Locale.ROOT).endsWith(".nup");
                boolean isDumpDir = baseInput.isDirectory();

                if (!isNup && !isDumpDir && !ImporterPort.ensureKeys(this)) {
                    building = false;
                    runOnUiThread(() -> {
                        if (uiHandle != null) {
                            uiHandle.setBuildProgress(false, false, 0, "Select prod.keys before building NSP/XCI files.", true);
                        }
                    });
                    return;
                }

                File updateInput = (!isNup && !isDumpDir && updateFolder != null)
                        ? findFirstGameFile(updateFolder, false) : null;
                List<File> dlcInputs = (!isNup && !isDumpDir && dlcFolder != null)
                        ? findAllDlcFiles(dlcFolder) : new ArrayList<>();

                String titleId = null;
                if (isNup || isDumpDir) {
                    try {
                        titleId = Pack.playableIdOf(baseInput);
                    } catch (Exception ignored) {}
                } else {
                    String probed = ImporterPort.get().probe(baseInput.getPath());
                    titleId = extractField(probed, "title_id");
                }

                if (titleId == null || titleId.isEmpty()) {
                    throw new IOException("Could not detect Switch Title ID from " + baseInput.getName());
                }
                titleId = titleId.toUpperCase(Locale.ROOT);
                Profile prof = Profile.of(titleId);
                String gameName = (prof != null && prof.name != null && !prof.name.isEmpty()) ? prof.name : titleId;

                BuildRequest req = new BuildRequest();
                req.titleId = titleId;
                req.name = gameName;
                req.base = baseInput;
                req.update = updateInput;
                req.dlcs = dlcInputs;
                req.gameDir = gameFolder;

                final String labelName = gameName;
                runOnUiThread(() -> {
                    if (uiHandle != null) {
                        uiHandle.setBuildProgress(true, false, 0, "Building " + labelName + "...", false);
                    }
                    BuildPipeline.start(this, req, new BuildListener() {
                        @Override
                        public void progress(String step, int percent, String detail) {
                            runOnUiThread(() -> {
                                String msg = percent + "% — " + step
                                        + (detail != null && !detail.isEmpty() ? " (" + detail + ")" : "");
                                if (uiHandle != null) {
                                    uiHandle.setBuildProgress(true, false, percent, msg, false);
                                }
                            });
                        }

                        @Override
                        public void done(boolean ok, String message, String code) {
                            runOnUiThread(() -> {
                                building = false;
                                if (uiHandle != null) {
                                    uiHandle.setBuildProgress(
                                            false,
                                            false,
                                            ok ? 100 : 0,
                                            ok ? "Build complete. Ready to play." : "Build failed: " + message,
                                            !ok
                                    );
                                    uiHandle.requestRefresh();
                                }
                            });
                        }
                    });
                });
            } catch (Exception e) {
                building = false;
                runOnUiThread(() -> {
                    if (uiHandle != null) {
                        uiHandle.setBuildProgress(false, false, 0, "Setup error: " + e.getMessage(), true);
                    }
                });
            }
        });
    }

    // ---- Game Launch + Issue #514 ModdedBuild Safety Gate ----

    private void launchGame(Game g) {
        io.execute(() -> {
            String packPath = g.packDir;
            boolean modsNotReady = false;
            try {
                File built = (g.gameDir != null && !g.gameDir.isEmpty()) ? new File(g.gameDir) : null;
                File fallbackHome = new File(getFilesDir(), "mods-home/" + g.titleId);
                File home = ModRuntime.home(this, g.titleId, built, fallbackHome);
                if (home == null) home = fallbackHome;
                List<ModStore.Mod> codeMods = ModStore.enabledCodeMods(ModRuntime.mods(home, g.titleId));
                if (!codeMods.isEmpty()) {
                    File variantPack = AppStorage.pack(this, ModStore.variantId(g.titleId, codeMods));
                    if (ModdedBuild.variantProblem(variantPack) == null) {
                        packPath = variantPack.getPath();
                    } else {
                        modsNotReady = true;
                    }
                }
            } catch (Exception e) {
                Log.w("nxnative", "Mod check failed: " + e.getMessage());
            }

            final String resolvedPack = packPath;
            final boolean warnMods = modsNotReady;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (warnMods) {
                    new AlertDialog.Builder(this)
                            .setTitle("Code mods are not built yet")
                            .setMessage(ModdedBuild.withoutModsWarning(g.name))
                            .setPositiveButton("Play without mods", (d, w) -> startWithDriver(g, resolvedPack))
                            .setNegativeButton("Cancel", null)
                            .show();
                } else {
                    startWithDriver(g, resolvedPack);
                }
            });
        });
    }

    private void startWithDriver(Game g, String packPath) {
        Intent i = new Intent(this, GameActivity.class)
                .putExtra("title_id", g.titleId)
                .putExtra("name", g.name)
                .putExtra("game", g.gameDir)
                .putExtra("pack", packPath);
        Screens.startGame(this, i);
        GameReturn.remember(this, g.titleId, g.name, g.gameDir, packPath);
    }

    // ---- Helpers ----

    private static File findFirstGameFile(File dir, boolean allowNup) {
        File[] files = dir.listFiles();
        if (files == null) return null;
        Arrays.sort(files);
        for (File f : files) {
            if (!f.isFile()) continue;
            String n = f.getName().toLowerCase(Locale.ROOT);
            if (n.endsWith(".nsp") || n.endsWith(".nsz") || n.endsWith(".xci") || n.endsWith(".xcz")
                    || (allowNup && n.endsWith(".nup"))) {
                return f;
            }
        }
        return null;
    }

    private static List<File> findAllDlcFiles(File dir) {
        List<File> out = new ArrayList<>();
        File[] files = dir.listFiles();
        if (files == null) return out;
        Arrays.sort(files);
        for (File f : files) {
            if (BuildRequest.isDlcFile(f)) out.add(f);
        }
        return out;
    }

    private static String extractField(String probed, String key) {
        if (probed == null) return null;
        for (String line : probed.split("\n")) {
            int eq = line.indexOf('=');
            if (eq > 0 && line.substring(0, eq).trim().equals(key)) {
                return line.substring(eq + 1).trim();
            }
        }
        return null;
    }

    private void copyUriToFile(Uri uri, File dst) throws IOException {
        try (InputStream in = getContentResolver().openInputStream(uri);
             FileOutputStream out = new FileOutputStream(dst)) {
            if (in == null) throw new IOException("Cannot open URI");
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        }
    }

    private static File resolveTreePath(Uri treeUri) {
        try {
            String docId = DocumentsContract.getTreeDocumentId(treeUri);
            if (docId == null) return null;
            int colon = docId.indexOf(':');
            if (colon < 0) return null;
            String volume = docId.substring(0, colon);
            String rel = docId.substring(colon + 1);
            if ("primary".equalsIgnoreCase(volume)) {
                return new File(Environment.getExternalStorageDirectory(), rel);
            }
            return new File("/storage/" + volume, rel);
        } catch (Exception e) {
            return null;
        }
    }

    // ---- ADB Control & FrontendLaunch Intents ----

    private void handleIncomingIntent(Intent raw) {
        if (raw == null) return;
        String frontendGame = raw.getStringExtra("frontend_game");
        if (frontendGame != null && !frontendGame.isEmpty()) {
            File dir = new File(frontendGame);
            selectedGameFolder = dir;
            if (uiHandle != null) uiHandle.setGameFolder(dir.getPath(), dir.getName());
            return;
        }
        handleAdbIntent(raw);
    }

    private boolean handleAdbIntent(Intent raw) {
        Intent i = gated(raw);
        if (i == null) return false;
        if (Prefs.adbControl(this) && i.getBooleanExtra("selftest", false)) {
            startActivity(new Intent(this, SelftestActivity.class));
            return true;
        }
        GpuDriver.fromIntent(this, i);
        String gamePath = i.getStringExtra("game");
        if (gamePath == null || gamePath.isEmpty()) return false;
        File dir = new File(gamePath);
        io.execute(() -> {
            try {
                String id = Pack.playableIdOf(dir);
                String p = i.getStringExtra("pack");
                File pack = p != null ? new File(p) : Folders.packFor(this, dir, id);
                if (pack == null) {
                    Log.e("nxnative", "handleAdbIntent: no pack found for " + id + " next to " + gamePath);
                    return;
                }
                Profile prof = Profile.of(id);
                String name = prof != null && prof.name != null && !prof.name.isEmpty() ? prof.name : id;
                Game g = Game.put(this, new Game(id, name, dir.getPath(), pack.getPath()));
                String save = i.getStringExtra("save");
                if (save != null && !save.isEmpty()) Prefs.folder(this, "save_" + id, new File(save).getPath());
                runOnUiThread(() -> {
                    if (uiHandle != null) uiHandle.requestRefresh();
                    if (i.getBooleanExtra("run", false)) launchGame(g);
                });
            } catch (IOException e) {
                Log.e("nxnative", "handleAdbIntent: " + e.getMessage());
            }
        });
        return true;
    }

    private Intent gated(Intent i) {
        if (i == null || Prefs.adbControl(this)) return i;
        List<String> asked = AdbControl.asked(i::hasExtra);
        if (asked.isEmpty()) return i;
        Log.w("nxnative", "launcher intent with " + asked + " ignored: ADB control is off");
        Intent out = new Intent(i);
        for (String k : asked) out.removeExtra(k);
        return out;
    }
}

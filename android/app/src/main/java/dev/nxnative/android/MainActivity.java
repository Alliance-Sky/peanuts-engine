package dev.nxnative.android;

import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.DocumentsContract;
import android.provider.Settings;
import android.util.Log;
import android.widget.Toast;

import androidx.activity.ComponentActivity;
import android.graphics.Color;
import androidx.activity.EdgeToEdge;
import androidx.activity.SystemBarStyle;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;

import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import dev.nxnative.android.ui.PeanutsUiHandle;
import dev.nxnative.android.ui.PeanutsUiHost;
import dev.nxnative.android.ui.screens.LauncherActions;
import dev.peanuts.GameReturn;
import dev.peanuts.Screens;
import dev.peanuts.build.ModdedBuild;
import dev.peanuts.mods.ModRuntime;
import dev.peanuts.mods.ModStore;

/**
 * Thin ComponentActivity host for the generic Jetpack Compose launcher UI.
 * Preserves engine contracts: GameActivity launch via dev.peanuts.Screens,
 * Issue #514 ModdedBuild save-safety gate, AdbControl.gated intents, and FrontendLaunch handoff.
 */
public class MainActivity extends ComponentActivity implements LauncherActions {
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private PeanutsUiHandle uiHandle;

    private final ActivityResultLauncher<Uri> pickGameTree = registerForActivityResult(
            new ActivityResultContracts.OpenDocumentTree(),
            uri -> {
                if (uri == null) return;
                try {
                    getContentResolver().takePersistableUriPermission(
                            uri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                    );
                } catch (SecurityException ignored) {}
                File resolved = resolveTreePath(uri);
                if (resolved == null || !resolved.exists()) {
                    Toast.makeText(this, "Could not resolve folder path on shared storage.", Toast.LENGTH_LONG).show();
                    return;
                }
                addGameFolderAsync(resolved);
            }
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
        EdgeToEdge.enable(this, SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT));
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

    @Override
    public void onPlayGame(String titleId, String name, String gameDir, String packDir) {
        launchGame(new Game(titleId, name, gameDir, packDir));
    }

    @Override
    public void onAddGameFolder() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !Environment.isExternalStorageManager()) {
            onOpenStoragePermission();
            return;
        }
        pickGameTree.launch(null);
    }

    @Override
    public void onInstallDriverZip() {
        pickDriverZip.launch(new String[]{
                "application/zip",
                "application/x-zip-compressed",
                "application/octet-stream"
        });
    }

    @Override
    public void onOpenStoragePermission() {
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

    private void addGameFolderAsync(File dir) {
        io.execute(() -> {
            try {
                String id = Pack.playableIdOf(dir);
                File pack = Folders.packFor(this, dir, id);
                Profile prof = Profile.of(id);
                String name = prof != null && prof.name != null && !prof.name.isEmpty() ? prof.name : dir.getName();
                Game.put(this, new Game(id, name, dir.getPath(), pack != null ? pack.getPath() : ""));
                runOnUiThread(() -> {
                    Toast.makeText(this, "Added " + name, Toast.LENGTH_SHORT).show();
                    if (uiHandle != null) uiHandle.requestRefresh();
                });
            } catch (Exception e) {
                runOnUiThread(() ->
                        Toast.makeText(this, "Could not add game: " + e.getMessage(), Toast.LENGTH_LONG).show());
            }
        });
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

    private void handleIncomingIntent(Intent raw) {
        if (raw == null) return;
        String frontendGame = raw.getStringExtra("frontend_game");
        if (frontendGame != null && !frontendGame.isEmpty()) {
            addGameFolderAsync(new File(frontendGame));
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

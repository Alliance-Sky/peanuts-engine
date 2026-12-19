package dev.nxnative.android;

import android.app.AlertDialog;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.DocumentsContract;
import android.content.Context;
import android.os.storage.StorageManager;
import android.os.storage.StorageVolume;
import android.provider.MediaStore;
import android.provider.OpenableColumns;
import android.provider.Settings;
import android.util.Log;
import android.widget.Toast;

import androidx.activity.ComponentActivity;
import androidx.activity.EdgeToEdge;
import androidx.activity.SystemBarStyle;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import dev.nxnative.android.ui.PeanutsUiHandle;
import dev.nxnative.android.ui.PeanutsUiHost;
import dev.nxnative.android.ui.config.UiConfig;
import dev.nxnative.android.ui.config.UiConfigLoader;
import dev.nxnative.android.ui.screens.LauncherActions;
import dev.peanuts.GameReturn;
import dev.peanuts.PeanutsPrefs;
import dev.peanuts.Screens;
import dev.peanuts.build.BuildHistory;
import dev.peanuts.build.BuildListener;
import dev.peanuts.build.BuildPipeline;
import dev.peanuts.build.BuildRequest;
import dev.peanuts.build.ImporterPort;
import dev.peanuts.build.ModdedBuild;
import dev.peanuts.mods.ModRuntime;
import dev.peanuts.mods.ModStore;

/**
 * Single-game ComponentActivity shell for the generic Jetpack Compose UI.
 * Enforces strict profile-driven multi-layer validation (SetupValidator + Profile + ImporterPort)
 * for prod.keys, Firmware .zip, Game Folder, Update Folder (including supported build version), and DLC Folder.
 */
public class MainActivity extends ComponentActivity implements LauncherActions {
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private PeanutsUiHandle uiHandle;

    private volatile boolean building = false;
    private volatile boolean buildPaused = false;
    private volatile int activeBuildId = 0;
    private volatile boolean gameLaunching = false;
    private volatile long lastLaunchAttemptMs = 0L;
    private volatile long lastResumeRefreshMs = 0L;
    private volatile int lastPercent = 0;
    private volatile int lastStep = 0;
    private volatile int lastStepPercent = -1;
    private volatile String lastEtaText = "";
    private volatile BuildRequest lastBuildRequest = null;
    private volatile File selectedGameFolder;
    private volatile File selectedBaseInput;
    private volatile String selectedBaseTitleId = "";
    private volatile String selectedBaseAppId = "";
    private volatile String selectedBaseName = "";
    private volatile boolean selectedBaseIsNupOrDump = false;
    private volatile boolean selectedBaseIncludesUpdate = false;

    private volatile File selectedUpdateFolder;
    private volatile File selectedUpdateFile;

    private volatile File selectedDlcFolder;
    private volatile List<File> selectedDlcFiles = new ArrayList<>();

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

    private final ActivityResultLauncher<String[]> pickLsfgDll = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(),
            uri -> {
                if (uri == null) return;
                io.execute(() -> {
                    String err = Lsfg.install(this, uri);
                    runOnUiThread(() -> {
                        android.widget.Toast.makeText(
                                this,
                                err == null ? "Lossless.dll installed" : ("Lossless.dll error: " + err),
                                android.widget.Toast.LENGTH_LONG
                        ).show();
                        if (uiHandle != null) uiHandle.requestRefresh();
                    });
                });
            }
    );

    private volatile boolean packImporting = false;
    private volatile File importedPackDir;
    private final Runnable buildWaitObserver = this::syncBuildWaitState;

    private final ActivityResultLauncher<String[]> pickPackZip = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(),
            uri -> {
                if (uri != null) importPackFromZipUriAsync(uri);
            }
    );

    private final ActivityResultLauncher<String[]> pickProfileFile = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(),
            uri -> {
                if (uri != null) importProfileFromUriAsync(uri);
            }
    );

    private final ActivityResultLauncher<Uri> pickPackFolder = registerForActivityResult(
            new ActivityResultContracts.OpenDocumentTree(),
            uri -> {
                if (uri != null) importPackFromFolderUriAsync(uri);
            }
    );

    private final ActivityResultLauncher<String[]> pickModZip = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(),
            uri -> {
                if (uri == null) return;
                String tid = activeTitleIdForSettings();
                String name = queryDisplayName(uri);
                io.execute(() -> {
                    String err = SettingsBridge.importModZipBlocking(this, tid, uri, name);
                    runOnUiThread(() -> {
                        android.widget.Toast.makeText(this, err == null ? "Mod imported" : err, android.widget.Toast.LENGTH_LONG).show();
                        if (uiHandle != null) uiHandle.requestRefresh();
                    });
                });
            }
    );

    private final ActivityResultLauncher<String[]> pickCheatsFile = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(),
            uri -> {
                if (uri == null) return;
                String tid = activeTitleIdForSettings();
                String name = queryDisplayName(uri);
                io.execute(() -> {
                    String err = SettingsBridge.importCheatsUriBlocking(this, tid, uri, name);
                    runOnUiThread(() -> {
                        android.widget.Toast.makeText(this, err == null ? "Cheats imported" : err, android.widget.Toast.LENGTH_LONG).show();
                        if (uiHandle != null) uiHandle.requestRefresh();
                    });
                });
            }
    );

    private final ActivityResultLauncher<String[]> pickAmiiboFile = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(),
            uri -> {
                if (uri == null) return;
                io.execute(() -> {
                    String msg = SettingsBridge.importAmiiboUriBlocking(this, uri);
                    runOnUiThread(() -> {
                        android.widget.Toast.makeText(this, msg, android.widget.Toast.LENGTH_LONG).show();
                        if (uiHandle != null) uiHandle.requestRefresh();
                    });
                });
            }
    );

    private static final String STATE_PENDING_EXPORT_SAVE_PATH = "pending_export_save_path";
    private static final String STATE_SELECTED_GAME_FOLDER = "selected_game_folder";
    private static final String STATE_SELECTED_BASE_INPUT = "selected_base_input";
    private static final String STATE_SELECTED_BASE_TITLE_ID = "selected_base_title_id";
    private static final String STATE_SELECTED_BASE_APP_ID = "selected_base_app_id";
    private static final String STATE_SELECTED_BASE_NAME = "selected_base_name";
    private static final String STATE_SELECTED_BASE_IS_NUP = "selected_base_is_nup_or_dump";
    private static final String STATE_SELECTED_BASE_INC_UPD = "selected_base_includes_update";
    private static final String STATE_SELECTED_UPDATE_FOLDER = "selected_update_folder";
    private static final String STATE_SELECTED_UPDATE_FILE = "selected_update_file";
    private static final String STATE_SELECTED_DLC_FOLDER = "selected_dlc_folder";
    private static final String STATE_IMPORTED_PACK_DIR = "imported_pack_dir";
    private String pendingExportSavePath;

    private final ActivityResultLauncher<String> createSaveZip = registerForActivityResult(
            new ActivityResultContracts.CreateDocument("application/zip"),
            uri -> {
                String path = pendingExportSavePath;
                pendingExportSavePath = null;
                if (uri == null || path == null || path.isEmpty()) return;
                io.execute(() -> {
                    String err = SettingsBridge.exportSaveZipBlocking(this, path, uri);
                    runOnUiThread(() -> android.widget.Toast.makeText(
                            this, err == null ? "Backup exported to .zip" : err, android.widget.Toast.LENGTH_LONG
                    ).show());
                });
            }
    );

    private final ActivityResultLauncher<String[]> pickSaveZip = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(),
            uri -> {
                if (uri == null) return;
                String tid = activeTitleIdForSettings();
                io.execute(() -> {
                    String err = SettingsBridge.importSaveZipBlocking(this, tid, uri);
                    runOnUiThread(() -> {
                        android.widget.Toast.makeText(this, err == null ? "Save imported" : err, android.widget.Toast.LENGTH_LONG).show();
                        if (uiHandle != null) uiHandle.requestRefresh();
                    });
                });
            }
    );

    private final ActivityResultLauncher<String[]> pickDriverZip = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(),
            uri -> {
                if (uri == null) return;
                GpuDriver.picked(this, uri, () -> {
                    GpuDriver.Info sel = GpuDriver.selected(this);
                    String tid = activeTitleIdForSettings();
                    if (sel != null && tid != null && !tid.isEmpty()) {
                        GpuDriver.choice(this, tid, sel.dir.getName());
                    }
                    if (uiHandle != null) uiHandle.requestRefresh();
                });
            }
    );

    private final ActivityResultLauncher<String> requestNotificationPermission = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(),
            granted -> {}
    );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        EdgeToEdge.enable(
                this,
                SystemBarStyle.dark(Color.TRANSPARENT),
                SystemBarStyle.dark(Color.TRANSPARENT)
        );
        super.onCreate(savedInstanceState);
        if (savedInstanceState != null) {
            pendingExportSavePath = savedInstanceState.getString(STATE_PENDING_EXPORT_SAVE_PATH);
            selectedGameFolder = fileFromState(savedInstanceState, STATE_SELECTED_GAME_FOLDER);
            selectedBaseInput = fileFromState(savedInstanceState, STATE_SELECTED_BASE_INPUT);
            selectedBaseTitleId = savedInstanceState.getString(STATE_SELECTED_BASE_TITLE_ID, "");
            selectedBaseAppId = savedInstanceState.getString(STATE_SELECTED_BASE_APP_ID, "");
            selectedBaseName = savedInstanceState.getString(STATE_SELECTED_BASE_NAME, "");
            selectedBaseIsNupOrDump = savedInstanceState.getBoolean(STATE_SELECTED_BASE_IS_NUP, false);
            selectedBaseIncludesUpdate = savedInstanceState.getBoolean(STATE_SELECTED_BASE_INC_UPD, false);
            selectedUpdateFolder = fileFromState(savedInstanceState, STATE_SELECTED_UPDATE_FOLDER);
            selectedUpdateFile = fileFromState(savedInstanceState, STATE_SELECTED_UPDATE_FILE);
            selectedDlcFolder = fileFromState(savedInstanceState, STATE_SELECTED_DLC_FOLDER);
            importedPackDir = fileFromState(savedInstanceState, STATE_IMPORTED_PACK_DIR);
        }

        uiHandle = PeanutsUiHost.attach(this, this);
        BuildPipeline.observe(buildWaitObserver);
        reattachRunningBuild();
        handleIncomingIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIncomingIntent(intent);
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        if (pendingExportSavePath != null) {
            outState.putString(STATE_PENDING_EXPORT_SAVE_PATH, pendingExportSavePath);
        }
        putFileState(outState, STATE_SELECTED_GAME_FOLDER, selectedGameFolder);
        putFileState(outState, STATE_SELECTED_BASE_INPUT, selectedBaseInput);
        outState.putString(STATE_SELECTED_BASE_TITLE_ID, selectedBaseTitleId != null ? selectedBaseTitleId : "");
        outState.putString(STATE_SELECTED_BASE_APP_ID, selectedBaseAppId != null ? selectedBaseAppId : "");
        outState.putString(STATE_SELECTED_BASE_NAME, selectedBaseName != null ? selectedBaseName : "");
        outState.putBoolean(STATE_SELECTED_BASE_IS_NUP, selectedBaseIsNupOrDump);
        outState.putBoolean(STATE_SELECTED_BASE_INC_UPD, selectedBaseIncludesUpdate);
        putFileState(outState, STATE_SELECTED_UPDATE_FOLDER, selectedUpdateFolder);
        putFileState(outState, STATE_SELECTED_UPDATE_FILE, selectedUpdateFile);
        putFileState(outState, STATE_SELECTED_DLC_FOLDER, selectedDlcFolder);
        putFileState(outState, STATE_IMPORTED_PACK_DIR, importedPackDir);
    }

    private static void putFileState(Bundle outState, String key, File f) {
        if (f != null) outState.putString(key, f.getPath());
    }

    private static File fileFromState(Bundle state, String key) {
        String p = state.getString(key);
        return (p != null && !p.isEmpty()) ? new File(p) : null;
    }

    private boolean isSetupBusy() {
        return building || packImporting || BuildPipeline.running() != 0;
    }

    @Override
    protected void onResume() {
        super.onResume();
        gameLaunching = false;
        BuildPipeline.front(true);
        BuildPipeline.resume(this);
        reattachRunningBuild();
        long now = android.os.SystemClock.elapsedRealtime();
        if (uiHandle != null && (building || now - lastResumeRefreshMs >= 1500L)) {
            lastResumeRefreshMs = now;
            uiHandle.requestRefresh();
        }
    }

    @Override
    protected void onPause() {
        BuildPipeline.front(false);
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        int id = activeBuildId;
        if (id != 0) BuildPipeline.detach(id);
        BuildPipeline.unobserve(buildWaitObserver);
        super.onDestroy();
        io.shutdownNow();
    }

    private void syncBuildWaitState() {
        if (!building || uiHandle == null) return;
        if (BuildPipeline.held()) {
            buildPaused = true;
            uiHandle.setBuildProgress(true, true, false, lastPercent, lastStep, lastStepPercent, "Paused", "Build paused", false);
            return;
        }
        String wait = BuildPipeline.waitReason();
        int waitingId = BuildPipeline.waitingFor();
        if (wait != null && (waitingId == 0 || activeBuildId == 0 || waitingId == activeBuildId)) {
            String msg = dev.peanuts.build.BuildQueue.waitText(wait);
            if (msg == null || msg.isEmpty()) msg = "Waiting (" + wait + ")...";
            uiHandle.setBuildProgress(true, false, false, lastPercent, lastStep, lastStepPercent, "Waiting", msg, false);
        } else if (!buildPaused) {
            uiHandle.setBuildProgress(true, false, false, lastPercent, lastStep, lastStepPercent, lastEtaText, "", false);
        }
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
                try {
                    startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));
                } catch (Exception fallbackErr) {
                    try {
                        startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.parse("package:" + getPackageName())));
                    } catch (Exception ignored) {
                        android.widget.Toast.makeText(
                                this,
                                "Open Settings -> Apps -> Special app access -> All files access.",
                                android.widget.Toast.LENGTH_LONG
                        ).show();
                    }
                }
            }
        }
    }

    @Override
    public void onSelectProdKeys() {
        if (isSetupBusy()) return;
        // Android has no standard MIME type for .keys files; strict content & JNI validation runs before saving.
        pickProdKeys.launch(new String[]{"*/*"});
    }

    @Override
    public void onSelectFirmware() {
        if (isSetupBusy()) return;
        // Allow ZIP and octet-stream (some OEM pickers tag .zip as octet-stream); strict ZIP/NCA validation runs before install.
        pickFirmwareZip.launch(new String[]{
                "application/zip",
                "application/x-zip-compressed",
                "application/octet-stream"
        });
    }

    @Override
    public void onSelectGameFolder() {
        if (isSetupBusy()) return;
        if (!hasAllFilesAccess()) {
            onAllowFilesAccess();
            return;
        }
        pickGameFolder.launch(null);
    }

    @Override
    public void onSelectUpdateFolder() {
        if (isSetupBusy()) return;
        if (!hasAllFilesAccess()) {
            onAllowFilesAccess();
            return;
        }
        pickUpdateFolder.launch(null);
    }

    @Override
    public void onSelectDlcFolder() {
        if (isSetupBusy()) return;
        if (!hasAllFilesAccess()) {
            onAllowFilesAccess();
            return;
        }
        pickDlcFolder.launch(null);
    }

    @Override
    public void onClearUpdateFolder() {
        if (isSetupBusy()) return;
        selectedUpdateFolder = null;
        selectedUpdateFile = null;
        if (uiHandle != null) uiHandle.setUpdateFolder("", "");
    }

    @Override
    public void onClearDlcFolder() {
        if (isSetupBusy()) return;
        selectedDlcFolder = null;
        selectedDlcFiles = new ArrayList<>();
        if (uiHandle != null) uiHandle.setDlcFolder("", "", 0);
    }

    @Override
    public void onClearImportedPack() {
        if (isSetupBusy()) return;
        importedPackDir = null;
        if (uiHandle != null) uiHandle.setPackImported("", "");
    }

    @Override
    public void onSetupAndBuild() {
        startSetupAndBuild();
    }

    @Override
    public void onPauseBuild() {
        buildPaused = true;
        BuildPipeline.pause(this);
        if (uiHandle != null) {
            uiHandle.setBuildProgress(
                    true,
                    true,
                    false,
                    lastPercent,
                    lastStep,
                    lastStepPercent,
                    "Paused",
                    "Build paused",
                    false
            );
        }
    }

    @Override
    public void onResumeBuild() {
        buildPaused = false;
        building = true;
        dev.peanuts.build.BuildQueue q = BuildPipeline.queue(this);
        dev.peanuts.build.BuildQueue.Item nextItem = q != null ? q.next() : null;
        int resumeId = activeBuildId != 0 ? activeBuildId : (BuildPipeline.running() != 0 ? BuildPipeline.running() : (nextItem != null ? nextItem.id : 0));
        if (resumeId != 0) {
            activeBuildId = resumeId;
            BuildPipeline.attach(resumeId, createBuildListener());
            BuildPipeline.release(this);
        } else if (lastBuildRequest != null) {
            startBuildRequest(lastBuildRequest);
            return;
        } else {
            BuildPipeline.release(this);
        }
        if (uiHandle != null) {
            uiHandle.setBuildProgress(
                    true,
                    false,
                    false,
                    lastPercent,
                    lastStep,
                    lastStepPercent,
                    lastEtaText,
                    "Resuming build...",
                    false
            );
        }
    }

    @Override
    public void onStopBuild() {
        int runningId = BuildPipeline.running();
        int id = activeBuildId != 0 ? activeBuildId : runningId;
        if (id != 0) {
            BuildPipeline.detach(id);
        }
        if (runningId != 0) {
            BuildPipeline.cancel(this);
        } else if (id != 0) {
            BuildPipeline.remove(this, id);
            dev.peanuts.build.BuildQueue q = BuildPipeline.queue(this);
            if (q != null && q.held() && q.next() == null) {
                q.release();
            }
        } else if (BuildPipeline.held() || (BuildPipeline.queue(this) != null && BuildPipeline.queue(this).next() != null)) {
            BuildPipeline.cancelAll(this);
        }
        building = false;
        buildPaused = false;
        activeBuildId = 0;
        lastBuildRequest = null;
        if (uiHandle != null) {
            uiHandle.setBuildProgress(false, false, false, 0, 0, -1, "", "Build stopped.", false);
        }
    }

    @Override
    public void onPlayGame(String titleId, String name, String gameDir, String packDir) {
        launchGame(new Game(titleId, name, gameDir, packDir));
    }

    @Override
    public void onPickLsfgDll() {
        pickLsfgDll.launch(new String[]{"*/*"});
    }

    @Override
    public void onImportPackZip() {
        if (building || packImporting) {
            notifyBusy("Wait for the current build or import to finish.");
            return;
        }
        pickPackZip.launch(new String[]{
                "application/zip",
                "application/x-zip-compressed",
                "application/octet-stream",
                "*/*"
        });
    }

    @Override
    public void onImportPackFolder() {
        if (building || packImporting) {
            notifyBusy("Wait for the current build or import to finish.");
            return;
        }
        pickPackFolder.launch(null);
    }

    @Override
    public void onImportProfile() {
        if (building || packImporting) {
            notifyBusy("Wait for the current build or import to finish.");
            return;
        }
        pickProfileFile.launch(new String[]{
                "application/zip",
                "application/x-zip-compressed",
                "text/tab-separated-values",
                "text/plain",
                "application/octet-stream",
                "*/*"
        });
    }

    @Override
    public void onResetProfile() {
        if (building || packImporting) {
            notifyBusy("Wait for the current build or import to finish.");
            return;
        }
        io.execute(() -> {
            try {
                ProfileOverride.clear(getFilesDir());
                clearSelectedGameInputs();
                SetupValidator.ProfileSpec defSpec = activeProfileSpec();
                boolean defReady = defSpec != null && EngineBridge.isGameReady(this, defSpec.titleId);
                String defId = defSpec != null ? defSpec.titleId : "";
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (uiHandle != null) {
                        uiHandle.clearGameSelections();
                        uiHandle.setBuildProgress(false, false, 0, "Setup target set to APK default (imported profiles stay active).", false);
                        uiHandle.requestRefresh();
                        if (defReady) uiHandle.openReadyGame(defId);
                        else uiHandle.openSetup();
                    }
                    android.widget.Toast.makeText(this, "Setup target: APK default", android.widget.Toast.LENGTH_SHORT).show();
                });
            } catch (Exception e) {
                String msg = e.getMessage() != null ? e.getMessage() : "Could not reset profile.";
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (uiHandle != null) uiHandle.setBuildProgress(false, false, 0, msg, true);
                    android.widget.Toast.makeText(this, msg, android.widget.Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    @Override
    public void onSwitchProfile(String titleId) {
        if (building || packImporting) {
            notifyBusy("Wait for the current build or import to finish.");
            return;
        }
        io.execute(() -> {
            try {
                ProfileOverride.SavedProfile switched = ProfileOverride.activate(getFilesDir(), titleId);
                clearSelectedGameInputs();
                boolean ready = EngineBridge.isGameReady(this, switched.titleId);
                String msg = ready
                        ? "Selected ready game: " + switched.name + " (" + switched.titleId + ")"
                        : "Setup target: " + switched.name + " (" + switched.titleId + ")";
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (uiHandle != null) {
                        uiHandle.clearGameSelections();
                        uiHandle.setBuildProgress(false, false, 0, msg, false);
                        uiHandle.requestRefresh();
                        if (ready) uiHandle.openReadyGame(switched.titleId);
                        else uiHandle.openSetup();
                    }
                    android.widget.Toast.makeText(this, msg, android.widget.Toast.LENGTH_SHORT).show();
                });
            } catch (Exception e) {
                String msg = e.getMessage() != null ? e.getMessage() : "Could not switch profile.";
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (uiHandle != null) uiHandle.setBuildProgress(false, false, 0, msg, true);
                    android.widget.Toast.makeText(this, msg, android.widget.Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    @Override
    public void onDeleteProfile(String titleId) {
        if (building || packImporting) {
            notifyBusy("Wait for the current build or import to finish.");
            return;
        }
        io.execute(() -> {
            try {
                boolean wasSetupTarget = ProfileOverride.isSetupTarget(titleId);
                ProfileOverride.remove(getFilesDir(), titleId);
                if (wasSetupTarget) clearSelectedGameInputs();
                String msg = wasSetupTarget
                        ? "Removed profile " + titleId + " (Setup target reset to APK default)"
                        : "Removed imported profile " + titleId;
                runOnUiThread(() -> {
                    if (uiHandle != null) {
                        if (wasSetupTarget) uiHandle.clearGameSelections();
                        uiHandle.setBuildProgress(false, false, 0, msg, false);
                        uiHandle.requestRefresh();
                    }
                    android.widget.Toast.makeText(this, msg, android.widget.Toast.LENGTH_SHORT).show();
                });
            } catch (Exception e) {
                String msg = e.getMessage() != null ? e.getMessage() : "Could not remove profile.";
                runOnUiThread(() -> {
                    if (uiHandle != null) uiHandle.setBuildProgress(false, false, 0, msg, true);
                    android.widget.Toast.makeText(this, msg, android.widget.Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    /**
     * Ensures an imported profile override has a compiled <TITLEID>.profile.bin on disk
     * by asking :pack (PackService.MSG_COMPILE_PROFILE) to run gen_runtime_profile.py.
     * Must be called off the main thread. Returns null on success or when not needed.
     */
    private String ensureImportedProfileBinSync(String titleId) {
        if (!BuildConfig.NX_GENERIC_HOST || titleId == null || titleId.trim().isEmpty()) return null;
        final String id = titleId.trim().toUpperCase(Locale.ROOT);
        ProfileOverride.init(getFilesDir());
        if (!ProfileOverride.isActive(id) || ProfileOverride.findProfileBin(id) != null) return null;

        final java.util.concurrent.CountDownLatch latch = new java.util.concurrent.CountDownLatch(1);
        final boolean[] okOut = new boolean[] { false };
        final String[] errOut = new String[] { "Timed out compiling imported game profile." };
        final android.os.HandlerThread replyThread = new android.os.HandlerThread("profile-compile-reply");
        replyThread.start();
        final android.os.Messenger replyTo = new android.os.Messenger(new android.os.Handler(replyThread.getLooper(), msg -> {
            if (msg.what == PackService.MSG_COMPILE_PROFILE_DONE) {
                Bundle b = msg.getData();
                okOut[0] = b.getBoolean(PackService.KEY_PROFILE_OK, false);
                errOut[0] = b.getString(PackService.KEY_PROFILE_ERROR, "");
                latch.countDown();
                return true;
            }
            return false;
        }));

        final Context appCtx = getApplicationContext();
        final android.content.ServiceConnection conn = new android.content.ServiceConnection() {
            @Override public void onServiceConnected(android.content.ComponentName name, android.os.IBinder binder) {
                try {
                    android.os.Messenger svc = new android.os.Messenger(binder);
                    android.os.Message req = android.os.Message.obtain(null, PackService.MSG_COMPILE_PROFILE);
                    Bundle b = new Bundle();
                    b.putString(PackService.KEY_PROFILE_TITLE, id);
                    req.setData(b);
                    req.replyTo = replyTo;
                    svc.send(req);
                } catch (Exception e) {
                    errOut[0] = "Could not send profile compile request: " + e.getMessage();
                    latch.countDown();
                }
            }
            @Override public void onServiceDisconnected(android.content.ComponentName name) {
                errOut[0] = "Packer service disconnected while compiling game profile.";
                latch.countDown();
            }
            @Override public void onBindingDied(android.content.ComponentName name) {
                errOut[0] = "Packer service stopped while compiling game profile.";
                latch.countDown();
            }
            @Override public void onNullBinding(android.content.ComponentName name) {
                errOut[0] = "Packer service refused binding for profile compilation.";
                latch.countDown();
            }
        };

        boolean bound = false;
        try {
            bound = appCtx.bindService(new Intent(appCtx, PackService.class), conn, Context.BIND_AUTO_CREATE);
            if (!bound) return "Could not start packer service to compile imported profile.";
            if (!latch.await(60, java.util.concurrent.TimeUnit.SECONDS)) {
                return "Timed out compiling imported game profile.";
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return "Interrupted while compiling imported game profile.";
        } catch (Exception e) {
            return "Could not compile imported game profile: " + e.getMessage();
        } finally {
            if (bound) {
                try { appCtx.unbindService(conn); } catch (Exception ignored) {}
            }
            replyThread.quitSafely();
        }
        if (!okOut[0]) {
            return (errOut[0] != null && !errOut[0].isEmpty()) ? errOut[0] : "Could not compile imported game profile.";
        }
        return ProfileOverride.findProfileBin(id) != null
                ? null
                : "Imported profile compiled but profile.bin is still missing.";
    }

    private void clearSelectedGameInputs() {
        selectedGameFolder = null;
        selectedBaseInput = null;
        selectedBaseTitleId = "";
        selectedBaseAppId = "";
        selectedBaseName = "";
        selectedBaseIsNupOrDump = false;
        selectedBaseIncludesUpdate = false;
        selectedUpdateFolder = null;
        selectedUpdateFile = null;
        selectedDlcFolder = null;
        selectedDlcFiles = new ArrayList<>();
        importedPackDir = null;
    }

    private void importProfileFromUriAsync(Uri uri) {
        runOnUiThread(() -> {
            if (uiHandle != null) uiHandle.setVerifying(true, "Importing game profile...");
        });
        io.execute(() -> {
            try {
                String displayName = queryDisplayName(uri);
                ProfileOverride.ImportResult res;
                try (java.io.InputStream in = getContentResolver().openInputStream(uri)) {
                    if (in == null) throw new java.io.IOException("Could not open selected profile file.");
                    res = ProfileOverride.importStream(getFilesDir(), in, displayName);
                }
                String compileNote = "";
                if (BuildConfig.NX_GENERIC_HOST && ProfileOverride.findProfileBin(res.titleId) == null) {
                    runOnUiThread(() -> {
                        if (uiHandle != null) uiHandle.setVerifying(true, "Compiling game profile...");
                    });
                    String compileErr = ensureImportedProfileBinSync(res.titleId);
                    if (compileErr != null && !compileErr.isEmpty()) {
                        compileNote = " (profile.bin pending: " + compileErr + ")";
                    }
                }
                clearSelectedGameInputs();
                String status = "Imported profile: " + res.name + " (" + res.titleId + ") — active for Setup & Play" + compileNote;
                runOnUiThread(() -> {
                    if (uiHandle != null) {
                        uiHandle.clearGameSelections();
                        uiHandle.setBuildProgress(false, false, 0, status, false);
                        uiHandle.requestRefresh();
                        uiHandle.openSetup();
                    }
                    android.widget.Toast.makeText(this, status, android.widget.Toast.LENGTH_LONG).show();
                });
            } catch (Exception e) {
                String msg = e.getMessage() != null ? e.getMessage() : "Could not import game profile.";
                runOnUiThread(() -> {
                    if (uiHandle != null) {
                        uiHandle.setVerifying(false, "");
                        uiHandle.setBuildProgress(false, false, 0, msg, true);
                    }
                    android.widget.Toast.makeText(this, msg, android.widget.Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    @Override
    public void onImportModZip() {
        pickModZip.launch(new String[]{"application/zip", "application/x-zip-compressed", "*/*"});
    }

    @Override
    public void onImportCheatsFile() {
        pickCheatsFile.launch(new String[]{"text/plain", "application/zip", "*/*"});
    }

    @Override
    public void onImportAmiiboFile() {
        pickAmiiboFile.launch(new String[]{"application/octet-stream", "application/zip", "*/*"});
    }

    @Override
    public void onImportSaveZip() {
        pickSaveZip.launch(new String[]{"application/zip", "application/x-zip-compressed", "*/*"});
    }

    @Override
    public void onExportSaveZip(String backupPath, String suggestedName) {
        pendingExportSavePath = backupPath;
        createSaveZip.launch(suggestedName != null && !suggestedName.isEmpty() ? suggestedName : "save-backup.zip");
    }

    @Override
    public void onInstallDriverZip() {
        pickDriverZip.launch(new String[]{
                "application/zip",
                "application/x-zip-compressed"
        });
    }

    // ---- Strict Off-Main-Thread Setup Handlers ----

    private boolean hasAllFilesAccess() {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.R || Environment.isExternalStorageManager();
    }

    private SetupValidator.ProfileSpec activeProfileSpec() {
        UiConfig cfg = UiConfigLoader.INSTANCE.load(this);
        return EngineBridge.resolveActiveProfileSpec(cfg.getTargetTitleId());
    }

    private void installKeysAsync(Uri uri) {
        runOnUiThread(() -> {
            if (uiHandle != null) uiHandle.setVerifying(true, "Verifying prod.keys...");
        });
        io.execute(() -> {
            File tmp = new File(getCacheDir(), "prod.keys.staging");
            try {
                UriMeta meta = queryUriMeta(uri);
                if (SetupValidator.isForbiddenKeysName(meta.displayName)) {
                    rejectRow("keys", "Invalid file (" + meta.displayName + "). Select a Switch prod.keys text file.");
                    return;
                }
                if (meta.size == 0) {
                    rejectRow("keys", "Selected file is empty.");
                    return;
                }
                if (meta.size > SetupValidator.MAX_KEYS_BYTES) {
                    rejectRow("keys", "File is too large (> 2 MB). Select your prod.keys text file.");
                    return;
                }

                copyUriToFileCapped(uri, tmp, SetupValidator.MAX_KEYS_BYTES);
                SetupValidator.ValidationResult check = SetupValidator.validateKeysFile(tmp);
                if (!check.valid) {
                    rejectRow("keys", check.error);
                    return;
                }

                ImporterPort imp = ImporterPort.get();
                if (imp.available()) {
                    int rc = imp.keys(tmp.getPath());
                    if (rc != 0) {
                        String err = imp.lastError();
                        File existing = PeanutsPrefs.keysFile(this);
                        if (!SetupValidator.isValidKeysFile(existing) || imp.keys(existing.getPath()) != 0) {
                            ImporterPort.invalidateKeys();
                        }
                        rejectRow("keys", "Invalid prod.keys: " + (err != null && !err.isEmpty() ? err : "failed key check"));
                        return;
                    }
                }

                File dst = PeanutsPrefs.keysFile(this);
                if (dst.getParentFile() != null) dst.getParentFile().mkdirs();
                copyFileAtomically(tmp, dst);
                if (imp.available()) {
                    ImporterPort.invalidateKeys();
                    if (imp.keys(dst.getPath()) != 0) {
                        String err = imp.lastError();
                        rejectRow("keys", "Failed to load installed prod.keys: " + (err != null && !err.isEmpty() ? err : "key load error"));
                        return;
                    }
                    ImporterPort.ensureKeys(this);
                }

                runOnUiThread(() -> {
                    if (uiHandle != null) {
                        uiHandle.setRowError("keys", "");
                        uiHandle.setBuildProgress(false, false, 0, "prod.keys verified and installed.", false);
                        uiHandle.requestRefresh();
                    }
                });
                File curGame = selectedGameFolder;
                if (curGame != null && curGame.isDirectory()) {
                    validateAndApplyGameFolder(curGame);
                } else {
                    File curUpd = selectedUpdateFolder;
                    if (curUpd != null && curUpd.isDirectory()) validateAndApplyUpdateFolder(curUpd);
                    File curDlc = selectedDlcFolder;
                    if (curDlc != null && curDlc.isDirectory()) validateAndApplyDlcFolder(curDlc);
                }
            } catch (Exception e) {
                rejectRow("keys", "Could not verify prod.keys: " + e.getMessage());
            } finally {
                if (tmp.exists()) tmp.delete();
            }
        });
    }

    private void installFirmwareAsync(Uri uri) {
        runOnUiThread(() -> {
            if (uiHandle != null) uiHandle.setVerifying(true, "Verifying Switch firmware archive...");
        });
        io.execute(() -> {
            if (!ensureVerifiedKeysLoaded()) {
                rejectRow("firmware", "Select a valid prod.keys file first before installing firmware.");
                return;
            }
            File tmp = null;
            try {
                UriMeta meta = queryUriMeta(uri);
                if (meta.displayName != null && !SetupValidator.isValidFirmwareZipName(meta.displayName)) {
                    rejectRow("firmware", "Invalid file (" + meta.displayName + "). Select a Switch firmware .zip archive.");
                    return;
                }

                String local = PathUtil.documentToPath(uri);
                File fwFile = (local != null && new File(local).isFile() && new File(local).canRead())
                        ? new File(local) : null;
                if (fwFile == null) {
                    tmp = new File(getCacheDir(), "firmware-import.zip");
                    copyUriToFileCapped(uri, tmp, 2L * 1024L * 1024L * 1024L);
                    fwFile = tmp;
                }

                SetupValidator.ValidationResult zipCheck = SetupValidator.validateFirmwareZipFile(fwFile);
                if (!zipCheck.valid) {
                    rejectRow("firmware", zipCheck.error);
                    return;
                }

                runOnUiThread(() -> {
                    if (uiHandle != null) {
                        uiHandle.setVerifying(true,
                                "Extracting firmware shared fonts (" + zipCheck.count + " NCAs)...");
                    }
                });

                File out = PeanutsPrefs.fontsDir(this);
                out.mkdirs();
                ImporterPort imp = ImporterPort.get();
                int r = imp.firmwareFonts(fwFile.getPath(), out.getPath());
                String err = imp.lastError();
                if (r != 0 || !PeanutsPrefs.hasFonts(this)) {
                    rejectRow("firmware", "Firmware verification failed: "
                            + (err != null && !err.isEmpty() ? err : "shared fonts not found or keys mismatch"));
                    return;
                }

                PeanutsPrefs.firmwareRead(this, 3);
                runOnUiThread(() -> {
                    if (uiHandle != null) {
                        uiHandle.setRowError("firmware", "");
                        uiHandle.setVerifying(false, "");
                        uiHandle.setBuildProgress(false, false, 0, "Switch firmware verified and installed.", false);
                        uiHandle.requestRefresh();
                    }
                });
            } catch (Exception e) {
                rejectRow("firmware", "Firmware error: " + e.getMessage());
            } finally {
                if (tmp != null && tmp.exists()) tmp.delete();
            }
        });
    }

    private void handleFolderPick(Uri treeUri, String kind) {
        if (treeUri == null) return;
        File dir = resolveTreePath(treeUri);
        if (dir == null || !dir.isDirectory()) {
            String auth = treeUri.getAuthority();
            rejectRow(kind, "Could not resolve folder path on shared storage" + (auth != null && !auth.isEmpty() ? " (" + auth + "). Try selecting it from Internal Storage or SD Card." : "."));
            return;
        }

        runOnUiThread(() -> {
            if (uiHandle != null) uiHandle.setVerifying(true, "Verifying " + kind + " folder...");
        });

        io.execute(() -> {
            if ("game".equals(kind)) {
                validateAndApplyGameFolder(dir);
            } else if ("update".equals(kind)) {
                validateAndApplyUpdateFolder(dir);
            } else if ("dlc".equals(kind)) {
                validateAndApplyDlcFolder(dir);
            }
        });
    }

    private void validateAndApplyGameFolder(File dir) {
        boolean keysReady = ensureVerifiedKeysLoaded();
        SetupValidator.ProfileSpec profile = activeProfileSpec();
        SetupValidator.ProbeProvider probeProvider = f -> ImporterPort.get().probe(f.getPath());
        SetupValidator.GameFolderResult res = SetupValidator.validateGameFolder(
                dir,
                keysReady,
                profile,
                probeProvider,
                Pack::playableIdOf
        );
        if (!res.valid) {
            // Auto-switch Setup Target if the picked game matches another installed profile.
            String curId = profile != null ? profile.titleId : "";
            for (Profile cand : Profile.all()) {
                if (cand.titleId.equalsIgnoreCase(curId)) continue;
                SetupValidator.ProfileSpec candSpec = EngineBridge.profileSpecFor(cand.titleId);
                if (candSpec == null) continue;
                SetupValidator.GameFolderResult candRes = SetupValidator.validateGameFolder(
                        dir,
                        keysReady,
                        candSpec,
                        probeProvider,
                        Pack::playableIdOf
                );
                if (candRes.valid) {
                    try {
                        if (ProfileOverride.isActive(cand.titleId)) {
                            ProfileOverride.activate(getFilesDir(), cand.titleId);
                        } else {
                            ProfileOverride.deactivate(getFilesDir());
                        }
                        profile = candSpec;
                        res = candRes;
                        selectedUpdateFolder = null;
                        selectedUpdateFile = null;
                        selectedDlcFolder = null;
                        selectedDlcFiles = new ArrayList<>();
                        importedPackDir = null;
                        final String switchedName = cand.name;
                        runOnUiThread(() -> {
                            if (uiHandle != null) {
                                uiHandle.setUpdateFolderSelected("", "");
                                uiHandle.setDlcFolderSelected("", "", 0);
                                uiHandle.setPackImported("", "");
                                uiHandle.requestRefresh();
                            }
                            android.widget.Toast.makeText(this, "Auto-selected profile: " + switchedName, android.widget.Toast.LENGTH_SHORT).show();
                        });
                    } catch (Exception e) {
                        Log.w("nxnative", "Auto-switch profile failed for " + cand.titleId, e);
                    }
                    break;
                }
            }
        }
        if (!res.valid) {
            selectedGameFolder = null;
            selectedBaseInput = null;
            selectedBaseTitleId = "";
            selectedBaseAppId = "";
            selectedBaseName = "";
            selectedBaseIsNupOrDump = false;
            selectedBaseIncludesUpdate = false;
            rejectRow("game", res.error);
            return;
        }

        String prevTitleId = selectedBaseTitleId;
        if (prevTitleId != null && !prevTitleId.isEmpty() && !prevTitleId.equalsIgnoreCase(res.titleId)) {
            importedPackDir = null;
            runOnUiThread(() -> {
                if (uiHandle != null) uiHandle.setPackImported("", "");
            });
        }
        selectedGameFolder = dir;
        selectedBaseInput = res.baseInput;
        selectedBaseTitleId = res.titleId;
        selectedBaseAppId = res.appId;
        selectedBaseName = res.name;
        selectedBaseIsNupOrDump = res.isNupOrDump;
        selectedBaseIncludesUpdate = res.includesSupportedUpdate;

        EngineBridge.ensureGameIcon(this, res.titleId, res.baseInput != null ? res.baseInput.getPath() : dir.getPath());
        File existingReadyPack = findReusableReadyPack(dir, res.baseInput, res.titleId);
        boolean compressedDirectNote = false;
        if (!res.isNupOrDump && res.baseInput != null && PeanutsPrefs.directNsp(this)) {
            String bn = res.baseInput.getName().toLowerCase(Locale.ROOT);
            compressedDirectNote = bn.endsWith(".nsz") || bn.endsWith(".xcz");
        }
        final String folderSummary = existingReadyPack != null
                ? res.summary + " • Existing build found (no rebuild needed)"
                : (compressedDirectNote ? res.summary + " • Compressed (.nsz/.xcz): will build .nup" : res.summary);
        final boolean hasReadyPack = existingReadyPack != null;
        final boolean finalIsNupOrDump = res.isNupOrDump || hasReadyPack;
        final boolean finalIncludesUpdate = res.includesSupportedUpdate || hasReadyPack;

        runOnUiThread(() -> {
            if (uiHandle != null) {
                uiHandle.setGameFolder(dir.getPath(), folderSummary, finalIsNupOrDump, finalIncludesUpdate);
                uiHandle.setBuildProgress(false, false, 0, "Verified Base Game: " + folderSummary, false);
            }
        });

        // Re-validate any previously picked Update or DLC folder against the newly selected Base Game.
        boolean clearedExtraForNup = false;
        if (selectedUpdateFolder != null) {
            if (res.isNupOrDump) {
                selectedUpdateFolder = null;
                selectedUpdateFile = null;
                clearedExtraForNup = true;
                runOnUiThread(() -> {
                    if (uiHandle != null) uiHandle.setUpdateFolder("", "");
                });
            } else {
                validateAndApplyUpdateFolder(selectedUpdateFolder);
            }
        }
        if (selectedDlcFolder != null) {
            if (res.isNupOrDump) {
                selectedDlcFolder = null;
                selectedDlcFiles = new ArrayList<>();
                clearedExtraForNup = true;
                runOnUiThread(() -> {
                    if (uiHandle != null) uiHandle.setDlcFolder("", "", 0);
                });
            } else {
                validateAndApplyDlcFolder(selectedDlcFolder);
            }
        }
        if (clearedExtraForNup) {
            notifyBusy("Cleared separate Update/DLC folder (not needed for .nup or dump).");
        }

        // Auto-detect matching Update and DLC files co-located in the same Game Folder.
        if (!res.isNupOrDump && !hasReadyPack) {
            if (selectedUpdateFolder == null && !res.includesSupportedUpdate) {
                SetupValidator.UpdateFolderResult autoUpd = SetupValidator.validateUpdateFolder(
                        dir, keysReady, res.appId, profile, f -> ImporterPort.get().probe(f.getPath()));
                if (autoUpd.valid) {
                    selectedUpdateFolder = dir;
                    selectedUpdateFile = autoUpd.updateFile;
                    runOnUiThread(() -> {
                        if (uiHandle != null) uiHandle.setUpdateFolder(dir.getPath(), autoUpd.summary);
                    });
                }
            }
            if (selectedDlcFolder == null) {
                SetupValidator.DlcFolderResult autoDlc = SetupValidator.validateDlcFolder(
                        dir, keysReady, res.appId, profile, f -> ImporterPort.get().probe(f.getPath()));
                if (autoDlc.valid) {
                    selectedDlcFolder = dir;
                    selectedDlcFiles = new ArrayList<>(autoDlc.dlcFiles);
                    runOnUiThread(() -> {
                        if (uiHandle != null) uiHandle.setDlcFolder(dir.getPath(), autoDlc.summary, autoDlc.dlcFiles.size());
                    });
                }
            }
        }
    }

    private void validateAndApplyUpdateFolder(File dir) {
        if (selectedBaseIsNupOrDump) {
            selectedUpdateFolder = null;
            selectedUpdateFile = null;
            rejectRow("update", "Not needed when Base Game is a .nup or dump folder.");
            return;
        }
        boolean keysReady = ensureVerifiedKeysLoaded();
        SetupValidator.ProfileSpec profile = activeProfileSpec();
        String expectedAppId = !selectedBaseAppId.isEmpty()
                ? selectedBaseAppId
                : (profile != null ? profile.titleId : "");
        SetupValidator.UpdateFolderResult res = SetupValidator.validateUpdateFolder(
                dir,
                keysReady,
                expectedAppId,
                profile,
                f -> ImporterPort.get().probe(f.getPath())
        );
        if (!res.valid) {
            selectedUpdateFolder = null;
            selectedUpdateFile = null;
            rejectRow("update", res.error);
            return;
        }

        selectedUpdateFolder = dir;
        selectedUpdateFile = res.updateFile;
        runOnUiThread(() -> {
            if (uiHandle != null) {
                uiHandle.setUpdateFolder(dir.getPath(), res.summary);
                uiHandle.setBuildProgress(false, false, 0, "Verified Update: " + res.summary, false);
            }
        });
    }

    private void validateAndApplyDlcFolder(File dir) {
        if (selectedBaseIsNupOrDump) {
            selectedDlcFolder = null;
            selectedDlcFiles = new ArrayList<>();
            rejectRow("dlc", "Not needed when Base Game is a .nup or dump folder.");
            return;
        }
        boolean keysReady = ensureVerifiedKeysLoaded();
        SetupValidator.ProfileSpec profile = activeProfileSpec();
        String expectedAppId = !selectedBaseAppId.isEmpty()
                ? selectedBaseAppId
                : (profile != null ? profile.titleId : "");
        SetupValidator.DlcFolderResult res = SetupValidator.validateDlcFolder(
                dir,
                keysReady,
                expectedAppId,
                profile,
                f -> ImporterPort.get().probe(f.getPath())
        );
        if (!res.valid) {
            selectedDlcFolder = null;
            selectedDlcFiles = new ArrayList<>();
            rejectRow("dlc", res.error);
            return;
        }

        selectedDlcFolder = dir;
        selectedDlcFiles = new ArrayList<>(res.dlcFiles);
        runOnUiThread(() -> {
            if (uiHandle != null) {
                uiHandle.setDlcFolder(dir.getPath(), res.summary, res.dlcFiles.size());
                uiHandle.setBuildProgress(false, false, 0, "Verified DLC: " + res.summary, false);
            }
        });
    }

    private void startSetupAndBuild() {
        if (packImporting) {
            notifyBusy("Wait for pack import to finish first.");
            return;
        }
        if (building || BuildPipeline.running() != 0) return;
        if (!hasAllFilesAccess()) {
            onAllowFilesAccess();
            return;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestNotificationPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS);
        }
        File gameFolder = selectedGameFolder;
        if (gameFolder == null || !gameFolder.isDirectory()) {
            rejectRow("game", "Select a verified Game Folder first.");
            return;
        }

        building = true;
        if (uiHandle != null) uiHandle.setVerifying(true, "Re-verifying selected files...");

        final File updateFolder = selectedUpdateFolder;
        final File dlcFolder = selectedDlcFolder;

        io.execute(() -> {
            try {
                boolean keysReady = ensureVerifiedKeysLoaded();
                SetupValidator.ProfileSpec profile = activeProfileSpec();

                SetupValidator.GameFolderResult gameCheck = SetupValidator.validateGameFolder(
                        gameFolder,
                        keysReady,
                        profile,
                        f -> ImporterPort.get().probe(f.getPath()),
                        Pack::playableIdOf
                );
                if (!gameCheck.valid) {
                    building = false;
                    rejectRow("game", gameCheck.error);
                    return;
                }

                File precheckReadyPack = findReusableReadyPack(gameFolder, gameCheck.baseInput, gameCheck.titleId);
                boolean needSeparateUpdate = precheckReadyPack == null
                        && profile != null
                        && profile.requiresUpdate
                        && !gameCheck.isNupOrDump
                        && !gameCheck.includesSupportedUpdate;

                File updateInput = null;
                if (!gameCheck.isNupOrDump && updateFolder != null) {
                    SetupValidator.UpdateFolderResult updCheck = SetupValidator.validateUpdateFolder(
                            updateFolder,
                            keysReady,
                            gameCheck.appId,
                            profile,
                            f -> ImporterPort.get().probe(f.getPath())
                    );
                    if (!updCheck.valid) {
                        building = false;
                        rejectRow("update", updCheck.error);
                        return;
                    }
                    updateInput = updCheck.updateFile;
                } else if (needSeparateUpdate) {
                    building = false;
                    rejectRow("update", profile.name + " requires Update " + profile.versionsDescription() + ".");
                    return;
                }

                if (profile != null && profile.requiresFirmwareFonts && !PeanutsPrefs.hasFonts(this)) {
                    building = false;
                    rejectRow("firmware", profile.name + " requires Switch firmware shared fonts.");
                    return;
                }

                List<File> dlcInputs = new ArrayList<>();
                if (!gameCheck.isNupOrDump && dlcFolder != null) {
                    SetupValidator.DlcFolderResult dlcCheck = SetupValidator.validateDlcFolder(
                            dlcFolder,
                            keysReady,
                            gameCheck.appId,
                            profile,
                            f -> ImporterPort.get().probe(f.getPath())
                    );
                    if (!dlcCheck.valid) {
                        building = false;
                        rejectRow("dlc", dlcCheck.error);
                        return;
                    }
                    dlcInputs.addAll(dlcCheck.dlcFiles);
                }

                String titleId = gameCheck.titleId;
                Profile prof = Profile.of(titleId);
                String gameName = (prof != null && prof.name != null && !prof.name.isEmpty())
                        ? prof.name
                        : (!gameCheck.name.isEmpty() ? gameCheck.name : titleId);

                File gameInputForPack = gameCheck.baseInput != null ? gameCheck.baseInput : gameFolder;
                File reusablePack = findReusableReadyPack(gameFolder, gameCheck.baseInput, titleId);
                if (reusablePack != null) {
                    registerReadyGame(titleId, gameName, gameInputForPack, reusablePack);
                    runOnUiThread(() -> {
                        building = false;
                        activeBuildId = 0;
                        if (uiHandle != null) {
                            uiHandle.setVerifying(false, "");
                            uiHandle.setBuildProgress(
                                    false,
                                    false,
                                    false,
                                    100,
                                    4,
                                    100,
                                    "",
                                    "Existing build found. Ready to play.",
                                    false
                            );
                            uiHandle.requestRefresh();
                        }
                    });
                    return;
                }

                BuildRequest req = new BuildRequest();
                req.titleId = titleId;
                req.name = gameName;
                req.base = gameCheck.baseInput;
                req.update = updateInput;
                req.dlcs = dlcInputs;
                req.gameDir = gameFolder;
                File buildDestRoot = resolveBuildDestinationRoot(gameFolder, gameCheck.baseInput, titleId);
                File imp = importedPackDir;
                boolean impMatchesTitle = false;
                if (imp != null && new File(imp, "pack.tsv").isFile()) {
                    try {
                        impMatchesTitle = titleId.equalsIgnoreCase(PackZip.titleOf(imp));
                    } catch (Exception ignored) {}
                }
                boolean importedInAppStorage = impMatchesTitle
                        && (buildDestRoot == null || !imp.getAbsolutePath().startsWith(buildDestRoot.getAbsolutePath()));
                if (buildDestRoot != null && !importedInAppStorage) {
                    req.buildDestination = buildDestRoot.getPath();
                }

                final String labelName = gameName;
                runOnUiThread(() -> {
                    if (uiHandle != null) {
                        lastPercent = 0; lastStep = 0; lastStepPercent = 0; lastEtaText = "Calculating time...";
                    uiHandle.setBuildProgress(true, false, false, 0, 0, 0, lastEtaText, "Building " + labelName + "...", false);
                    }
                    lastBuildRequest = req;
                    startBuildRequest(req);
                });
            } catch (Exception e) {
                building = false;
                runOnUiThread(() -> {
                    if (uiHandle != null) {
                        uiHandle.setBuildProgress(false, false, false, 0, 0, -1, "", "Setup error: " + e.getMessage(), true);
                    }
                });
            }
        });
    }

    // ---- Game Launch + Issue #514 ModdedBuild Safety Gate ----

    private void launchGame(Game g) {
        if (g == null || g.titleId == null || g.titleId.trim().isEmpty()
                || g.gameDir == null || g.gameDir.trim().isEmpty()
                || g.packDir == null || g.packDir.trim().isEmpty()) {
            Toast.makeText(this, "Game files or pack path are missing. Rebuild from Setup.", Toast.LENGTH_LONG).show();
            return;
        }
        if (!hasAllFilesAccess()) {
            Toast.makeText(this, "All files access is required to launch games.", Toast.LENGTH_LONG).show();
            onAllowFilesAccess();
            return;
        }
        long nowMs = android.os.SystemClock.elapsedRealtime();
        if (gameLaunching || nowMs - lastLaunchAttemptMs < 800L) return;
        gameLaunching = true;
        lastLaunchAttemptMs = nowMs;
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
            File gameCheck = new File(g.gameDir);
            File packCheck = resolvedPack != null ? new File(resolvedPack) : null;
            if (!gameCheck.exists() || packCheck == null || !packCheck.isDirectory()) {
                runOnUiThread(() -> {
                    gameLaunching = false;
                    if (isFinishing() || isDestroyed()) return;
                    Toast.makeText(this, "Game files or built pack are missing. Rebuild from Setup.", Toast.LENGTH_LONG).show();
                    if (uiHandle != null) uiHandle.requestRefresh();
                });
                return;
            }
            String profileErr = ensureImportedProfileBinSync(g.titleId);
            if (profileErr != null) {
                final String errMsg = profileErr;
                runOnUiThread(() -> {
                    gameLaunching = false;
                    if (isFinishing() || isDestroyed()) return;
                    Toast.makeText(this, errMsg, Toast.LENGTH_LONG).show();
                    if (uiHandle != null) uiHandle.requestRefresh();
                });
                return;
            }
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) {
                    gameLaunching = false;
                    return;
                }
                if (warnMods) {
                    new AlertDialog.Builder(this)
                            .setTitle("Code mods are not built yet")
                            .setMessage(ModdedBuild.withoutModsWarning(g.name))
                            .setPositiveButton("Play without mods", (d, w) -> {
                                gameLaunching = false;
                                startWithDriver(g, resolvedPack);
                            })
                            .setNegativeButton("Cancel", (d, w) -> gameLaunching = false)
                            .setOnCancelListener(d -> gameLaunching = false)
                            .show();
                } else {
                    gameLaunching = false;
                    startWithDriver(g, resolvedPack);
                }
            });
        });
    }

    private void startWithDriver(Game g, String packPath) {
        if (g == null || g.titleId == null || g.gameDir == null || packPath == null) {
            Toast.makeText(this, "Cannot start game: missing launch parameters.", Toast.LENGTH_LONG).show();
            return;
        }
        Intent i = new Intent(this, GameActivity.class)
                .putExtra("title_id", g.titleId)
                .putExtra("name", g.name != null ? g.name : "")
                .putExtra("game", g.gameDir)
                .putExtra("pack", packPath);
        boolean gameAlreadyRunning = GameReturn.processAlive(this, ":game", -1);
        if (Screens.startGame(this, i)) {
            if (!gameAlreadyRunning) {
                GameReturn.remember(this, g.titleId, g.name, g.gameDir, packPath);
            }
        } else {
            Toast.makeText(this, "Could not launch game activity.", Toast.LENGTH_LONG).show();
        }
    }

    // ---- Helpers ----

    private boolean ensureVerifiedKeysLoaded() {
        File k = PeanutsPrefs.keysFile(this);
        if (!SetupValidator.isValidKeysFile(k)) return false;
        return ImporterPort.ensureKeys(this);
    }

    private void notifyBusy(String message) {
        runOnUiThread(() -> Toast.makeText(this, message, Toast.LENGTH_SHORT).show());
    }

    private void rejectRow(String row, String message) {
        runOnUiThread(() -> {
            if (uiHandle != null) {
                uiHandle.setRowError(row, message);
                uiHandle.setVerifying(false, "");
                uiHandle.requestRefresh();
            }
            Toast.makeText(this, message, Toast.LENGTH_LONG).show();
        });
    }

    private static final class UriMeta {
        final String displayName;
        final long size;
        UriMeta(String displayName, long size) {
            this.displayName = displayName;
            this.size = size;
        }
    }

    private UriMeta queryUriMeta(Uri uri) {
        String name = null;
        long size = -1L;
        try (Cursor c = getContentResolver().query(
                uri,
                new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE},
                null,
                null,
                null
        )) {
            if (c != null && c.moveToFirst()) {
                int ni = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                int si = c.getColumnIndex(OpenableColumns.SIZE);
                if (ni >= 0 && !c.isNull(ni)) name = c.getString(ni);
                if (si >= 0 && !c.isNull(si)) size = c.getLong(si);
            }
        } catch (Exception ignored) {}
        return new UriMeta(name, size);
    }

    private void copyUriToFileCapped(Uri uri, File dst, long maxBytes) throws IOException {
        try (InputStream in = getContentResolver().openInputStream(uri);
             FileOutputStream out = new FileOutputStream(dst)) {
            if (in == null) throw new IOException("Cannot open selected file");
            byte[] buf = new byte[65536];
            long total = 0L;
            int n;
            while ((n = in.read(buf)) > 0) {
                total += n;
                if (total > maxBytes) {
                    throw new IOException("Selected file exceeds maximum allowed size.");
                }
                out.write(buf, 0, n);
            }
        } catch (IOException e) {
            if (dst.exists()) dst.delete();
            throw e;
        }
    }

    private static void copyFileAtomically(File src, File dst) throws IOException {
        File part = new File(dst.getParentFile(), dst.getName() + ".part");
        try (InputStream in = new FileInputStream(src);
             FileOutputStream out = new FileOutputStream(part)) {
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            out.getFD().sync();
        }
        if (!part.renameTo(dst)) {
            if (dst.exists()) dst.delete();
            if (!part.renameTo(dst)) {
                try (InputStream in = new FileInputStream(part);
                     FileOutputStream out = new FileOutputStream(dst)) {
                    byte[] buf = new byte[65536];
                    int n;
                    while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                    out.getFD().sync();
                } finally {
                    part.delete();
                }
            }
        }
    }

    private File resolveTreePath(Uri treeUri) {
        return resolveTreePath(this, treeUri);
    }

    private static File resolveTreePath(Context ctx, Uri treeUri) {
        if (treeUri == null) return null;
        try {
            if ("file".equalsIgnoreCase(treeUri.getScheme())) {
                String p = treeUri.getPath();
                if (p != null && !p.isEmpty()) {
                    File f = new File(p);
                    if (f.isDirectory()) return f;
                }
            }

            String authority = treeUri.getAuthority();
            String docId = null;
            try {
                docId = DocumentsContract.getTreeDocumentId(treeUri);
            } catch (Exception ignored) {
                try {
                    docId = DocumentsContract.getDocumentId(treeUri);
                } catch (Exception ignored2) {}
            }

            if (docId != null && !docId.isEmpty()) {
                // 1. Direct absolute path or raw:<abs_path> (Downloads provider / OEM pickers)
                if (docId.startsWith("raw:")) {
                    File f = new File(docId.substring(4));
                    if (f.isDirectory()) return f;
                }
                if (docId.startsWith("/")) {
                    File f = new File(docId);
                    if (f.isDirectory()) return f;
                }

                // 2. Downloads root or MediaStore Downloads ID (msd:<id> / numeric)
                if ("downloads".equalsIgnoreCase(docId)) {
                    File dl = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
                    if (dl != null && dl.isDirectory()) return dl;
                }
                if ("com.android.providers.downloads.documents".equals(authority)) {
                    String numId = null;
                    if (docId.startsWith("msd:") || docId.startsWith("msf:")) {
                        numId = docId.substring(4);
                    } else if (docId.matches("\\d+")) {
                        numId = docId;
                    }
                    if (numId != null && ctx != null) {
                        File resolved = queryMediaStoreDirById(ctx, numId);
                        if (resolved != null && resolved.isDirectory()) return resolved;
                    }
                }

                // 3. Standard <volume>:<relative_path> format
                int colon = docId.indexOf(':');
                if (colon >= 0) {
                    String volume = docId.substring(0, colon);
                    String rel = docId.substring(colon + 1);
                    while (rel.startsWith("/")) rel = rel.substring(1);

                    if ("primary".equalsIgnoreCase(volume) || "0".equals(volume)) {
                        File base = Environment.getExternalStorageDirectory();
                        File f = rel.isEmpty() ? base : new File(base, rel);
                        if (f.isDirectory()) return f;
                    } else if ("home".equalsIgnoreCase(volume)) {
                        // Android "Documents" shortcut maps to primary Documents/<rel>
                        File docs = new File(Environment.getExternalStorageDirectory(), Environment.DIRECTORY_DOCUMENTS);
                        File f = rel.isEmpty() ? docs : new File(docs, rel);
                        if (f.isDirectory()) return f;
                    }

                    // 4. Resolve SD card / USB OTG / OEM volumes via StorageManager (API 30+)
                    if (ctx != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        StorageManager sm = (StorageManager) ctx.getSystemService(Context.STORAGE_SERVICE);
                        if (sm != null) {
                            for (StorageVolume sv : sm.getStorageVolumes()) {
                                File dir = sv.getDirectory();
                                if (dir == null) continue;
                                String uuid = sv.getUuid();
                                boolean match = (uuid != null && volume.equalsIgnoreCase(uuid))
                                        || volume.equalsIgnoreCase(dir.getName())
                                        || (sv.isPrimary() && "primary".equalsIgnoreCase(volume));
                                if (match) {
                                    File f = rel.isEmpty() ? dir : new File(dir, rel);
                                    if (f.isDirectory()) return f;
                                }
                            }
                        }
                    }

                    // 5. Fallback mount roots
                    String[] roots = new String[]{"/storage/" + volume, "/mnt/media_rw/" + volume};
                    for (String root : roots) {
                        File f = rel.isEmpty() ? new File(root) : new File(root, rel);
                        if (f.isDirectory()) return f;
                    }
                }

                // 6. Query provider _data or _display_name fallback (third-party file managers / Downloads)
                if (ctx != null) {
                    File fromProvider = queryTreeProviderFallback(ctx, treeUri, docId, authority);
                    if (fromProvider != null && fromProvider.isDirectory()) return fromProvider;
                }
            }

            // 7. Last resort: extract embedded /storage/ or /sdcard/ path from URI path
            String uriPath = treeUri.getPath();
            if (uriPath != null) {
                int idx = uriPath.indexOf("/storage/");
                if (idx < 0) idx = uriPath.indexOf("/sdcard/");
                if (idx >= 0) {
                    File f = new File(uriPath.substring(idx));
                    if (f.isDirectory()) return f;
                }
            }

            Log.w("nxnative", "resolveTreePath failed: uri=" + treeUri + " authority=" + authority + " docId=" + docId);
            return null;
        } catch (Exception e) {
            Log.w("nxnative", "resolveTreePath error for " + treeUri + ": " + e.getMessage());
            return null;
        }
    }

    private static File queryMediaStoreDirById(Context ctx, String id) {
        Uri[] uris = new Uri[]{
                MediaStore.Files.getContentUri("external")
        };
        String[] proj = new String[]{"_data", MediaStore.MediaColumns.RELATIVE_PATH, MediaStore.MediaColumns.DISPLAY_NAME};
        for (Uri u : uris) {
            try (Cursor c = ctx.getContentResolver().query(u, proj, "_id=?", new String[]{id}, null)) {
                if (c != null && c.moveToFirst()) {
                    int dataIdx = c.getColumnIndex("_data");
                    if (dataIdx >= 0) {
                        String data = c.getString(dataIdx);
                        if (data != null && !data.isEmpty()) {
                            File f = new File(data);
                            if (f.isDirectory()) return f;
                        }
                    }
                    int relIdx = c.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH);
                    int nameIdx = c.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME);
                    String rel = relIdx >= 0 ? c.getString(relIdx) : null;
                    String name = nameIdx >= 0 ? c.getString(nameIdx) : null;
                    if (rel != null && name != null) {
                        File f = new File(new File(Environment.getExternalStorageDirectory(), rel), name);
                        if (f.isDirectory()) return f;
                    }
                }
            } catch (Exception ignored) {}
        }
        return null;
    }

    private static File queryTreeProviderFallback(Context ctx, Uri treeUri, String docId, String authority) {
        try {
            Uri docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId);
            try (Cursor c = ctx.getContentResolver().query(
                    docUri,
                    new String[]{"_data", DocumentsContract.Document.COLUMN_DISPLAY_NAME},
                    null, null, null)) {
                if (c != null && c.moveToFirst()) {
                    int dataIdx = c.getColumnIndex("_data");
                    if (dataIdx >= 0) {
                        String data = c.getString(dataIdx);
                        if (data != null && !data.isEmpty()) {
                            File f = new File(data);
                            if (f.isDirectory()) return f;
                        }
                    }
                    int nameIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME);
                    if (nameIdx >= 0 && "com.android.providers.downloads.documents".equals(authority)) {
                        String name = c.getString(nameIdx);
                        if (name != null && !name.isEmpty()) {
                            File dl = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
                            File candidate = new File(dl, name);
                            if (candidate.isDirectory()) return candidate;
                        }
                    }
                }
            }
        } catch (Exception ignored) {}
        return null;
    }

    // ---- ADB Control & FrontendLaunch Intents ----

    private void handleIncomingIntent(Intent raw) {
        if (raw == null) return;
        if (GameReturn.back(this, raw)) return;
        if (raw.getBooleanExtra(BuildPipeline.OPEN_BUILDS, false)) {
            reattachRunningBuild();
            return;
        }
        String frontendGame = raw.getStringExtra("frontend_game");
        if (frontendGame != null && !frontendGame.isEmpty()) {
            File dir = new File(frontendGame);
            io.execute(() -> validateAndApplyGameFolder(dir));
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
        if (!hasAllFilesAccess()) {
            Log.e("nxnative", "handleAdbIntent: missing all files access");
            return false;
        }
        File dir = new File(gamePath);
        if (!dir.exists()) {
            Log.e("nxnative", "handleAdbIntent: game path does not exist: " + gamePath);
            return false;
        }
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
                    if (uiHandle != null) {
                        uiHandle.openReadyGame(id);
                        uiHandle.requestRefresh();
                    }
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

    private static int resolveActiveBuildStep(String step, String detail) {
        if ("import".equals(step)) return 0;
        if ("companion".equals(step) || "done".equals(step)) return 4;
        int stage = BuildPipeline.stage();
        if (stage == BuildHistory.IMPORT) return 0;
        if (stage == BuildHistory.CODE) return 1;
        if (stage == BuildHistory.FIND) return 2;
        if (stage == BuildHistory.SHADERS) return 3;
        if (stage == BuildHistory.FINISH || stage == BuildHistory.COMPANION) return 4;
        if (detail != null) {
            String d = detail.toLowerCase(Locale.ROOT);
            if (d.contains("finish")) return 4;
            if (d.contains("making shader")) return 3;
            if (d.contains("finding") || d.contains("scanning shader") || d.contains("shader scan")) return 2;
            if (d.contains("convert")) return 1;
        }
        return 0;
    }

    private static String formatEtaText(long leftMs) {
        if (leftMs <= 0) return "Calculating time...";
        if (leftMs < 60_000L) {
            long sec = Math.max(1L, (leftMs + 500L) / 1000L);
            return "About " + sec + (sec == 1L ? " second left" : " seconds left");
        }
        if (leftMs < 110_000L) {
            return "About 1 minute left";
        }
        long min = Math.max(2L, Math.round(leftMs / 60_000.0));
        return "About " + min + " minutes left";
    }

    private void reattachRunningBuild() {
        int runningId = BuildPipeline.running();
        boolean held = BuildPipeline.held();
        dev.peanuts.build.BuildQueue q = BuildPipeline.queue(this);
        if (runningId != 0) {
            activeBuildId = runningId;
            building = true;
            buildPaused = held;
            BuildPipeline.attach(runningId, createBuildListener());
            if (held && uiHandle != null) {
                uiHandle.setBuildProgress(true, true, false, lastPercent, lastStep, lastStepPercent, "Paused", "Build paused", false);
            }
        } else if (held && q != null && q.next() != null) {
            dev.peanuts.build.BuildQueue.Item heldItem = q.next();
            activeBuildId = heldItem.id;
            building = true;
            buildPaused = true;
            BuildPipeline.attach(heldItem.id, createBuildListener());
            if (uiHandle != null) {
                uiHandle.setBuildProgress(true, true, false, lastPercent, lastStep, lastStepPercent, "Paused", "Build paused", false);
            }
        }
    }

    private BuildListener createBuildListener() {
        return new BuildListener() {
            @Override
            public void progress(String step, int percent, String detail) {
                if (!building || buildPaused || BuildPipeline.held()) return;
                int activeStep = resolveActiveBuildStep(step, detail);
                double frac = BuildPipeline.stageFraction();
                int stepPct = frac >= 0
                        ? Math.max(0, Math.min(99, (int) Math.round(frac * 100.0)))
                        : -1;
                String eta = formatEtaText(BuildPipeline.leftMs());
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed() || !building || buildPaused || BuildPipeline.held()) return;
                    lastPercent = percent;
                    lastStep = activeStep;
                    lastStepPercent = stepPct;
                    lastEtaText = eta;
                    String msg = percent + "% — " + step
                            + (detail != null && !detail.isEmpty() ? " (" + detail + ")" : "");
                    if (uiHandle != null) {
                        uiHandle.setBuildProgress(true, false, false, percent, activeStep, stepPct, eta, msg, false);
                    }
                });
            }

            @Override
            public void done(boolean ok, String message, String code) {
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (!ok && (buildPaused || BuildPipeline.held())) {
                        building = true;
                        buildPaused = true;
                        if (uiHandle != null) {
                            uiHandle.setBuildProgress(true, true, false, lastPercent, lastStep, lastStepPercent, "Paused", "Build paused", false);
                        }
                        return;
                    }
                    building = false;
                    buildPaused = false;
                    activeBuildId = 0;
                    if (uiHandle != null) {
                        uiHandle.setBuildProgress(
                                false,
                                false,
                                false,
                                ok ? 100 : 0,
                                ok ? 4 : lastStep,
                                ok ? 100 : -1,
                                "",
                                ok ? "Build complete. Ready to play." : (message != null && !message.isEmpty() ? message : "Build stopped."),
                                !ok
                        );
                        uiHandle.requestRefresh();
                    }
                });
            }
        };
    }

    private void startBuildRequest(BuildRequest req) {
        building = true;
        buildPaused = false;
        activeBuildId = BuildPipeline.start(this, req, createBuildListener());
        if (activeBuildId == 0) {
            building = false;
        }
    }


    private File findReusableReadyPack(File gameFolder, File baseInput, String titleId) {
        if (titleId == null || titleId.isEmpty()) return null;
        String tidUpper = titleId.toUpperCase(Locale.ROOT);
        File gameInput = baseInput != null ? baseInput : gameFolder;
        if (gameInput == null || !gameInput.exists()) return null;
        if (gameInput.isFile() && SetupValidator.isNspOrXciName(gameInput.getName())) return null;

        List<File> candidates = new ArrayList<>();
        if (importedPackDir != null) candidates.add(importedPackDir);
        if (gameFolder != null) {
            candidates.add(new File(gameFolder, "pack"));
            candidates.add(gameFolder);
            candidates.add(new File(new File(gameFolder, tidUpper), "pack"));
            File[] sub = gameFolder.listFiles();
            if (sub != null) {
                for (File f : sub) {
                    if (f.isDirectory() && f.getName().equalsIgnoreCase(tidUpper)) {
                        candidates.add(new File(f, "pack"));
                    }
                }
            }
        }
        if (baseInput != null && baseInput.getParentFile() != null) {
            candidates.add(new File(baseInput.getParentFile(), "pack"));
        }
        File discovered = Folders.packFor(this, gameInput, tidUpper);
        if (discovered != null) {
            candidates.add(discovered);
        }

        for (File cand : candidates) {
            if (cand == null || !new File(cand, "pack.tsv").isFile()) continue;
            try {
                Pack p = Pack.read(cand);
                if (!tidUpper.equalsIgnoreCase(p.titleId)) continue;
                if (PackCheck.blocking(this, p, gameInput) != null) continue;
                String libProb = Pack.libraryProblem(cand, tidUpper);
                boolean playableOlder = libProb != null
                        && (Pack.playableLibrary(cand, tidUpper) != null || Pack.legacyLibrary(cand, tidUpper) != null);
                if (libProb != null && !playableOlder) continue;
                return cand;
            } catch (IOException ignored) {
                // Not a readable/valid pack
            }
        }
        return null;
    }

    private File resolveBuildDestinationRoot(File gameFolder, File baseInput, String titleId) {
        if (titleId == null || titleId.isEmpty()) return null;
        if (baseInput != null && baseInput.getParentFile() != null) {
            File baseParent = baseInput.getParentFile();
            if (baseParent.getName().equalsIgnoreCase(titleId) && baseParent.getParentFile() != null) {
                return baseParent.getParentFile();
            }
        }
        if (gameFolder != null) {
            if (gameFolder.getName().equalsIgnoreCase(titleId) && gameFolder.getParentFile() != null) {
                return gameFolder.getParentFile();
            }
            return gameFolder;
        }
        return null;
    }

    private void registerReadyGame(String titleId, String gameName, File gameInput, File packDir) {
        String tidUpper = titleId.toUpperCase(Locale.ROOT);
        Folders.pickedPack(this, tidUpper, packDir.getPath());
        EngineBridge.ensureGameIcon(this, tidUpper, gameInput.getPath());
        synchronized (Game.class) {
            List<Game> existing = Game.load(this);
            List<Game> updated = new ArrayList<>();
            for (Game g : existing) {
                if (!tidUpper.equalsIgnoreCase(g.titleId)) {
                    updated.add(g);
                }
            }
            updated.add(new Game(tidUpper, gameName, gameInput.getPath(), packDir.getPath(), System.currentTimeMillis()));
            Game.save(this, updated);
        }
    }


    private void importPackFromZipUriAsync(Uri uri) {
        packImporting = true;
        runOnUiThread(() -> {
            if (uiHandle != null) uiHandle.setVerifying(true, "Importing & verifying pack (.zip)...");
        });
        io.execute(() -> {
            File tmpZip = null;
            try {
                File target = resolveImportedPackTarget();
                File parent = target.getParentFile();
                if (parent == null || (!parent.isDirectory() && !parent.mkdirs())) {
                    rejectRow("pack", "Could not prepare pack storage directory.");
                    return;
                }
                try (java.io.InputStream in = getContentResolver().openInputStream(uri)) {
                    if (in == null) {
                        rejectRow("pack", "Could not open the selected pack .zip file.");
                        return;
                    }
                    byte[] hdr = new byte[4];
                    int got = 0;
                    while (got < 4) {
                        int r = in.read(hdr, got, 4 - got);
                        if (r < 0) break;
                        got += r;
                    }
                    boolean isZip = got == 4 && hdr[0] == 'P' && hdr[1] == 'K'
                            && (hdr[2] == 3 || hdr[2] == 5 || hdr[2] == 7)
                            && (hdr[3] == 4 || hdr[3] == 6 || hdr[3] == 8);
                    if (!isZip) {
                        rejectRow("pack", "Selected file is not a valid .zip pack archive.");
                        return;
                    }
                    tmpZip = new File(getCacheDir(), "pack-import-" + System.currentTimeMillis() + ".zip");
                    try (java.io.FileOutputStream out = new java.io.FileOutputStream(tmpZip)) {
                        out.write(hdr, 0, 4);
                        byte[] buf = new byte[1 << 16];
                        int n;
                        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                        out.getFD().sync();
                    }
                }
                importPackSource(tmpZip, target);
            } catch (Exception e) {
                rejectRow("pack", e.getMessage() != null ? e.getMessage() : "Pack import failed.");
            } finally {
                if (tmpZip != null && tmpZip.exists()) tmpZip.delete();
                packImporting = false;
            }
        });
    }

    private void importPackFromFolderUriAsync(Uri treeUri) {
        File dir = resolveTreePath(treeUri);
        if (dir == null || !dir.isDirectory()) {
            rejectRow("pack", "Could not resolve pack folder on shared storage.");
            return;
        }
        packImporting = true;
        runOnUiThread(() -> {
            if (uiHandle != null) uiHandle.setVerifying(true, "Importing & verifying pack folder...");
        });
        io.execute(() -> {
            try {
                File target = resolveImportedPackTarget();
                importPackSource(dir, target);
            } catch (Exception e) {
                rejectRow("pack", e.getMessage() != null ? e.getMessage() : "Pack import failed.");
            } finally {
                packImporting = false;
            }
        });
    }

    private File resolveImportedPackTarget() {
        SetupValidator.ProfileSpec profile = activeProfileSpec();
        String tid = (profile != null && profile.titleId != null && !profile.titleId.isEmpty())
                ? profile.titleId.toUpperCase(Locale.ROOT)
                : (selectedBaseTitleId != null ? selectedBaseTitleId.toUpperCase(Locale.ROOT) : "");
        if (selectedGameFolder != null && !tid.isEmpty()) {
            File root = resolveBuildDestinationRoot(selectedGameFolder, selectedBaseInput, tid);
            if (root != null && root.isDirectory() && root.canWrite()) {
                File gameBuildDir = dev.peanuts.PeanutsPrefs.buildGameDir(root.getPath(), tid);
                if (gameBuildDir != null) return new File(gameBuildDir, "pack");
            }
        }
        return AppStorage.pack(this, tid.isEmpty() ? "pack" : tid);
    }

    private static long treeSizeBytes(File f) {
        if (f == null || !f.exists()) return 0L;
        if (!f.isDirectory()) return f.length();
        long sum = 0L;
        File[] list = f.listFiles();
        if (list != null) {
            for (File x : list) sum += treeSizeBytes(x);
        }
        return sum;
    }

    private static long usableSpaceFor(File target) {
        for (File f = target; f != null; f = f.getParentFile()) {
            if (f.isDirectory()) return f.getUsableSpace();
        }
        return 0L;
    }

    private void importPackSource(File source, File target) {
        SetupValidator.ProfileSpec profile = activeProfileSpec();
        String wantTitleId = (profile != null && profile.titleId != null && !profile.titleId.isEmpty())
                ? profile.titleId.toUpperCase(Locale.ROOT)
                : (selectedBaseTitleId != null && !selectedBaseTitleId.isEmpty()
                    ? selectedBaseTitleId.toUpperCase(Locale.ROOT)
                    : null);
        if (wantTitleId == null || wantTitleId.isEmpty()) {
            rejectRow("pack", "No target game profile is configured for this app.");
            return;
        }
        if (building) {
            notifyBusy("A build is currently running. Stop or wait for it first.");
            return;
        }
        if (!dev.peanuts.pack.PackImport.take(wantTitleId)) {
            notifyBusy("A pack import is already running for this game.");
            return;
        }
        try {
            importPackSourceLocked(source, target, wantTitleId);
        } finally {
            dev.peanuts.pack.PackImport.release(wantTitleId);
        }
    }

    private void importPackSourceLocked(File source, File target, String wantTitleId) {
        File parent = target.getParentFile();
        if (parent == null || (!parent.isDirectory() && !parent.mkdirs())) {
            rejectRow("pack", "Cannot create destination folder for imported pack.");
            return;
        }

        // 1. Verify title ID & free space (size + 256 MB spare) before unpacking
        String packTitleId;
        try {
            packTitleId = PackZip.titleOf(source);
        } catch (IOException e) {
            rejectRow("pack", e.getMessage() != null ? e.getMessage() : "Not a valid Peanuts pack.");
            return;
        }
        if (!wantTitleId.equalsIgnoreCase(packTitleId)) {
            rejectRow("pack", "Wrong game pack (" + packTitleId + "). Expected " + wantTitleId + ".");
            return;
        }
        long need = treeSizeBytes(source) + (256L << 20);
        long free = usableSpaceFor(parent);
        if (free > 0L && free < need) {
            rejectRow("pack", "Not enough free storage to unpack this pack (need ~" + ((need + (1L << 20) - 1) >> 20) + " MB).");
            return;
        }

        // 2. If the picked folder is already our own pack folder, accept it directly after validation
        if (source.isDirectory() && (SaveStore.inside(source, parent) || SaveStore.inside(parent, source))) {
            try {
                Pack existing = Pack.read(source);
                if (!wantTitleId.equalsIgnoreCase(existing.titleId)) {
                    rejectRow("pack", "Wrong game pack (" + existing.titleId + "). Expected " + wantTitleId + ".");
                    return;
                }
                String libProb = Pack.libraryProblem(source, wantTitleId);
                boolean playableOlder = libProb != null
                        && (Pack.playableLibrary(source, wantTitleId) != null || Pack.legacyLibrary(source, wantTitleId) != null);
                if (libProb != null && !playableOlder) {
                    rejectRow("pack", "Incompatible shader library: " + libProb);
                    return;
                }
                File baseInput = selectedBaseInput != null ? selectedBaseInput : selectedGameFolder;
                boolean readyNow = false;
                if (baseInput != null && selectedBaseIsNupOrDump) {
                    BuildCheck.Result bc = BuildCheck.build(existing, baseInput);
                    if (!bc.ok()) { rejectRow("pack", bc.message != null ? bc.message : "Pack does not match your selected game build."); return; }
                    readyNow = (libProb == null || playableOlder);
                }
                importedPackDir = source;
                Folders.pickedPack(this, wantTitleId, source.getPath());
                if (readyNow) {
                    Profile prof = Profile.of(wantTitleId);
                    String gName = (prof != null && prof.name != null && !prof.name.isEmpty()) ? prof.name : (selectedBaseName != null && !selectedBaseName.isEmpty() ? selectedBaseName : wantTitleId);
                    registerReadyGame(wantTitleId, gName, baseInput, source);
                }
                String packLabel = "Pack ready (v" + existing.version + ") · shaders included";
                final boolean finalReadyNow = readyNow;
                runOnUiThread(() -> {
                    if (uiHandle != null) {
                        uiHandle.setVerifying(false, "");
                        uiHandle.setRowError("pack", "");
                        uiHandle.setPackImported(source.getPath(), packLabel);
                        uiHandle.setBuildProgress(false, false, finalReadyNow ? 100 : 0, packLabel, false);
                        if (finalReadyNow) uiHandle.openReadyGame(wantTitleId);
                        uiHandle.requestRefresh();
                    }
                });
                return;
            } catch (IOException e) {
                rejectRow("pack", e.getMessage() != null ? e.getMessage() : "Not a valid Peanuts pack folder.");
                return;
            }
        }

        // 2. Stage into .partial with zip-slip, module completeness, and shader checks
        Pack staged;
        try {
            staged = PackZip.stage(source, parent, wantTitleId);
        } catch (IOException e) {
            rejectRow("pack", e.getMessage() != null ? e.getMessage() : "Pack failed integrity checks.");
            return;
        }
        File part = staged.dir;
        try {
            // 3. Verify shader library compatibility
            String libProb = Pack.libraryProblem(part, wantTitleId);
            boolean playableOlder = libProb != null
                    && (Pack.playableLibrary(part, wantTitleId) != null || Pack.legacyLibrary(part, wantTitleId) != null);
            if (libProb != null && !playableOlder) {
                rejectRow("pack", "Incompatible shader library: " + libProb);
                return;
            }

            // 4. If a .nup or unpacked dump is already selected, verify BuildCheck matches before swapping in
            File baseInput = selectedBaseInput != null ? selectedBaseInput : selectedGameFolder;
            boolean readyNow = false;
            if (baseInput != null && selectedBaseIsNupOrDump) {
                BuildCheck.Result bc = BuildCheck.build(staged, baseInput);
                if (!bc.ok()) {
                    rejectRow("pack", bc.message != null ? bc.message : "Pack does not match your selected game build.");
                    return;
                }
                readyNow = true;
            }

            // 5. Atomic swap into target (keeps .replaced until rename succeeds)
            PackZip.swapIn(part, target);
            importedPackDir = target;
            Folders.pickedPack(this, wantTitleId, target.getPath());
            if (readyNow && baseInput != null) {
                Profile prof = Profile.of(wantTitleId);
                String gName = (prof != null && prof.name != null && !prof.name.isEmpty()) ? prof.name : (selectedBaseName != null && !selectedBaseName.isEmpty() ? selectedBaseName : wantTitleId);
                registerReadyGame(wantTitleId, gName, baseInput, target);
            }

            String ver = staged.version != null && !staged.version.isEmpty() ? ("v" + staged.version) : "verified";
            final String packLabel = readyNow
                    ? "Pack imported (" + ver + ") • Ready to play (no rebuild needed)"
                    : "Pack imported (" + ver + ") • Shaders ready (skips shader build)";

            // If Game Folder is already selected and ready now, refresh its summary too
            final boolean updateGameRow = readyNow && selectedGameFolder != null;
            final String gameFolderPath = selectedGameFolder != null ? selectedGameFolder.getPath() : "";
            final String gameSummary = (selectedBaseName != null && !selectedBaseName.isEmpty() ? selectedBaseName : wantTitleId)
                    + " • Imported pack ready (no rebuild needed)";

            final boolean finalReadyNow = readyNow;
            runOnUiThread(() -> {
                if (uiHandle != null) {
                    uiHandle.setVerifying(false, "");
                    uiHandle.setRowError("pack", "");
                    uiHandle.setPackImported(target.getPath(), packLabel);
                    if (updateGameRow) {
                        uiHandle.setGameFolder(gameFolderPath, gameSummary, true, true);
                    }
                    uiHandle.setBuildProgress(false, false, finalReadyNow ? 100 : 0, packLabel, false);
                    if (finalReadyNow) uiHandle.openReadyGame(wantTitleId);
                    uiHandle.requestRefresh();
                }
            });
        } catch (Exception e) {
            rejectRow("pack", e.getMessage() != null ? e.getMessage() : "Could not finalize pack import.");
        } finally {
            if (part != null && part.exists()) SaveStore.deleteTree(part);
        }
    }


    private String activeTitleIdForSettings() {
        String selectedReady = getSharedPreferences(
                dev.nxnative.android.ui.state.LauncherViewModel.PREFS_NAME,
                Context.MODE_PRIVATE
        ).getString(dev.nxnative.android.ui.state.LauncherViewModel.KEY_SELECTED_READY_TITLE_ID, "");
        if (selectedReady != null && !selectedReady.trim().isEmpty()) {
            return selectedReady.trim().toUpperCase(Locale.ROOT);
        }
        SetupValidator.ProfileSpec profile = activeProfileSpec();
        if (profile != null && profile.titleId != null && !profile.titleId.isEmpty()) {
            return profile.titleId.toUpperCase(Locale.ROOT);
        }
        if (selectedBaseTitleId != null && !selectedBaseTitleId.isEmpty()) {
            return selectedBaseTitleId.toUpperCase(Locale.ROOT);
        }
        List<Game> games = Game.load(this);
        if (!games.isEmpty() && games.get(0).titleId != null) {
            return games.get(0).titleId.toUpperCase(Locale.ROOT);
        }
        return "";
    }

    private String queryDisplayName(Uri uri) {
        try (android.database.Cursor c = getContentResolver().query(
                uri,
                new String[]{android.provider.OpenableColumns.DISPLAY_NAME},
                null, null, null
        )) {
            if (c != null && c.moveToFirst()) return c.getString(0);
        } catch (RuntimeException ignored) {}
        String last = uri.getLastPathSegment();
        return last != null ? last : "file";
    }

}

package dev.nxnative.android.ui.state

import android.app.Application
import android.os.Build
import android.os.Environment
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.nxnative.android.EngineBridge
import dev.nxnative.android.GameEntry
import dev.nxnative.android.GameReadinessStatus
import dev.nxnative.android.GlobalSettingsSnapshot
import dev.nxnative.android.ui.config.UiConfig
import dev.nxnative.android.ui.config.UiConfigLoader
import dev.peanuts.PeanutsPrefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class LauncherDestination {
    SETUP,
    SETTINGS,
}

data class SetupSelections(
    val hasAllFilesAccess: Boolean = false,
    val hasProdKeys: Boolean = false,
    val hasFirmware: Boolean = false,
    val gameFolderPath: String = "",
    val gameFolderSummary: String = "",
    val updateFolderPath: String = "",
    val updateFolderSummary: String = "",
    val dlcFolderPath: String = "",
    val dlcFolderSummary: String = "",
    val dlcCount: Int = 0,
)

data class BuildProgressState(
    val isBuilding: Boolean = false,
    val indeterminate: Boolean = false,
    val percent: Int = 0,
    val statusText: String = "",
    val isError: Boolean = false,
)

data class LauncherUiState(
    val isLoading: Boolean = true,
    val config: UiConfig = UiConfig(),
    val destination: LauncherDestination = LauncherDestination.SETUP,
    val setup: SetupSelections = SetupSelections(),
    val buildProgress: BuildProgressState = BuildProgressState(),
    val installedGame: GameEntry? = null,
    val settings: GlobalSettingsSnapshot? = null,
) {
    val isReadyToPlay: Boolean
        get() = installedGame?.status == GameReadinessStatus.READY

    val canStartBuild: Boolean
        get() = !buildProgress.isBuilding &&
            setup.hasAllFilesAccess &&
            setup.gameFolderPath.isNotBlank()
}

class LauncherViewModel(application: Application) : AndroidViewModel(application) {
    private val _uiState = MutableStateFlow(LauncherUiState())
    val uiState: StateFlow<LauncherUiState> = _uiState.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            val cfg = withContext(Dispatchers.IO) { UiConfigLoader.load(ctx) }
            val games = EngineBridge.loadLibrary(ctx)
            val settings = EngineBridge.loadGlobalSettings(ctx)
            val hasAccess = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Environment.isExternalStorageManager()
            } else {
                true
            }
            val (hasKeys, hasFw) = withContext(Dispatchers.IO) {
                PeanutsPrefs.hasKeys(ctx) to (PeanutsPrefs.hasFonts(ctx) || PeanutsPrefs.firmwareRead(ctx) > 0)
            }
            val activeGame = if (cfg.targetTitleId.isNotBlank()) {
                games.firstOrNull { it.titleId.equals(cfg.targetTitleId, ignoreCase = true) }
                    ?: games.firstOrNull()
            } else {
                games.firstOrNull()
            }

            _uiState.update { cur ->
                cur.copy(
                    isLoading = false,
                    config = cfg,
                    installedGame = activeGame,
                    settings = settings,
                    setup = cur.setup.copy(
                        hasAllFilesAccess = hasAccess,
                        hasProdKeys = hasKeys,
                        hasFirmware = hasFw,
                    ),
                )
            }
        }
    }

    fun navigate(destination: LauncherDestination) {
        _uiState.update { it.copy(destination = destination) }
    }

    fun updateGameFolder(path: String, summary: String) {
        _uiState.update {
            it.copy(setup = it.setup.copy(gameFolderPath = path, gameFolderSummary = summary))
        }
    }

    fun updateUpdateFolder(path: String, summary: String) {
        _uiState.update {
            it.copy(setup = it.setup.copy(updateFolderPath = path, updateFolderSummary = summary))
        }
    }

    fun updateDlcFolder(path: String, summary: String, count: Int) {
        _uiState.update {
            it.copy(
                setup = it.setup.copy(
                    dlcFolderPath = path,
                    dlcFolderSummary = summary,
                    dlcCount = count,
                ),
            )
        }
    }

    fun updateBuildProgress(
        isBuilding: Boolean,
        indeterminate: Boolean,
        percent: Int,
        statusText: String,
        isError: Boolean = false,
    ) {
        _uiState.update {
            it.copy(
                buildProgress = BuildProgressState(
                    isBuilding = isBuilding,
                    indeterminate = indeterminate,
                    percent = percent.coerceIn(0, 100),
                    statusText = statusText,
                    isError = isError,
                ),
            )
        }
    }

    fun setWindowResolution(value: String) {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            EngineBridge.setWindowResolution(ctx, value)
            val refreshed = EngineBridge.loadGlobalSettings(ctx)
            _uiState.update { it.copy(settings = refreshed) }
        }
    }

    fun setOverlayEnabled(enabled: Boolean) {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            EngineBridge.setOverlayEnabled(ctx, enabled)
            val refreshed = EngineBridge.loadGlobalSettings(ctx)
            _uiState.update { it.copy(settings = refreshed) }
        }
    }

    fun setRumbleDefault(enabled: Boolean) {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            EngineBridge.setRumbleDefault(ctx, enabled)
            val refreshed = EngineBridge.loadGlobalSettings(ctx)
            _uiState.update { it.copy(settings = refreshed) }
        }
    }

    fun setPinThreadsDefault(enabled: Boolean) {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            EngineBridge.setPinThreadsDefault(ctx, enabled)
            val refreshed = EngineBridge.loadGlobalSettings(ctx)
            _uiState.update { it.copy(settings = refreshed) }
        }
    }

    fun setRotationAuto(auto: Boolean) {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            EngineBridge.setRotationAuto(ctx, auto)
            val refreshed = EngineBridge.loadGlobalSettings(ctx)
            _uiState.update { it.copy(settings = refreshed) }
        }
    }

    fun selectDriver(folderName: String?) {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            EngineBridge.selectDriver(ctx, folderName)
            val refreshed = EngineBridge.loadGlobalSettings(ctx)
            _uiState.update { it.copy(settings = refreshed) }
        }
    }
}

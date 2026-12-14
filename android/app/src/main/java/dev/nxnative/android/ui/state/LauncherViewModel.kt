package dev.nxnative.android.ui.state

import android.app.Application
import android.os.Build
import android.os.Environment
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.nxnative.android.ActiveProfileInfo
import dev.nxnative.android.EngineBridge
import dev.nxnative.android.GameEntry
import dev.nxnative.android.GameReadinessStatus
import dev.nxnative.android.GlobalSettingsSnapshot
import dev.nxnative.android.SetupValidator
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
    val isVerifying: Boolean = false,
    val keysError: String = "",
    val firmwareError: String = "",
    val gameFolderPath: String = "",
    val gameFolderSummary: String = "",
    val gameIsNupOrDump: Boolean = false,
    val gameIncludesSupportedUpdate: Boolean = false,
    val gameError: String = "",
    val updateFolderPath: String = "",
    val updateFolderSummary: String = "",
    val updateError: String = "",
    val dlcFolderPath: String = "",
    val dlcFolderSummary: String = "",
    val dlcCount: Int = 0,
    val dlcError: String = "",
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
    val activeProfile: ActiveProfileInfo? = null,
    val destination: LauncherDestination = LauncherDestination.SETUP,
    val setup: SetupSelections = SetupSelections(),
    val buildProgress: BuildProgressState = BuildProgressState(),
    val installedGame: GameEntry? = null,
    val settings: GlobalSettingsSnapshot? = null,
) {
    val isReadyToPlay: Boolean
        get() = installedGame?.status == GameReadinessStatus.READY

    val updateRequired: Boolean
        get() = (activeProfile?.requiresUpdate == true) &&
            !setup.gameIsNupOrDump &&
            !setup.gameIncludesSupportedUpdate

    val canStartBuild: Boolean
        get() {
            if (buildProgress.isBuilding || setup.isVerifying) return false
            if (!setup.hasAllFilesAccess) return false
            if (setup.gameFolderPath.isBlank() || setup.gameError.isNotBlank()) return false
            if (!setup.gameIsNupOrDump && !setup.hasProdKeys) return false
            if (updateRequired && (setup.updateFolderPath.isBlank() || setup.updateError.isNotBlank())) return false
            if (activeProfile?.requiresFirmwareFonts == true && !setup.hasFirmware) return false
            return true
        }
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
            val profile = EngineBridge.loadActiveProfile(cfg.targetTitleId)
            val games = EngineBridge.loadLibrary(ctx)
            val settings = EngineBridge.loadGlobalSettings(ctx)
            val hasAccess = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Environment.isExternalStorageManager()
            } else {
                true
            }
            val (hasKeys, hasFw) = withContext(Dispatchers.IO) {
                val keysOk = SetupValidator.isValidKeysFile(PeanutsPrefs.keysFile(ctx))
                val fwOk = PeanutsPrefs.hasFonts(ctx)
                keysOk to fwOk
            }
            val targetTid = cfg.targetTitleId.ifBlank { profile?.titleId.orEmpty() }
            val activeGame = if (targetTid.isNotBlank()) {
                games.firstOrNull { it.titleId.equals(targetTid, ignoreCase = true) }
                    ?: games.firstOrNull()
            } else {
                games.firstOrNull()
            }

            _uiState.update { cur ->
                cur.copy(
                    isLoading = false,
                    config = cfg,
                    activeProfile = profile,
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

    fun setVerifying(verifying: Boolean, message: String) {
        _uiState.update { cur ->
            cur.copy(
                setup = cur.setup.copy(isVerifying = verifying),
                buildProgress = if (verifying) {
                    BuildProgressState(
                        isBuilding = false,
                        indeterminate = true,
                        percent = 0,
                        statusText = message,
                        isError = false,
                    )
                } else {
                    cur.buildProgress
                },
            )
        }
    }

    fun setRowError(row: String, error: String) {
        _uiState.update { cur ->
            val s = when (row) {
                "keys" -> cur.setup.copy(keysError = error, isVerifying = false)
                "firmware" -> cur.setup.copy(firmwareError = error, isVerifying = false)
                "game" -> cur.setup.copy(
                    gameFolderPath = "",
                    gameFolderSummary = "",
                    gameIsNupOrDump = false,
                    gameIncludesSupportedUpdate = false,
                    gameError = error,
                    isVerifying = false,
                )
                "update" -> cur.setup.copy(
                    updateFolderPath = "",
                    updateFolderSummary = "",
                    updateError = error,
                    isVerifying = false,
                )
                "dlc" -> cur.setup.copy(
                    dlcFolderPath = "",
                    dlcFolderSummary = "",
                    dlcCount = 0,
                    dlcError = error,
                    isVerifying = false,
                )
                else -> cur.setup.copy(isVerifying = false)
            }
            cur.copy(setup = s)
        }
    }

    fun updateGameFolder(path: String, summary: String, isNupOrDump: Boolean, includesUpdate: Boolean) {
        _uiState.update {
            it.copy(
                setup = it.setup.copy(
                    gameFolderPath = path,
                    gameFolderSummary = summary,
                    gameIsNupOrDump = isNupOrDump,
                    gameIncludesSupportedUpdate = includesUpdate,
                    gameError = "",
                    isVerifying = false,
                ),
            )
        }
    }

    fun updateUpdateFolder(path: String, summary: String) {
        _uiState.update {
            it.copy(
                setup = it.setup.copy(
                    updateFolderPath = path,
                    updateFolderSummary = summary,
                    updateError = "",
                    isVerifying = false,
                ),
            )
        }
    }

    fun updateDlcFolder(path: String, summary: String, count: Int) {
        _uiState.update {
            it.copy(
                setup = it.setup.copy(
                    dlcFolderPath = path,
                    dlcFolderSummary = summary,
                    dlcCount = count,
                    dlcError = "",
                    isVerifying = false,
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
                setup = it.setup.copy(isVerifying = false),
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

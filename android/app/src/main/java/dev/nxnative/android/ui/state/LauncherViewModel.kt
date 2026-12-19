package dev.nxnative.android.ui.state

import android.app.Application
import android.content.Context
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
    val prodKeysLabel: String = "",
    val hasFirmware: Boolean = false,
    val firmwareLabel: String = "",
    val gameFolderPath: String = "",
    val gameFolderLabel: String = "",
    val gameIsNupOrDump: Boolean = false,
    val gameIncludesSupportedUpdate: Boolean = false,
    val updateFolderPath: String = "",
    val updateFolderLabel: String = "",
    val dlcFolderPath: String = "",
    val dlcFolderLabel: String = "",
    val dlcCount: Int = 0,
    val isVerifying: Boolean = false,
    val verifyingLabel: String = "",
    val keysError: String = "",
    val firmwareError: String = "",
    val gameError: String = "",
    val updateError: String = "",
    val dlcError: String = "",
    val packPath: String = "",
    val packLabel: String = "",
    val packError: String = "",
)

data class BuildProgressState(
    val isBuilding: Boolean = false,
    val isPaused: Boolean = false,
    val indeterminate: Boolean = false,
    val percent: Int = 0,
    val activeStep: Int = 0,
    val activeStepPercent: Int = -1,
    val etaText: String = "",
    val statusText: String = "",
    val isError: Boolean = false,
)

data class LauncherUiState(
    val isLoading: Boolean = true,
    val config: UiConfig = UiConfig(),
    val activeProfile: ActiveProfileInfo? = null,
    val destination: LauncherDestination = LauncherDestination.SETUP,
    val forceSetupScreen: Boolean = false,
    val setup: SetupSelections = SetupSelections(),
    val buildProgress: BuildProgressState = BuildProgressState(),
    val installedGame: GameEntry? = null,
    val readyGames: List<GameEntry> = emptyList(),
    val selectedReadyTitleId: String = "",
    val settings: GlobalSettingsSnapshot? = null,
) {
    val displayReadyGame: GameEntry?
        get() = readyGames.firstOrNull { it.titleId.equals(selectedReadyTitleId, ignoreCase = true) }
            ?: installedGame?.takeIf { it.status == GameReadinessStatus.READY }
            ?: readyGames.firstOrNull()

    val isReadyToPlay: Boolean
        get() = displayReadyGame != null

    val updateRequired: Boolean
        get() = (activeProfile?.requiresUpdate == true) &&
            !setup.gameIsNupOrDump &&
            !setup.gameIncludesSupportedUpdate

    val canStartBuild: Boolean
        get() {
            if (buildProgress.isBuilding || buildProgress.isPaused || setup.isVerifying) return false
            if (!setup.hasAllFilesAccess) return false
            if (setup.keysError.isNotBlank() || setup.firmwareError.isNotBlank()) return false
            if (setup.updateError.isNotBlank() || setup.dlcError.isNotBlank() || setup.packError.isNotBlank()) return false
            if (setup.gameFolderPath.isBlank() || setup.gameError.isNotBlank()) return false
            if (!setup.gameIsNupOrDump && !setup.hasProdKeys) return false
            if (updateRequired && setup.updateFolderPath.isBlank()) return false
            if (activeProfile?.requiresFirmwareFonts == true && !setup.hasFirmware) return false
            return true
        }
}

class LauncherViewModel(application: Application) : AndroidViewModel(application) {
    companion object {
        const val PREFS_NAME = "peanuts_launcher_prefs"
        const val KEY_SELECTED_READY_TITLE_ID = "selected_ready_title_id"
    }

    private val _uiState = MutableStateFlow(
        LauncherUiState(
            selectedReadyTitleId = application
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_SELECTED_READY_TITLE_ID, "")
                .orEmpty()
                .trim()
                .uppercase(),
        ),
    )
    val uiState: StateFlow<LauncherUiState> = _uiState.asStateFlow()
    @Volatile private var lastExplicitSelectionMs: Long = 0L

    private fun persistSelectedReadyTitleId(titleId: String) {
        val tid = titleId.trim().uppercase()
        val editor = getApplication<Application>()
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
        if (tid.isEmpty()) editor.remove(KEY_SELECTED_READY_TITLE_ID)
        else editor.putString(KEY_SELECTED_READY_TITLE_ID, tid)
        editor.apply()
    }

    init {
        refresh()
    }

    fun refresh() {
        val ctx = getApplication<Application>()
        val hasAccessNow = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            true
        }
        _uiState.update { prev ->
            if (prev.setup.hasAllFilesAccess == hasAccessNow) prev
            else prev.copy(setup = prev.setup.copy(hasAllFilesAccess = hasAccessNow))
        }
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

            val readyList = games.filter { it.status == GameReadinessStatus.READY }
            val effectiveTarget = profile?.titleId?.takeIf { it.isNotBlank() } ?: cfg.targetTitleId
            val targetGame = if (effectiveTarget.isNotBlank()) {
                games.firstOrNull { it.titleId.equals(effectiveTarget, ignoreCase = true) }
            } else {
                games.firstOrNull()
            }

            _uiState.update { prev ->
                val newlyReady = targetGame?.takeIf { tg ->
                    tg.status == GameReadinessStatus.READY &&
                        prev.readyGames.none { it.titleId.equals(tg.titleId, ignoreCase = true) }
                }?.titleId
                val keepSelected = prev.selectedReadyTitleId.takeIf { sel ->
                    sel.isNotBlank() && readyList.any { it.titleId.equals(sel, ignoreCase = true) }
                }
                val recentlyExplicit = android.os.SystemClock.elapsedRealtime() - lastExplicitSelectionMs < 2000L
                val resolvedSelected = if (recentlyExplicit && keepSelected != null) {
                    keepSelected
                } else {
                    newlyReady ?: keepSelected
                }
                    ?: targetGame?.takeIf { it.status == GameReadinessStatus.READY }?.titleId
                    ?: readyList.firstOrNull()?.titleId.orEmpty()
                if (!resolvedSelected.equals(prev.selectedReadyTitleId, ignoreCase = true)) {
                    persistSelectedReadyTitleId(resolvedSelected)
                }
                prev.copy(
                    isLoading = false,
                    config = cfg,
                    activeProfile = profile,
                    installedGame = targetGame,
                    readyGames = readyList,
                    selectedReadyTitleId = resolvedSelected,
                    settings = settings,
                    setup = prev.setup.copy(
                        hasAllFilesAccess = hasAccess,
                        hasProdKeys = hasKeys,
                        prodKeysLabel = if (hasKeys) "Verified prod.keys" else prev.setup.prodKeysLabel,
                        hasFirmware = hasFw,
                        firmwareLabel = if (hasFw) "Verified Switch firmware fonts" else prev.setup.firmwareLabel,
                    ),
                )
            }
        }
    }

    fun selectDestination(dest: LauncherDestination) {
        _uiState.update { it.copy(destination = dest) }
    }

    fun openSetupFromSettings() {
        _uiState.update {
            it.copy(
                destination = LauncherDestination.SETUP,
                forceSetupScreen = true,
            )
        }
    }

    fun returnToReadyScreen() {
        _uiState.update {
            it.copy(
                destination = LauncherDestination.SETUP,
                forceSetupScreen = false,
            )
        }
    }

    fun selectReadyGame(titleId: String) {
        val tid = titleId.trim().uppercase()
        if (tid.isNotEmpty()) {
            lastExplicitSelectionMs = android.os.SystemClock.elapsedRealtime()
            persistSelectedReadyTitleId(tid)
        }
        _uiState.update {
            it.copy(
                selectedReadyTitleId = if (tid.isNotEmpty()) tid else it.selectedReadyTitleId,
                destination = LauncherDestination.SETUP,
                forceSetupScreen = false,
            )
        }
    }

    fun selectSettingsGame(titleId: String) {
        val tid = titleId.trim().uppercase()
        if (tid.isEmpty()) return
        lastExplicitSelectionMs = android.os.SystemClock.elapsedRealtime()
        persistSelectedReadyTitleId(tid)
        _uiState.update {
            it.copy(
                selectedReadyTitleId = tid,
            )
        }
    }

    fun setVerifying(verifying: Boolean, label: String = "") {
        _uiState.update { state ->
            state.copy(
                setup = state.setup.copy(
                    isVerifying = verifying,
                    verifyingLabel = label,
                ),
                buildProgress = if (verifying && state.buildProgress.isError) {
                    state.buildProgress.copy(isError = false, statusText = "")
                } else {
                    state.buildProgress
                },
            )
        }
    }

    fun setRowError(row: String, error: String) {
        _uiState.update { state ->
            val s = state.setup
            val updatedSetup = when (row) {
                "keys" -> s.copy(isVerifying = false, verifyingLabel = "", keysError = error)
                "firmware" -> s.copy(isVerifying = false, verifyingLabel = "", firmwareError = error)
                "game" -> if (error.isNotBlank()) {
                    s.copy(
                        isVerifying = false,
                        verifyingLabel = "",
                        gameFolderPath = "",
                        gameFolderLabel = "",
                        gameIsNupOrDump = false,
                        gameIncludesSupportedUpdate = false,
                        gameError = error,
                    )
                } else {
                    s.copy(isVerifying = false, verifyingLabel = "", gameError = "")
                }
                "update" -> s.copy(isVerifying = false, verifyingLabel = "", updateError = error)
                "dlc" -> s.copy(isVerifying = false, verifyingLabel = "", dlcError = error)
                "pack" -> s.copy(isVerifying = false, verifyingLabel = "", packError = error)
                else -> s.copy(isVerifying = false, verifyingLabel = "")
            }
            val anyRowError = updatedSetup.keysError.isNotBlank() ||
                updatedSetup.firmwareError.isNotBlank() ||
                updatedSetup.gameError.isNotBlank() ||
                updatedSetup.updateError.isNotBlank() ||
                updatedSetup.dlcError.isNotBlank() ||
                updatedSetup.packError.isNotBlank()
            state.copy(
                setup = updatedSetup,
                buildProgress = when {
                    error.isNotBlank() -> state.buildProgress.copy(
                        isBuilding = false,
                        isPaused = false,
                        statusText = error,
                        isError = true,
                    )
                    state.buildProgress.isError && !anyRowError -> state.buildProgress.copy(
                        isError = false,
                        statusText = "",
                    )
                    else -> state.buildProgress
                },
            )
        }
    }

    fun clearGameSelections() {
        _uiState.update { state ->
            state.copy(
                setup = state.setup.copy(
                    isVerifying = false,
                    verifyingLabel = "",
                    gameFolderPath = "",
                    gameFolderLabel = "",
                    gameIsNupOrDump = false,
                    gameIncludesSupportedUpdate = false,
                    updateFolderPath = "",
                    updateFolderLabel = "",
                    dlcFolderPath = "",
                    dlcFolderLabel = "",
                    dlcCount = 0,
                    gameError = "",
                    updateError = "",
                    dlcError = "",
                    packPath = "",
                    packLabel = "",
                    packError = "",
                ),
            )
        }
    }

    fun setAllFilesAccessGranted(granted: Boolean) {
        _uiState.update { state ->
            state.copy(setup = state.setup.copy(hasAllFilesAccess = granted))
        }
    }

    fun setProdKeysSelected(hasKeys: Boolean, label: String) {
        _uiState.update { state ->
            state.copy(
                setup = state.setup.copy(
                    isVerifying = false,
                    verifyingLabel = "",
                    hasProdKeys = hasKeys,
                    prodKeysLabel = label,
                    keysError = "",
                ),
                buildProgress = state.buildProgress.copy(isError = false, statusText = ""),
            )
        }
    }

    fun setFirmwareSelected(hasFirmware: Boolean, label: String) {
        _uiState.update { state ->
            state.copy(
                setup = state.setup.copy(
                    isVerifying = false,
                    verifyingLabel = "",
                    hasFirmware = hasFirmware,
                    firmwareLabel = label,
                    firmwareError = "",
                ),
                buildProgress = state.buildProgress.copy(isError = false, statusText = ""),
            )
        }
    }

    private fun clearBannerIfNoRowErrors(setup: SetupSelections, build: BuildProgressState): BuildProgressState {
        val anyErr = setup.keysError.isNotBlank() ||
            setup.firmwareError.isNotBlank() ||
            setup.gameError.isNotBlank() ||
            setup.updateError.isNotBlank() ||
            setup.dlcError.isNotBlank() ||
            setup.packError.isNotBlank()
        return if (!anyErr && build.isError) build.copy(isError = false, statusText = "") else build
    }

    fun setGameFolderSelected(
        path: String,
        label: String,
        isNupOrDump: Boolean,
        includesSupportedUpdate: Boolean = false,
    ) {
        _uiState.update { state ->
            val updated = state.setup.copy(
                isVerifying = false,
                verifyingLabel = "",
                gameFolderPath = path,
                gameFolderLabel = label,
                gameIsNupOrDump = isNupOrDump,
                gameIncludesSupportedUpdate = includesSupportedUpdate,
                gameError = "",
                updateError = if (isNupOrDump || includesSupportedUpdate) "" else state.setup.updateError,
                dlcError = if (isNupOrDump) "" else state.setup.dlcError,
            )
            state.copy(
                setup = updated,
                buildProgress = clearBannerIfNoRowErrors(updated, state.buildProgress),
            )
        }
    }

    fun setUpdateFolderSelected(path: String, label: String) {
        _uiState.update { state ->
            val updated = state.setup.copy(
                isVerifying = false,
                verifyingLabel = "",
                updateFolderPath = path,
                updateFolderLabel = label,
                updateError = "",
            )
            state.copy(
                setup = updated,
                buildProgress = clearBannerIfNoRowErrors(updated, state.buildProgress),
            )
        }
    }

    fun setPackImported(path: String, label: String) {
        _uiState.update { state ->
            val updated = state.setup.copy(
                packPath = path,
                packLabel = label,
                packError = "",
                isVerifying = false,
                verifyingLabel = "",
            )
            state.copy(
                setup = updated,
                buildProgress = clearBannerIfNoRowErrors(updated, state.buildProgress),
            )
        }
    }

    fun setDlcFolderSelected(path: String, label: String, count: Int = 0) {
        _uiState.update { state ->
            val updated = state.setup.copy(
                isVerifying = false,
                verifyingLabel = "",
                dlcFolderPath = path,
                dlcFolderLabel = label,
                dlcCount = count,
                dlcError = "",
            )
            state.copy(
                setup = updated,
                buildProgress = clearBannerIfNoRowErrors(updated, state.buildProgress),
            )
        }
    }

    fun setBuildProgress(
        isBuilding: Boolean,
        isPaused: Boolean,
        indeterminate: Boolean,
        percent: Int,
        activeStep: Int,
        activeStepPercent: Int,
        etaText: String,
        statusText: String,
        isError: Boolean = false,
    ) {
        _uiState.update { state ->
            val clearForceSetup = !isBuilding && !isPaused && !isError && percent >= 100
            state.copy(
                forceSetupScreen = if (clearForceSetup) false else state.forceSetupScreen,
                buildProgress = BuildProgressState(
                    isBuilding = isBuilding,
                    isPaused = isPaused,
                    indeterminate = indeterminate,
                    percent = percent.coerceIn(0, 100),
                    activeStep = activeStep.coerceIn(0, 4),
                    activeStepPercent = activeStepPercent,
                    etaText = etaText,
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

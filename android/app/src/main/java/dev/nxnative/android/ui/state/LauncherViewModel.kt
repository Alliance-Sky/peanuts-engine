package dev.nxnative.android.ui.state

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.nxnative.android.EngineBridge
import dev.nxnative.android.GameEntry
import dev.nxnative.android.GlobalSettingsSnapshot
import dev.nxnative.android.ui.config.UiConfig
import dev.nxnative.android.ui.config.UiConfigLoader
import dev.nxnative.android.ui.config.UiMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class LauncherDestination {
    LIBRARY,
    SETTINGS,
}

enum class LibrarySort {
    RECENT,
    NAME,
}

data class LauncherUiState(
    val isLoading: Boolean = true,
    val config: UiConfig = UiConfig(),
    val destination: LauncherDestination = LauncherDestination.LIBRARY,
    val searchQuery: String = "",
    val sort: LibrarySort = LibrarySort.RECENT,
    val games: List<GameEntry> = emptyList(),
    val selectedTitleId: String? = null,
    val settings: GlobalSettingsSnapshot? = null,
) {
    val visibleGames: List<GameEntry>
        get() {
            val base = if (config.mode == UiMode.SINGLE_GAME && config.targetTitleId.isNotBlank()) {
                games.filter { it.titleId.equals(config.targetTitleId, ignoreCase = true) }
            } else {
                games
            }
            val filtered = if (searchQuery.isBlank()) {
                base
            } else {
                val q = searchQuery.trim()
                base.filter {
                    it.name.contains(q, ignoreCase = true) ||
                        it.titleId.contains(q, ignoreCase = true)
                }
            }
            return when (sort) {
                LibrarySort.RECENT -> filtered.sortedWith(
                    compareByDescending<GameEntry> { it.lastUsedMs }.thenBy { it.name.lowercase() },
                )
                LibrarySort.NAME -> filtered.sortedBy { it.name.lowercase() }
            }
        }

    val selectedGame: GameEntry?
        get() = visibleGames.firstOrNull { it.titleId == selectedTitleId }
            ?: if (config.mode == UiMode.SINGLE_GAME) visibleGames.firstOrNull() else null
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
            _uiState.update { it.copy(isLoading = true) }
            val cfg = UiConfigLoader.load(ctx)
            val games = EngineBridge.loadLibrary(ctx)
            val settings = EngineBridge.loadGlobalSettings(ctx)
            val defaultSort = if (cfg.layout.defaultSort.equals("name", ignoreCase = true)) {
                LibrarySort.NAME
            } else {
                LibrarySort.RECENT
            }
            _uiState.update { current ->
                val targetSelection = when {
                    cfg.mode == UiMode.SINGLE_GAME && cfg.targetTitleId.isNotBlank() -> cfg.targetTitleId
                    current.selectedTitleId != null && games.any { it.titleId == current.selectedTitleId } -> current.selectedTitleId
                    else -> games.firstOrNull()?.titleId
                }
                current.copy(
                    isLoading = false,
                    config = cfg,
                    sort = defaultSort,
                    games = games,
                    selectedTitleId = targetSelection,
                    settings = settings,
                )
            }
        }
    }

    fun navigate(destination: LauncherDestination) {
        _uiState.update { it.copy(destination = destination) }
    }

    fun updateSearch(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun toggleSort() {
        _uiState.update {
            it.copy(sort = if (it.sort == LibrarySort.RECENT) LibrarySort.NAME else LibrarySort.RECENT)
        }
    }

    fun selectGame(titleId: String?) {
        _uiState.update { it.copy(selectedTitleId = titleId) }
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

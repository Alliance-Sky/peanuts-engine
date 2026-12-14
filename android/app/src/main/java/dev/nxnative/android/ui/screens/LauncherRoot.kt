package dev.nxnative.android.ui.screens

import androidx.activity.ComponentActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import dev.nxnative.android.GameEntry
import dev.nxnative.android.GameReadinessStatus
import dev.nxnative.android.ui.adaptive.AdaptivePostureState
import dev.nxnative.android.ui.adaptive.DevicePosture
import dev.nxnative.android.ui.adaptive.NavChrome
import dev.nxnative.android.ui.adaptive.WidthTier
import dev.nxnative.android.ui.adaptive.rememberAdaptivePostureState
import dev.nxnative.android.ui.config.LocalUiConfig
import dev.nxnative.android.ui.config.UiMode
import dev.nxnative.android.ui.ext.UiExtensionRegistry
import dev.nxnative.android.ui.state.LauncherDestination
import dev.nxnative.android.ui.state.LauncherUiState
import dev.nxnative.android.ui.state.LauncherViewModel
import dev.nxnative.android.ui.theme.LocalPeanutsTheme
import dev.nxnative.android.ui.theme.PeanutsTheme

interface LauncherActions {
    fun onPlayGame(titleId: String, name: String, gameDir: String, packDir: String)
    fun onAddGameFolder()
    fun onInstallDriverZip()
    fun onOpenStoragePermission()
}

@Composable
fun PeanutsLauncherRoot(
    activity: ComponentActivity,
    actions: LauncherActions,
    refreshSignal: Int,
    viewModel: LauncherViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val posture = rememberAdaptivePostureState(activity)

    LaunchedEffect(refreshSignal) {
        if (refreshSignal > 0) viewModel.refresh()
    }

    var compactDetailOpen by remember { mutableStateOf(false) }

    SideEffect {
        activity.window.isNavigationBarContrastEnforced = posture.navChrome != NavChrome.BOTTOM_BAR
    }

    val backEnabled = (!posture.isDualPaneRecommended && compactDetailOpen) ||
        state.searchQuery.isNotBlank() ||
        state.destination != LauncherDestination.LIBRARY
    val backState = rememberNavigationEventState(currentInfo = NavigationEventInfo.None)
    NavigationBackHandler(
        state = backState,
        isBackEnabled = backEnabled,
        onBackCompleted = {
            when {
                !posture.isDualPaneRecommended && compactDetailOpen -> compactDetailOpen = false
                state.searchQuery.isNotBlank() -> viewModel.updateSearch("")
                state.destination != LauncherDestination.LIBRARY -> viewModel.navigate(LauncherDestination.LIBRARY)
            }
        },
    )

    PeanutsTheme(config = state.config) {
        val tokens = LocalPeanutsTheme.current

        Scaffold(
            containerColor = tokens.colors.canvas,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (posture.navChrome == NavChrome.BOTTOM_BAR) {
                    NavigationBar(containerColor = tokens.colors.surface) {
                        NavigationBarItem(
                            selected = state.destination == LauncherDestination.LIBRARY,
                            onClick = {
                                compactDetailOpen = false
                                viewModel.navigate(LauncherDestination.LIBRARY)
                            },
                            icon = { Icon(Icons.Filled.SportsEsports, contentDescription = "Library") },
                            label = { Text("Library") },
                        )
                        NavigationBarItem(
                            selected = state.destination == LauncherDestination.SETTINGS,
                            onClick = {
                                compactDetailOpen = false
                                viewModel.navigate(LauncherDestination.SETTINGS)
                            },
                            icon = { Icon(Icons.Filled.Settings, contentDescription = "Settings") },
                            label = { Text("Settings") },
                        )
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .background(tokens.colors.canvas),
            ) {
                if (posture.navChrome != NavChrome.BOTTOM_BAR) {
                    NavigationRail(
                        containerColor = tokens.colors.surface,
                        windowInsets = WindowInsets.safeDrawing.only(
                            WindowInsetsSides.Vertical + WindowInsetsSides.Start,
                        ),
                        modifier = Modifier.fillMaxHeight(),
                    ) {
                        Spacer(Modifier.height(8.dp))
                        NavigationRailItem(
                            selected = state.destination == LauncherDestination.LIBRARY,
                            onClick = {
                                compactDetailOpen = false
                                viewModel.navigate(LauncherDestination.LIBRARY)
                            },
                            icon = { Icon(Icons.Filled.SportsEsports, contentDescription = "Library") },
                            label = { Text("Library") },
                        )
                        NavigationRailItem(
                            selected = state.destination == LauncherDestination.SETTINGS,
                            onClick = {
                                compactDetailOpen = false
                                viewModel.navigate(LauncherDestination.SETTINGS)
                            },
                            icon = { Icon(Icons.Filled.Settings, contentDescription = "Settings") },
                            label = { Text("Settings") },
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                ) {
                    AnimatedContent(
                        targetState = state.destination,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "destination_switch",
                    ) { dest ->
                        when (dest) {
                            LauncherDestination.LIBRARY -> LibraryWorkspace(
                                state = state,
                                posture = posture,
                                contentPadding = innerPadding,
                                compactDetailOpen = compactDetailOpen,
                                onSelectGame = { tid ->
                                    viewModel.selectGame(tid)
                                    if (!posture.isDualPaneRecommended) compactDetailOpen = true
                                },
                                onCloseCompactDetail = { compactDetailOpen = false },
                                onSearchChange = viewModel::updateSearch,
                                onToggleSort = viewModel::toggleSort,
                                onRefresh = viewModel::refresh,
                                actions = actions,
                            )
                            LauncherDestination.SETTINGS -> SettingsWorkspace(
                                state = state,
                                posture = posture,
                                contentPadding = innerPadding,
                                viewModel = viewModel,
                                actions = actions,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LibraryWorkspace(
    state: LauncherUiState,
    posture: AdaptivePostureState,
    contentPadding: PaddingValues,
    compactDetailOpen: Boolean,
    onSelectGame: (String) -> Unit,
    onCloseCompactDetail: () -> Unit,
    onSearchChange: (String) -> Unit,
    onToggleSort: () -> Unit,
    onRefresh: () -> Unit,
    actions: LauncherActions,
) {
    val tokens = LocalPeanutsTheme.current
    val cfg = LocalUiConfig.current

    val topBarInsets = if (posture.navChrome == NavChrome.BOTTOM_BAR) {
        WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    } else {
        WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.End)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(
                if (posture.navChrome == NavChrome.BOTTOM_BAR) {
                    WindowInsets(0, 0, 0, 0)
                } else {
                    WindowInsets.safeDrawing.only(WindowInsetsSides.End)
                },
            ),
    ) {
        TopAppBar(
            windowInsets = topBarInsets,
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = tokens.colors.canvas,
                titleContentColor = tokens.colors.textPrimary,
            ),
            navigationIcon = {
                if (!posture.isDualPaneRecommended && compactDetailOpen) {
                    IconButton(onClick = onCloseCompactDetail) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            },
            title = {
                Column {
                    Text(
                        text = cfg.brand.appName,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (cfg.brand.subtitle.isNotBlank()) {
                        Text(
                            text = cfg.brand.subtitle,
                            style = MaterialTheme.typography.labelMedium,
                            color = tokens.colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            },
            actions = {
                if (posture.hasSecondaryDeviceDisplay || posture.isTvConnected) {
                    DisplayBadge(
                        label = if (posture.isTvConnected) "TV" else "DUAL",
                        color = tokens.colors.statusReady,
                    )
                }
                if (cfg.mode == UiMode.MULTI_GAME) {
                    IconButton(onClick = onToggleSort) {
                        Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = "Sort")
                    }
                }
                IconButton(onClick = onRefresh) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Refresh")
                }
                IconButton(onClick = actions::onAddGameFolder) {
                    Icon(Icons.Filled.Add, contentDescription = "Add game")
                }
            },
        )

        if (state.isLoading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = tokens.colors.accent)
            }
            return
        }

        if (cfg.mode == UiMode.SINGLE_GAME) {
            val heroGame = state.selectedGame
            if (heroGame == null) {
                EmptyLibraryState(
                    contentPadding = contentPadding,
                    actions = actions,
                    message = "Add your game dump folder to launch ${cfg.brand.appName}.",
                )
            } else {
                GameDetailPane(
                    game = heroGame,
                    contentPadding = contentPadding,
                    actions = actions,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            return
        }

        if (posture.posture == DevicePosture.TABLETOP_HORIZONTAL_HINGE) {
            val hingeGapDp = with(LocalDensity.current) {
                (posture.hingeBoundsPx?.height() ?: 0).toDp().coerceAtLeast(12.dp)
            }
            Column(Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .weight(0.45f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    val active = state.selectedGame
                    if (active != null) {
                        CompactHeroBanner(game = active, actions = actions)
                    } else {
                        EmptyLibraryState(contentPadding = PaddingValues(0.dp), actions = actions)
                    }
                }
                Spacer(Modifier.height(hingeGapDp))
                Box(
                    modifier = Modifier
                        .weight(0.55f)
                        .fillMaxWidth(),
                ) {
                    LibraryGridPane(
                        state = state,
                        posture = posture,
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            bottom = contentPadding.calculateBottomPadding() + 16.dp,
                        ),
                        onSearchChange = onSearchChange,
                        onSelectGame = onSelectGame,
                        actions = actions,
                    )
                }
            }
            return
        }

        if (posture.isDualPaneRecommended) {
            val hingeGapDp = with(LocalDensity.current) {
                (posture.hingeBoundsPx?.width() ?: 0).toDp().coerceAtLeast(16.dp)
            }
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(0.54f)
                        .fillMaxHeight(),
                ) {
                    LibraryGridPane(
                        state = state,
                        posture = posture,
                        contentPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding() + 16.dp),
                        onSearchChange = onSearchChange,
                        onSelectGame = onSelectGame,
                        actions = actions,
                    )
                }
                Spacer(Modifier.width(hingeGapDp))
                Box(
                    modifier = Modifier
                        .weight(0.46f)
                        .fillMaxHeight(),
                ) {
                    val selected = state.selectedGame
                    if (selected != null) {
                        GameDetailPane(
                            game = selected,
                            contentPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding() + 16.dp),
                            actions = actions,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        EmptyDetailPlaceholder()
                    }
                }
            }
            return
        }

        if (compactDetailOpen && state.selectedGame != null) {
            GameDetailPane(
                game = state.selectedGame!!,
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    bottom = contentPadding.calculateBottomPadding() + 16.dp,
                ),
                actions = actions,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            LibraryGridPane(
                state = state,
                posture = posture,
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    bottom = contentPadding.calculateBottomPadding() + 16.dp,
                ),
                onSearchChange = onSearchChange,
                onSelectGame = onSelectGame,
                actions = actions,
            )
        }
    }
}

@Composable
private fun LibraryGridPane(
    state: LauncherUiState,
    posture: AdaptivePostureState,
    contentPadding: PaddingValues,
    onSearchChange: (String) -> Unit,
    onSelectGame: (String) -> Unit,
    actions: LauncherActions,
) {
    val cfg = LocalUiConfig.current
    val columns = when (posture.widthTier) {
        WidthTier.COMPACT -> cfg.layout.compactGridColumns
        WidthTier.MEDIUM -> cfg.layout.mediumGridColumns
        WidthTier.EXPANDED, WidthTier.LARGE -> if (posture.isDualPaneRecommended) 2 else cfg.layout.expandedGridColumns
    }

    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = state.searchQuery,
            onValueChange = onSearchChange,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (posture.isDualPaneRecommended) 0.dp else 16.dp)
                .padding(bottom = 12.dp),
            singleLine = true,
            placeholder = { Text("Search games or Title ID") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                if (state.searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchChange("") }) {
                        Icon(Icons.Filled.Close, contentDescription = "Clear search")
                    }
                }
            },
        )

        if (state.visibleGames.isEmpty()) {
            EmptyLibraryState(
                contentPadding = contentPadding,
                actions = actions,
                message = if (state.searchQuery.isNotBlank()) {
                    "No games match '${state.searchQuery}'."
                } else {
                    "Add a Switch game folder or dump to start playing."
                },
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(columns),
                contentPadding = contentPadding,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(
                    items = state.visibleGames,
                    key = { it.titleId },
                    contentType = { "game_card" },
                ) { game ->
                    GameCard(
                        game = game,
                        selected = game.titleId == state.selectedTitleId,
                        onClick = { onSelectGame(game.titleId) },
                    )
                }
            }
        }
    }
}

@Composable
private fun GameCard(
    game: GameEntry,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val tokens = LocalPeanutsTheme.current
    var focused by remember { mutableStateOf(false) }

    val borderColor = when {
        focused -> tokens.colors.accent
        selected -> tokens.colors.accent.copy(alpha = 0.65f)
        else -> tokens.colors.borderSubtle
    }
    val statusColor = when (game.status) {
        GameReadinessStatus.READY -> tokens.colors.statusReady
        GameReadinessStatus.NEEDS_PACK -> tokens.colors.statusWarning
        GameReadinessStatus.MISSING_FILES -> tokens.colors.statusError
    }
    val statusLabel = when (game.status) {
        GameReadinessStatus.READY -> "READY"
        GameReadinessStatus.NEEDS_PACK -> "NEEDS PACK"
        GameReadinessStatus.MISSING_FILES -> "MISSING"
    }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = if (selected) tokens.colors.surfaceElevated else tokens.colors.surface,
        border = BorderStroke(if (focused) 2.dp else 1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(statusColor),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = statusLabel,
                    style = tokens.telemetrySmallStyle,
                    color = statusColor,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = game.name,
                style = MaterialTheme.typography.titleMedium,
                color = tokens.colors.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = game.titleId,
                style = tokens.telemetrySmallStyle,
                color = tokens.colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun CompactHeroBanner(
    game: GameEntry,
    actions: LauncherActions,
) {
    val tokens = LocalPeanutsTheme.current
    Surface(
        shape = MaterialTheme.shapes.large,
        color = tokens.colors.surface,
        border = BorderStroke(1.dp, tokens.colors.borderSubtle),
        modifier = Modifier.fillMaxSize(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = game.name,
                    style = MaterialTheme.typography.headlineMedium,
                    color = tokens.colors.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = game.titleId,
                    style = tokens.telemetryStyle,
                    color = tokens.colors.textSecondary,
                )
            }
            Spacer(Modifier.width(12.dp))
            Button(
                onClick = { actions.onPlayGame(game.titleId, game.name, game.gameDir, game.packDir) },
                enabled = game.status == GameReadinessStatus.READY,
                colors = ButtonDefaults.buttonColors(
                    containerColor = tokens.colors.accent,
                    contentColor = tokens.colors.onAccent,
                ),
                modifier = Modifier.height(48.dp),
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Play")
            }
        }
    }
}

@Composable
private fun GameDetailPane(
    game: GameEntry,
    contentPadding: PaddingValues,
    actions: LauncherActions,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalPeanutsTheme.current
    val cfg = LocalUiConfig.current
    val preset = cfg.gamePresets[game.titleId.uppercase()]
    val extraSections = remember(game.titleId) { UiExtensionRegistry.gameSectionsFor(game.titleId) }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(contentPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = tokens.colors.surface,
            border = BorderStroke(1.dp, tokens.colors.borderSubtle),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text(
                    text = game.name,
                    style = MaterialTheme.typography.headlineMedium,
                    color = tokens.colors.textPrimary,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = game.titleId,
                    style = tokens.telemetryStyle,
                    color = tokens.colors.textSecondary,
                )
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { actions.onPlayGame(game.titleId, game.name, game.gameDir, game.packDir) },
                        enabled = game.status == GameReadinessStatus.READY,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = tokens.colors.accent,
                            contentColor = tokens.colors.onAccent,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (game.status == GameReadinessStatus.READY) "Launch Game" else "Pack Required")
                    }
                }
            }
        }

        if (preset != null) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = tokens.colors.surface,
                border = BorderStroke(1.dp, tokens.colors.borderSubtle),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Recommended Preset", style = MaterialTheme.typography.titleMedium)
                    preset.recommendedWindow?.let {
                        Text("Resolution: $it", style = tokens.telemetryStyle, color = tokens.colors.textSecondary)
                    }
                    preset.recommendedFpsCap?.let {
                        Text("Frame Cap: $it FPS", style = tokens.telemetryStyle, color = tokens.colors.textSecondary)
                    }
                    preset.driverHint?.let {
                        Text("Driver Note: $it", style = MaterialTheme.typography.bodyMedium, color = tokens.colors.textSecondary)
                    }
                }
            }
        }

        Surface(
            shape = MaterialTheme.shapes.medium,
            color = tokens.colors.surface,
            border = BorderStroke(1.dp, tokens.colors.borderSubtle),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Paths", style = MaterialTheme.typography.titleMedium)
                Text("Game: ${game.gameDir}", style = tokens.telemetrySmallStyle, color = tokens.colors.textSecondary)
                Text(
                    "Pack: ${game.packDir.ifBlank { "Not prepared yet" }}",
                    style = tokens.telemetrySmallStyle,
                    color = tokens.colors.textSecondary,
                )
            }
        }

        extraSections.forEach { slot ->
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = tokens.colors.surface,
                border = BorderStroke(1.dp, tokens.colors.borderSubtle),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(slot.title, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    slot.content(game.titleId)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsWorkspace(
    state: LauncherUiState,
    posture: AdaptivePostureState,
    contentPadding: PaddingValues,
    viewModel: LauncherViewModel,
    actions: LauncherActions,
) {
    val tokens = LocalPeanutsTheme.current
    val cfg = LocalUiConfig.current
    val settings = state.settings

    val topBarInsets = if (posture.navChrome == NavChrome.BOTTOM_BAR) {
        WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    } else {
        WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.End)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(
                if (posture.navChrome == NavChrome.BOTTOM_BAR) {
                    WindowInsets(0, 0, 0, 0)
                } else {
                    WindowInsets.safeDrawing.only(WindowInsetsSides.End)
                },
            ),
    ) {
        TopAppBar(
            windowInsets = topBarInsets,
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = tokens.colors.canvas,
                titleContentColor = tokens.colors.textPrimary,
            ),
            title = { Text("Settings") },
        )

        if (settings == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = tokens.colors.accent)
            }
            return
        }

        LazyColumn(
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 4.dp,
                bottom = contentPadding.calculateBottomPadding() + 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 880.dp),
        ) {
            item(key = "sec_display", contentType = "settings_card") {
                SettingsSectionCard(title = "Graphics & Display") {
                    Text(
                        "Default Window Resolution",
                        style = MaterialTheme.typography.labelMedium,
                        color = tokens.colors.textSecondary,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        settings.availableWindows.take(4).forEach { res ->
                            val active = res == settings.windowResolution
                            FilledTonalButton(
                                onClick = { viewModel.setWindowResolution(res) },
                                colors = if (active) {
                                    ButtonDefaults.filledTonalButtonColors(
                                        containerColor = tokens.colors.accent,
                                        contentColor = tokens.colors.onAccent,
                                    )
                                } else {
                                    ButtonDefaults.filledTonalButtonColors()
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.height(40.dp),
                            ) {
                                Text(res, style = tokens.telemetrySmallStyle, maxLines = 1)
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    SettingsToggleRow(
                        title = "Performance HUD Overlay",
                        subtitle = "Show FPS & frame-time telemetry in-game",
                        checked = settings.overlayEnabled,
                        onCheckedChange = viewModel::setOverlayEnabled,
                    )
                    SettingsToggleRow(
                        title = "Automatic Screen Rotation",
                        subtitle = "Follow device orientation instead of locking landscape",
                        checked = settings.rotationAuto,
                        onCheckedChange = viewModel::setRotationAuto,
                    )
                }
            }

            item(key = "sec_input", contentType = "settings_card") {
                SettingsSectionCard(title = "Controls & Performance") {
                    SettingsToggleRow(
                        title = "Controller Rumble",
                        subtitle = "Default vibration state for games",
                        checked = settings.rumbleDefault,
                        onCheckedChange = viewModel::setRumbleDefault,
                    )
                    SettingsToggleRow(
                        title = "Pin Threads to Fast Cores",
                        subtitle = "Experimental CPU affinity hint",
                        checked = settings.pinThreadsDefault,
                        onCheckedChange = viewModel::setPinThreadsDefault,
                    )
                }
            }

            if (cfg.features.drivers) {
                item(key = "sec_drivers", contentType = "settings_card") {
                    SettingsSectionCard(title = "GPU Drivers") {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = settings.installedDrivers
                                    .firstOrNull { it.folderName == settings.selectedDriverFolder }
                                    ?.label ?: "System Vulkan Driver",
                                style = MaterialTheme.typography.bodyMedium,
                                color = tokens.colors.textSecondary,
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedButton(
                                onClick = actions::onInstallDriverZip,
                                modifier = Modifier.height(44.dp),
                            ) {
                                Icon(Icons.Filled.Memory, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Install ZIP")
                            }
                        }
                        if (settings.installedDrivers.isNotEmpty()) {
                            Spacer(Modifier.height(10.dp))
                            DriverOptionRow(
                                label = "System Vulkan Driver",
                                selected = settings.selectedDriverFolder == null,
                                onClick = { viewModel.selectDriver(null) },
                            )
                            settings.installedDrivers.forEach { d ->
                                DriverOptionRow(
                                    label = d.label,
                                    selected = d.folderName == settings.selectedDriverFolder,
                                    onClick = { viewModel.selectDriver(d.folderName) },
                                )
                            }
                        }
                    }
                }
            }

            item(key = "sec_storage_about", contentType = "settings_card") {
                SettingsSectionCard(title = "Storage, Displays & Build") {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("All Files Access", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Required to read game dumps and packs on shared storage",
                                style = MaterialTheme.typography.bodyMedium,
                                color = tokens.colors.textSecondary,
                            )
                        }
                        OutlinedButton(
                            onClick = actions::onOpenStoragePermission,
                            modifier = Modifier.height(44.dp),
                        ) {
                            Text("Manage")
                        }
                    }
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 10.dp),
                        color = tokens.colors.borderSubtle,
                    )
                    Text(
                        "Posture: ${posture.widthTier.name} / ${posture.posture.name}" +
                            (if (posture.hasSecondaryDeviceDisplay) " · Secondary Display Ready" else "") +
                            (if (posture.isTvConnected) " · TV Connected" else ""),
                        style = tokens.telemetrySmallStyle,
                        color = tokens.colors.textSecondary,
                    )
                    if (cfg.brand.showBuildTag) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Build: ${settings.buildTag}",
                            style = tokens.telemetrySmallStyle,
                            color = tokens.colors.textSecondary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit,
) {
    val tokens = LocalPeanutsTheme.current
    Surface(
        shape = MaterialTheme.shapes.large,
        color = tokens.colors.surface,
        border = BorderStroke(1.dp, tokens.colors.borderSubtle),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = tokens.colors.textPrimary)
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val tokens = LocalPeanutsTheme.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = tokens.colors.textPrimary)
            Text(subtitle, style = MaterialTheme.typography.labelMedium, color = tokens.colors.textSecondary)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun DriverOptionRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val tokens = LocalPeanutsTheme.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .background(if (selected) tokens.colors.surfaceElevated else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(if (selected) tokens.colors.accent else tokens.colors.borderSubtle),
        )
        Spacer(Modifier.width(10.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, color = tokens.colors.textPrimary)
    }
}

@Composable
private fun DisplayBadge(label: String, color: Color) {
    val tokens = LocalPeanutsTheme.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .padding(end = 4.dp)
            .clip(MaterialTheme.shapes.small)
            .border(1.dp, color.copy(alpha = 0.5f), MaterialTheme.shapes.small)
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        Icon(Icons.Filled.Tv, contentDescription = null, tint = color, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(4.dp))
        Text(label, style = tokens.telemetrySmallStyle, color = color)
    }
}

@Composable
private fun EmptyLibraryState(
    contentPadding: PaddingValues,
    actions: LauncherActions,
    message: String = "Add a Switch game folder or dump to start playing.",
) {
    val tokens = LocalPeanutsTheme.current
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .padding(24.dp),
    ) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = tokens.colors.surface,
            border = BorderStroke(1.dp, tokens.colors.borderSubtle),
            modifier = Modifier.widthIn(max = 420.dp),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(24.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.FolderOpen,
                    contentDescription = null,
                    tint = tokens.colors.accent,
                    modifier = Modifier.size(40.dp),
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.colors.textSecondary,
                )
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = actions::onAddGameFolder,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = tokens.colors.accent,
                        contentColor = tokens.colors.onAccent,
                    ),
                    modifier = Modifier.height(48.dp),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Add Game Folder")
                }
            }
        }
    }
}

@Composable
private fun EmptyDetailPlaceholder() {
    val tokens = LocalPeanutsTheme.current
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Filled.Warning,
                contentDescription = null,
                tint = tokens.colors.textSecondary,
                modifier = Modifier.size(28.dp),
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "Select a game to inspect or launch",
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.colors.textSecondary,
            )
        }
    }
}

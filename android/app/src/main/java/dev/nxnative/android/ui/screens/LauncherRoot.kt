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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import dev.nxnative.android.ui.adaptive.AdaptivePostureState
import dev.nxnative.android.ui.adaptive.DevicePosture
import dev.nxnative.android.ui.adaptive.NavChrome
import dev.nxnative.android.ui.adaptive.rememberAdaptivePostureState
import dev.nxnative.android.ui.config.LocalUiConfig
import dev.nxnative.android.ui.ext.UiExtensionRegistry
import dev.nxnative.android.ui.state.LauncherDestination
import dev.nxnative.android.ui.state.LauncherUiState
import dev.nxnative.android.ui.state.LauncherViewModel
import dev.nxnative.android.ui.theme.LocalPeanutsTheme
import dev.nxnative.android.ui.theme.PeanutsTheme

interface LauncherActions {
    fun onAllowFilesAccess()
    fun onSelectProdKeys()
    fun onSelectFirmware()
    fun onSelectGameFolder()
    fun onSelectUpdateFolder()
    fun onSelectDlcFolder()
    fun onSetupAndBuild()
    fun onPlayGame(titleId: String, name: String, gameDir: String, packDir: String)
    fun onInstallDriverZip()
}

data class HostUiEvent(
    val id: Int = 0,
    val type: String = "",
    val str1: String = "",
    val str2: String = "",
    val int1: Int = 0,
    val flag1: Boolean = false,
    val flag2: Boolean = false,
)

@Composable
fun PeanutsLauncherRoot(
    activity: ComponentActivity,
    actions: LauncherActions,
    refreshSignal: Int,
    hostEvent: HostUiEvent,
    viewModel: LauncherViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val posture = rememberAdaptivePostureState(activity)

    LaunchedEffect(refreshSignal) {
        if (refreshSignal > 0) viewModel.refresh()
    }

    LaunchedEffect(hostEvent.id) {
        if (hostEvent.id <= 0) return@LaunchedEffect
        when (hostEvent.type) {
            "game_folder" -> viewModel.updateGameFolder(hostEvent.str1, hostEvent.str2)
            "update_folder" -> viewModel.updateUpdateFolder(hostEvent.str1, hostEvent.str2)
            "dlc_folder" -> viewModel.updateDlcFolder(hostEvent.str1, hostEvent.str2, hostEvent.int1)
            "build_progress" -> viewModel.updateBuildProgress(
                isBuilding = hostEvent.flag1,
                indeterminate = hostEvent.flag2,
                percent = hostEvent.int1,
                statusText = hostEvent.str1,
                isError = hostEvent.str2 == "error",
            )
        }
    }

    SideEffect {
        activity.window.isNavigationBarContrastEnforced = posture.navChrome != NavChrome.BOTTOM_BAR
    }

    val backState = rememberNavigationEventState(currentInfo = NavigationEventInfo.None)
    NavigationBackHandler(
        state = backState,
        isBackEnabled = state.destination != LauncherDestination.SETUP,
        onBackCompleted = { viewModel.navigate(LauncherDestination.SETUP) },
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
                            selected = state.destination == LauncherDestination.SETUP,
                            onClick = { viewModel.navigate(LauncherDestination.SETUP) },
                            icon = { Icon(Icons.Filled.Build, contentDescription = "Setup") },
                            label = { Text("Setup") },
                        )
                        NavigationBarItem(
                            selected = state.destination == LauncherDestination.SETTINGS,
                            onClick = { viewModel.navigate(LauncherDestination.SETTINGS) },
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
                            selected = state.destination == LauncherDestination.SETUP,
                            onClick = { viewModel.navigate(LauncherDestination.SETUP) },
                            icon = { Icon(Icons.Filled.Build, contentDescription = "Setup") },
                            label = { Text("Setup") },
                        )
                        NavigationRailItem(
                            selected = state.destination == LauncherDestination.SETTINGS,
                            onClick = { viewModel.navigate(LauncherDestination.SETTINGS) },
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
                            LauncherDestination.SETUP -> SingleGameSetupWorkspace(
                                state = state,
                                posture = posture,
                                contentPadding = innerPadding,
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
private fun SingleGameSetupWorkspace(
    state: LauncherUiState,
    posture: AdaptivePostureState,
    contentPadding: PaddingValues,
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
                IconButton(onClick = onRefresh) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Refresh")
                }
            },
        )

        if (state.isLoading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = tokens.colors.accent)
            }
            return
        }

        val bottomPad = contentPadding.calculateBottomPadding() + 20.dp

        // Tabletop / Horizontal Hinge Foldable: top screen = Hero + Actions, bottom screen = 6 Setup items.
        if (posture.posture == DevicePosture.TABLETOP_HORIZONTAL_HINGE) {
            val hingeGapDp = with(LocalDensity.current) {
                (posture.hingeBoundsPx?.height() ?: 0).toDp().coerceAtLeast(12.dp)
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
            ) {
                Box(modifier = Modifier.weight(0.42f).fillMaxWidth()) {
                    GameHeroAndActionsCard(
                        state = state,
                        actions = actions,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Spacer(Modifier.height(hingeGapDp))
                SetupChecklistColumn(
                    state = state,
                    actions = actions,
                    contentPadding = PaddingValues(bottom = bottomPad),
                    showPrimaryButtons = false,
                    modifier = Modifier.weight(0.58f).fillMaxWidth(),
                )
            }
            return
        }

        // Book Foldable / Tablet / Wide Landscape: 2-pane split (Hero+Build left, 6 Setup items right).
        if (posture.isDualPaneRecommended) {
            val hingeGapDp = with(LocalDensity.current) {
                (posture.hingeBoundsPx?.width() ?: 0).toDp().coerceAtLeast(16.dp)
            }
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
            ) {
                Column(
                    modifier = Modifier
                        .weight(0.44f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = bottomPad),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    GameHeroAndActionsCard(
                        state = state,
                        actions = actions,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    DeveloperExtensionSlots(state = state)
                }
                Spacer(Modifier.width(hingeGapDp))
                SetupChecklistColumn(
                    state = state,
                    actions = actions,
                    contentPadding = PaddingValues(bottom = bottomPad),
                    showPrimaryButtons = false,
                    modifier = Modifier.weight(0.56f).fillMaxHeight(),
                )
            }
            return
        }

        // Compact Portrait / Medium Single-Pane: Hero + 6 Setup items + Setup & Build CTA.
        SetupChecklistColumn(
            state = state,
            actions = actions,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = bottomPad),
            showPrimaryButtons = true,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun GameHeroAndActionsCard(
    state: LauncherUiState,
    actions: LauncherActions,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalPeanutsTheme.current
    val cfg = LocalUiConfig.current
    val game = state.installedGame
    val build = state.buildProgress

    val statusColor = when {
        build.isBuilding -> tokens.colors.statusWorking
        build.isError -> tokens.colors.statusError
        state.isReadyToPlay -> tokens.colors.statusReady
        else -> tokens.colors.statusWarning
    }
    val statusText = when {
        build.isBuilding -> "BUILDING"
        build.isError -> "BUILD FAILED"
        state.isReadyToPlay -> "READY TO PLAY"
        else -> "SETUP REQUIRED"
    }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = tokens.colors.surface,
        border = BorderStroke(1.dp, tokens.colors.borderSubtle),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(statusColor),
                )
                Spacer(Modifier.width(8.dp))
                Text(statusText, style = tokens.telemetrySmallStyle, color = statusColor)
            }

            Column {
                Text(
                    text = game?.name ?: cfg.brand.appName,
                    style = MaterialTheme.typography.headlineMedium,
                    color = tokens.colors.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val tid = game?.titleId?.ifBlank { cfg.targetTitleId } ?: cfg.targetTitleId
                if (tid.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(tid, style = tokens.telemetryStyle, color = tokens.colors.textSecondary)
                }
            }

            if (build.isBuilding || build.statusText.isNotBlank()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (build.isBuilding) {
                        if (build.indeterminate) {
                            LinearProgressIndicator(
                                color = tokens.colors.accent,
                                trackColor = tokens.colors.surfaceElevated,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        } else {
                            LinearProgressIndicator(
                                progress = { build.percent / 100f },
                                color = tokens.colors.accent,
                                trackColor = tokens.colors.surfaceElevated,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                    if (build.statusText.isNotBlank()) {
                        Text(
                            text = build.statusText,
                            style = tokens.telemetrySmallStyle,
                            color = if (build.isError) tokens.colors.statusError else tokens.colors.textSecondary,
                        )
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (state.isReadyToPlay && game != null) {
                    Button(
                        onClick = { actions.onPlayGame(game.titleId, game.name, game.gameDir, game.packDir) },
                        enabled = !build.isBuilding,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = tokens.colors.accent,
                            contentColor = tokens.colors.onAccent,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Play")
                    }
                    FilledTonalButton(
                        onClick = actions::onSetupAndBuild,
                        enabled = state.canStartBuild,
                        modifier = Modifier.height(48.dp),
                    ) {
                        Icon(Icons.Filled.Build, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Rebuild")
                    }
                } else {
                    Button(
                        onClick = actions::onSetupAndBuild,
                        enabled = state.canStartBuild,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = tokens.colors.accent,
                            contentColor = tokens.colors.onAccent,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                    ) {
                        Icon(Icons.Filled.Build, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (build.isBuilding) "Building..." else "Setup and Build")
                    }
                }
            }
        }
    }
}

@Composable
private fun SetupChecklistColumn(
    state: LauncherUiState,
    actions: LauncherActions,
    contentPadding: PaddingValues,
    showPrimaryButtons: Boolean,
    modifier: Modifier = Modifier,
) {
    val setup = state.setup
    val busy = state.buildProgress.isBuilding

    LazyColumn(
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier,
    ) {
        if (showPrimaryButtons) {
            item(key = "hero_card", contentType = "hero") {
                GameHeroAndActionsCard(
                    state = state,
                    actions = actions,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        item(key = "step_files_access", contentType = "setup_row") {
            SetupItemRow(
                icon = Icons.Filled.VerifiedUser,
                title = "Allow Files Access",
                subtitle = if (setup.hasAllFilesAccess) "Granted" else "Required to read game, update, and DLC folders",
                completed = setup.hasAllFilesAccess,
                enabled = !busy,
                onClick = actions::onAllowFilesAccess,
            )
        }

        item(key = "step_prod_keys", contentType = "setup_row") {
            SetupItemRow(
                icon = Icons.Filled.Key,
                title = "Select Prod Keys",
                subtitle = if (setup.hasProdKeys) "prod.keys installed & verified" else "Select prod.keys (required for NSP / XCI)",
                completed = setup.hasProdKeys,
                enabled = !busy,
                onClick = actions::onSelectProdKeys,
            )
        }

        item(key = "step_firmware", contentType = "setup_row") {
            SetupItemRow(
                icon = Icons.Filled.Memory,
                title = "Select Firmware",
                subtitle = if (setup.hasFirmware) "Firmware shared fonts installed" else "Optional — select firmware .zip",
                completed = setup.hasFirmware,
                enabled = !busy,
                onClick = actions::onSelectFirmware,
            )
        }

        item(key = "step_game_folder", contentType = "setup_row") {
            SetupItemRow(
                icon = Icons.Filled.FolderOpen,
                title = "Select Game Folder",
                subtitle = setup.gameFolderSummary.ifBlank { "Pick folder containing base NSP / XCI / NUP or dump" },
                completed = setup.gameFolderPath.isNotBlank(),
                enabled = !busy,
                onClick = actions::onSelectGameFolder,
            )
        }

        item(key = "step_update_folder", contentType = "setup_row") {
            SetupItemRow(
                icon = Icons.Filled.SystemUpdate,
                title = "Select Update Folder",
                subtitle = setup.updateFolderSummary.ifBlank { "Optional — pick folder containing game update" },
                completed = setup.updateFolderPath.isNotBlank(),
                enabled = !busy,
                onClick = actions::onSelectUpdateFolder,
            )
        }

        item(key = "step_dlc_folder", contentType = "setup_row") {
            SetupItemRow(
                icon = Icons.Filled.Extension,
                title = "Select DLC Folder",
                subtitle = setup.dlcFolderSummary.ifBlank { "Optional — pick folder containing DLC files" },
                completed = setup.dlcFolderPath.isNotBlank(),
                enabled = !busy,
                onClick = actions::onSelectDlcFolder,
            )
        }

        if (showPrimaryButtons) {
            item(key = "ext_slots", contentType = "extensions") {
                DeveloperExtensionSlots(state = state)
            }
        }
    }
}

@Composable
private fun SetupItemRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    completed: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val tokens = LocalPeanutsTheme.current
    var focused by remember { mutableStateOf(false) }

    val borderColor = when {
        focused -> tokens.colors.accent
        completed -> tokens.colors.statusReady.copy(alpha = 0.45f)
        else -> tokens.colors.borderSubtle
    }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = if (focused) tokens.colors.surfaceElevated else tokens.colors.surface,
        border = BorderStroke(if (focused) 2.dp else 1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(enabled = enabled, onClick = onClick),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(
                        if (completed) tokens.colors.statusReady.copy(alpha = 0.14f)
                        else tokens.colors.surfaceElevated,
                    ),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (completed) tokens.colors.statusReady else tokens.colors.accent,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = tokens.colors.textPrimary,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (completed) tokens.colors.statusReady else tokens.colors.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(10.dp))
            Icon(
                imageVector = if (completed) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                contentDescription = null,
                tint = if (completed) tokens.colors.statusReady else tokens.colors.textSecondary,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun DeveloperExtensionSlots(state: LauncherUiState) {
    val tokens = LocalPeanutsTheme.current
    val tid = state.installedGame?.titleId ?: state.config.targetTitleId
    val slots = remember(tid) { UiExtensionRegistry.gameSectionsFor(tid) }
    if (slots.isEmpty()) return

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        slots.forEach { slot ->
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = tokens.colors.surface,
                border = BorderStroke(1.dp, tokens.colors.borderSubtle),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(slot.title, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    slot.content(tid)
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
                        subtitle = "Default vibration state for the game",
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
                                Icon(Icons.Filled.Folder, contentDescription = null)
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

            item(key = "sec_about", contentType = "settings_card") {
                SettingsSectionCard(title = "Displays & Build") {
                    Text(
                        "Posture: ${posture.widthTier.name} / ${posture.posture.name}" +
                            (if (posture.hasSecondaryDeviceDisplay) " · Secondary Display Ready" else "") +
                            (if (posture.isTvConnected) " · TV Connected" else ""),
                        style = tokens.telemetrySmallStyle,
                        color = tokens.colors.textSecondary,
                    )
                    if (cfg.brand.showBuildTag) {
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 8.dp),
                            color = tokens.colors.borderSubtle,
                        )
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

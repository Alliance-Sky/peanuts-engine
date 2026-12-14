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
import androidx.compose.material.icons.filled.ErrorOutline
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
import kotlinx.coroutines.flow.SharedFlow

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
    hostEvents: SharedFlow<HostUiEvent>,
    viewModel: LauncherViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val posture = rememberAdaptivePostureState(activity)

    LaunchedEffect(hostEvents) {
        hostEvents.collect { ev ->
            when (ev.type) {
                "refresh" -> viewModel.refresh()
                "verifying" -> viewModel.setVerifying(ev.flag1, ev.str1)
                "row_error" -> viewModel.setRowError(ev.str1, ev.str2)
                "game_folder" -> viewModel.updateGameFolder(ev.str1, ev.str2, ev.flag1, ev.flag2)
                "update_folder" -> viewModel.updateUpdateFolder(ev.str1, ev.str2)
                "dlc_folder" -> viewModel.updateDlcFolder(ev.str1, ev.str2, ev.int1)
                "build_progress" -> viewModel.updateBuildProgress(
                    isBuilding = ev.flag1,
                    indeterminate = ev.flag2,
                    percent = ev.int1,
                    statusText = ev.str1,
                    isError = ev.str2 == "error",
                )
            }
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
    val profile = state.activeProfile
    val build = state.buildProgress
    val verifying = state.setup.isVerifying

    val statusColor = when {
        build.isBuilding || verifying -> tokens.colors.statusWorking
        build.isError -> tokens.colors.statusError
        state.isReadyToPlay -> tokens.colors.statusReady
        else -> tokens.colors.statusWarning
    }
    val statusText = when {
        verifying -> "VERIFYING"
        build.isBuilding -> "BUILDING"
        build.isError -> "ACTION NEEDED"
        state.isReadyToPlay -> "READY TO PLAY"
        else -> "SETUP REQUIRED"
    }

    val heroTitle = game?.name?.ifBlank { null }
        ?: profile?.name?.ifBlank { null }
        ?: cfg.brand.appName
    val heroTid = game?.titleId?.ifBlank { null }
        ?: profile?.titleId?.ifBlank { null }
        ?: cfg.targetTitleId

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
                    text = heroTitle,
                    style = MaterialTheme.typography.headlineMedium,
                    color = tokens.colors.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val metaLine = buildString {
                    if (heroTid.isNotBlank()) append(heroTid)
                    if (profile != null && profile.supportedVersionsLabel.isNotBlank()) {
                        if (isNotEmpty()) append("  •  ")
                        append("v${profile.supportedVersionsLabel}")
                    }
                }
                if (metaLine.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(metaLine, style = tokens.telemetryStyle, color = tokens.colors.textSecondary)
                }
            }

            if (build.isBuilding || verifying || build.statusText.isNotBlank()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (build.isBuilding || verifying) {
                        if (build.indeterminate || verifying) {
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
                        enabled = !build.isBuilding && !verifying,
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
                        Text(
                            when {
                                verifying -> "Verifying..."
                                build.isBuilding -> "Building..."
                                else -> "Setup and Build"
                            },
                        )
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
    val profile = state.activeProfile
    val busy = state.buildProgress.isBuilding || setup.isVerifying

    val updateDefaultSubtitle = when {
        setup.gameIsNupOrDump -> "Not needed for .nup or dump folder"
        setup.gameIncludesSupportedUpdate -> "Included in selected Base Game file"
        state.updateRequired && profile != null && profile.supportedVersionsLabel.isNotBlank() ->
            "Required: Update v${profile.supportedVersionsLabel} (.nsp/.xci)"
        else -> "Optional (matching game Update .nsp/.xci)"
    }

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
                errorMessage = "",
                completed = setup.hasAllFilesAccess,
                actionLabel = if (setup.hasAllFilesAccess) "Granted" else "Allow",
                enabled = !busy,
                onClick = actions::onAllowFilesAccess,
            )
        }

        item(key = "step_prod_keys", contentType = "setup_row") {
            SetupItemRow(
                icon = Icons.Filled.Key,
                title = "Select Prod Keys",
                subtitle = if (setup.hasProdKeys) "Verified prod.keys installed" else "Required for NSP / XCI / Firmware",
                errorMessage = setup.keysError,
                completed = setup.hasProdKeys,
                actionLabel = if (setup.hasProdKeys) "Change" else "Select",
                enabled = !busy,
                onClick = actions::onSelectProdKeys,
            )
        }

        item(key = "step_firmware", contentType = "setup_row") {
            SetupItemRow(
                icon = Icons.Filled.Memory,
                title = "Select Firmware",
                subtitle = if (setup.hasFirmware) {
                    "Switch shared fonts installed"
                } else if (profile?.requiresFirmwareFonts == true) {
                    "Required (.zip archive containing .nca files)"
                } else {
                    "Optional (.zip archive containing .nca files)"
                },
                errorMessage = setup.firmwareError,
                completed = setup.hasFirmware,
                actionLabel = if (setup.hasFirmware) "Change" else "Select",
                enabled = !busy,
                onClick = actions::onSelectFirmware,
            )
        }

        item(key = "step_game_folder", contentType = "setup_row") {
            SetupItemRow(
                icon = Icons.Filled.Folder,
                title = "Select Game Folder",
                subtitle = setup.gameFolderSummary.ifBlank {
                    if (profile != null) {
                        "Required: ${profile.name} (.nsp/.xci/.nsz/.xcz/.nup)"
                    } else {
                        "Required (Base Game .nsp/.xci/.nsz/.xcz/.nup or dump)"
                    }
                },
                errorMessage = setup.gameError,
                completed = setup.gameFolderPath.isNotBlank() && setup.gameError.isBlank(),
                actionLabel = if (setup.gameFolderPath.isNotBlank()) "Change" else "Select",
                enabled = !busy,
                onClick = actions::onSelectGameFolder,
            )
        }

        item(key = "step_update_folder", contentType = "setup_row") {
            SetupItemRow(
                icon = Icons.Filled.SystemUpdate,
                title = "Select Update Folder",
                subtitle = setup.updateFolderSummary.ifBlank { updateDefaultSubtitle },
                errorMessage = setup.updateError,
                completed = (setup.updateFolderPath.isNotBlank() && setup.updateError.isBlank()) ||
                    setup.gameIncludesSupportedUpdate,
                actionLabel = if (setup.updateFolderPath.isNotBlank()) "Change" else "Select",
                enabled = !busy && !setup.gameIsNupOrDump,
                onClick = actions::onSelectUpdateFolder,
            )
        }

        item(key = "step_dlc_folder", contentType = "setup_row") {
            SetupItemRow(
                icon = Icons.Filled.Extension,
                title = "Select DLC Folder",
                subtitle = setup.dlcFolderSummary.ifBlank {
                    if (setup.gameIsNupOrDump) "Not needed for .nup or dump folder"
                    else "Optional (matching game DLC .nsp/.xci)"
                },
                errorMessage = setup.dlcError,
                completed = setup.dlcFolderPath.isNotBlank() && setup.dlcCount > 0 && setup.dlcError.isBlank(),
                actionLabel = if (setup.dlcFolderPath.isNotBlank()) "Change" else "Select",
                enabled = !busy && !setup.gameIsNupOrDump,
                onClick = actions::onSelectDlcFolder,
            )
        }

        if (showPrimaryButtons) {
            item(key = "dev_slots", contentType = "slots") {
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
    errorMessage: String,
    completed: Boolean,
    actionLabel: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val tokens = LocalPeanutsTheme.current
    var focused by remember { mutableStateOf(false) }
    val hasError = errorMessage.isNotBlank()

    val borderColor = when {
        focused -> tokens.colors.accent
        hasError -> tokens.colors.statusError
        completed -> tokens.colors.statusReady.copy(alpha = 0.45f)
        else -> tokens.colors.borderSubtle
    }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = tokens.colors.surface,
        border = BorderStroke(if (focused || hasError) 1.5.dp else 1.dp, borderColor),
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
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(
                        when {
                            hasError -> tokens.colors.statusError.copy(alpha = 0.14f)
                            completed -> tokens.colors.statusReady.copy(alpha = 0.14f)
                            else -> tokens.colors.surfaceElevated
                        },
                    ),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = when {
                        hasError -> tokens.colors.statusError
                        completed -> tokens.colors.statusReady
                        else -> tokens.colors.textSecondary
                    },
                    modifier = Modifier.size(20.dp),
                )
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = tokens.colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        imageVector = when {
                            hasError -> Icons.Filled.ErrorOutline
                            completed -> Icons.Filled.CheckCircle
                            else -> Icons.Filled.RadioButtonUnchecked
                        },
                        contentDescription = null,
                        tint = when {
                            hasError -> tokens.colors.statusError
                            completed -> tokens.colors.statusReady
                            else -> tokens.colors.textSecondary
                        },
                        modifier = Modifier.size(16.dp),
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (hasError) errorMessage else subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (hasError) tokens.colors.statusError else tokens.colors.textSecondary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(Modifier.width(10.dp))

            OutlinedButton(
                onClick = onClick,
                enabled = enabled,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                border = BorderStroke(
                    1.dp,
                    if (hasError) tokens.colors.statusError else tokens.colors.borderSubtle,
                ),
            ) {
                Text(actionLabel, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun DeveloperExtensionSlots(state: LauncherUiState) {
    val tid = state.installedGame?.titleId ?: state.activeProfile?.titleId ?: return
    val slots = UiExtensionRegistry.gameSectionsFor(tid)
    if (slots.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        for (slot in slots) {
            slot.content(tid)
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
            title = { Text("Settings", style = MaterialTheme.typography.titleLarge) },
        )

        if (settings == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = tokens.colors.accent)
            }
            return
        }

        val activeDriverLabel = settings.installedDrivers
            .firstOrNull { it.folderName == settings.selectedDriverFolder }
            ?.label ?: "System Default"

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = contentPadding.calculateBottomPadding() + 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SettingsSectionCard(title = "Display & Performance") {
                        SettingsToggleRow(
                            title = "On-Screen FPS Overlay",
                            subtitle = "Show live FPS, frame time, and GPU telemetry",
                            checked = settings.overlayEnabled,
                            onCheckedChange = viewModel::setOverlayEnabled,
                        )
                        HorizontalDivider(color = tokens.colors.borderSubtle)
                        SettingsToggleRow(
                            title = "Pin CPU Threads",
                            subtitle = "Keep main emulation threads on performance cores",
                            checked = settings.pinThreadsDefault,
                            onCheckedChange = viewModel::setPinThreadsDefault,
                        )
                        HorizontalDivider(color = tokens.colors.borderSubtle)
                        SettingsToggleRow(
                            title = "Controller Rumble",
                            subtitle = "Enable HD rumble forwarding to connected pads",
                            checked = settings.rumbleDefault,
                            onCheckedChange = viewModel::setRumbleDefault,
                        )
                        HorizontalDivider(color = tokens.colors.borderSubtle)
                        SettingsToggleRow(
                            title = "Auto Rotation",
                            subtitle = "Rotate gameplay automatically with device orientation",
                            checked = settings.rotationAuto,
                            onCheckedChange = viewModel::setRotationAuto,
                        )
                    }

                    SettingsSectionCard(title = "GPU Driver") {
                        Text(
                            text = "Active: $activeDriverLabel",
                            style = tokens.telemetryStyle,
                            color = tokens.colors.textSecondary,
                        )
                        Spacer(Modifier.height(8.dp))
                        DriverOptionRow(
                            label = "System Default",
                            selected = settings.selectedDriverFolder == null,
                            onClick = { viewModel.selectDriver(null) },
                        )
                        for (driver in settings.installedDrivers) {
                            DriverOptionRow(
                                label = driver.label,
                                selected = driver.folderName == settings.selectedDriverFolder,
                                onClick = { viewModel.selectDriver(driver.folderName) },
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = actions::onInstallDriverZip,
                            border = BorderStroke(1.dp, tokens.colors.borderSubtle),
                        ) {
                            Icon(Icons.Filled.FolderOpen, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Install Turnip / Vulkan Driver (.zip)")
                        }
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
        shape = MaterialTheme.shapes.medium,
        color = tokens.colors.surface,
        border = BorderStroke(1.dp, tokens.colors.borderSubtle),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = tokens.colors.accent)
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
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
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

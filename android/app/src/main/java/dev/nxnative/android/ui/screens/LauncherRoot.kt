package dev.nxnative.android.ui.screens

import androidx.compose.ui.focus.onFocusChanged
import android.app.Activity
import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.TextButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.foundation.border
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.produceState
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.nxnative.android.EngineBridge
import dev.nxnative.android.SettingsBridge
import dev.nxnative.android.ui.adaptive.AdaptivePostureState
import dev.nxnative.android.ui.adaptive.rememberAdaptivePostureState
import dev.nxnative.android.ui.config.LocalUiConfig
import dev.nxnative.android.ui.state.LauncherDestination
import dev.nxnative.android.ui.state.LauncherUiState
import dev.nxnative.android.ui.state.LauncherViewModel
import dev.nxnative.android.ui.theme.LocalPeanutsTheme
import dev.nxnative.android.ui.theme.PeanutsTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.absoluteValue

interface LauncherActions {
    fun onAllowFilesAccess()
    fun onSelectProdKeys()
    fun onSelectFirmware()
    fun onSelectGameFolder()
    fun onSelectUpdateFolder()
    fun onSelectDlcFolder()
    fun onClearUpdateFolder()
    fun onClearDlcFolder()
    fun onClearImportedPack()
    fun onSetupAndBuild()
    fun onPauseBuild()
    fun onResumeBuild()
    fun onStopBuild()
    fun onPlayGame(titleId: String, name: String, gameDir: String, packDir: String)
    fun onInstallDriverZip()
    fun onImportSaveZip()
    fun onExportSaveZip(backupPath: String, suggestedName: String)
    fun onImportAmiiboFile()
    fun onImportCheatsFile()
    fun onImportModZip()
    fun onImportPackZip()
    fun onImportPackFolder()
    fun onImportProfile()
    fun onResetProfile()
    fun onSwitchProfile(titleId: String)
    fun onDeleteProfile(titleId: String)
    fun onPickLsfgDll()
}

private enum class SingleGameStage {
    SETUP,
    BUILDING,
    READY,
}

private val BUILD_STEP_LABELS = listOf(
    "Importing the game",
    "Converting the game's code",
    "Finding the shaders",
    "Making shaders for this phone",
    "Finishing up",
)

@Composable
fun LauncherRoot(
    viewModel: LauncherViewModel,
    actions: LauncherActions,
    externalRefreshTick: Int = 0,
) {
    val state by viewModel.uiState.collectAsState()
    val activity = LocalContext.current as Activity
    val posture = rememberAdaptivePostureState(activity)
    var settingsRoute by rememberSaveable { mutableStateOf(SettingsRoute.HUB) }
    var graphicsRefreshTick by remember { mutableIntStateOf(0) }
    androidx.compose.runtime.LaunchedEffect(state.destination) {
        if (state.destination != LauncherDestination.SETTINGS) settingsRoute = SettingsRoute.HUB
    }
    androidx.compose.runtime.LaunchedEffect(state.settings, externalRefreshTick) {
        graphicsRefreshTick++
    }

    val canNavigateBack = when {
        state.destination == LauncherDestination.SETTINGS -> true
        state.destination == LauncherDestination.SETUP &&
            (state.buildProgress.isBuilding || state.buildProgress.isPaused) -> true
        state.destination == LauncherDestination.SETUP &&
            state.forceSetupScreen &&
            state.isReadyToPlay &&
            !state.setup.isVerifying -> true
        else -> false
    }

    val navEventState = rememberNavigationEventState(currentInfo = NavigationEventInfo.None)
    NavigationBackHandler(
        state = navEventState,
        isBackEnabled = canNavigateBack,
        onBackCompleted = {
            when {
                state.destination == LauncherDestination.SETTINGS -> {
                    val parent = settingsRoute.parent()
                    if (parent != null) {
                        settingsRoute = parent
                    } else if (state.isReadyToPlay && !state.forceSetupScreen) {
                        viewModel.returnToReadyScreen()
                    } else {
                        viewModel.selectDestination(LauncherDestination.SETUP)
                    }
                }
                state.buildProgress.isBuilding || state.buildProgress.isPaused -> {
                    activity.moveTaskToBack(true)
                }
                state.forceSetupScreen && state.isReadyToPlay -> {
                    viewModel.returnToReadyScreen()
                }
            }
        },
    )

    CompositionLocalProvider(LocalUiConfig provides state.config) {
        PeanutsTheme(config = state.config) {
            val tokens = LocalPeanutsTheme.current

            Scaffold(
                containerColor = tokens.colors.canvas,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
            ) { innerPadding ->
                AnimatedContent(
                    targetState = state.destination,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "destination_switch",
                ) { dest ->
                    when (dest) {
                        LauncherDestination.SETUP -> SingleGameFlowWorkspace(
                            state = state,
                            posture = posture,
                            contentPadding = innerPadding,
                            onRefresh = viewModel::refresh,
                            onOpenSettings = { viewModel.selectDestination(LauncherDestination.SETTINGS) },
                            onOpenSetup = viewModel::openSetupFromSettings,
                            onReturnToReady = viewModel::returnToReadyScreen,
                            onSelectReadyGame = viewModel::selectReadyGame,
                            actions = actions,
                        )
                    LauncherDestination.SETTINGS -> {
                        val activeTitleId = if (state.forceSetupScreen) {
                            state.activeProfile?.titleId
                                ?: state.installedGame?.titleId
                                ?: state.displayReadyGame?.titleId
                                ?: state.config.targetTitleId
                                ?: ""
                        } else {
                            state.displayReadyGame?.titleId
                                ?: state.installedGame?.titleId
                                ?: state.activeProfile?.titleId
                                ?: state.config.targetTitleId
                                ?: ""
                        }
                        val activeGameName = state.readyGames
                            .firstOrNull { it.titleId.equals(activeTitleId, ignoreCase = true) }?.name
                            ?.takeIf { it.isNotBlank() }
                            ?: state.installedGame?.takeIf { it.titleId.equals(activeTitleId, ignoreCase = true) }?.name
                                ?.takeIf { it.isNotBlank() }
                            ?: state.activeProfile?.takeIf { it.titleId.equals(activeTitleId, ignoreCase = true) }?.name
                                ?.takeIf { it.isNotBlank() }
                            ?: activeTitleId
                        val exitSettings = {
                            settingsRoute = SettingsRoute.HUB
                            if (state.isReadyToPlay && !state.forceSetupScreen) {
                                viewModel.returnToReadyScreen()
                            } else {
                                viewModel.selectDestination(LauncherDestination.SETUP)
                            }
                        }
                        when (settingsRoute) {
                            SettingsRoute.HUB -> SettingsHubScreen(
                                contentPadding = innerPadding,
                                onBack = exitSettings,
                                onSelectCategory = { settingsRoute = it },
                                activeGameName = activeGameName,
                                activeTitleId = activeTitleId,
                                readyGames = state.readyGames,
                                onSelectReadyGame = viewModel::selectSettingsGame,
                            )
                            SettingsRoute.PROFILES -> ProfilesSettingsScreen(
                                refreshTick = externalRefreshTick,
                                contentPadding = innerPadding,
                                onBack = { settingsRoute = SettingsRoute.HUB },
                                onImportProfile = actions::onImportProfile,
                                onSelectBuiltInDefault = actions::onResetProfile,
                                onSwitchProfile = actions::onSwitchProfile,
                                onDeleteProfile = actions::onDeleteProfile,
                            )
                            SettingsRoute.GRAPHICS -> GraphicsSettingsScreen(
                                titleId = activeTitleId,
                                refreshTick = graphicsRefreshTick,
                                contentPadding = innerPadding,
                                onBack = { settingsRoute = SettingsRoute.HUB },
                                onOpenGpuDriver = { settingsRoute = SettingsRoute.GRAPHICS_DRIVER },
                                onOpenOverlay = { settingsRoute = SettingsRoute.GRAPHICS_OVERLAY },
                                onPickLsfgDll = actions::onPickLsfgDll,
                            )
                            SettingsRoute.GRAPHICS_DRIVER -> GpuDriverSettingsScreen(
                                titleId = activeTitleId,
                                refreshTick = graphicsRefreshTick,
                                contentPadding = innerPadding,
                                onBack = { settingsRoute = SettingsRoute.GRAPHICS },
                                onInstallLocalZip = actions::onInstallDriverZip,
                                onDriversChanged = {
                                    graphicsRefreshTick++
                                    viewModel.refresh()
                                },
                            )
                            SettingsRoute.GRAPHICS_OVERLAY -> OverlaySettingsScreen(
                                titleId = activeTitleId,
                                refreshTick = graphicsRefreshTick,
                                contentPadding = innerPadding,
                                onBack = { settingsRoute = SettingsRoute.GRAPHICS },
                            )
                            SettingsRoute.CONTROLS -> ControlsSettingsScreen(
                                titleId = activeTitleId,
                                refreshTick = graphicsRefreshTick,
                                contentPadding = innerPadding,
                                onBack = { settingsRoute = SettingsRoute.HUB },
                                onOpenTouchControls = { settingsRoute = SettingsRoute.CONTROLS_TOUCH },
                                onOpenPhysicalControllers = { settingsRoute = SettingsRoute.CONTROLS_PAD },
                            )
                            SettingsRoute.CONTROLS_TOUCH -> TouchControlsSettingsScreen(
                                titleId = activeTitleId,
                                refreshTick = graphicsRefreshTick,
                                contentPadding = innerPadding,
                                onBack = { settingsRoute = SettingsRoute.CONTROLS },
                            )
                            SettingsRoute.CONTROLS_PAD -> PhysicalControllersSettingsScreen(
                                titleId = activeTitleId,
                                refreshTick = graphicsRefreshTick,
                                contentPadding = innerPadding,
                                onBack = { settingsRoute = SettingsRoute.CONTROLS },
                            )
                            SettingsRoute.SYSTEM_AUDIO -> SystemSettingsScreen(
                                titleId = activeTitleId,
                                refreshTick = graphicsRefreshTick,
                                contentPadding = innerPadding,
                                onBack = { settingsRoute = SettingsRoute.HUB },
                            )
                            SettingsRoute.MODS -> ModsSettingsScreen(
                                titleId = activeTitleId,
                                refreshTick = graphicsRefreshTick,
                                contentPadding = innerPadding,
                                onBack = { settingsRoute = SettingsRoute.HUB },
                                onImportModZip = actions::onImportModZip,
                            )
                            SettingsRoute.CHEATS -> CheatsSettingsScreen(
                                titleId = activeTitleId,
                                refreshTick = graphicsRefreshTick,
                                contentPadding = innerPadding,
                                onBack = { settingsRoute = SettingsRoute.HUB },
                                onImportCheatsFile = actions::onImportCheatsFile,
                            )
                            SettingsRoute.AMIIBO -> AmiiboSettingsScreen(
                                titleId = activeTitleId,
                                refreshTick = graphicsRefreshTick,
                                contentPadding = innerPadding,
                                onBack = { settingsRoute = SettingsRoute.HUB },
                                onImportAmiiboFile = actions::onImportAmiiboFile,
                            )
                            SettingsRoute.USERS_SAVES -> UsersSavesSettingsScreen(
                                titleId = activeTitleId,
                                refreshTick = graphicsRefreshTick,
                                contentPadding = innerPadding,
                                onBack = { settingsRoute = SettingsRoute.HUB },
                                onImportSaveZip = actions::onImportSaveZip,
                                onExportSaveZip = actions::onExportSaveZip,
                            )
                            SettingsRoute.SETUP_FILES -> GameSetupFilesSettingsScreen(
                                titleId = activeTitleId,
                                refreshTick = graphicsRefreshTick,
                                contentPadding = innerPadding,
                                onBack = { settingsRoute = SettingsRoute.HUB },
                                onOpenSetup = { viewModel.openSetupFromSettings() },
                            )
                        }
                    }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SingleGameFlowWorkspace(
    state: LauncherUiState,
    posture: AdaptivePostureState,
    contentPadding: PaddingValues,
    onRefresh: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSetup: () -> Unit,
    onReturnToReady: () -> Unit,
    onSelectReadyGame: (String) -> Unit,
    actions: LauncherActions,
) {
    val tokens = LocalPeanutsTheme.current
    val cfg = LocalUiConfig.current

    val stage = when {
        state.buildProgress.isBuilding || state.buildProgress.isPaused -> SingleGameStage.BUILDING
        state.isReadyToPlay && !state.forceSetupScreen -> SingleGameStage.READY
        else -> SingleGameStage.SETUP
    }

    val topBarInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
    ) {
        TopAppBar(
            windowInsets = topBarInsets,
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = tokens.colors.canvas,
                titleContentColor = tokens.colors.textPrimary,
            ),
            navigationIcon = {
                if (stage == SingleGameStage.SETUP && state.forceSetupScreen && state.isReadyToPlay) {
                    IconButton(onClick = onReturnToReady, enabled = !state.setup.isVerifying) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Ready Games")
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
                if (stage == SingleGameStage.SETUP) {
                    IconButton(onClick = onOpenSettings, enabled = !state.isLoading && !state.setup.isVerifying) {
                        Icon(Icons.Filled.Settings, contentDescription = "Settings")
                    }
                } else if (stage == SingleGameStage.READY) {
                    IconButton(onClick = onOpenSetup) {
                        Icon(Icons.Filled.FolderOpen, contentDescription = "Add Game or Open Setup")
                    }
                }
            },
        )

        if (state.isLoading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = tokens.colors.accent)
            }
            return
        }

        val bottomInset = WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)

        AnimatedContent(
            targetState = stage,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "single_game_stage",
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(bottomInset),
        ) { activeStage ->
            when (activeStage) {
                SingleGameStage.SETUP -> SingleGameSetupStage(
                    state = state,
                    actions = actions,
                )
                SingleGameStage.BUILDING -> SingleGameBuildingStage(
                    state = state,
                    actions = actions,
                )
                SingleGameStage.READY -> SingleGameReadyStage(
                    state = state,
                    posture = posture,
                    onOpenSettings = onOpenSettings,
                    onSelectReadyGame = onSelectReadyGame,
                    actions = actions,
                )
            }
        }
    }
}

@Composable
private fun SingleGameSetupStage(
    state: LauncherUiState,
    actions: LauncherActions,
) {
    val tokens = LocalPeanutsTheme.current
    val context = LocalContext.current
    var directNsp by remember(state.settings) { mutableStateOf(SettingsBridge.directNsp(context)) }
    val setup = state.setup
    val build = state.buildProgress
    val profile = state.activeProfile
    val rowsEnabled = !setup.isVerifying && !build.isBuilding && !build.isPaused

    val updateSubtitle = when {
        setup.updateError.isNotBlank() -> setup.updateError
        setup.updateFolderLabel.isNotBlank() -> setup.updateFolderLabel
        setup.gameIsNupOrDump -> "Not needed (included in NUP / unpacked dump)"
        setup.gameIncludesSupportedUpdate -> "Bundled update already detected in game file"
        state.updateRequired && profile != null && profile.supportedVersionsLabel.isNotBlank() ->
            "Required: ${formatVersionLabel(profile.supportedVersionsLabel)}"
        state.updateRequired -> "Required for this game profile"
        else -> "Optional game update folder (NSP / XCI)"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .widthIn(max = 680.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (profile != null && profile.name.isNotBlank()) {
                val targetDetail = buildString {
                    append(if (profile.isOverride) "Target (Imported): " else "Target: ")
                    append(profile.name)
                    if (profile.isOverride) {
                        append(" [")
                        append(profile.titleId)
                        append("]")
                    }
                    if (state.updateRequired && profile.supportedVersionsLabel.isNotBlank()) {
                        append("  •  Update ")
                        append(formatVersionLabel(profile.supportedVersionsLabel))
                    }
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = tokens.colors.surfaceElevated,
                    border = BorderStroke(1.dp, tokens.colors.accent.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = targetDetail,
                        style = tokens.telemetrySmallStyle,
                        color = tokens.colors.accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(
                    onClick = actions::onImportProfile,
                    enabled = !setup.isVerifying && !state.buildProgress.isBuilding && !state.buildProgress.isPaused,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Filled.FolderOpen,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Import Profile (.zip / game.tsv)",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (profile?.isSetupTargetOverride == true) {
                    FilledTonalButton(
                        onClick = actions::onResetProfile,
                        enabled = !setup.isVerifying && !state.buildProgress.isBuilding && !state.buildProgress.isPaused,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Default")
                    }
                }
            }

            SetupItemRow(
                icon = Icons.Filled.Security,
                title = "Allow Files Access",
                subtitle = if (setup.hasAllFilesAccess) {
                    "Storage permission granted"
                } else {
                    "Required to read keys, firmware, and game folders"
                },
                completed = setup.hasAllFilesAccess,
                required = true,
                enabled = rowsEnabled,
                onClick = { if (!setup.hasAllFilesAccess) actions.onAllowFilesAccess() },
            )

            SetupToggleRow(
                icon = Icons.Filled.FolderOpen,
                title = "Load Direct NSP/XCI",
                subtitle = if (directNsp) {
                    "Reads NSP/XCI directly without creating a .nup copy (requires prod.keys)"
                } else {
                    "Skip creating a .nup copy and load NSP/XCI directly"
                },
                checked = directNsp,
                enabled = rowsEnabled,
                onCheckedChange = {
                    directNsp = it
                    SettingsBridge.setDirectNsp(context, it)
                },
            )

            SetupItemRow(
                icon = Icons.Filled.Key,
                title = "Select Prod Keys",
                subtitle = setup.keysError.ifBlank {
                    when {
                        setup.hasProdKeys && setup.prodKeysLabel.isNotBlank() -> setup.prodKeysLabel
                        setup.hasProdKeys -> "prod.keys verified"
                        else -> "Select Switch prod.keys text file"
                    }
                },
                completed = setup.hasProdKeys && setup.keysError.isBlank(),
                isError = setup.keysError.isNotBlank(),
                required = !setup.gameIsNupOrDump,
                enabled = rowsEnabled,
                onClick = actions::onSelectProdKeys,
            )

            SetupItemRow(
                icon = Icons.Filled.SystemUpdate,
                title = "Select Firmware",
                subtitle = setup.firmwareError.ifBlank {
                    when {
                        setup.hasFirmware && setup.firmwareLabel.isNotBlank() -> setup.firmwareLabel
                        setup.hasFirmware -> "Firmware shared fonts verified"
                        else -> "Select Switch firmware .zip archive"
                    }
                },
                completed = setup.hasFirmware && setup.firmwareError.isBlank(),
                isError = setup.firmwareError.isNotBlank(),
                required = profile?.requiresFirmwareFonts == true,
                enabled = rowsEnabled,
                onClick = actions::onSelectFirmware,
            )

            SetupItemRow(
                icon = Icons.Filled.FolderOpen,
                title = "Select Game Folder",
                subtitle = setup.gameError.ifBlank {
                    setup.gameFolderLabel.ifBlank {
                        if (profile != null && profile.titleId.isNotBlank()) {
                            "Folder containing ${profile.name} (${profile.titleId})"
                        } else {
                            "Folder containing NSP, XCI, NUP, or unpacked dump"
                        }
                    }
                },
                completed = setup.gameFolderPath.isNotBlank() && setup.gameError.isBlank(),
                isError = setup.gameError.isNotBlank(),
                required = true,
                enabled = rowsEnabled,
                onClick = actions::onSelectGameFolder,
            )

            SetupItemRow(
                icon = Icons.Filled.FolderOpen,
                title = "Select Update Folder",
                subtitle = updateSubtitle,
                completed = (setup.updateFolderPath.isNotBlank() && setup.updateError.isBlank()) ||
                    setup.gameIncludesSupportedUpdate ||
                    setup.gameIsNupOrDump,
                isError = setup.updateError.isNotBlank(),
                required = state.updateRequired,
                enabled = rowsEnabled,
                onClear = if (setup.updateFolderPath.isNotBlank() || setup.updateError.isNotBlank()) actions::onClearUpdateFolder else null,
                onClick = actions::onSelectUpdateFolder,
            )

            SetupItemRow(
                icon = Icons.Filled.FolderOpen,
                title = "Select DLC Folder",
                subtitle = setup.dlcError.ifBlank {
                    when {
                        setup.dlcFolderLabel.isNotBlank() -> setup.dlcFolderLabel
                        setup.dlcCount > 0 -> "${setup.dlcCount} DLC file(s) verified"
                        else -> "Optional folder containing DLC NSPs"
                    }
                },
                completed = setup.dlcFolderPath.isNotBlank() && setup.dlcError.isBlank(),
                isError = setup.dlcError.isNotBlank(),
                required = false,
                enabled = rowsEnabled,
                onClear = if (setup.dlcFolderPath.isNotBlank() || setup.dlcError.isNotBlank()) actions::onClearDlcFolder else null,
                onClick = actions::onSelectDlcFolder,
            )

            var showPackImportDialog by rememberSaveable { mutableStateOf(false) }

            SetupItemRow(
                icon = Icons.Filled.FolderOpen,
                title = "Import Pack (Optional)",
                subtitle = setup.packError.ifBlank {
                    when {
                        setup.packLabel.isNotBlank() -> setup.packLabel
                        else -> "Import a pre-built pack (.zip or folder) to skip building shaders"
                    }
                },
                completed = setup.packPath.isNotBlank() && setup.packError.isBlank(),
                isError = setup.packError.isNotBlank(),
                required = false,
                enabled = rowsEnabled,
                onClear = if (setup.packPath.isNotBlank() || setup.packError.isNotBlank()) actions::onClearImportedPack else null,
                onClick = { showPackImportDialog = true },
            )

            if (showPackImportDialog) {
                androidx.compose.material3.AlertDialog(
                    onDismissRequest = { showPackImportDialog = false },
                    title = { Text("Import Pre-Built Pack") },
                    text = {
                        Text(
                            "Import an exported pack (.zip) or extracted pack folder for this game to skip shader compilation. You still need your Game Folder for game data.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    },
                    confirmButton = {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            androidx.compose.material3.TextButton(
                                onClick = {
                                    showPackImportDialog = false
                                    actions.onImportPackFolder()
                                },
                            ) {
                                Text("Select Folder")
                            }
                            androidx.compose.material3.TextButton(
                                onClick = {
                                    showPackImportDialog = false
                                    actions.onImportPackZip()
                                },
                            ) {
                                Text("Select .zip")
                            }
                        }
                    },
                    dismissButton = {
                        androidx.compose.material3.TextButton(
                            onClick = { showPackImportDialog = false },
                        ) {
                            Text("Cancel")
                        }
                    },
                )
            }

            if (build.isError && build.statusText.isNotBlank()) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = tokens.colors.statusError.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, tokens.colors.statusError.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = build.statusText,
                        style = tokens.telemetrySmallStyle,
                        color = tokens.colors.statusError,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Button(
                onClick = actions::onSetupAndBuild,
                enabled = state.canStartBuild,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = tokens.colors.accent,
                    contentColor = tokens.colors.onAccent,
                    disabledContainerColor = tokens.colors.surfaceElevated,
                    disabledContentColor = tokens.colors.textSecondary.copy(alpha = 0.65f),
                ),
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .height(54.dp),
            ) {
                if (setup.isVerifying) {
                    CircularProgressIndicator(
                        color = tokens.colors.accent,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(setup.verifyingLabel.ifBlank { "Verifying..." }, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                } else {
                    Icon(Icons.Filled.Build, contentDescription = null)
                    Spacer(Modifier.width(10.dp))
                    Text("Setup and Build", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun SingleGameBuildingStage(
    state: LauncherUiState,
    actions: LauncherActions,
) {
    val tokens = LocalPeanutsTheme.current
    val cfg = LocalUiConfig.current
    val build = state.buildProgress
    val profile = state.activeProfile
    val game = state.installedGame

    val title = game?.name?.ifBlank { null }
        ?: profile?.name?.ifBlank { null }
        ?: cfg.brand.appName
    val titleId = game?.titleId?.ifBlank { null }
        ?: profile?.titleId?.ifBlank { null }
        ?: cfg.targetTitleId

    val iconBitmap by rememberGameIconBitmap(game?.iconPath ?: "", titleId, state.setup.gameFolderPath)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 20.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                GameThumbnail(
                    bitmap = iconBitmap,
                    title = title,
                    size = 64.dp,
                    cornerRadius = 16.dp,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = tokens.colors.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = if (build.isPaused) "Paused" else "Building",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (build.isPaused) tokens.colors.statusWarning else tokens.colors.textSecondary,
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (build.indeterminate) {
                    LinearProgressIndicator(
                        color = tokens.colors.accent,
                        trackColor = tokens.colors.surfaceElevated,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                    )
                } else {
                    LinearProgressIndicator(
                        progress = { build.percent / 100f },
                        color = tokens.colors.accent,
                        trackColor = tokens.colors.surfaceElevated,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${build.percent} %",
                        style = tokens.telemetryStyle,
                        fontWeight = FontWeight.SemiBold,
                        color = tokens.colors.accent,
                    )
                    Text(
                        text = when {
                            build.isPaused -> "Paused"
                            build.etaText.isNotBlank() -> build.etaText
                            else -> "Calculating time..."
                        },
                        style = tokens.telemetrySmallStyle,
                        color = tokens.colors.textSecondary,
                    )
                }
                if (build.statusText.isNotBlank()) {
                    Text(
                        text = build.statusText,
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.colors.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                BUILD_STEP_LABELS.forEachIndexed { index, stepLabel ->
                    val isDone = index < build.activeStep
                    val isActive = index == build.activeStep
                    val rowBorder = when {
                        isActive -> tokens.colors.accent.copy(alpha = 0.55f)
                        isDone -> tokens.colors.statusReady.copy(alpha = 0.35f)
                        else -> tokens.colors.borderSubtle
                    }
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = tokens.colors.surface,
                        border = BorderStroke(1.dp, rowBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                        ) {
                            Box(
                                modifier = Modifier.size(22.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                when {
                                    isDone -> Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        tint = tokens.colors.statusReady,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    isActive && !build.isPaused -> CircularProgressIndicator(
                                        color = tokens.colors.accent,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    isActive && build.isPaused -> Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(tokens.colors.statusWarning),
                                    )
                                    else -> Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(tokens.colors.textSecondary.copy(alpha = 0.35f)),
                                    )
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = stepLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                                color = when {
                                    isActive -> tokens.colors.textPrimary
                                    isDone -> tokens.colors.textSecondary
                                    else -> tokens.colors.textSecondary.copy(alpha = 0.65f)
                                },
                                modifier = Modifier.weight(1f),
                            )
                            if (isActive && build.activeStepPercent in 0..100) {
                                Text(
                                    text = "${build.activeStepPercent} %",
                                    style = tokens.telemetrySmallStyle,
                                    fontWeight = FontWeight.SemiBold,
                                    color = tokens.colors.accent,
                                )
                            } else if (isDone) {
                                Text(
                                    text = "100 %",
                                    style = tokens.telemetrySmallStyle,
                                    color = tokens.colors.statusReady,
                                )
                            }
                        }
                    }
                }
            }

            var showStopConfirm by remember { mutableStateOf(false) }
            if (showStopConfirm) {
                AlertDialog(
                    onDismissRequest = { showStopConfirm = false },
                    title = { Text("Stop build?") },
                    text = { Text("Stopping will cancel the current build progress. You can start it again later from Setup.") },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                showStopConfirm = false
                                actions.onStopBuild()
                            },
                        ) {
                            Text("Stop build")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showStopConfirm = false }) {
                            Text("Keep building")
                        }
                    },
                )
            }

            var actionPending by remember(build.isPaused, build.isBuilding) { mutableStateOf(false) }
            var pauseFocused by remember { mutableStateOf(false) }
            var stopFocused by remember { mutableStateOf(false) }

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
            ) {
                FilledTonalButton(
                    onClick = {
                        if (!actionPending) {
                            actionPending = true
                            if (build.isPaused) actions.onResumeBuild() else actions.onPauseBuild()
                        }
                    },
                    enabled = !actionPending,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = tokens.colors.surfaceElevated,
                        contentColor = tokens.colors.textPrimary,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .onFocusChanged { pauseFocused = it.isFocused }
                        .then(if (pauseFocused) Modifier.border(2.dp, tokens.colors.accent, RoundedCornerShape(16.dp)) else Modifier),
                ) {
                    Text(
                        text = if (build.isPaused) "Resume" else "Pause",
                        fontWeight = FontWeight.Medium,
                    )
                }

                OutlinedButton(
                    onClick = { showStopConfirm = true },
                    enabled = !actionPending,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(if (stopFocused) 2.dp else 1.dp, if (stopFocused) tokens.colors.accent else tokens.colors.borderSubtle),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = tokens.colors.textPrimary,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .onFocusChanged { stopFocused = it.isFocused },
                ) {
                    Text("Stop", fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

@Composable
private fun SingleGameReadyStage(
    state: LauncherUiState,
    posture: AdaptivePostureState,
    onOpenSettings: () -> Unit,
    onSelectReadyGame: (String) -> Unit,
    actions: LauncherActions,
) {
    val tokens = LocalPeanutsTheme.current
    val cfg = LocalUiConfig.current
    val scope = rememberCoroutineScope()
    val readyGames = state.readyGames
    val multiGame = readyGames.size > 1

    val fallbackGame = state.displayReadyGame ?: state.installedGame
    val selectedIndex = if (multiGame) {
        readyGames.indexOfFirst {
            it.titleId.equals(fallbackGame?.titleId ?: state.selectedReadyTitleId, ignoreCase = true)
        }.coerceAtLeast(0)
    } else {
        0
    }

    val pagerState = rememberPagerState(
        initialPage = selectedIndex,
        pageCount = { if (multiGame) readyGames.size else 1 },
    )
    var lastSettledPage by remember(multiGame, readyGames.size) { mutableIntStateOf(selectedIndex) }
    val currentOnSelectReadyGame by rememberUpdatedState(onSelectReadyGame)

    if (multiGame) {
        LaunchedEffect(selectedIndex, readyGames.size, pagerState.isScrollInProgress) {
            if (selectedIndex in readyGames.indices &&
                selectedIndex != pagerState.currentPage &&
                !pagerState.isScrollInProgress
            ) {
                lastSettledPage = selectedIndex
                pagerState.animateScrollToPage(selectedIndex)
            }
        }
        LaunchedEffect(pagerState.settledPage, readyGames) {
            val page = pagerState.settledPage
            val settled = readyGames.getOrNull(page)
            if (page != lastSettledPage || (settled != null && !settled.titleId.equals(state.selectedReadyTitleId, ignoreCase = true))) {
                lastSettledPage = page
                if (settled != null && !settled.titleId.equals(state.selectedReadyTitleId, ignoreCase = true)) {
                    currentOnSelectReadyGame(settled.titleId)
                }
            }
        }
    }

    val game = if (multiGame) {
        readyGames.getOrNull(pagerState.currentPage) ?: fallbackGame
    } else {
        fallbackGame
    }
    val profile = state.activeProfile

    val title = game?.name?.ifBlank { null }
        ?: profile?.name?.ifBlank { null }
        ?: cfg.brand.appName
    val titleId = game?.titleId?.ifBlank { null }
        ?: profile?.titleId?.ifBlank { null }
        ?: cfg.targetTitleId

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .onPreviewKeyEvent { keyEvent ->
                if (!multiGame || keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (keyEvent.key) {
                    Key.DirectionLeft -> {
                        val prev = (pagerState.currentPage - 1).coerceAtLeast(0)
                        if (prev != pagerState.currentPage) {
                            scope.launch { pagerState.animateScrollToPage(prev) }
                            true
                        } else false
                    }
                    Key.DirectionRight -> {
                        val next = (pagerState.currentPage + 1).coerceAtMost(readyGames.lastIndex)
                        if (next != pagerState.currentPage) {
                            scope.launch { pagerState.animateScrollToPage(next) }
                            true
                        } else false
                    }
                    else -> false
                }
            },
    ) {
        val wideLandscape = maxWidth >= 600.dp && maxWidth > maxHeight
        val coverSize = when {
            wideLandscape && maxHeight < 440.dp -> 176.dp
            wideLandscape -> 216.dp
            posture.isDualPaneRecommended -> 190.dp
            else -> 250.dp
        }
        val portraitPeek = ((maxWidth - coverSize) / 2).coerceAtLeast(24.dp)

        @Composable
        fun CoverTile(
            entryTitle: String,
            entryTitleId: String,
            entryIconPath: String,
            entryGameDir: String,
            showBadge: Boolean,
            modifier: Modifier = Modifier,
        ) {
            val bmp by rememberGameIconBitmap(entryIconPath, entryTitleId, entryGameDir)
            Box(
                modifier = modifier,
                contentAlignment = Alignment.TopEnd,
            ) {
                GameThumbnail(
                    bitmap = bmp,
                    title = entryTitle,
                    size = coverSize,
                    cornerRadius = 24.dp,
                )
                if (showBadge) {
                    Box(
                        modifier = Modifier
                            .padding(10.dp)
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(tokens.colors.statusReady),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = "Ready",
                            tint = Color.Black,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }

        val carouselDots: @Composable () -> Unit = {
            if (multiGame) {
                Row(
                    modifier = Modifier.padding(top = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    readyGames.forEachIndexed { idx, _ ->
                        val active = idx == pagerState.currentPage
                        Box(
                            modifier = Modifier
                                .height(7.dp)
                                .width(if (active) 22.dp else 7.dp)
                                .clip(CircleShape)
                                .background(
                                    if (active) tokens.colors.accent
                                    else tokens.colors.textSecondary.copy(alpha = 0.35f),
                                )
                                .clickable {
                                    scope.launch { pagerState.animateScrollToPage(idx) }
                                },
                        )
                    }
                }
            }
        }

        val coverCarousel: @Composable (Dp) -> Unit = { horizontalPeek ->
            if (multiGame) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    HorizontalPager(
                        state = pagerState,
                        contentPadding = PaddingValues(horizontal = horizontalPeek),
                        pageSize = PageSize.Fixed(coverSize),
                        pageSpacing = 16.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) { page ->
                        val entry = readyGames[page]
                        val pageOffset = (
                            (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
                            ).absoluteValue.coerceIn(0f, 1f)
                        val scale = 0.84f + (1f - pageOffset) * 0.16f
                        val alpha = 0.48f + (1f - pageOffset) * 0.52f
                        CoverTile(
                            entryTitle = entry.name.ifBlank { entry.titleId },
                            entryTitleId = entry.titleId,
                            entryIconPath = entry.iconPath,
                            entryGameDir = entry.gameDir,
                            showBadge = pageOffset < 0.35f,
                            modifier = Modifier
                                .graphicsLayer {
                                    scaleX = scale
                                    scaleY = scale
                                    this.alpha = alpha
                                }
                                .clickable {
                                    if (page != pagerState.currentPage) {
                                        scope.launch { pagerState.animateScrollToPage(page) }
                                    }
                                },
                        )
                    }
                    carouselDots()
                }
            } else {
                CoverTile(
                    entryTitle = title,
                    entryTitleId = titleId,
                    entryIconPath = game?.iconPath ?: "",
                    entryGameDir = game?.gameDir ?: "",
                    showBadge = true,
                )
            }
        }

        val infoAndActions: @Composable (Boolean) -> Unit = { alignStart ->
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = if (alignStart) Alignment.Start else Alignment.CenterHorizontally,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = tokens.colors.textPrimary,
                    textAlign = if (alignStart) TextAlign.Start else TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                Spacer(Modifier.height(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(tokens.colors.statusReady),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            tint = Color.Black,
                            modifier = Modifier.size(12.dp),
                        )
                    }
                    Text(
                        text = "Ready",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = tokens.colors.textPrimary,
                    )
                    if (titleId.isNotBlank()) {
                        Text(
                            text = titleId,
                            style = tokens.telemetrySmallStyle,
                            color = tokens.colors.textSecondary,
                        )
                    }
                }

                if (state.buildProgress.isError && state.buildProgress.statusText.isNotBlank()) {
                    Spacer(Modifier.height(12.dp))
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = tokens.colors.statusError.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, tokens.colors.statusError.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ErrorOutline,
                                contentDescription = null,
                                tint = tokens.colors.statusError,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = state.buildProgress.statusText,
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.colors.textPrimary,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                Spacer(Modifier.height(if (wideLandscape) 20.dp else 24.dp))

                var playFocused by remember { mutableStateOf(false) }
                var settingsFocused by remember { mutableStateOf(false) }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Button(
                        onClick = {
                            if (game != null) {
                                actions.onPlayGame(game.titleId, game.name, game.gameDir, game.packDir)
                            }
                        },
                        enabled = game != null,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = tokens.colors.accent,
                            contentColor = Color.Black,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .onFocusChanged { playFocused = it.isFocused }
                            .then(if (playFocused) Modifier.border(2.dp, Color.White, RoundedCornerShape(16.dp)) else Modifier),
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Play", fontWeight = FontWeight.SemiBold)
                    }

                    FilledTonalButton(
                        onClick = {
                            if (game != null && !game.titleId.equals(state.selectedReadyTitleId, ignoreCase = true)) {
                                onSelectReadyGame(game.titleId)
                            }
                            onOpenSettings()
                        },
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = tokens.colors.surfaceElevated,
                            contentColor = tokens.colors.textPrimary,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .onFocusChanged { settingsFocused = it.isFocused }
                            .then(if (settingsFocused) Modifier.border(2.dp, tokens.colors.accent, RoundedCornerShape(16.dp)) else Modifier),
                    ) {
                        Icon(Icons.Filled.Settings, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Settings", fontWeight = FontWeight.Medium)
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            if (wideLandscape) {
                Row(
                    modifier = Modifier
                        .widthIn(max = 820.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                ) {
                    Box(
                        modifier = Modifier.width(if (multiGame) coverSize + 72.dp else coverSize),
                        contentAlignment = Alignment.Center,
                    ) {
                        coverCarousel(36.dp)
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        infoAndActions(true)
                    }
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    coverCarousel(portraitPeek)
                    Spacer(Modifier.height(20.dp))
                    Box(
                        modifier = Modifier
                            .widthIn(max = 460.dp)
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp),
                    ) {
                        infoAndActions(false)
                    }
                }
            }
        }
    }
}

private val gameIconCache = android.util.LruCache<String, ImageBitmap>(24)
private val missingIconKeys = java.util.Collections.synchronizedSet(HashSet<String>())

@Composable
private fun rememberGameIconBitmap(iconPath: String, titleId: String, sourcePath: String = ""): androidx.compose.runtime.State<ImageBitmap?> {
    val ctx = LocalContext.current.applicationContext
    val cacheKey = "${titleId.trim().uppercase()}|$iconPath|$sourcePath"
    val cached = gameIconCache.get(cacheKey)
    return produceState<ImageBitmap?>(initialValue = cached, cacheKey) {
        if (cached != null) {
            value = cached
            return@produceState
        }
        if (missingIconKeys.contains(cacheKey)) {
            value = null
            return@produceState
        }
        val decoded = withContext(Dispatchers.IO) {
            val resolved = when {
                iconPath.isNotBlank() && File(iconPath).isFile -> iconPath
                else -> EngineBridge.cachedIconPath(ctx, titleId).ifBlank {
                    EngineBridge.ensureGameIcon(ctx, titleId, sourcePath)
                }
            }
            if (resolved.isBlank()) return@withContext null
            val f = File(resolved)
            if (!f.isFile) return@withContext null
            runCatching { BitmapFactory.decodeFile(f.absolutePath)?.asImageBitmap() }.getOrNull()
        }
        if (decoded != null) {
            gameIconCache.put(cacheKey, decoded)
            missingIconKeys.remove(cacheKey)
        } else {
            missingIconKeys.add(cacheKey)
        }
        value = decoded
    }
}

@Composable
private fun GameThumbnail(
    bitmap: ImageBitmap?,
    title: String,
    size: Dp,
    cornerRadius: Dp,
) {
    val tokens = LocalPeanutsTheme.current
    Surface(
        shape = RoundedCornerShape(cornerRadius),
        color = tokens.colors.surfaceElevated,
        border = BorderStroke(1.dp, tokens.colors.borderSubtle),
        modifier = Modifier.size(size),
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Gamepad,
                    contentDescription = title,
                    tint = tokens.colors.accent,
                    modifier = Modifier.size(size * 0.42f),
                )
            }
        }
    }
}

@Composable
private fun SetupToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) {
    val tokens = LocalPeanutsTheme.current
    var isFocused by remember { mutableStateOf(false) }
    val contentAlpha = if (enabled) 1f else 0.45f
    val borderColor = when {
        isFocused && enabled -> tokens.colors.accent
        checked -> tokens.colors.statusReady.copy(alpha = 0.45f * contentAlpha)
        else -> tokens.colors.borderSubtle
    }
    val tint = (if (checked) tokens.colors.statusReady else tokens.colors.accent).copy(alpha = contentAlpha)
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = if (isFocused && enabled) tokens.colors.surfaceElevated else tokens.colors.surface,
        border = BorderStroke(if (isFocused && enabled) 2.dp else 1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { isFocused = it.isFocused }
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = tokens.colors.textPrimary.copy(alpha = contentAlpha))
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = tokens.colors.textSecondary.copy(alpha = contentAlpha))
            }
            Switch(checked = checked, onCheckedChange = null, enabled = enabled)
        }
    }
}

private fun formatVersionLabel(raw: String): String {
    val trimmed = raw.trim()
    return if (trimmed.isNotEmpty() && trimmed[0].isDigit()) "v$trimmed" else trimmed
}

@Composable
private fun SetupItemRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    completed: Boolean,
    isError: Boolean = false,
    required: Boolean,
    enabled: Boolean = true,
    onClear: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    val tokens = LocalPeanutsTheme.current
    var isFocused by remember { mutableStateOf(false) }
    val contentAlpha = if (enabled) 1f else 0.45f
    val borderColor = when {
        isFocused && enabled -> tokens.colors.accent
        isError -> tokens.colors.statusError.copy(alpha = 0.75f * contentAlpha)
        completed -> tokens.colors.statusReady.copy(alpha = 0.45f * contentAlpha)
        else -> tokens.colors.borderSubtle
    }
    val tint = when {
        isError -> tokens.colors.statusError
        completed -> tokens.colors.statusReady
        else -> tokens.colors.accent
    }.copy(alpha = contentAlpha)
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = MaterialTheme.shapes.medium,
        color = if (isFocused) tokens.colors.surfaceElevated else tokens.colors.surface,
        border = BorderStroke(if (isFocused) 2.dp else 1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { isFocused = it.isFocused },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(22.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = tokens.colors.textPrimary,
                    )
                    if (!required && !completed && !isError) {
                        Text(
                            text = "Optional",
                            style = tokens.telemetrySmallStyle,
                            color = tokens.colors.textSecondary.copy(alpha = 0.65f),
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = tokens.telemetrySmallStyle,
                    color = if (isError) tokens.colors.statusError else tokens.colors.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (onClear != null) {
                IconButton(
                    onClick = onClear,
                    enabled = enabled,
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Clear",
                        tint = tokens.colors.textSecondary.copy(alpha = contentAlpha),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            when {
                isError -> Icon(
                    imageVector = Icons.Filled.ErrorOutline,
                    contentDescription = "Invalid",
                    tint = tokens.colors.statusError,
                    modifier = Modifier.size(20.dp),
                )
                completed -> Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = "Verified",
                    tint = tokens.colors.statusReady,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun DisplayBadge(label: String, color: Color) {
    Surface(
        color = color.copy(alpha = 0.16f),
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.padding(end = 4.dp),
    ) {
        Text(
            text = label,
            style = LocalPeanutsTheme.current.telemetrySmallStyle,
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsWorkspace(
    state: LauncherUiState,
    contentPadding: PaddingValues,
    viewModel: LauncherViewModel,
    onBack: () -> Unit,
    onOpenSetup: () -> Unit,
    actions: LauncherActions,
) {
    val tokens = LocalPeanutsTheme.current
    val settings = state.settings
    val topBarInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    val bottomPad = contentPadding.calculateBottomPadding() + 24.dp

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
            ),
    ) {
        TopAppBar(
            windowInsets = topBarInsets,
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = tokens.colors.canvas,
                titleContentColor = tokens.colors.textPrimary,
            ),
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
            },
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
                .padding(bottom = bottomPad),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SettingsSectionCard(title = "Game Setup & Files") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                Text(
                                    "Setup, Updates & DLC",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = tokens.colors.textPrimary,
                                )
                                Text(
                                    "Change keys, firmware, update, DLC, or rebuild",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = tokens.colors.textSecondary,
                                )
                            }
                            FilledTonalButton(onClick = onOpenSetup) {
                                Text("Open Setup")
                            }
                        }
                    }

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
    Surface(
        onClick = onClick,
        color = Color.Transparent,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(vertical = 6.dp),
        ) {
            RadioButton(selected = selected, onClick = onClick)
            Spacer(Modifier.width(8.dp))
            Text(label, style = MaterialTheme.typography.bodyMedium, color = tokens.colors.textPrimary)
        }
    }
}

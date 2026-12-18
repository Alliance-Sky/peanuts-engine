package dev.nxnative.android.ui.ingame

import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.KeyEventType
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import dev.nxnative.android.InGameBridge
import dev.nxnative.android.InGameHostActions
import dev.nxnative.android.InGameSnapshot
import dev.nxnative.android.ui.config.UiConfigLoader
import dev.nxnative.android.ui.theme.LocalPeanutsTheme
import dev.nxnative.android.ui.theme.PeanutsTheme
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private enum class DrawerTab(val label: String) {
    PERF("Performance"),
    CONTROLS("Controls"),
    CHEATS("Cheats"),
    GENERAL("General"),
}

private const val PREF_DRAWER = "launcher"
private const val KEY_PANEL_SIZE = "panel_size" // 0 = Small, 1 = Normal, 2 = Large

@Suppress("DEPRECATION")
private fun loadPanelSize(context: Context): Int =
    context.getSharedPreferences(PREF_DRAWER, Context.MODE_MULTI_PROCESS)
        .getInt(KEY_PANEL_SIZE, 1)
        .coerceIn(0, 2)

@Suppress("DEPRECATION")
private fun savePanelSize(context: Context, size: Int) {
    context.getSharedPreferences(PREF_DRAWER, Context.MODE_MULTI_PROCESS)
        .edit()
        .putInt(KEY_PANEL_SIZE, size.coerceIn(0, 2))
        .commit()
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InGameDrawerOverlay(
    visible: Boolean,
    refreshTick: Int,
    actions: InGameHostActions,
) {
    val context = LocalContext.current
    val uiConfig = remember(context) { UiConfigLoader.load(context) }
    PeanutsTheme(config = uiConfig) {
        val tokens = LocalPeanutsTheme.current
        val scope = rememberCoroutineScope()

        var tab by remember { mutableStateOf(DrawerTab.PERF) }
        var localTick by remember { mutableIntStateOf(0) }
        var statusBanner by remember { mutableStateOf<String?>(null) }
        var showTouchTune by remember { mutableStateOf(false) }
        var panelSize by remember { mutableIntStateOf(loadPanelSize(context)) }

        val snap = remember(visible, refreshTick, localTick) {
            if (visible) InGameBridge.snapshot(context, actions) else null
        }

        LaunchedEffect(visible) {
            if (visible) {
                statusBanner = null
                panelSize = loadPanelSize(context)
                localTick++
            }
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isLandscape = maxWidth > maxHeight
            val targetMaxDp = when (panelSize) {
                0 -> 340.dp
                2 -> 520.dp
                else -> 420.dp
            }
            val targetShare = when (panelSize) {
                0 -> if (isLandscape) 0.45f else 0.85f
                2 -> if (isLandscape) 0.70f else 0.94f
                else -> if (isLandscape) 0.55f else 0.90f
            }
            val drawerWidth = min(targetMaxDp, maxWidth * targetShare)

            AnimatedVisibility(
                visible = visible,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.50f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { actions.closeDrawer() },
                )
            }

            AnimatedVisibility(
                visible = visible,
                modifier = Modifier.align(Alignment.CenterEnd),
                enter = slideInHorizontally { it } + fadeIn(),
                exit = slideOutHorizontally { it } + fadeOut(),
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(drawerWidth)
                        .onPreviewKeyEvent { ev ->
                            if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                            val tabs = DrawerTab.values().toList()
                            val idx = tabs.indexOf(tab)
                            when (ev.nativeKeyEvent.keyCode) {
                                android.view.KeyEvent.KEYCODE_BUTTON_L1 -> {
                                    tab = tabs[(idx - 1 + tabs.size) % tabs.size]
                                    true
                                }
                                android.view.KeyEvent.KEYCODE_BUTTON_R1 -> {
                                    tab = tabs[(idx + 1) % tabs.size]
                                    true
                                }
                                android.view.KeyEvent.KEYCODE_BUTTON_B -> {
                                    actions.closeDrawer()
                                    true
                                }
                                else -> false
                            }
                        },
                    color = tokens.colors.canvas.copy(alpha = 0.96f),
                    border = BorderStroke(1.dp, tokens.colors.borderSubtle),
                    shape = RoundedCornerShape(topStart = 12.dp, bottomStart = 12.dp),
                ) {
                    if (snap != null) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.End + WindowInsetsSides.Top + WindowInsetsSides.Bottom))
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                        ) {
                            // Peanuts Engine Header: compact single-line title + close X
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 38.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = snap.gameName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = tokens.colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(
                                    onClick = { actions.closeDrawer() },
                                    modifier = Modifier.size(34.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Close",
                                        tint = tokens.colors.textPrimary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }

                            Spacer(Modifier.height(6.dp))

                            // Peanuts Engine 4-Tab Bar: solid accent fill + dark text when selected
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                DrawerTab.entries.forEach { t ->
                                    val selected = tab == t
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(40.dp)
                                            .clickable { tab = t },
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (selected) tokens.colors.accent else tokens.colors.surface,
                                        border = BorderStroke(
                                            1.dp,
                                            if (selected) tokens.colors.accent else tokens.colors.borderSubtle,
                                        ),
                                    ) {
                                        Box(
                                            modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = t.label,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                color = if (selected) Color.Black else tokens.colors.textPrimary,
                                            )
                                        }
                                    }
                                }
                            }

                            statusBanner?.let { msg ->
                                Spacer(Modifier.height(8.dp))
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    color = tokens.colors.surfaceElevated,
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, tokens.colors.borderSubtle),
                                ) {
                                    Text(
                                        text = msg,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = tokens.colors.textPrimary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    )
                                }
                            }

                            Spacer(Modifier.height(8.dp))
                            HorizontalDivider(color = tokens.colors.borderSubtle.copy(alpha = 0.7f))

                            // Scrollable Flat Tab Body (Peanuts Engine style)
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .verticalScroll(rememberScrollState())
                                    .padding(top = 8.dp, bottom = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                when (tab) {
                                    DrawerTab.PERF -> PerfTabContent(
                                        snap = snap,
                                        actions = actions,
                                        onChanged = { localTick++ },
                                    )
                                    DrawerTab.CONTROLS -> ControlsTabContent(
                                        snap = snap,
                                        actions = actions,
                                        showTouchTune = showTouchTune,
                                        onToggleTouchTune = { showTouchTune = !showTouchTune },
                                        onChanged = { localTick++ },
                                    )
                                    DrawerTab.CHEATS -> CheatsAmiiboTabContent(
                                        snap = snap,
                                        onStatus = { statusBanner = it },
                                        onChanged = { localTick++ },
                                    )
                                    DrawerTab.GENERAL -> GeneralTabContent(
                                        snap = snap,
                                        actions = actions,
                                        panelSize = panelSize,
                                        onPanelSizeChange = { next ->
                                            panelSize = next
                                            savePanelSize(context, next)
                                        },
                                        onTogglePause = {
                                            actions.togglePauseLive()
                                            localTick++
                                        },
                                        onToggleMute = {
                                            actions.setAudioMutedLive(!snap.audioMuted)
                                            localTick++
                                        },
                                        onScreenshot = {
                                            actions.closeDrawer()
                                            actions.takeScreenshotLive()
                                        },
                                        onBackupSave = {
                                            statusBanner = "Backing up save..."
                                            scope.launch {
                                                val res = InGameBridge.backupSaveLive(context, actions)
                                                statusBanner = res.fold(
                                                    onSuccess = { it },
                                                    onFailure = { it.message ?: "Backup failed." },
                                                )
                                            }
                                        },
                                        onShareLog = {
                                            val err = InGameBridge.shareRunLogLive(context, snap.titleId)
                                            if (err != null) statusBanner = err
                                        },
                                        onExit = { actions.exitGameLive() },
                                        onChanged = { localTick++ },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PerfTabContent(
    snap: InGameSnapshot,
    actions: InGameHostActions,
    onChanged: () -> Unit,
) {
    val context = LocalContext.current
    val tokens = LocalPeanutsTheme.current

    // Frame Rate Cap (Live) — single-row Peanuts Engine segmented strip
    if (snap.fpsCaps.isNotEmpty()) {
        DrawerCard("Frame Rate Cap") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                snap.fpsCaps.forEach { cap ->
                    val selected = snap.fpsCapCurrent == cap
                    val shortLabel = InGameBridge.shortFpsCapLabel(snap.titleId, cap)
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .clickable {
                                InGameBridge.setFpsCapLive(context, snap.titleId, cap)
                                onChanged()
                            },
                        shape = RoundedCornerShape(8.dp),
                        color = if (selected) tokens.colors.accent else tokens.colors.surface,
                        border = BorderStroke(
                            1.dp,
                            if (selected) tokens.colors.accent else tokens.colors.borderSubtle,
                        ),
                    ) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = shortLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) Color.Black else tokens.colors.textPrimary,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
            if (snap.supportsHold60) {
                DrawerDivider()
                DrawerSwitchRow(
                    title = "Hold 60 FPS",
                    subtitle = "Prevent drops to 30 FPS step when under 60",
                    checked = snap.hold60,
                    onCheckedChange = {
                        InGameBridge.setHold60Live(context, snap.titleId, it)
                        onChanged()
                    },
                )
            }
            if (snap.supportsDecouple) {
                DrawerDivider()
                DrawerSwitchRow(
                    title = "Full Speed at Low FPS",
                    subtitle = "Decouple game speed from frame cap",
                    checked = snap.decouple,
                    onCheckedChange = {
                        InGameBridge.setDecoupleLive(context, snap.titleId, it)
                        onChanged()
                    },
                )
            }
        }
    }

    // Live Console Mode (Docked / Handheld) — only when profile supports live switching
    if (snap.supportsLiveConsoleMode) {
        DrawerCard("Console Mode (Live)") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = snap.dockedMode,
                    onClick = {
                        InGameBridge.setConsoleModeLive(context, snap.titleId, true)
                        onChanged()
                    },
                    label = { Text("Docked") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = tokens.colors.accent.copy(alpha = 0.22f),
                        selectedLabelColor = tokens.colors.accent,
                    ),
                )
                FilterChip(
                    selected = !snap.dockedMode,
                    onClick = {
                        InGameBridge.setConsoleModeLive(context, snap.titleId, false)
                        onChanged()
                    },
                    label = { Text("Handheld") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = tokens.colors.accent.copy(alpha = 0.22f),
                        selectedLabelColor = tokens.colors.accent,
                    ),
                )
            }
        }
    }

    // Live Frame Generation (LSFG) — only when supported & DLL present
    if (snap.lsfgReady) {
        DrawerCard("Frame Generation (Live)") {
            DrawerSwitchRow(
                title = "Enable Frame Generation",
                subtitle = snap.frameGenStatus.ifBlank { "Applies immediately" },
                checked = snap.lsfgEnabled,
                onCheckedChange = {
                    InGameBridge.setFrameGenLive(context, it, snap.lsfgMultiplier, snap.lsfgTarget, snap.lsfgFlow)
                    onChanged()
                },
            )
            if (snap.lsfgEnabled) {
                DrawerDivider()
                Text("Target FPS", style = MaterialTheme.typography.labelMedium, color = tokens.colors.textSecondary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    InGameBridge.LSFG_TARGETS.forEach { tgt ->
                        FilterChip(
                            selected = snap.lsfgTarget == tgt,
                            onClick = { InGameBridge.setFrameGenLive(context, true, snap.lsfgMultiplier, tgt, snap.lsfgFlow); onChanged() },
                            label = { Text(if (tgt == 0) "Fixed" else "$tgt") },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = tokens.colors.accent.copy(alpha = 0.22f), selectedLabelColor = tokens.colors.accent),
                        )
                    }
                }
                if (snap.lsfgTarget == 0) {
                    Text("Multiplier", style = MaterialTheme.typography.labelMedium, color = tokens.colors.textSecondary)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        InGameBridge.LSFG_MULTS.forEach { m ->
                            FilterChip(
                                selected = snap.lsfgMultiplier == m,
                                onClick = { InGameBridge.setFrameGenLive(context, true, m, 0, snap.lsfgFlow); onChanged() },
                                label = { Text("${m}x") },
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = tokens.colors.accent.copy(alpha = 0.22f), selectedLabelColor = tokens.colors.accent),
                            )
                        }
                    }
                }
                Text("Flow Scale", style = MaterialTheme.typography.labelMedium, color = tokens.colors.textSecondary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    InGameBridge.LSFG_FLOWS.forEach { f ->
                        FilterChip(
                            selected = snap.lsfgFlow == f,
                            onClick = {
                                InGameBridge.setFrameGenLive(context, true, snap.lsfgMultiplier, snap.lsfgTarget, f)
                                onChanged()
                            },
                            label = { Text("$f%") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = tokens.colors.accent.copy(alpha = 0.22f),
                                selectedLabelColor = tokens.colors.accent,
                            ),
                        )
                    }
                }
            }
        }
    }

    // Dynamic Resolution (DRS) — only for DRS-capable games
    if (snap.supportsDrs) {
        DrawerCard("Dynamic Resolution (DRS)") {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                snap.drsNames.forEachIndexed { idx, label ->
                    FilterChip(
                        selected = snap.drsIndex == idx,
                        onClick = {
                            InGameBridge.setDrsLive(context, snap.titleId, idx)
                            onChanged()
                        },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = tokens.colors.accent.copy(alpha = 0.22f),
                            selectedLabelColor = tokens.colors.accent,
                        ),
                    )
                }
            }
        }
    }

    // Performance Overlay (HUD)
    DrawerCard("Performance Overlay (HUD)") {
        DrawerSwitchRow(
            title = "Show HUD Overlay",
            subtitle = "Live FPS, thermals, power, and memory metrics",
            checked = snap.overlayMaster,
            onCheckedChange = {
                InGameBridge.setOverlayMasterLive(context, it)
                onChanged()
            },
        )
        if (snap.overlayMaster) {
            val hudPrefs = remember(context) { context.getSharedPreferences("launcher", android.content.Context.MODE_MULTI_PROCESS) }
            var hudStyle by remember(snap) { mutableStateOf(hudPrefs.getString("pn_overlay_style", "table") ?: "table") }
            var hudCorner by remember(snap) {
                val def = if (hudStyle == "pill") "tc" else "tr"
                mutableStateOf(hudPrefs.getString("pn_overlay_corner", def) ?: def)
            }
            DrawerDivider()
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf("table" to "Table", "pill" to "Compact Pill", "classic" to "Classic").forEach { (key, label) ->
                    FilterChip(
                        selected = hudStyle == key,
                        onClick = {
                            hudStyle = key
                            hudPrefs.edit().putString("pn_overlay_style", key).commit()
                            onChanged()
                        },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = tokens.colors.accent.copy(alpha = 0.22f),
                            selectedLabelColor = tokens.colors.accent,
                        ),
                    )
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf("tl" to "TL", "tc" to "TC", "tr" to "TR", "bl" to "BL", "bc" to "BC", "br" to "BR").forEach { (key, label) ->
                    FilterChip(
                        selected = hudCorner == key,
                        onClick = {
                            hudCorner = key
                            hudPrefs.edit().putString("pn_overlay_corner", key).commit()
                            onChanged()
                        },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = tokens.colors.accent.copy(alpha = 0.22f),
                            selectedLabelColor = tokens.colors.accent,
                        ),
                    )
                }
            }
            DrawerDivider()
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                InGameBridge.OVERLAY_METRIC_KEYS.forEach { (key, label) ->
                    val on = snap.overlayMetrics[key] ?: true
                    FilterChip(
                        selected = on,
                        onClick = {
                            InGameBridge.setOverlayMetricLive(context, key, !on)
                            onChanged()
                        },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = tokens.colors.accent.copy(alpha = 0.22f),
                            selectedLabelColor = tokens.colors.accent,
                        ),
                    )
                }
            }
        }
    }

    // Display Fit & Picture Size (only when live DM_CTL is active)
    if (snap.liveCtlSupported) {
        DrawerCard("Display Fit & Picture") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !snap.stretch,
                    onClick = {
                        actions.setPictureLive(false, snap.pictureSizePct)
                        onChanged()
                    },
                    label = { Text("Fit Aspect") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = tokens.colors.accent.copy(alpha = 0.22f),
                        selectedLabelColor = tokens.colors.accent,
                    ),
                )
                FilterChip(
                    selected = snap.stretch,
                    onClick = {
                        actions.setPictureLive(true, snap.pictureSizePct)
                        onChanged()
                    },
                    label = { Text("Stretch") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = tokens.colors.accent.copy(alpha = 0.22f),
                        selectedLabelColor = tokens.colors.accent,
                    ),
                )
            }
            DrawerSliderRow(
                title = "Picture Size",
                valueText = "${snap.pictureSizePct}%",
                value = snap.pictureSizePct.toFloat(),
                valueRange = 50f..100f,
                onValueChange = {
                    actions.setPictureLive(snap.stretch, it.roundToInt())
                    onChanged()
                },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ControlsTabContent(
    snap: InGameSnapshot,
    actions: InGameHostActions,
    showTouchTune: Boolean,
    onToggleTouchTune: () -> Unit,
    onChanged: () -> Unit,
) {
    val context = LocalContext.current
    val tokens = LocalPeanutsTheme.current

    // On-Screen Touch Controls
    DrawerCard("On-Screen Touch Controls") {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            snap.touchModeNames.forEachIndexed { idx, label ->
                FilterChip(
                    selected = snap.touchModeIndex == idx,
                    onClick = {
                        InGameBridge.setTouchModeLive(context, snap.titleId, idx, actions)
                        onChanged()
                    },
                    label = { Text(label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = tokens.colors.accent.copy(alpha = 0.22f),
                        selectedLabelColor = tokens.colors.accent,
                    ),
                )
            }
        }
        DrawerSliderRow(
            title = "Opacity",
            valueText = "${snap.touchOpacityPct}%",
            value = snap.touchOpacityPct.toFloat(),
            valueRange = 10f..100f,
            onValueChange = {
                InGameBridge.setTouchOpacityLive(context, snap.titleId, it.roundToInt(), actions)
                onChanged()
            },
        )
        DrawerSliderRow(
            title = "Button Scale",
            valueText = "${snap.touchScalePct}%",
            value = snap.touchScalePct.toFloat(),
            valueRange = 60f..150f,
            onValueChange = {
                InGameBridge.setTouchScaleLive(context, snap.titleId, it.roundToInt(), actions)
                onChanged()
            },
        )
        DrawerSwitchRow(
            title = "Touch Haptics",
            subtitle = "Vibrate on touch button press",
            checked = snap.touchHaptics,
            onCheckedChange = {
                InGameBridge.setTouchHapticsLive(context, snap.titleId, it, actions)
                onChanged()
            },
        )
        Text("Left Stick", style = MaterialTheme.typography.labelMedium, color = tokens.colors.textSecondary)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            InGameBridge.STICK_MODE_VALUES.forEachIndexed { i, v ->
                if (v == "swipe") return@forEachIndexed
                FilterChip(
                    selected = snap.leftStickMode.equals(v, ignoreCase = true),
                    onClick = {
                        InGameBridge.setStickModeLive(context, snap.titleId, false, v, actions)
                        onChanged()
                    },
                    label = { Text(InGameBridge.STICK_MODE_LABELS[i]) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = tokens.colors.accent.copy(alpha = 0.22f),
                        selectedLabelColor = tokens.colors.accent,
                    ),
                )
            }
        }
        Text("Right Stick", style = MaterialTheme.typography.labelMedium, color = tokens.colors.textSecondary)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            InGameBridge.STICK_MODE_VALUES.forEachIndexed { i, v ->
                FilterChip(
                    selected = snap.rightStickMode.equals(v, ignoreCase = true),
                    onClick = {
                        InGameBridge.setStickModeLive(context, snap.titleId, true, v, actions)
                        onChanged()
                    },
                    label = { Text(InGameBridge.STICK_MODE_LABELS[i]) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = tokens.colors.accent.copy(alpha = 0.22f),
                        selectedLabelColor = tokens.colors.accent,
                    ),
                )
            }
        }
        OutlinedButton(
            onClick = {
                actions.closeDrawer()
                actions.startEditTouchLayoutLive()
            },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
        ) {
            Icon(Icons.Filled.TouchApp, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.size(6.dp))
            Text("Edit On-Screen Layout")
        }

        // Collapsible Touch Feel & Precision (Native.touchTune)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggleTouchTune)
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Touch Feel & Precision",
                style = MaterialTheme.typography.labelLarge,
                color = tokens.colors.textPrimary,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = if (showTouchTune) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                contentDescription = null,
                tint = tokens.colors.textSecondary,
            )
        }
        if (showTouchTune) {
            DrawerSwitchRow(
                title = "D-Pad Slide",
                subtitle = "Slide thumb across directions seamlessly",
                checked = snap.touchDpadSlide,
                onCheckedChange = {
                    InGameBridge.setTouchTuneLive(context, snap.touchPair, snap.touchDiagonal, it, snap.touchMethod, snap.touchContact)
                    onChanged()
                },
            )
            DrawerSliderRow(
                title = "Diagonal Zone",
                valueText = "${snap.touchDiagonal}%",
                value = snap.touchDiagonal.toFloat(),
                valueRange = 0f..100f,
                onValueChange = {
                    InGameBridge.setTouchTuneLive(context, snap.touchPair, it.roundToInt(), snap.touchDpadSlide, snap.touchMethod, snap.touchContact)
                    onChanged()
                },
            )
            DrawerSliderRow(
                title = "Touch Contact Size",
                valueText = "${snap.touchContact}%",
                value = snap.touchContact.toFloat(),
                valueRange = 50f..150f,
                onValueChange = {
                    InGameBridge.setTouchTuneLive(context, snap.touchPair, snap.touchDiagonal, snap.touchDpadSlide, snap.touchMethod, it.roundToInt())
                    onChanged()
                },
            )
        }
    }

    // Rumble & Motion
    DrawerCard("Rumble & Gyro") {
        DrawerSwitchRow(
            title = "HD Rumble",
            subtitle = "Controller or phone vibration",
            checked = snap.rumbleEnabled,
            onCheckedChange = {
                actions.setRumbleLive(it)
                onChanged()
            },
        )
        DrawerDivider()
        Text("Motion / Gyro Sensitivity", style = MaterialTheme.typography.labelMedium, color = tokens.colors.textSecondary)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            snap.motionSensNames.forEachIndexed { idx, label ->
                FilterChip(
                    selected = snap.motionSensIndex == idx,
                    onClick = {
                        InGameBridge.setMotionSensLive(context, snap.titleId, idx)
                        onChanged()
                    },
                    label = { Text(label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = tokens.colors.accent.copy(alpha = 0.22f),
                        selectedLabelColor = tokens.colors.accent,
                    ),
                )
            }
        }
    }

    // Player 1 Controller Picker (shown when 2+ controllers connected)
    if (snap.gamepads.size >= 2) {
        DrawerCard("Player 1 Controller") {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FilterChip(
                    selected = snap.playerOneKey.isEmpty(),
                    onClick = {
                        actions.choosePlayerOneLive("")
                        onChanged()
                    },
                    label = { Text("Automatic") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = tokens.colors.accent.copy(alpha = 0.22f),
                        selectedLabelColor = tokens.colors.accent,
                    ),
                )
                snap.gamepads.forEach { pad ->
                    FilterChip(
                        selected = snap.playerOneKey == pad.key,
                        onClick = {
                            actions.choosePlayerOneLive(pad.key)
                            onChanged()
                        },
                        label = { Text(pad.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = tokens.colors.accent.copy(alpha = 0.22f),
                            selectedLabelColor = tokens.colors.accent,
                        ),
                    )
                }
            }
        }
    }

    // Connected Controller Deadzone / Layout
    if (snap.padConfigs.isNotEmpty()) {
        DrawerCard("Connected Controllers") {
            snap.padConfigs.forEachIndexed { idx, pad ->
                if (idx > 0) DrawerDivider()
                Text(
                    text = pad.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = tokens.colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                DrawerSwitchRow(
                    title = "Nintendo A/B by Label",
                    subtitle = "Off uses physical Switch right-side A",
                    checked = pad.aByLabel,
                    onCheckedChange = {
                        InGameBridge.updatePadLive(context, pad.deviceId, aByLabel = it, titleId = snap.titleId)
                        onChanged()
                    },
                )
                DrawerSliderRow(
                    title = "Left Stick Deadzone",
                    valueText = "${pad.dzLeftPct}%",
                    value = pad.dzLeftPct.toFloat(),
                    valueRange = 0f..50f,
                    onValueChange = {
                        InGameBridge.updatePadLive(context, pad.deviceId, dzLeftPct = it.roundToInt())
                        onChanged()
                    },
                )
                DrawerSliderRow(
                    title = "Right Stick Deadzone",
                    valueText = "${pad.dzRightPct}%",
                    value = pad.dzRightPct.toFloat(),
                    valueRange = 0f..50f,
                    onValueChange = {
                        InGameBridge.updatePadLive(context, pad.deviceId, dzRightPct = it.roundToInt())
                        onChanged()
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CheatsAmiiboTabContent(
    snap: InGameSnapshot,
    onStatus: (String) -> Unit,
    onChanged: () -> Unit,
) {
    val context = LocalContext.current
    val tokens = LocalPeanutsTheme.current

    // Live Cheats
    DrawerCard("Live Cheats") {
        if (snap.cheats.isEmpty()) {
            Text(
                text = "No cheats are loaded for this session. Enable or import cheats in Launcher Settings → Cheats before starting the game.",
                style = MaterialTheme.typography.bodySmall,
                color = tokens.colors.textSecondary,
            )
        } else {
            OutlinedButton(
                onClick = {
                    val n = InGameBridge.reloadCheatsLive()
                    onStatus(if (n >= 0) "Cheats reloaded ($n active)." else "Cheat reload unavailable.")
                    onChanged()
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(6.dp))
                Text("Reload Active Cheats")
            }
            snap.cheats.forEach { entry ->
                if (entry.isLabel) {
                    Text(
                        text = entry.name,
                        style = MaterialTheme.typography.labelLarge,
                        color = tokens.colors.accent,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                } else {
                    DrawerSwitchRow(
                        title = entry.name,
                        subtitle = if (entry.isMaster) "Master code (always active)" else entry.section,
                        checked = entry.enabled,
                        enabled = !entry.isMaster,
                        onCheckedChange = {
                            InGameBridge.setCheatLive(context, snap.titleId, entry.key, it)
                            onChanged()
                        },
                    )
                }
            }
        }
    }

    // Amiibo NFC
    DrawerCard("Amiibo NFC") {
        Text("When game scans for Amiibo", style = MaterialTheme.typography.labelMedium, color = tokens.colors.textSecondary)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            InGameBridge.AMIIBO_WHEN_LABELS.forEachIndexed { idx, label ->
                FilterChip(
                    selected = snap.amiiboWhenIndex == idx,
                    onClick = {
                        InGameBridge.setAmiiboWhenLive(context, idx)
                        onChanged()
                    },
                    label = { Text(label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = tokens.colors.accent.copy(alpha = 0.22f),
                        selectedLabelColor = tokens.colors.accent,
                    ),
                )
            }
        }
        if (snap.amiiboOwned.isEmpty()) {
            Text(
                text = "No Amiibo tags added yet. Import .bin files in Launcher Settings → Amiibo.",
                style = MaterialTheme.typography.bodySmall,
                color = tokens.colors.textSecondary,
            )
        } else {
            Text(
                text = "${snap.amiiboOwned.size} Amiibo tag(s) ready in library",
                style = MaterialTheme.typography.bodySmall,
                color = tokens.colors.textSecondary,
            )
            snap.amiiboOwned.take(12).forEach { tag ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = tag.name,
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.colors.textPrimary,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (tag.hasGameData) {
                        Text(
                            text = "Saved data",
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.colors.accent,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GeneralTabContent(
    snap: InGameSnapshot,
    actions: InGameHostActions,
    panelSize: Int,
    onPanelSizeChange: (Int) -> Unit,
    onTogglePause: () -> Unit,
    onToggleMute: () -> Unit,
    onScreenshot: () -> Unit,
    onBackupSave: () -> Unit,
    onShareLog: () -> Unit,
    onExit: () -> Unit,
    onChanged: () -> Unit,
) {
    val context = LocalContext.current
    val tokens = LocalPeanutsTheme.current

    DrawerCard("Game") {
        DrawerActionRow(
            icon = if (snap.paused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
            label = if (snap.paused) "Resume the game" else "Pause the game",
            highlighted = snap.paused,
            onClick = onTogglePause,
        )
        DrawerActionRow(
            icon = if (snap.audioMuted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
            label = if (snap.audioMuted) "Unmute audio" else "Mute audio",
            highlighted = snap.audioMuted,
            onClick = onToggleMute,
        )
        DrawerActionRow(
            icon = Icons.Filled.CameraAlt,
            label = "Take screenshot",
            onClick = onScreenshot,
        )
        DrawerActionRow(
            icon = Icons.Filled.Save,
            label = "Backup save",
            onClick = onBackupSave,
        )
        DrawerActionRow(
            icon = Icons.Filled.Share,
            label = "Share run log",
            onClick = onShareLog,
        )
    }

    DrawerCard("Panel Size") {
        val sizes = listOf("Small", "Normal", "Large")
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            sizes.forEachIndexed { idx, label ->
                val selected = panelSize == idx
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                        .clickable { onPanelSizeChange(idx) },
                    shape = RoundedCornerShape(8.dp),
                    color = if (selected) tokens.colors.accent else tokens.colors.surface,
                    border = BorderStroke(
                        1.dp,
                        if (selected) tokens.colors.accent else tokens.colors.borderSubtle,
                    ),
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) Color.Black else tokens.colors.textPrimary,
                        )
                    }
                }
            }
        }
    }

    DrawerCard("Runtime") {
        DrawerSwitchRow(
            title = "Pause on return",
            subtitle = "Stay paused when returning from background",
            checked = snap.pauseOnReturn,
            onCheckedChange = {
                InGameBridge.setPauseOnReturnLive(context, snap.titleId, it)
                onChanged()
            },
        )
        DrawerDivider()
        DrawerSwitchRow(
            title = "Pin CPU threads",
            subtitle = "Keep heavy game threads on fast cores",
            checked = snap.pinThreads,
            onCheckedChange = {
                InGameBridge.setPinThreadsLive(context, snap.titleId, it)
                onChanged()
            },
        )
        DrawerDivider()
        DrawerSwitchRow(
            title = "Auto-rotate screen",
            subtitle = "Off locks landscape on phones",
            checked = snap.rotationAuto,
            onCheckedChange = {
                InGameBridge.setRotationAutoLive(context, it, actions)
                onChanged()
            },
        )
        DrawerDivider()
        DrawerSwitchRow(
            title = "Live engine log",
            subtitle = "Show scrolling runtime log over the game",
            checked = snap.liveLog,
            onCheckedChange = {
                InGameBridge.setLiveLogLive(context, it, actions)
                onChanged()
            },
        )
    }

    DrawerCard("Session") {
        DrawerActionRow(
            icon = Icons.Filled.ExitToApp,
            label = "Stop the game",
            danger = true,
            onClick = onExit,
        )
        DrawerActionRow(
            icon = Icons.Filled.PlayArrow,
            label = "Back to the game",
            onClick = { actions.closeDrawer() },
        )
    }
}

@Composable
private fun DrawerActionRow(
    icon: ImageVector,
    label: String,
    highlighted: Boolean = false,
    danger: Boolean = false,
    onClick: () -> Unit,
) {
    val tokens = LocalPeanutsTheme.current
    val bg = when {
        danger -> tokens.colors.statusError.copy(alpha = 0.16f)
        highlighted -> tokens.colors.accent.copy(alpha = 0.22f)
        else -> tokens.colors.surface
    }
    val fg = when {
        danger -> tokens.colors.statusError
        highlighted -> tokens.colors.accent
        else -> tokens.colors.textPrimary
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 42.dp)
            .clickable(onClick = onClick),
        color = bg,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(
            1.dp,
            if (danger) tokens.colors.statusError.copy(alpha = 0.45f)
            else if (highlighted) tokens.colors.accent.copy(alpha = 0.5f)
            else tokens.colors.borderSubtle,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(icon, contentDescription = label, tint = fg, modifier = Modifier.size(18.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun DrawerCard(
    title: String,
    content: @Composable () -> Unit,
) {
    val tokens = LocalPeanutsTheme.current
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = tokens.colors.accent,
            fontWeight = FontWeight.SemiBold,
        )
        content()
        Spacer(Modifier.height(2.dp))
        HorizontalDivider(color = tokens.colors.borderSubtle.copy(alpha = 0.45f))
    }
}

@Composable
private fun DrawerSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) {
    val tokens = LocalPeanutsTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 42.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = if (enabled) tokens.colors.textPrimary else tokens.colors.textSecondary,
                fontWeight = FontWeight.Medium,
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.colors.textSecondary,
                )
            }
        }
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.Black,
                checkedTrackColor = tokens.colors.accent,
            ),
        )
    }
}

@Composable
private fun DrawerSliderRow(
    title: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
) {
    val tokens = LocalPeanutsTheme.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = tokens.colors.textPrimary)
            Text(valueText, style = MaterialTheme.typography.labelMedium, color = tokens.colors.accent)
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = tokens.colors.accent,
                activeTrackColor = tokens.colors.accent,
            ),
        )
    }
}

@Composable
private fun DrawerDivider() {
    val tokens = LocalPeanutsTheme.current
    HorizontalDivider(color = tokens.colors.borderSubtle.copy(alpha = 0.5f))
}

package dev.nxnative.android.ui.screens

import androidx.compose.material3.OutlinedTextField
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.nxnative.android.GraphicsBridge
import dev.nxnative.android.GraphicsSettingsSnapshot
import dev.nxnative.android.OnlineDriverAsset
import dev.nxnative.android.ui.theme.LocalPeanutsTheme
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun GraphicsSettingsScreen(
    titleId: String,
    refreshTick: Int,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onOpenGpuDriver: () -> Unit,
    onOpenOverlay: () -> Unit,
    onPickLsfgDll: () -> Unit,
) {
    val context = LocalContext.current
    val tokens = LocalPeanutsTheme.current
    val topBarInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    val bottomPad = contentPadding.calculateBottomPadding() + 24.dp

    var localTick by remember { mutableIntStateOf(0) }
    val snap = remember(titleId, refreshTick, localTick) {
        GraphicsBridge.load(context, titleId)
    }
    var advancedExpanded by rememberSaveable { mutableStateOf(false) }

    fun reload() {
        localTick++
    }

    val enabledMetrics = snap.overlayItems.values.count { it }
    val overlaySummary = if (snap.overlayEnabled) {
        "On · $enabledMetrics of ${snap.overlayItems.size} metrics"
    } else {
        "Off"
    }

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
            title = { Text("Graphics", style = MaterialTheme.typography.titleLarge) },
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = bottomPad),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Top quick-access sub-pages: GPU Driver & Performance Overlay
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = tokens.colors.surface,
                    border = BorderStroke(1.dp, tokens.colors.borderSubtle),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        GfxSubPageRow(
                            icon = Icons.Filled.Memory,
                            title = "GPU Driver",
                            subtitle = snap.activeDriverLabel,
                            onClick = onOpenGpuDriver,
                        )
                        HorizontalDivider(
                            color = tokens.colors.borderSubtle.copy(alpha = 0.65f),
                            modifier = Modifier.padding(start = 66.dp),
                        )
                        GfxSubPageRow(
                            icon = Icons.Filled.Speed,
                            title = "Performance Overlay (HUD)",
                            subtitle = overlaySummary,
                            onClick = onOpenOverlay,
                        )
                    }
                }

                // 1. Resolution & Scaling
                GfxSectionCard(title = "Resolution & Scaling") {
                    if (snap.showConsoleMode) {
                        if (snap.consoleModeFixedText != null) {
                            GfxStaticNoteRow("Console Mode", snap.consoleModeFixedText)
                        } else {
                            GfxChoiceGroup(
                                title = "Console Mode",
                                subtitle = snap.consoleModeNote ?: "Docked renders up to 1080p; Handheld up to 720p (lighter on GPU). Next start.",
                                options = listOf("Docked", "Handheld"),
                                selectedIndex = snap.consoleModeIndex,
                                onSelect = {
                                    GraphicsBridge.setConsoleMode(context, titleId, it)
                                    reload()
                                },
                            )
                        }
                        GfxDivider()
                    }

                    GfxChoiceGroup(
                        title = "Resolution Scale",
                        subtitle = "Internal render target multiplier. Above 1x is sharper and heavier; below 1x is faster. Next start.",
                        options = GraphicsBridge.RES_SCALE_LABELS,
                        selectedIndex = GraphicsBridge.RES_SCALE_QUARTERS.indexOf(snap.resScaleQuarters).coerceAtLeast(2),
                        onSelect = { idx ->
                            GraphicsBridge.setResScale(context, titleId, GraphicsBridge.RES_SCALE_QUARTERS[idx])
                            reload()
                        },
                    )

                    if (snap.resPresets.isNotEmpty()) {
                        GfxDivider()
                        Text(
                            "Resolution Preset",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = tokens.colors.textPrimary,
                        )
                        Text(
                            "Window and 3D scene scale together for this game profile.",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.colors.textSecondary,
                        )
                        snap.resPresets.forEach { preset ->
                            GfxRadioRow(
                                label = preset.label,
                                detail = preset.detail,
                                selected = snap.selectedResPresetId == preset.id,
                                onClick = {
                                    GraphicsBridge.setResPreset(context, titleId, preset.id)
                                    reload()
                                },
                            )
                        }
                    }

                    if (snap.showDrs) {
                        GfxDivider()
                        GfxChoiceGroup(
                            title = "Dynamic Resolution (DRS)",
                            subtitle = "Minimum dynamic resolution floor. Applies live.",
                            options = snap.drsNames,
                            selectedIndex = snap.drsIndex,
                            onSelect = { idx ->
                                GraphicsBridge.setDrs(context, titleId, idx)
                                reload()
                            },
                        )
                    }
                }

                // 2. Upscaling, Sharpening & Filters
                GfxSectionCard(title = "Upscaling, Sharpening & Filters") {
                    Text(
                        if (snap.isDlssStandin) "Upscaler (DLSS Stand-in)" else "Upscaler",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = tokens.colors.textPrimary,
                    )
                    Text(
                        "Applies live during gameplay.",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.colors.textSecondary,
                    )
                    snap.upscalerModes.forEachIndexed { idx, label ->
                        GfxRadioRow(
                            label = label,
                            selected = snap.upscalerIndex == idx,
                            onClick = {
                                GraphicsBridge.setUpscaler(context, titleId, idx)
                                reload()
                            },
                        )
                    }

                    if (snap.showSharpness) {
                        GfxDivider()
                        GfxChoiceGroup(
                            title = snap.sharpnessTitle,
                            subtitle = "RCAS sharpening intensity. Applies live.",
                            options = snap.sharpnessNames,
                            selectedIndex = snap.sharpnessIndex,
                            onSelect = { idx ->
                                GraphicsBridge.setSharpness(context, titleId, idx)
                                reload()
                            },
                        )
                    }

                    if (snap.showMotionClarity) {
                        GfxDivider()
                        GfxChoiceGroup(
                            title = "Motion Clarity",
                            subtitle = "Steadier on the left, less ghosting on the right. Applies live.",
                            options = snap.motionClarityNames,
                            selectedIndex = snap.motionClarityIndex,
                            onSelect = { idx ->
                                GraphicsBridge.setMotionClarity(context, titleId, idx)
                                reload()
                            },
                        )
                    }

                    GfxDivider()
                    Text(
                        "CRT / Retro Filter",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = tokens.colors.textPrimary,
                    )
                    Text(
                        "Post-process scanline, CRT, or handheld LCD look. Applies live.",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.colors.textSecondary,
                    )
                    snap.crtModes.forEachIndexed { idx, label ->
                        GfxRadioRow(
                            label = label,
                            selected = snap.crtIndex == idx,
                            onClick = {
                                GraphicsBridge.setCrtMode(context, titleId, idx)
                                reload()
                            },
                        )
                    }
                }

                // 3. Frame Rate & Frame Generation
                GfxSectionCard(title = "Frame Rate & Frame Generation") {
                    if (snap.fpsChoices.isNotEmpty()) {
                        GfxChoiceGroup(
                            title = "Frame Rate Cap",
                            subtitle = "Filtered automatically for this game profile and your display's refresh rate.",
                            options = snap.fpsChoices.map { snap.fpsLabels[it] ?: "$it fps" },
                            selectedIndex = snap.fpsChoices.indexOf(snap.selectedFps).coerceAtLeast(0),
                            onSelect = { idx ->
                                GraphicsBridge.setFpsCap(context, titleId, snap.fpsChoices[idx])
                                reload()
                            },
                        )
                    }

                    if (snap.showDecouple) {
                        GfxDivider()
                        GfxToggleRow(
                            title = "Full Speed at Low FPS",
                            subtitle = "Decouple game speed when frame rate drops below target. Applies live.",
                            checked = snap.decoupleEnabled,
                            onCheckedChange = {
                                GraphicsBridge.setDecouple(context, titleId, it)
                                reload()
                            },
                        )
                    }

                    if (snap.showHold60) {
                        GfxDivider()
                        GfxToggleRow(
                            title = "Hold 60 FPS",
                            subtitle = "Keep whole-step games at one step per frame at 60 fps. Applies live.",
                            checked = snap.hold60Enabled,
                            onCheckedChange = {
                                GraphicsBridge.setHold60(context, titleId, it)
                                reload()
                            },
                        )
                    }

                    if (snap.lsfgSupported) {
                        GfxDivider()
                        GfxToggleRow(
                            title = "Frame Generation (LSFG)",
                            subtitle = if (snap.lsfgDllPresent) {
                                "Lossless.dll ready. Generates intermediate frames live."
                            } else {
                                "Requires your own Lossless.dll file."
                            },
                            checked = snap.lsfgEnabled,
                            onCheckedChange = {
                                GraphicsBridge.setLsfgEnabled(context, it)
                                reload()
                            },
                        )

                        if (snap.lsfgEnabled || !snap.lsfgDllPresent) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = snap.lsfgDllNote.ifBlank { "No Lossless.dll selected yet." },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (snap.lsfgDllPresent) tokens.colors.statusReady else tokens.colors.statusWarning,
                            )
                            OutlinedButton(
                                onClick = onPickLsfgDll,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(Icons.Filled.FolderOpen, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(if (snap.lsfgDllPresent) "Change Lossless.dll" else "Select Lossless.dll")
                            }
                        }

                        if (snap.lsfgEnabled) {
                            Spacer(Modifier.height(6.dp))
                            GfxChoiceGroup(
                                title = "Multiplier",
                                subtitle = "Generated frames per game frame.",
                                options = GraphicsBridge.LSFG_MULTS.map { "${it}x" },
                                selectedIndex = GraphicsBridge.LSFG_MULTS.indexOf(snap.lsfgMultiplier).coerceAtLeast(0),
                                onSelect = { idx ->
                                    GraphicsBridge.setLsfgMultiplier(context, GraphicsBridge.LSFG_MULTS[idx])
                                    reload()
                                },
                            )
                            Spacer(Modifier.height(6.dp))
                            GfxChoiceGroup(
                                title = "Target FPS",
                                subtitle = "Fixed multiplier or adaptive target frame rate.",
                                options = GraphicsBridge.LSFG_TARGETS.map { if (it == 0) "Fixed" else "$it fps" },
                                selectedIndex = GraphicsBridge.LSFG_TARGETS.indexOf(snap.lsfgTarget).coerceAtLeast(0),
                                onSelect = { idx ->
                                    GraphicsBridge.setLsfgTarget(context, GraphicsBridge.LSFG_TARGETS[idx])
                                    reload()
                                },
                            )
                            Spacer(Modifier.height(6.dp))
                            GfxChoiceGroup(
                                title = "Flow Scale",
                                subtitle = "Motion estimation resolution (lower = faster on GPU).",
                                options = GraphicsBridge.LSFG_FLOWS.map { "$it%" },
                                selectedIndex = GraphicsBridge.LSFG_FLOWS.indexOf(snap.lsfgFlow).coerceAtLeast(1),
                                onSelect = { idx ->
                                    GraphicsBridge.setLsfgFlow(context, GraphicsBridge.LSFG_FLOWS[idx])
                                    reload()
                                },
                            )
                        }
                    }
                }

                // 4. Display & Screen
                GfxSectionCard(title = "Display & Screen") {
                    GfxChoiceGroup(
                        title = "Display Fit",
                        subtitle = "Keep original aspect ratio or stretch to fill the screen. Next start.",
                        options = listOf("Fit (Keep Aspect)", "Stretch to Screen"),
                        selectedIndex = if (snap.stretchToScreen) 1 else 0,
                        onSelect = { idx ->
                            GraphicsBridge.setStretch(context, titleId, idx == 1)
                            reload()
                        },
                    )
                    GfxDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Picture Size",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = tokens.colors.textPrimary,
                            )
                            Text(
                                "Shrink the game viewport (50%–100%). Next start.",
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.colors.textSecondary,
                            )
                        }
                        Text(
                            "${snap.pictureSizePct}%",
                            style = MaterialTheme.typography.labelLarge,
                            color = tokens.colors.accent,
                        )
                    }
                    Slider(
                        value = snap.pictureSizePct.toFloat(),
                        onValueChange = { v ->
                            val snapped = ((v / 5f).roundToInt() * 5).coerceIn(50, 100)
                            if (snapped != snap.pictureSizePct) {
                                GraphicsBridge.setPictureSize(context, titleId, snapped)
                                reload()
                            }
                        },
                        valueRange = 50f..100f,
                        steps = 9,
                        colors = SliderDefaults.colors(
                            thumbColor = tokens.colors.accent,
                            activeTrackColor = tokens.colors.accent,
                        ),
                    )

                    if (snap.aspectChoices.isNotEmpty()) {
                        GfxDivider()
                        val opts = listOf("Default (16:9)") + snap.aspectChoices
                        val curIdx = snap.selectedAspect?.let { opts.indexOf(it) }?.takeIf { it >= 0 } ?: 0
                        GfxChoiceGroup(
                            title = "Aspect Ratio",
                            subtitle = "Profile-supported aspect ratios. Next start.",
                            options = opts,
                            selectedIndex = curIdx,
                            onSelect = { idx ->
                                GraphicsBridge.setAspect(context, titleId, if (idx == 0) null else opts[idx])
                                reload()
                            },
                        )
                    }

                    GfxDivider()
                    GfxToggleRow(
                        title = "Auto Rotation",
                        subtitle = "Follow device orientation automatically instead of locking landscape. Next start.",
                        checked = snap.rotationAuto,
                        onCheckedChange = {
                            GraphicsBridge.setRotationAuto(context, it)
                            reload()
                        },
                    )
                }

                // 5. Advanced Graphics (Collapsible)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = tokens.colors.surface,
                    border = BorderStroke(1.dp, tokens.colors.borderSubtle),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { advancedExpanded = !advancedExpanded }
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Advanced Graphics",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = tokens.colors.accent,
                                )
                                Text(
                                    "Vulkan pipelines, GPU timing, render passes, RAM saver, and profile tweaks",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.colors.textSecondary,
                                )
                            }
                            Icon(
                                imageVector = if (advancedExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                contentDescription = if (advancedExpanded) "Collapse" else "Expand",
                                tint = tokens.colors.textSecondary,
                            )
                        }

                        AnimatedVisibility(visible = advancedExpanded) {
                            Column(
                                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                GfxDivider()
                                GfxToggleRow(
                                    title = "Background Shader Pipelines",
                                    subtitle = "Compile Vulkan pipelines asynchronously to reduce stutter. Next start.",
                                    checked = snap.psoAsync,
                                    onCheckedChange = {
                                        GraphicsBridge.setPsoAsync(context, titleId, it)
                                        reload()
                                    },
                                )
                                GfxDivider()
                                val gpuTsLabels = listOf("Auto", "Segment", "Submission")
                                val gpuTsKeys = listOf("auto", "segment", "submission")
                                GfxChoiceGroup(
                                    title = "GPU Timing",
                                    subtitle = "Vulkan timestamp query mode for NVN GPU timing. Next start.",
                                    options = gpuTsLabels,
                                    selectedIndex = gpuTsKeys.indexOf(snap.gpuTsMode).coerceAtLeast(0),
                                    onSelect = { idx ->
                                        GraphicsBridge.setGpuTs(context, titleId, gpuTsKeys[idx])
                                        reload()
                                    },
                                )
                                GfxDivider()
                                GfxToggleRow(
                                    title = "Instanced Draws",
                                    subtitle = "Enable Vulkan instanced draw path. Next start.",
                                    checked = snap.instancedDraws,
                                    onCheckedChange = {
                                        GraphicsBridge.setInstancedDraws(context, titleId, it)
                                        reload()
                                    },
                                )
                                GfxDivider()
                                GfxToggleRow(
                                    title = "Classic Render Passes",
                                    subtitle = "Use classic Vulkan render passes instead of dynamic rendering. Next start.",
                                    checked = snap.classicPasses,
                                    onCheckedChange = {
                                        GraphicsBridge.setClassicPasses(context, titleId, it)
                                        reload()
                                    },
                                )
                                GfxDivider()
                                GfxToggleRow(
                                    title = "RAM Saver (Shader & Texture Pools)",
                                    subtitle = "Back shader and texture memory pools on cache storage to lower RAM use. Next start.",
                                    checked = snap.ramSaver,
                                    onCheckedChange = {
                                        GraphicsBridge.setRamSaver(context, titleId, it)
                                        reload()
                                    },
                                )

                                if (snap.showFullVegetation) {
                                    GfxDivider()
                                    GfxToggleRow(
                                        title = "Full Vegetation Detail",
                                        subtitle = "Keep full mesh vegetation density (off improves performance). Next start.",
                                        checked = snap.fullVegetation,
                                        onCheckedChange = {
                                            GraphicsBridge.setFullVegetation(context, titleId, it)
                                            reload()
                                        },
                                    )
                                }

                                if (snap.showSkipLayers) {
                                    GfxDivider()
                                    GfxToggleRow(
                                        title = "Speedhack: Skip Hidden Layers",
                                        subtitle = "Drop profile-marked hidden shader layers for extra speed. Next start.",
                                        checked = snap.skipLayers,
                                        onCheckedChange = {
                                            GraphicsBridge.setSkipLayers(context, titleId, it)
                                            reload()
                                        },
                                    )
                                }

                                snap.profileOptions.forEach { opt ->
                                    GfxDivider()
                                    GfxToggleRow(
                                        title = opt.label,
                                        subtitle = opt.description.ifBlank { "Game profile option (${opt.env}). Next start." },
                                        checked = opt.enabled,
                                        onCheckedChange = {
                                            GraphicsBridge.setProfileOption(context, titleId, opt.env, it)
                                            reload()
                                        },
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun GpuDriverSettingsScreen(
    titleId: String,
    refreshTick: Int,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onInstallLocalZip: () -> Unit,
    onDriversChanged: () -> Unit,
) {
    val context = LocalContext.current
    val tokens = LocalPeanutsTheme.current
    val scope = rememberCoroutineScope()
    val topBarInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    val bottomPad = contentPadding.calculateBottomPadding() + 24.dp

    var localTick by remember { mutableIntStateOf(0) }
    val snap = remember(titleId, refreshTick, localTick) {
        GraphicsBridge.load(context, titleId)
    }

    var selectedRepo by rememberSaveable { mutableStateOf("") } // "" = All
    var onlineDrivers by remember { mutableStateOf<List<OnlineDriverAsset>>(emptyList()) }
    var isFetchingOnline by remember { mutableStateOf(false) }
    var onlineError by remember { mutableStateOf<String?>(null) }
    var installingAssetName by remember { mutableStateOf<String?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var releaseSearch by rememberSaveable { mutableStateOf("") }

    fun reload() {
        localTick++
        onDriversChanged()
    }

    fun fetchOnline() {
        scope.launch {
            isFetchingOnline = true
            onlineError = null
            val res = GraphicsBridge.fetchOnlineDrivers(selectedRepo.ifBlank { null })
            isFetchingOnline = false
            res.onSuccess { list ->
                onlineDrivers = list
                if (list.isEmpty()) onlineError = "No .zip driver releases found."
            }.onFailure { err ->
                onlineError = err.message ?: "Failed to fetch releases."
            }
        }
    }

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
            title = { Text("GPU Driver", style = MaterialTheme.typography.titleLarge) },
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = bottomPad),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (!statusMessage.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = tokens.colors.surfaceElevated,
                        border = BorderStroke(1.dp, tokens.colors.accent.copy(alpha = 0.5f)),
                    ) {
                        Text(
                            text = statusMessage!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.colors.textPrimary,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }

                // Installed Drivers Card
                GfxSectionCard(title = "Installed Drivers") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                "Active: ${snap.activeDriverLabel}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = tokens.colors.textPrimary,
                            )
                            Text(
                                "Applies on next game start (triggers Preparing Shaders on first run)",
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.colors.textSecondary,
                            )
                        }
                        if (snap.selectedDriverFolder != null) {
                            OutlinedButton(
                                onClick = {
                                    GraphicsBridge.selectDriver(context, titleId, null)
                                    statusMessage = "Reset to System Default driver."
                                    reload()
                                },
                            ) {
                                Text("Reset to System")
                            }
                        }
                    }
                    GfxRadioRow(
                        label = "System Default",
                        detail = "Use your device's built-in Vulkan driver",
                        selected = snap.selectedDriverFolder == null,
                        onClick = {
                            GraphicsBridge.selectDriver(context, titleId, null)
                            statusMessage = "Selected System Default driver."
                            reload()
                        },
                    )

                    snap.installedDrivers.forEach { drv ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    GraphicsBridge.selectDriver(context, titleId, drv.folderName)
                                    statusMessage = "Selected ${drv.label}."
                                    reload()
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = snap.selectedDriverFolder == drv.folderName,
                                onClick = {
                                    GraphicsBridge.selectDriver(context, titleId, drv.folderName)
                                    statusMessage = "Selected ${drv.label}."
                                    reload()
                                },
                                colors = RadioButtonDefaults.colors(selectedColor = tokens.colors.accent),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    drv.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = tokens.colors.textPrimary,
                                )
                                if (!drv.problemNote.isNullOrBlank()) {
                                    Text(
                                        drv.problemNote,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = tokens.colors.statusWarning,
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    GraphicsBridge.removeDriver(context, titleId, drv.folderName)
                                    statusMessage = "Removed ${drv.label}."
                                    reload()
                                },
                            ) {
                                Icon(
                                    Icons.Filled.Delete,
                                    contentDescription = "Remove driver",
                                    tint = tokens.colors.textSecondary,
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = onInstallLocalZip,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Filled.FolderOpen, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Install Local Turnip / Vulkan Driver (.zip)")
                    }
                }

                // Online GPU Driver Downloader Card
                GfxSectionCard(title = "Download GPU Driver (Online)") {
                    Text(
                        "Fetch latest Turnip (Adreno) and PanVK (Mali) driver releases directly from GitHub.",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.colors.textSecondary,
                    )

                    val repoLabels = listOf("" to "All") + GraphicsBridge.ONLINE_DRIVER_REPOS.map {
                        it to GraphicsBridge.repoDisplayName(it)
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        repoLabels.forEach { (repoKey, label) ->
                            FilterChip(
                                selected = selectedRepo == repoKey,
                                onClick = { selectedRepo = repoKey },
                                label = { Text(label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = tokens.colors.accent.copy(alpha = 0.2f),
                                    selectedLabelColor = tokens.colors.accent,
                                ),
                            )
                        }
                    }

                    Button(
                        onClick = { fetchOnline() },
                        enabled = !isFetchingOnline && installingAssetName == null,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = tokens.colors.accent,
                            contentColor = Color.Black,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (isFetchingOnline) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = Color.Black,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Loading Releases…")
                        } else {
                            Icon(Icons.Filled.CloudDownload, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(if (onlineDrivers.isEmpty()) "Fetch Available Drivers" else "Refresh Releases")
                        }
                    }

                    if (!onlineError.isNullOrBlank()) {
                        Text(
                            text = onlineError!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.colors.statusError,
                        )
                    }

                    val releaseGroups = onlineDrivers.take(40).groupBy { it.repoName to it.releaseTag }.entries.toList()
                    releaseGroups.forEachIndexed { relIdx, (relKey, relAssets) ->
                        if (relIdx > 0) {
                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = 8.dp),
                                thickness = 1.dp,
                                color = tokens.colors.borderSubtle,
                            )
                        }
                        Text(
                            text = listOf(relKey.first, relKey.second)
                                .filter { it.isNotBlank() }
                                .joinToString(" · "),
                            style = MaterialTheme.typography.labelMedium,
                            color = tokens.colors.accent,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(top = 2.dp, bottom = 4.dp),
                        )
                        relAssets.forEach { asset ->
                            val isInstallingThis = installingAssetName == asset.assetName
                            val sizeMb = if (asset.sizeBytes > 0) {
                                String.format(java.util.Locale.US, "%.1f MB", asset.sizeBytes / (1024.0 * 1024.0))
                            } else {
                                ""
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                    Text(
                                        text = asset.assetName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = tokens.colors.textPrimary,
                                    )
                                    if (sizeMb.isNotBlank()) {
                                        Text(
                                            text = sizeMb,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = tokens.colors.textSecondary,
                                        )
                                    }
                                }
                                OutlinedButton(
                                    enabled = installingAssetName == null,
                                    onClick = {
                                        scope.launch {
                                            installingAssetName = asset.assetName
                                            statusMessage = "Downloading ${asset.assetName}…"
                                            val res = GraphicsBridge.downloadAndInstallDriver(context, titleId, asset)
                                            installingAssetName = null
                                            res.onSuccess { installedLabel ->
                                                statusMessage = "Installed and selected: $installedLabel"
                                                reload()
                                            }.onFailure { err ->
                                                statusMessage = "Install failed: ${err.message}"
                                            }
                                        }
                                    },
                                ) {
                                    if (isInstallingThis) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                            color = tokens.colors.accent,
                                        )
                                    } else {
                                        Text("Install")
                                    }
                                }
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
fun OverlaySettingsScreen(
    titleId: String,
    refreshTick: Int,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val tokens = LocalPeanutsTheme.current
    val topBarInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    val bottomPad = contentPadding.calculateBottomPadding() + 24.dp

    var localTick by remember { mutableIntStateOf(0) }
    val snap = remember(titleId, refreshTick, localTick) {
        GraphicsBridge.load(context, titleId)
    }

    fun reload() {
        localTick++
    }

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
            title = { Text("Performance Overlay", style = MaterialTheme.typography.titleLarge) },
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = bottomPad),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                GfxSectionCard(title = "HUD Overlay") {
                    GfxToggleRow(
                        title = "Show On-Screen Overlay",
                        subtitle = "Draws telemetry directly into the game presentation. Applies live.",
                        checked = snap.overlayEnabled,
                        onCheckedChange = {
                            GraphicsBridge.setOverlayEnabled(context, it)
                            reload()
                        },
                    )
                }

                GfxSectionCard(title = "HUD Style & Position") {
                    val currentStyle = remember(localTick, refreshTick) { GraphicsBridge.hudStyle(context) }
                    val currentCorner = remember(localTick, refreshTick) { GraphicsBridge.hudCorner(context) }
                    Text(
                        "Layout Style",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.colors.textSecondary,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        listOf("table" to "Full Table", "pill" to "Compact 1-Line Pill", "classic" to "Classic").forEach { (key, label) ->
                            FilterChip(
                                selected = currentStyle == key,
                                enabled = snap.overlayEnabled,
                                onClick = {
                                    GraphicsBridge.setHudStyle(context, key)
                                    reload()
                                },
                                label = { Text(label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = tokens.colors.accent.copy(alpha = 0.2f),
                                    selectedLabelColor = tokens.colors.accent,
                                ),
                            )
                        }
                    }
                    GfxDivider()
                    Text(
                        "Screen Position",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.colors.textSecondary,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        listOf(
                            "tl" to "Top-Left",
                            "tc" to "Top-Center",
                            "tr" to "Top-Right",
                            "bl" to "Bottom-Left",
                            "bc" to "Bottom-Center",
                            "br" to "Bottom-Right",
                        ).forEach { (key, label) ->
                            FilterChip(
                                selected = currentCorner == key,
                                enabled = snap.overlayEnabled,
                                onClick = {
                                    GraphicsBridge.setHudCorner(context, key)
                                    reload()
                                },
                                label = { Text(label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = tokens.colors.accent.copy(alpha = 0.2f),
                                    selectedLabelColor = tokens.colors.accent,
                                ),
                            )
                        }
                    }
                }

                GfxSectionCard(title = "Visible Metrics") {
                    GraphicsBridge.OVERLAY_METRIC_DEFS.forEachIndexed { idx, (key, label, desc) ->
                        if (idx > 0) GfxDivider()
                        GfxToggleRow(
                            title = label,
                            subtitle = desc,
                            checked = snap.overlayItems[key] ?: true,
                            enabled = snap.overlayEnabled,
                            onCheckedChange = {
                                GraphicsBridge.setOverlayMetric(context, key, it)
                                reload()
                            },
                        )
                    }
                }
            }
        }
    }
}

// ---- Shared Graphics UI Primitives ----

@Composable
private fun GfxSubPageRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    val tokens = LocalPeanutsTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = tokens.colors.surfaceElevated,
            modifier = Modifier.size(38.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = tokens.colors.accent, modifier = Modifier.size(20.dp))
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = tokens.colors.textPrimary,
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = tokens.colors.textSecondary,
            )
        }
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = tokens.colors.textSecondary,
        )
    }
}

@Composable
private fun GfxSectionCard(
    title: String,
    content: @Composable () -> Unit,
) {
    val tokens = LocalPeanutsTheme.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = tokens.colors.surface,
        border = BorderStroke(1.dp, tokens.colors.borderSubtle),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = tokens.colors.accent)
            content()
        }
    }
}

@Composable
private fun GfxDivider() {
    val tokens = LocalPeanutsTheme.current
    HorizontalDivider(
        color = tokens.colors.borderSubtle.copy(alpha = 0.55f),
        modifier = Modifier.padding(vertical = 4.dp),
    )
}

@Composable
private fun GfxToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) {
    val tokens = LocalPeanutsTheme.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyMedium,
                color = if (enabled) tokens.colors.textPrimary else tokens.colors.textSecondary,
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = tokens.colors.textSecondary,
            )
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GfxChoiceGroup(
    title: String,
    subtitle: String,
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    val tokens = LocalPeanutsTheme.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = tokens.colors.textPrimary,
        )
        if (subtitle.isNotBlank()) {
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = tokens.colors.textSecondary,
            )
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            options.forEachIndexed { idx, label ->
                FilterChip(
                    selected = idx == selectedIndex,
                    onClick = { onSelect(idx) },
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

@Composable
private fun GfxRadioRow(
    label: String,
    detail: String? = null,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val tokens = LocalPeanutsTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(
            selected = selected,
            onClick = onClick,
            colors = RadioButtonDefaults.colors(selectedColor = tokens.colors.accent),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = tokens.colors.textPrimary)
            if (!detail.isNullOrBlank()) {
                Text(detail, style = MaterialTheme.typography.bodySmall, color = tokens.colors.textSecondary)
            }
        }
    }
}

@Composable
private fun GfxStaticNoteRow(title: String, note: String) {
    val tokens = LocalPeanutsTheme.current
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = tokens.colors.textPrimary,
        )
        Text(
            note,
            style = MaterialTheme.typography.bodySmall,
            color = tokens.colors.textSecondary,
        )
    }
}

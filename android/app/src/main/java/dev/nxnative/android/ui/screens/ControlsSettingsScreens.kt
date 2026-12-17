package dev.nxnative.android.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.nxnative.android.SettingsBridge
import dev.nxnative.android.ui.theme.LocalPeanutsTheme
import dev.peanuts.controllers.PadSetup
import dev.peanuts.touch.ControllerSettings
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ControlsSettingsScreen(
    titleId: String,
    refreshTick: Int,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onOpenTouchControls: () -> Unit,
    onOpenPhysicalControllers: () -> Unit,
) {
    val context = LocalContext.current
    val tokens = LocalPeanutsTheme.current
    var localTick by remember { mutableIntStateOf(0) }
    val snap = remember(titleId, refreshTick, localTick) {
        SettingsBridge.loadControls(context, titleId)
    }
    var showTouchTune by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding),
    ) {
        TopAppBar(
            title = { Text("Controls", fontWeight = FontWeight.SemiBold) },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = tokens.colors.canvas,
                titleContentColor = tokens.colors.textPrimary,
                navigationIconContentColor = tokens.colors.textPrimary,
            ),
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                CtrlSubPageRow(
                    icon = Icons.Filled.TouchApp,
                    title = "On-Screen Touch Controls",
                    subtitle = "Mode: ${snap.touchModeNames.getOrElse(snap.touchModeIndex) { "Auto" }} • ${snap.touchOpacityPct}% opacity • ${snap.touchScalePct}% scale",
                    onClick = onOpenTouchControls,
                )
            }
            item {
                val padSub = if (snap.connectedPads.isEmpty()) {
                    "No physical controller connected • ${snap.padMapSummary}"
                } else {
                    "${snap.connectedPads.size} connected (${snap.connectedPads.first().name})"
                }
                CtrlSubPageRow(
                    icon = Icons.Filled.Gamepad,
                    title = "Physical Controllers",
                    subtitle = padSub,
                    onClick = onOpenPhysicalControllers,
                )
            }

            item {
                CtrlSectionCard(title = "Haptics & Motion") {
                    CtrlSwitchRow(
                        title = "HD Rumble",
                        subtitle = "Send game vibration to phone or controller",
                        checked = snap.rumbleEnabled,
                        onCheckedChange = {
                            SettingsBridge.setRumble(context, titleId, it)
                            localTick++
                        },
                    )
                    CtrlDivider()
                    Text(
                        "Motion / Gyro Sensitivity",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = tokens.colors.textPrimary,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        snap.motionSensNames.forEachIndexed { idx, label ->
                            FilterChip(
                                selected = snap.motionSensIndex == idx,
                                onClick = {
                                    SettingsBridge.setMotionSens(context, titleId, idx)
                                    localTick++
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
            }

            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = tokens.colors.surface,
                    border = BorderStroke(1.dp, tokens.colors.borderSubtle),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showTouchTune = !showTouchTune },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Touch Feel & Precision",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = tokens.colors.textPrimary,
                                )
                                Text(
                                    "D-pad diagonals, slide, multi-button chords, and contact radius",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.colors.textSecondary,
                                )
                            }
                            Icon(
                                imageVector = if (showTouchTune) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                contentDescription = null,
                                tint = tokens.colors.textSecondary,
                            )
                        }

                        AnimatedVisibility(visible = showTouchTune) {
                            Column(
                                modifier = Modifier.padding(top = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                CtrlDivider()
                                CtrlSwitchRow(
                                    title = "D-Pad Slide",
                                    subtitle = "Allow sliding finger smoothly across D-pad directions",
                                    checked = snap.touchDpadSlide,
                                    onCheckedChange = {
                                        SettingsBridge.setTouchTune(context, snap.touchPair, snap.touchDiagonal, it, snap.touchMethod, snap.touchContact)
                                        localTick++
                                    },
                                )
                                CtrlSliderRow(
                                    title = "D-Pad Diagonal Zone",
                                    valueText = "${snap.touchDiagonal}%",
                                    value = snap.touchDiagonal.toFloat(),
                                    valueRange = 20f..100f,
                                    onValueChange = {
                                        SettingsBridge.setTouchTune(context, snap.touchPair, it.roundToInt(), snap.touchDpadSlide, snap.touchMethod, snap.touchContact)
                                        localTick++
                                    },
                                )
                                CtrlSliderRow(
                                    title = "Button Pair Bridge",
                                    valueText = "${snap.touchPair}%",
                                    value = snap.touchPair.toFloat(),
                                    valueRange = 0f..100f,
                                    onValueChange = {
                                        SettingsBridge.setTouchTune(context, it.roundToInt(), snap.touchDiagonal, snap.touchDpadSlide, snap.touchMethod, snap.touchContact)
                                        localTick++
                                    },
                                )
                                CtrlSliderRow(
                                    title = "Touch Contact Radius",
                                    valueText = "${snap.touchContact}%",
                                    value = snap.touchContact.toFloat(),
                                    valueRange = 50f..150f,
                                    onValueChange = {
                                        SettingsBridge.setTouchTune(context, snap.touchPair, snap.touchDiagonal, snap.touchDpadSlide, snap.touchMethod, it.roundToInt())
                                        localTick++
                                    },
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TouchControlsSettingsScreen(
    titleId: String,
    refreshTick: Int,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val tokens = LocalPeanutsTheme.current
    var localTick by remember { mutableIntStateOf(0) }
    val snap = remember(titleId, refreshTick, localTick) {
        SettingsBridge.loadControls(context, titleId)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding),
    ) {
        TopAppBar(
            title = { Text("On-Screen Touch Controls", fontWeight = FontWeight.SemiBold) },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = tokens.colors.canvas,
                titleContentColor = tokens.colors.textPrimary,
                navigationIconContentColor = tokens.colors.textPrimary,
            ),
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                CtrlSectionCard(title = "Layout Editor") {
                    Text(
                        "Drag buttons and sticks, resize controls, and customize button colors or opacity.",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.colors.textSecondary,
                    )
                    Button(
                        onClick = {
                            val intent = android.content.Intent(
                                context,
                                Class.forName("dev.nxnative.android.TouchEditor"),
                            )
                            if (titleId.isNotBlank()) intent.putExtra("title_id", titleId)
                            context.startActivity(intent)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = tokens.colors.accent,
                            contentColor = tokens.colors.canvas,
                        ),
                    ) {
                        Text("Edit On-Screen Layout", fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            item {
                CtrlSectionCard(title = "Visibility & Appearance") {
                    Text("Display Mode", style = MaterialTheme.typography.bodyMedium, color = tokens.colors.textPrimary)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        snap.touchModeNames.forEachIndexed { idx, label ->
                            FilterChip(
                                selected = snap.touchModeIndex == idx,
                                onClick = {
                                    SettingsBridge.setTouchMode(context, titleId, idx)
                                    localTick++
                                },
                                label = { Text(label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = tokens.colors.accent.copy(alpha = 0.2f),
                                    selectedLabelColor = tokens.colors.accent,
                                ),
                            )
                        }
                    }
                    CtrlDivider()
                    CtrlSliderRow(
                        title = "Opacity",
                        valueText = "${snap.touchOpacityPct}%",
                        value = snap.touchOpacityPct.toFloat(),
                        valueRange = 10f..100f,
                        onValueChange = {
                            SettingsBridge.setTouchOpacityPct(context, titleId, it.roundToInt())
                            localTick++
                        },
                    )
                    CtrlSliderRow(
                        title = "Overall Scale",
                        valueText = "${snap.touchScalePct}%",
                        value = snap.touchScalePct.toFloat(),
                        valueRange = 60f..150f,
                        onValueChange = {
                            SettingsBridge.setTouchScalePct(context, titleId, it.roundToInt())
                            localTick++
                        },
                    )
                    CtrlDivider()
                    Text("Auto-Hide After No Touch", style = MaterialTheme.typography.bodyMedium, color = tokens.colors.textPrimary)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SettingsBridge.HIDE_AFTER_OPTIONS.forEach { sec ->
                            FilterChip(
                                selected = snap.touchHideAfterSec == sec,
                                onClick = {
                                    SettingsBridge.setTouchHideAfter(context, titleId, sec)
                                    localTick++
                                },
                                label = { Text(if (sec == 0) "Off" else "${sec}s") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = tokens.colors.accent.copy(alpha = 0.2f),
                                    selectedLabelColor = tokens.colors.accent,
                                ),
                            )
                        }
                    }
                }
            }

            item {
                CtrlSectionCard(title = "Sticks & Swipe") {
                    Text("Left Stick Mode", style = MaterialTheme.typography.bodyMedium, color = tokens.colors.textPrimary)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SettingsBridge.STICK_MODE_VALUES.forEachIndexed { i, mode ->
                            if (mode == "swipe") return@forEachIndexed
                            FilterChip(
                                selected = snap.leftStickMode.equals(mode, ignoreCase = true),
                                onClick = {
                                    SettingsBridge.setStickMode(context, titleId, false, mode)
                                    localTick++
                                },
                                label = { Text(SettingsBridge.STICK_MODE_LABELS[i]) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = tokens.colors.accent.copy(alpha = 0.2f),
                                    selectedLabelColor = tokens.colors.accent,
                                ),
                            )
                        }
                    }
                    CtrlDivider()
                    Text("Right Stick Mode", style = MaterialTheme.typography.bodyMedium, color = tokens.colors.textPrimary)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SettingsBridge.STICK_MODE_VALUES.forEachIndexed { i, mode ->
                            FilterChip(
                                selected = snap.rightStickMode.equals(mode, ignoreCase = true),
                                onClick = {
                                    SettingsBridge.setStickMode(context, titleId, true, mode)
                                    localTick++
                                },
                                label = { Text(SettingsBridge.STICK_MODE_LABELS[i]) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = tokens.colors.accent.copy(alpha = 0.2f),
                                    selectedLabelColor = tokens.colors.accent,
                                ),
                            )
                        }
                    }
                    CtrlDivider()
                    CtrlSliderRow(
                        title = "Right Stick Swipe Sensitivity",
                        valueText = "${snap.swipeSensPct}%",
                        value = snap.swipeSensPct.toFloat(),
                        valueRange = 25f..300f,
                        onValueChange = {
                            SettingsBridge.setSwipeSensPct(context, titleId, it.roundToInt())
                            localTick++
                        },
                    )
                }
            }

            item {
                CtrlSectionCard(title = "Behavior & Layout Grid") {
                    CtrlSwitchRow(
                        title = "Vibrate on Button Press",
                        subtitle = "Tactile click feedback on virtual buttons",
                        checked = snap.touchHaptics,
                        onCheckedChange = {
                            SettingsBridge.setTouchBool(context, titleId, "haptics", it)
                            localTick++
                        },
                    )
                    CtrlDivider()
                    CtrlSwitchRow(
                        title = "Fit Controls to Screen",
                        subtitle = "Keep controls inside safe margins",
                        checked = snap.touchFitScreen,
                        onCheckedChange = {
                            SettingsBridge.setTouchBool(context, titleId, "fit", it)
                            localTick++
                        },
                    )
                    CtrlDivider()
                    CtrlSwitchRow(
                        title = "Touch Beside Buttons",
                        subtitle = "Send touches outside virtual buttons to the Switch touchscreen",
                        checked = snap.touchBesideButtons,
                        onCheckedChange = {
                            SettingsBridge.setTouchBool(context, titleId, "beside", it)
                            localTick++
                        },
                    )
                    CtrlDivider()
                    CtrlSwitchRow(
                        title = "Show Quick Hide/Show Button",
                        subtitle = "Floating button to toggle controls in-game",
                        checked = snap.touchShowHideButton,
                        onCheckedChange = {
                            SettingsBridge.setTouchBool(context, titleId, "button", it)
                            localTick++
                        },
                    )
                    CtrlDivider()
                    CtrlSwitchRow(
                        title = "Snap Editor to Grid",
                        subtitle = "Align dragged buttons to ${snap.gridSizeDp}dp grid",
                        checked = snap.gridSnap,
                        onCheckedChange = {
                            SettingsBridge.setGridSnap(context, it)
                            localTick++
                        },
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ControllerSettings.GRID_SIZES.forEach { dp ->
                            FilterChip(
                                selected = snap.gridSizeDp == dp,
                                onClick = {
                                    SettingsBridge.setGridSizeDp(context, dp)
                                    localTick++
                                },
                                label = { Text("${dp}dp") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = tokens.colors.accent.copy(alpha = 0.2f),
                                    selectedLabelColor = tokens.colors.accent,
                                ),
                            )
                        }
                    }
                    if (snap.hasPerGameTouchOverrides) {
                        CtrlDivider()
                        OutlinedButton(
                            onClick = {
                                SettingsBridge.resetGameTouchOverrides(context, titleId)
                                localTick++
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Reset This Game's Touch Settings to Global Defaults")
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PhysicalControllersSettingsScreen(
    titleId: String,
    refreshTick: Int,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val tokens = LocalPeanutsTheme.current
    var localTick by remember { mutableIntStateOf(0) }
    val snap = remember(titleId, refreshTick, localTick) {
        SettingsBridge.loadControls(context, titleId)
    }
    val layoutNames = listOf("Auto", "Xbox", "Nintendo", "PlayStation")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding),
    ) {
        TopAppBar(
            title = { Text("Physical Controllers", fontWeight = FontWeight.SemiBold) },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = tokens.colors.canvas,
                titleContentColor = tokens.colors.textPrimary,
                navigationIconContentColor = tokens.colors.textPrimary,
            ),
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                CtrlSectionCard(title = "Face Button Mapping & In-Game Menu") {
                    Text(
                        "Current map: ${snap.padMapSummary}",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.colors.textSecondary,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                SettingsBridge.setPadPresetMap(context, titleId, nintendoByLabel = false)
                                localTick++
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Switch Position")
                        }
                        OutlinedButton(
                            onClick = {
                                SettingsBridge.setPadPresetMap(context, titleId, nintendoByLabel = true)
                                localTick++
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Match Labels (A=A)")
                        }
                    }
                    CtrlDivider()
                    Text("Open In-Game Menu Shortcut", style = MaterialTheme.typography.bodyMedium, color = tokens.colors.textPrimary)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        snap.panelPadNames.forEachIndexed { idx, label ->
                            FilterChip(
                                selected = snap.panelPadIndex == idx,
                                onClick = {
                                    SettingsBridge.setPanelPad(context, idx)
                                    localTick++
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
            }

            if (snap.connectedPads.isEmpty()) {
                item {
                    CtrlSectionCard(title = "Connected Controllers") {
                        Text(
                            "No Bluetooth, USB, or handheld gamepad detected right now. Connect a controller to tune its button layout, stick deadzones, and per-controller rumble strength.",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.colors.textSecondary,
                        )
                    }
                }
            } else {
                snap.connectedPads.forEach { pad ->
                    item(key = pad.deviceId) {
                        CtrlSectionCard(title = pad.name) {
                            Text("Button Labels", style = MaterialTheme.typography.bodyMedium, color = tokens.colors.textPrimary)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                layoutNames.forEachIndexed { idx, label ->
                                    FilterChip(
                                        selected = pad.layout == idx,
                                        onClick = {
                                            SettingsBridge.updateConnectedPad(context, pad.deviceId, layout = idx)
                                            localTick++
                                        },
                                        label = { Text(label) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = tokens.colors.accent.copy(alpha = 0.2f),
                                            selectedLabelColor = tokens.colors.accent,
                                        ),
                                    )
                                }
                            }
                            CtrlDivider()
                            CtrlSwitchRow(
                                title = "Match Printed Labels (A = A)",
                                subtitle = "Off uses Nintendo right-side A / bottom B positions",
                                checked = pad.aByLabel,
                                onCheckedChange = {
                                    SettingsBridge.updateConnectedPad(context, pad.deviceId, aByLabel = it, titleId = titleId)
                                    localTick++
                                },
                            )
                            CtrlDivider()
                            CtrlSliderRow(
                                title = "Left Stick Deadzone",
                                valueText = "${pad.dzLeftPct}%",
                                value = pad.dzLeftPct.toFloat(),
                                valueRange = 0f..40f,
                                onValueChange = {
                                    SettingsBridge.updateConnectedPad(context, pad.deviceId, dzLeftPct = it.roundToInt())
                                    localTick++
                                },
                            )
                            CtrlSliderRow(
                                title = "Right Stick Deadzone",
                                valueText = "${pad.dzRightPct}%",
                                value = pad.dzRightPct.toFloat(),
                                valueRange = 0f..40f,
                                onValueChange = {
                                    SettingsBridge.updateConnectedPad(context, pad.deviceId, dzRightPct = it.roundToInt())
                                    localTick++
                                },
                            )
                            CtrlDivider()
                            Text("Controller Rumble Strength", style = MaterialTheme.typography.bodyMedium, color = tokens.colors.textPrimary)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                PadSetup.RUMBLE_NAMES.forEachIndexed { idx, label ->
                                    FilterChip(
                                        selected = pad.rumbleLevel == idx,
                                        onClick = {
                                            SettingsBridge.updateConnectedPad(context, pad.deviceId, rumbleLevel = idx)
                                            localTick++
                                        },
                                        label = { Text(label) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = tokens.colors.accent.copy(alpha = 0.2f),
                                            selectedLabelColor = tokens.colors.accent,
                                        ),
                                    )
                                }
                            }
                            CtrlDivider()
                            OutlinedButton(
                                onClick = {
                                    SettingsBridge.resetConnectedPad(context, pad.deviceId)
                                    localTick++
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text("Reset This Controller")
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun CtrlSubPageRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    val tokens = LocalPeanutsTheme.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = tokens.colors.surface,
        border = BorderStroke(1.dp, tokens.colors.borderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, tint = tokens.colors.accent)
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = tokens.colors.textPrimary)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = tokens.colors.textSecondary)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = tokens.colors.textSecondary)
        }
    }
}

@Composable
private fun CtrlSectionCard(
    title: String,
    content: @Composable () -> Unit,
) {
    val tokens = LocalPeanutsTheme.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = tokens.colors.surface,
        border = BorderStroke(1.dp, tokens.colors.borderSubtle),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = tokens.colors.accent,
            )
            content()
        }
    }
}

@Composable
private fun CtrlSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val tokens = LocalPeanutsTheme.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = tokens.colors.textPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = tokens.colors.textSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = tokens.colors.accent),
        )
    }
}

@Composable
private fun CtrlSliderRow(
    title: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
) {
    val tokens = LocalPeanutsTheme.current
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = tokens.colors.textPrimary)
            Text(valueText, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = tokens.colors.accent)
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(thumbColor = tokens.colors.accent, activeTrackColor = tokens.colors.accent),
        )
    }
}

@Composable
private fun CtrlDivider() {
    val tokens = LocalPeanutsTheme.current
    HorizontalDivider(color = tokens.colors.borderSubtle.copy(alpha = 0.6f))
}

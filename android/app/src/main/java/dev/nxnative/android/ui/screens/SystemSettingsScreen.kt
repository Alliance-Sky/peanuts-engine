package dev.nxnative.android.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.nxnative.android.GameLanguage
import dev.nxnative.android.SettingsBridge
import dev.nxnative.android.ui.theme.LocalPeanutsTheme

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SystemSettingsScreen(
    titleId: String,
    refreshTick: Int,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val tokens = LocalPeanutsTheme.current
    var localTick by remember { mutableIntStateOf(0) }
    val snap = remember(titleId, refreshTick, localTick) {
        SettingsBridge.loadSystem(context, titleId)
    }
    var timeDraft by remember(snap.timeOverride) { mutableStateOf(snap.timeOverride) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding),
    ) {
        TopAppBar(
            title = { Text("System & Audio", fontWeight = FontWeight.SemiBold) },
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
                SysSectionCard(title = "Performance & Audio") {
                    SysSwitchRow(
                        title = "Pin CPU Threads",
                        subtitle = "Keep heavy game threads pinned to high-performance cores",
                        checked = snap.pinThreads,
                        onCheckedChange = {
                            SettingsBridge.setPinThreads(context, titleId, it)
                            localTick++
                        },
                    )
                    SysDivider()
                    SysSwitchRow(
                        title = "Pause When Switching Apps",
                        subtitle = "Automatically pause the game when returning to Android",
                        checked = snap.pauseOnReturn,
                        onCheckedChange = {
                            SettingsBridge.setPauseOnReturn(context, titleId, it)
                            localTick++
                        },
                    )
                    SysDivider()
                    SysSwitchRow(
                        title = "Play with Other Apps' Sound",
                        subtitle = "Mix game audio with music, podcasts, or calls",
                        checked = snap.mixAudio,
                        onCheckedChange = {
                            SettingsBridge.setMixAudio(context, it)
                            localTick++
                        },
                    )
                }
            }

            item {
                SysSectionCard(title = "Game Language & Clock") {
                    Text(
                        "Current: ${snap.gameLangLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.colors.textSecondary,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        FilterChip(
                            selected = snap.gameLangCode == null,
                            onClick = {
                                SettingsBridge.setGameLang(context, titleId, null)
                                localTick++
                            },
                            label = { Text("Phone Default") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = tokens.colors.accent.copy(alpha = 0.2f),
                                selectedLabelColor = tokens.colors.accent,
                            ),
                        )
                        GameLanguage.CODES.forEachIndexed { idx, code ->
                            FilterChip(
                                selected = snap.gameLangCode == code,
                                onClick = {
                                    SettingsBridge.setGameLang(context, titleId, code)
                                    localTick++
                                },
                                label = { Text(GameLanguage.NAMES[idx]) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = tokens.colors.accent.copy(alpha = 0.2f),
                                    selectedLabelColor = tokens.colors.accent,
                                ),
                            )
                        }
                    }
                    SysDivider()
                    OutlinedTextField(
                        value = timeDraft,
                        onValueChange = { timeDraft = it },
                        label = { Text("Time of Day Override (DM_TIME)") },
                        placeholder = { Text("Blank = system clock (e.g. 2026-06-15 14:00)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                        TextButton(
                            onClick = {
                                timeDraft = ""
                                SettingsBridge.setTimeOverride(context, "")
                                localTick++
                            },
                        ) { Text("Clear") }
                        TextButton(
                            onClick = {
                                SettingsBridge.setTimeOverride(context, timeDraft)
                                localTick++
                            },
                        ) { Text("Save Time") }
                    }
                }
            }

            item {
                SysSectionCard(title = "Smooth Experience") {
                    SysSwitchRow(
                        title = "Enable Smooth Experience",
                        subtitle = "Hide start logs, warm up shaders, and streamline startup",
                        checked = snap.smoothEnabled,
                        onCheckedChange = {
                            SettingsBridge.setSmooth(context, it)
                            localTick++
                        },
                    )
                    if (snap.smoothEnabled) {
                        snap.smoothItems.forEach { item ->
                            SysDivider()
                            SysSwitchRow(
                                title = item.title,
                                subtitle = item.description,
                                checked = item.enabled,
                                onCheckedChange = {
                                    SettingsBridge.setSmoothItem(context, item.key, it)
                                    localTick++
                                },
                            )
                        }
                    }
                }
            }

            item {
                SysSectionCard(title = "Interface, Accessibility & Displays") {
                    Text("In-Game Panel Size", style = MaterialTheme.typography.bodyMedium, color = tokens.colors.textPrimary)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        snap.panelLookNames.forEachIndexed { idx, label ->
                            FilterChip(
                                selected = snap.panelSizeIndex == idx,
                                onClick = {
                                    SettingsBridge.setPanelSize(context, idx)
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
                    Text("In-Game Panel Text Size", style = MaterialTheme.typography.bodyMedium, color = tokens.colors.textPrimary)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        snap.panelLookNames.forEachIndexed { idx, label ->
                            FilterChip(
                                selected = snap.panelTextIndex == idx,
                                onClick = {
                                    SettingsBridge.setPanelText(context, idx)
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
                    SysDivider()
                    SysSwitchRow(
                        title = "UI Haptics",
                        subtitle = "Subtle vibration feedback in menus",
                        checked = snap.uiHapticsOn,
                        onCheckedChange = {
                            SettingsBridge.setUiHapticsOn(context, it)
                            localTick++
                        },
                    )
                    SysDivider()
                    SysSwitchRow(
                        title = "Reduce Motion",
                        subtitle = "Minimize launcher animations and transitions",
                        checked = snap.reduceMotion,
                        onCheckedChange = {
                            SettingsBridge.setReduceMotion(context, it)
                            localTick++
                        },
                    )
                    SysDivider()
                    SysSwitchRow(
                        title = "Show Live Log",
                        subtitle = "Display live engine output during gameplay",
                        checked = snap.liveLog,
                        onCheckedChange = {
                            SettingsBridge.setLiveLog(context, it)
                            localTick++
                        },
                    )
                    SysDivider()
                    SysSwitchRow(
                        title = "Play on External Display / TV",
                        subtitle = "Route game output to connected HDMI / USB-C display",
                        checked = snap.tvPlay,
                        onCheckedChange = {
                            SettingsBridge.setTvPlay(context, it)
                            localTick++
                        },
                    )
                    SysDivider()
                    SysSwitchRow(
                        title = "Swap Dual Screens",
                        subtitle = "Swap game and companion screen on dual-screen handhelds",
                        checked = snap.swapScreens,
                        onCheckedChange = {
                            SettingsBridge.setSwapScreens(context, it)
                            localTick++
                        },
                    )
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun SysSectionCard(title: String, content: @Composable () -> Unit) {
    val tokens = LocalPeanutsTheme.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = tokens.colors.surface,
        border = BorderStroke(1.dp, tokens.colors.borderSubtle),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = tokens.colors.accent)
            content()
        }
    }
}

@Composable
private fun SysSwitchRow(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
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
private fun SysDivider() {
    HorizontalDivider(color = LocalPeanutsTheme.current.colors.borderSubtle.copy(alpha = 0.6f))
}

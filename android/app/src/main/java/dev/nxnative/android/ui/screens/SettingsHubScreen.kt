package dev.nxnative.android.ui.screens

import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Nfc
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VideogameAsset
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.nxnative.android.GameEntry
import dev.nxnative.android.ui.theme.LocalPeanutsTheme

private data class SettingsCategoryEntry(
    val route: SettingsRoute,
    val name: String,
    val description: String,
    val icon: ImageVector,
)

private val SETTINGS_CATEGORIES = listOf(
    SettingsCategoryEntry(
        route = SettingsRoute.PROFILES,
        name = "Profiles",
        description = "Import game profiles, keep all installed games active simultaneously, or delete overrides",
        icon = Icons.Filled.SwapHoriz,
    ),
    SettingsCategoryEntry(
        route = SettingsRoute.GRAPHICS,
        name = "Graphics",
        description = "Resolution, upscaling, frame rate, CRT filter, display fit, GPU driver, and HUD overlay",
        icon = Icons.Filled.VideogameAsset,
    ),
    SettingsCategoryEntry(
        route = SettingsRoute.CONTROLS,
        name = "Controls",
        description = "Touch layout, stick modes, gamepad mapping, per-controller setup, gyro, and rumble",
        icon = Icons.Filled.Gamepad,
    ),
    SettingsCategoryEntry(
        route = SettingsRoute.SYSTEM_AUDIO,
        name = "System & Audio",
        description = "CPU pinning, background pause, mix audio, language, time override, and smooth startup",
        icon = Icons.Filled.Tune,
    ),
    SettingsCategoryEntry(
        route = SettingsRoute.MODS,
        name = "Mods",
        description = "Enable, reorder, and import RomFS or code mods",
        icon = Icons.Filled.Extension,
    ),
    SettingsCategoryEntry(
        route = SettingsRoute.CHEATS,
        name = "Cheats",
        description = "Toggle cheats and import or export Atmosphère cheat packs",
        icon = Icons.Filled.Code,
    ),
    SettingsCategoryEntry(
        route = SettingsRoute.AMIIBO,
        name = "Amiibo",
        description = "Manage imported .bin tags and add figures from the offline Amiibo list",
        icon = Icons.Filled.Nfc,
    ),
    SettingsCategoryEntry(
        route = SettingsRoute.USERS_SAVES,
        name = "Users & Saves",
        description = "Switch player profiles, verified save backups, and emulator save import",
        icon = Icons.Filled.People,
    ),
    SettingsCategoryEntry(
        route = SettingsRoute.SETUP_FILES,
        name = "Game Setup & Files",
        description = "Keys, firmware, game/update/DLC folders, build options, logs, and env overrides",
        icon = Icons.Filled.FolderOpen,
    ),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsHubScreen(
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onSelectCategory: (SettingsRoute) -> Unit,
    activeGameName: String = "",
    activeTitleId: String = "",
    readyGames: List<GameEntry> = emptyList(),
    onSelectReadyGame: (String) -> Unit = {},
) {
    val tokens = LocalPeanutsTheme.current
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

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = bottomPad),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (activeTitleId.isNotBlank()) {
                Surface(
                    modifier = Modifier
                        .widthIn(max = 680.dp)
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = tokens.colors.surfaceElevated,
                    border = BorderStroke(1.dp, tokens.colors.accent.copy(alpha = 0.4f)),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "ACTIVE GAME",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = tokens.colors.accent,
                        )
                        Text(
                            text = activeGameName.ifBlank { activeTitleId },
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = tokens.colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (activeGameName.isNotBlank() && !activeGameName.equals(activeTitleId, ignoreCase = true)) {
                                "$activeTitleId • Per-game graphics, controls, mods, cheats, saves, and cleanup apply here"
                            } else {
                                "Per-game graphics, controls, mods, cheats, saves, and cleanup apply here"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.colors.textSecondary,
                        )
                        if (readyGames.size > 1) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp)
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                readyGames.forEach { g ->
                                    val selected = g.titleId.equals(activeTitleId, ignoreCase = true)
                                    var chipFocused by remember { mutableStateOf(false) }
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = if (selected) tokens.colors.accent.copy(alpha = 0.22f) else tokens.colors.surface,
                                        border = BorderStroke(
                                            if (chipFocused) 2.dp else 1.dp,
                                            if (selected || chipFocused) tokens.colors.accent else tokens.colors.borderSubtle,
                                        ),
                                        modifier = Modifier
                                            .onFocusChanged { chipFocused = it.isFocused }
                                            .clickable { onSelectReadyGame(g.titleId) },
                                    ) {
                                        Text(
                                            text = g.name.ifBlank { g.titleId },
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                            ),
                                            color = if (selected) tokens.colors.accent else tokens.colors.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Surface(
                modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = tokens.colors.surface,
                border = BorderStroke(1.dp, tokens.colors.borderSubtle),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    SETTINGS_CATEGORIES.forEachIndexed { idx, cat ->
                        var rowFocused by remember { mutableStateOf(false) }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .onFocusChanged { rowFocused = it.isFocused }
                                .then(
                                    if (rowFocused) {
                                        Modifier
                                            .background(tokens.colors.accent.copy(alpha = 0.12f))
                                            .border(1.5.dp, tokens.colors.accent, RoundedCornerShape(8.dp))
                                    } else {
                                        Modifier
                                    },
                                )
                                .clickable { onSelectCategory(cat.route) }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = tokens.colors.surfaceElevated,
                                modifier = Modifier.size(40.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = cat.icon,
                                        contentDescription = null,
                                        tint = tokens.colors.accent,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = cat.name,
                                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                    color = tokens.colors.textPrimary,
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = cat.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.colors.textSecondary,
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = tokens.colors.textSecondary,
                            )
                        }
                        if (idx < SETTINGS_CATEGORIES.lastIndex) {
                            HorizontalDivider(
                                color = tokens.colors.borderSubtle.copy(alpha = 0.65f),
                                modifier = Modifier.padding(start = 70.dp),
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
fun SetupFilesShortcutScreen(
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onOpenSetup: () -> Unit,
) {
    val tokens = LocalPeanutsTheme.current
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
            title = { Text("Game Setup & Files", style = MaterialTheme.typography.titleLarge) },
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = bottomPad),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Surface(
                modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = tokens.colors.surface,
                border = androidx.compose.foundation.BorderStroke(1.dp, tokens.colors.borderSubtle),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        "Setup, Updates & DLC",
                        style = MaterialTheme.typography.titleSmall,
                        color = tokens.colors.accent,
                    )
                    Text(
                        "Change prod.keys, firmware, game folder, update folder, DLC folder, or rebuild the game pack.",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.colors.textSecondary,
                    )
                    Button(
                        onClick = onOpenSetup,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = tokens.colors.accent,
                            contentColor = Color.Black,
                        ),
                    ) {
                        Text("Open Setup Screen")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsCategoryPlaceholderScreen(
    title: String,
    subtitle: String,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
) {
    val tokens = LocalPeanutsTheme.current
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
            title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp)
                .padding(bottom = bottomPad),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.widthIn(max = 420.dp),
            ) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    color = tokens.colors.textPrimary,
                )
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.colors.textSecondary,
                )
            }
        }
    }
}

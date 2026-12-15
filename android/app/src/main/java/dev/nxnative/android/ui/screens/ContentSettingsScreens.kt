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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.nxnative.android.SettingsBridge
import dev.nxnative.android.ui.theme.LocalPeanutsTheme

// ==================== 3. MODS ====================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModsSettingsScreen(
    titleId: String,
    refreshTick: Int,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onImportModZip: () -> Unit,
) {
    val context = LocalContext.current
    val tokens = LocalPeanutsTheme.current
    var localTick by remember { mutableIntStateOf(0) }
    val snap = remember(titleId, refreshTick, localTick) {
        SettingsBridge.loadMods(context, titleId)
    }

    Column(modifier = Modifier.fillMaxSize().padding(contentPadding)) {
        TopAppBar(
            title = { Text("Mods", fontWeight = FontWeight.SemiBold) },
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
                Button(
                    onClick = onImportModZip,
                    colors = ButtonDefaults.buttonColors(containerColor = tokens.colors.accent, contentColor = Color.Black),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Filled.FolderOpen, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Import Mod (.zip)", fontWeight = FontWeight.SemiBold)
                }
            }

            if (snap.needsModdedBuild) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = tokens.colors.statusWarning.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, tokens.colors.statusWarning.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            "One or more enabled mods modify game code (ExeFS / IPS). A modded pack build will be applied automatically on launch.",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.colors.statusWarning,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }
            }

            if (snap.mods.isEmpty()) {
                item {
                    ContentCard(title = "Installed Mods") {
                        Text(
                            "No mods installed yet. Import a Switch RomFS or ExeFS mod .zip archive to enable it for this game.",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.colors.textSecondary,
                        )
                    }
                }
            } else {
                items(snap.mods, key = { it.folderName }) { mod ->
                    val badges = buildList {
                        if (mod.hasRomfs) add("RomFS")
                        if (mod.hasCode) add("Code")
                        if (mod.hasCheats) add("Cheats")
                    }.joinToString(" • ").ifBlank { mod.kind }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = tokens.colors.surface,
                        border = BorderStroke(1.dp, tokens.colors.borderSubtle),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(mod.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = tokens.colors.textPrimary)
                                Text(
                                    if (mod.version.isNotBlank()) "$badges • v${mod.version}" else badges,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.colors.textSecondary,
                                )
                            }
                            IconButton(onClick = { SettingsBridge.moveMod(context, titleId, mod.folderName, -1); localTick++ }) {
                                Icon(Icons.Filled.ArrowUpward, contentDescription = "Move up", tint = tokens.colors.textSecondary)
                            }
                            IconButton(onClick = { SettingsBridge.moveMod(context, titleId, mod.folderName, 1); localTick++ }) {
                                Icon(Icons.Filled.ArrowDownward, contentDescription = "Move down", tint = tokens.colors.textSecondary)
                            }
                            Switch(
                                checked = mod.enabled,
                                onCheckedChange = {
                                    SettingsBridge.setModEnabled(context, titleId, mod.folderName, it)
                                    localTick++
                                },
                                colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = tokens.colors.accent),
                            )
                            IconButton(onClick = { SettingsBridge.removeMod(context, titleId, mod.folderName); localTick++ }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete mod", tint = tokens.colors.statusError)
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

// ==================== 4. CHEATS ====================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CheatsSettingsScreen(
    titleId: String,
    refreshTick: Int,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onImportCheatsFile: () -> Unit,
) {
    val context = LocalContext.current
    val tokens = LocalPeanutsTheme.current
    var localTick by remember { mutableIntStateOf(0) }
    val snap = remember(titleId, refreshTick, localTick) {
        SettingsBridge.loadCheats(context, titleId)
    }

    Column(modifier = Modifier.fillMaxSize().padding(contentPadding)) {
        TopAppBar(
            title = { Text("Cheats", fontWeight = FontWeight.SemiBold) },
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
                ContentCard(title = "Master Switch & Import") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Enable Cheats", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = tokens.colors.textPrimary)
                            Text(
                                if (snap.buildId != null) "Build ID: ${snap.buildId}" else "Build the game first to match cheats",
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.colors.textSecondary,
                            )
                        }
                        Switch(
                            checked = snap.masterEnabled,
                            onCheckedChange = {
                                SettingsBridge.setCheatsMaster(context, titleId, it)
                                localTick++
                            },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = tokens.colors.accent),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onImportCheatsFile,
                            colors = ButtonDefaults.buttonColors(containerColor = tokens.colors.accent, contentColor = Color.Black),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Filled.FolderOpen, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Import .txt / .zip")
                        }
                        if (snap.importedFileCount > 0) {
                            OutlinedButton(
                                onClick = {
                                    SettingsBridge.clearImportedCheats(context, titleId)
                                    localTick++
                                },
                            ) {
                                Text("Clear (${snap.importedFileCount})")
                            }
                        }
                    }
                }
            }

            if (snap.entries.isEmpty()) {
                item {
                    ContentCard(title = "Available Cheats") {
                        Text(
                            "No cheats loaded for this build yet. Import an Atmosphère cheat .txt file or .zip bundle.",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.colors.textSecondary,
                        )
                    }
                }
            } else {
                items(snap.entries, key = { it.key + ":" + it.name }) { entry ->
                    if (entry.isLabel) {
                        Text(
                            entry.name,
                            style = MaterialTheme.typography.labelLarge,
                            color = tokens.colors.accent,
                            modifier = Modifier.padding(top = 6.dp, start = 4.dp),
                        )
                    } else {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = tokens.colors.surface,
                            border = BorderStroke(1.dp, tokens.colors.borderSubtle),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                    Text(entry.name, style = MaterialTheme.typography.bodyMedium, color = tokens.colors.textPrimary)
                                    if (entry.section.isNotBlank() || entry.isMaster) {
                                        Text(
                                            if (entry.isMaster) "Master code (always active when cheats enabled)" else entry.section,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = tokens.colors.textSecondary,
                                        )
                                    }
                                }
                                Switch(
                                    checked = entry.enabled,
                                    enabled = !entry.isMaster,
                                    onCheckedChange = {
                                        SettingsBridge.setCheatEnabled(context, titleId, entry.key, it)
                                        localTick++
                                    },
                                    colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = tokens.colors.accent),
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

// ==================== 5. AMIIBO ====================

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AmiiboSettingsScreen(
    titleId: String,
    refreshTick: Int,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onImportAmiiboFile: () -> Unit,
) {
    val context = LocalContext.current
    val tokens = LocalPeanutsTheme.current
    var localTick by remember { mutableIntStateOf(0) }
    var search by remember { mutableStateOf("") }
    val snap = remember(titleId, refreshTick, localTick) {
        SettingsBridge.loadAmiibo(context, titleId)
    }

    val filteredCatalog = remember(snap.catalog, search) {
        val q = search.trim().lowercase()
        if (q.isEmpty()) snap.catalog.take(40)
        else snap.catalog.filter { it.name.lowercase().contains(q) || it.series.lowercase().contains(q) }.take(60)
    }

    Column(modifier = Modifier.fillMaxSize().padding(contentPadding)) {
        TopAppBar(
            title = { Text("Amiibo", fontWeight = FontWeight.SemiBold) },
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
                ContentCard(title = "NFC Prompt & Import") {
                    Text("When Game Requests an Amiibo", style = MaterialTheme.typography.bodyMedium, color = tokens.colors.textPrimary)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SettingsBridge.AMIIBO_WHEN_LABELS.forEachIndexed { idx, label ->
                            FilterChip(
                                selected = snap.amiiboWhenIndex == idx,
                                onClick = {
                                    SettingsBridge.setAmiiboWhen(context, idx)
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
                    Button(
                        onClick = onImportAmiiboFile,
                        colors = ButtonDefaults.buttonColors(containerColor = tokens.colors.accent, contentColor = Color.Black),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Filled.FolderOpen, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Import Amiibo (.bin or .zip)", fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            item {
                ContentCard(title = "Your Amiibo Tags (${snap.owned.size})") {
                    if (snap.owned.isEmpty()) {
                        Text(
                            "No Amiibo tags added yet. Import .bin files or pick from the catalog below.",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.colors.textSecondary,
                        )
                    } else {
                        snap.owned.forEachIndexed { idx, item ->
                            if (idx > 0) HorizontalDivider(color = tokens.colors.borderSubtle.copy(alpha = 0.6f))
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.displayName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = tokens.colors.textPrimary)
                                    Text(
                                        (if (item.fromFile) "Imported .bin" else "Catalog tag") +
                                            if (item.hasGameData) " • Has saved game data" else "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = tokens.colors.textSecondary,
                                    )
                                }
                                if (item.hasGameData) {
                                    IconButton(onClick = { SettingsBridge.resetAmiiboData(context, titleId, item.key); localTick++ }) {
                                        Icon(Icons.Filled.Refresh, contentDescription = "Reset game data", tint = tokens.colors.textSecondary)
                                    }
                                }
                                IconButton(onClick = { SettingsBridge.removeAmiibo(context, item.key); localTick++ }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Remove", tint = tokens.colors.statusError)
                                }
                            }
                        }
                    }
                }
            }

            if (snap.catalog.isNotEmpty()) {
                item {
                    ContentCard(title = "Offline Amiibo Catalog") {
                        OutlinedTextField(
                            value = search,
                            onValueChange = { search = it },
                            label = { Text("Search Amiibo") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        filteredCatalog.forEachIndexed { idx, cat ->
                            if (idx > 0) HorizontalDivider(color = tokens.colors.borderSubtle.copy(alpha = 0.6f))
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(cat.name, style = MaterialTheme.typography.bodyMedium, color = tokens.colors.textPrimary)
                                    if (cat.series.isNotBlank()) {
                                        Text(cat.series, style = MaterialTheme.typography.bodySmall, color = tokens.colors.textSecondary)
                                    }
                                }
                                OutlinedButton(
                                    enabled = !cat.alreadyOwned,
                                    onClick = {
                                        SettingsBridge.addAmiiboFromCatalog(context, cat.id)
                                        localTick++
                                    },
                                ) {
                                    if (!cat.alreadyOwned) Icon(Icons.Filled.Add, contentDescription = null)
                                    Text(if (cat.alreadyOwned) "Added" else "Add")
                                }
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
private fun ContentCard(title: String, content: @Composable () -> Unit) {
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

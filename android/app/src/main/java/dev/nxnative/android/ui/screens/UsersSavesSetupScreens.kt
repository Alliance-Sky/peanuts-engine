package dev.nxnative.android.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.nxnative.android.SaveBackupItem
import dev.nxnative.android.SettingsBridge
import dev.nxnative.android.StorageCleanupBucket
import dev.nxnative.android.ui.theme.LocalPeanutsTheme
import kotlinx.coroutines.launch

// ==================== 6. USERS & SAVES ====================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UsersSavesSettingsScreen(
    titleId: String,
    refreshTick: Int,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onImportSaveZip: () -> Unit,
    onExportSaveZip: (String, String) -> Unit,
) {
    val context = LocalContext.current
    val tokens = LocalPeanutsTheme.current
    val scope = rememberCoroutineScope()
    var localTick by remember { mutableIntStateOf(0) }
    var statusBanner by remember { mutableStateOf("") }
    var showAddUserDialog by remember { mutableStateOf(false) }
    var newUserName by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var pendingRestore by remember { mutableStateOf<SaveBackupItem?>(null) }
    var pendingDelete by remember { mutableStateOf<SaveBackupItem?>(null) }

    val snap = remember(titleId, refreshTick, localTick) {
        SettingsBridge.loadUsersSaves(context, titleId)
    }

    if (showAddUserDialog) {
        AlertDialog(
            onDismissRequest = { showAddUserDialog = false },
            title = { Text("Add Switch Profile") },
            text = {
                OutlinedTextField(
                    value = newUserName,
                    onValueChange = { newUserName = it },
                    label = { Text("Profile nickname") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (newUserName.isNotBlank()) {
                            SettingsBridge.addUser(context, newUserName.trim())
                            newUserName = ""
                            localTick++
                        }
                        showAddUserDialog = false
                    },
                ) { Text("Add") }
            },
            dismissButton = {
                TextButton(onClick = { showAddUserDialog = false }) { Text("Cancel") }
            },
        )
    }

    pendingRestore?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingRestore = null },
            title = { Text("Restore Save Backup?") },
            text = { Text("Restore ${target.whenText.ifBlank { target.name }}? Your current save will be backed up automatically first.") },
            confirmButton = {
                TextButton(onClick = {
                    pendingRestore = null; busy = true
                    scope.launch {
                        val r = SettingsBridge.restoreSaveBackup(context, titleId, target.path)
                        statusBanner = r.fold(onSuccess = { it }, onFailure = { it.message ?: "Restore failed" })
                        busy = false; localTick++
                    }
                }) { Text("Restore", color = tokens.colors.accent) }
            },
            dismissButton = { TextButton(onClick = { pendingRestore = null }) { Text("Cancel") } },
        )
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete Backup?") },
            text = { Text("Permanently delete ${target.whenText.ifBlank { target.name }}? This cannot be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    pendingDelete = null; busy = true
                    scope.launch {
                        SettingsBridge.deleteSaveBackup(target.path)
                        statusBanner = "Backup deleted."; busy = false; localTick++
                    }
                }) { Text("Delete", color = tokens.colors.statusError) }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("Cancel") } },
        )
    }

    Column(modifier = Modifier.fillMaxSize().padding(contentPadding)) {
        TopAppBar(
            title = { Text("Users & Saves", fontWeight = FontWeight.SemiBold) },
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
            if (statusBanner.isNotBlank()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = tokens.colors.statusReady.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, tokens.colors.statusReady.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            statusBanner,
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.colors.statusReady,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }
            }

            item {
                UsSectionCard(title = "Switch Console Profiles (${snap.users.size}/8 · Shared)") {
                    snap.users.forEachIndexed { idx, user ->
                        if (idx > 0) HorizontalDivider(color = tokens.colors.borderSubtle.copy(alpha = 0.6f))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = user.isDefault,
                                onClick = {
                                    SettingsBridge.setDefaultUser(context, user.uid)
                                    localTick++
                                },
                                colors = RadioButtonDefaults.colors(selectedColor = tokens.colors.accent),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(user.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = tokens.colors.textPrimary)
                                if (user.isDefault) {
                                    Text("Active profile", style = MaterialTheme.typography.bodySmall, color = tokens.colors.accent)
                                }
                            }
                            if (!user.isFirst) {
                                IconButton(onClick = { SettingsBridge.removeUser(context, user.uid); localTick++ }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Remove profile", tint = tokens.colors.statusError)
                                }
                            }
                        }
                    }
                    if (snap.canAddUser) {
                        OutlinedButton(
                            onClick = { showAddUserDialog = true },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Add Profile")
                        }
                    }
                }
            }

            item {
                UsSectionCard(title = if (snap.gameName.isNotBlank()) "Save Backups — ${snap.gameName}" else "Save Backups (SHA-256 Verified)") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            enabled = !busy,
                            onClick = {
                                busy = true
                                scope.launch {
                                    val r = SettingsBridge.createSaveBackup(context, titleId)
                                    statusBanner = r.fold(onSuccess = { it }, onFailure = { it.message ?: "Backup failed" })
                                    busy = false
                                    localTick++
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = tokens.colors.accent, contentColor = Color.Black),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Filled.Save, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Back Up Now")
                        }
                        OutlinedButton(
                            enabled = !busy,
                            onClick = onImportSaveZip,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Filled.FolderOpen, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Import .zip")
                        }
                    }

                    if (snap.backups.isEmpty()) {
                        Text(
                            "No backups yet. Tap Back Up Now to snapshot your current save with SHA-256 verification.",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.colors.textSecondary,
                        )
                    } else {
                        snap.backups.forEachIndexed { idx, b ->
                            if (idx > 0) HorizontalDivider(color = tokens.colors.borderSubtle.copy(alpha = 0.6f))
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(b.whenText.ifBlank { b.name }, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = tokens.colors.textPrimary)
                                    Text("${b.fileCount} files • ${b.sizeText}", style = MaterialTheme.typography.bodySmall, color = tokens.colors.textSecondary)
                                }
                                IconButton(enabled = !busy, onClick = { onExportSaveZip(b.path, SettingsBridge.suggestedSaveZipName(titleId, b.name)) }) {
                                    Icon(Icons.Filled.Share, contentDescription = "Export .zip", tint = tokens.colors.textSecondary)
                                }
                                IconButton(enabled = !busy, onClick = { pendingRestore = b }) {
                                    Icon(Icons.Filled.Restore, contentDescription = "Restore", tint = tokens.colors.accent)
                                }
                                IconButton(enabled = !busy, onClick = { pendingDelete = b }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = tokens.colors.statusError)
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

// ==================== 7. GAME SETUP & FILES ====================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GameSetupFilesSettingsScreen(
    titleId: String,
    refreshTick: Int,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onOpenSetup: () -> Unit,
) {
    val context = LocalContext.current
    val tokens = LocalPeanutsTheme.current
    val scope = rememberCoroutineScope()
    var localTick by remember { mutableIntStateOf(0) }
    var statusText by remember { mutableStateOf("") }
    var showResetConfirm by remember { mutableStateOf(false) }
    var storageBuckets by remember { mutableStateOf<List<StorageCleanupBucket>>(emptyList()) }
    var storageLoading by remember { mutableStateOf(true) }
    var storageBusy by remember { mutableStateOf(false) }
    var pendingClearBucket by remember { mutableStateOf<StorageCleanupBucket?>(null) }

    LaunchedEffect(titleId, refreshTick, localTick) {
        storageLoading = true
        storageBuckets = SettingsBridge.loadStorageCleanup(context, titleId)
        storageLoading = false
    }

    pendingClearBucket?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingClearBucket = null },
            title = { Text("Clear ${target.title}?") },
            text = { Text("${target.confirmNote}\n\nSize: ${target.sizeText}") },
            confirmButton = {
                TextButton(
                    enabled = !storageBusy,
                    onClick = {
                        pendingClearBucket = null
                        storageBusy = true
                        scope.launch {
                            val r = SettingsBridge.clearStorageBucket(context, titleId, target.id)
                            statusText = r.fold(
                                onSuccess = { "${target.title}: $it" },
                                onFailure = { it.message ?: "Could not clear ${target.title}." },
                            )
                            storageBusy = false
                            localTick++
                        }
                    },
                ) { Text("Clear", color = tokens.colors.statusError) }
            },
            dismissButton = {
                TextButton(onClick = { pendingClearBucket = null }) { Text("Cancel") }
            },
        )
    }

    val snap = remember(titleId, refreshTick, localTick) {
        SettingsBridge.loadSetupFiles(context, titleId)
    }
    var envDraft by remember(snap.extraEnv) { mutableStateOf(snap.extraEnv) }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text("Reset All Game Settings?") },
            text = { Text("Resets per-game graphics, frame rate, controls, and environment overrides for ${snap.gameName} back to defaults. Your saves and game files are not touched.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        SettingsBridge.resetAllGameSettings(context, titleId)
                        showResetConfirm = false
                        statusText = "Game settings reset to defaults."
                        localTick++
                    },
                ) { Text("Reset", color = tokens.colors.statusError) }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) { Text("Cancel") }
            },
        )
    }

    Column(modifier = Modifier.fillMaxSize().padding(contentPadding)) {
        TopAppBar(
            title = { Text("Game Setup & Files", fontWeight = FontWeight.SemiBold) },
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
            if (statusText.isNotBlank()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = tokens.colors.surfaceElevated,
                        border = BorderStroke(1.dp, tokens.colors.borderSubtle),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(statusText, style = MaterialTheme.typography.bodySmall, color = tokens.colors.textPrimary, modifier = Modifier.padding(12.dp))
                    }
                }
            }

            item {
                UsSectionCard(title = "Setup & Files") {
                    Text(
                        "Change prod.keys, firmware, game/update/DLC folders, or import a pre-built shader pack.",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.colors.textSecondary,
                    )
                    Button(
                        onClick = onOpenSetup,
                        colors = ButtonDefaults.buttonColors(containerColor = tokens.colors.accent, contentColor = Color.Black),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Filled.FolderOpen, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Open Setup Screen", fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            item {
                UsSectionCard(title = "Build Preferences") {
                    UsSwitchRow(
                        title = "Keep Screen On While Building",
                        subtitle = "Prevent sleep while compiling shaders",
                        checked = snap.keepScreenOnBuild,
                        onCheckedChange = {
                            SettingsBridge.setKeepScreenOnBuild(context, it)
                            localTick++
                        },
                    )
                    HorizontalDivider(color = tokens.colors.borderSubtle.copy(alpha = 0.6f))
                    UsSwitchRow(
                        title = "Direct NSP Mode",
                        subtitle = "Play uncompressed NSPs without creating a separate .nup copy",
                        checked = snap.directNsp,
                        onCheckedChange = {
                            SettingsBridge.setDirectNsp(context, it)
                            localTick++
                        },
                    )
                    HorizontalDivider(color = tokens.colors.borderSubtle.copy(alpha = 0.6f))
                    UsSwitchRow(
                        title = "Build Only While Charging",
                        subtitle = "Pause background builds when unplugged",
                        checked = snap.buildOnlyCharging,
                        onCheckedChange = {
                            SettingsBridge.setBuildOnlyCharging(context, it)
                            localTick++
                        },
                    )
                    HorizontalDivider(color = tokens.colors.borderSubtle.copy(alpha = 0.6f))
                    UsSwitchRow(
                        title = "Build Overnight",
                        subtitle = "Schedule heavy shader builds for overnight charging",
                        checked = snap.buildOvernight,
                        onCheckedChange = {
                            SettingsBridge.setBuildOvernight(context, it)
                            localTick++
                        },
                    )
                }
            }

            item {
                UsSectionCard(title = "Extra Environment Variables") {
                    OutlinedTextField(
                        value = envDraft,
                        onValueChange = { envDraft = it },
                        label = { Text("KEY=VALUE (one per line)") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { envDraft = ""; SettingsBridge.setExtraEnv(context, titleId, ""); localTick++ }) {
                            Text("Clear")
                        }
                        TextButton(onClick = { SettingsBridge.setExtraEnv(context, titleId, envDraft); statusText = "Extra environment saved."; localTick++ }) {
                            Text("Save")
                        }
                    }
                }
            }

            item {
                UsSectionCard(title = if (snap.gameName.isNotBlank()) "Storage & Cleanup — ${snap.gameName}" else "Storage & Cleanup") {
                    if (storageLoading && storageBuckets.isEmpty()) {
                        Text(
                            "Scanning caches and logs…",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.colors.textSecondary,
                        )
                    } else {
                        storageBuckets.forEachIndexed { idx, bucket ->
                            if (idx > 0) {
                                HorizontalDivider(color = tokens.colors.borderSubtle.copy(alpha = 0.5f))
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${bucket.title} · ${bucket.sizeText}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = tokens.colors.textPrimary,
                                        fontWeight = FontWeight.Medium,
                                    )
                                    Text(
                                        text = bucket.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = tokens.colors.textSecondary,
                                    )
                                }
                                OutlinedButton(
                                    enabled = !storageBusy && bucket.itemCount > 0,
                                    onClick = { pendingClearBucket = bucket },
                                ) {
                                    Text(
                                        "Clear",
                                        color = if (bucket.destructive && bucket.itemCount > 0) {
                                            tokens.colors.statusError
                                        } else {
                                            Color.Unspecified
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                UsSectionCard(title = "Diagnostics & Reset") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                val err = SettingsBridge.shareRunLog(context, titleId)
                                if (err != null) statusText = err
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Share Run Log")
                        }
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    val r = SettingsBridge.shareBuildLog(context, titleId, snap.gameName)
                                    r.onFailure { statusText = it.message ?: "Could not share build log." }
                                }
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Share Build Log")
                        }
                    }
                    OutlinedButton(
                        onClick = { showResetConfirm = true },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Reset All Game Settings", color = tokens.colors.statusError)
                    }
                }
            }

            item {
                UsSectionCard(title = "Game & Build Info") {
                    InfoLine("Game", snap.gameName)
                    InfoLine("Title ID", snap.titleId)
                    InfoLine("Build Tag", snap.buildTag)
                    InfoLine("Game Path", snap.gameDirPath)
                    InfoLine("Pack Path", snap.packDirPath)
                    InfoLine("Save Path", snap.saveDirPath)
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    val tokens = LocalPeanutsTheme.current
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = tokens.colors.textSecondary)
        Text(value, style = MaterialTheme.typography.bodySmall, color = tokens.colors.textPrimary)
    }
}

@Composable
private fun UsSectionCard(title: String, content: @Composable () -> Unit) {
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
private fun UsSwitchRow(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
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

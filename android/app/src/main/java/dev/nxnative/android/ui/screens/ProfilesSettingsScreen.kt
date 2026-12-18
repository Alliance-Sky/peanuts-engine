package dev.nxnative.android.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.nxnative.android.EngineBridge
import dev.nxnative.android.ProfileLibraryItem
import dev.nxnative.android.ui.theme.LocalPeanutsTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfilesSettingsScreen(
    refreshTick: Int,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onImportProfile: () -> Unit,
    onSelectBuiltInDefault: () -> Unit,
    onSwitchProfile: (String) -> Unit,
    onDeleteProfile: (String) -> Unit,
) {
    val context = LocalContext.current
    val tokens = LocalPeanutsTheme.current
    val topBarInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    val bottomPad = contentPadding.calculateBottomPadding() + 24.dp

    var items by remember { mutableStateOf<List<ProfileLibraryItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }

    LaunchedEffect(refreshTick) {
        loading = true
        items = EngineBridge.loadProfileLibrary(context)
        loading = false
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
            title = { Text("Profiles", style = MaterialTheme.typography.titleLarge) },
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = bottomPad),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = tokens.colors.surface,
                border = BorderStroke(1.dp, tokens.colors.borderSubtle),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Game Profiles",
                        style = MaterialTheme.typography.titleSmall,
                        color = tokens.colors.accent,
                    )
                    Text(
                        text = "All imported profiles stay active simultaneously for building and launching games by Title ID. Tap any profile below to select it as the current Setup target.",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.colors.textSecondary,
                    )
                    Button(
                        onClick = onImportProfile,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = tokens.colors.accent,
                            contentColor = Color.Black,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.FolderOpen,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Import Profile (.zip / game.tsv)")
                    }
                }
            }

            if (loading) {
                Box(
                    modifier = Modifier
                        .widthIn(max = 680.dp)
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = tokens.colors.accent)
                }
            } else {
                Column(
                    modifier = Modifier
                        .widthIn(max = 680.dp)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items.forEach { item ->
                        ProfileRowCard(
                            item = item,
                            onClick = {
                                if (!item.isActive) {
                                    if (item.isBuiltIn) {
                                        onSelectBuiltInDefault()
                                    } else {
                                        onSwitchProfile(item.titleId)
                                    }
                                }
                            },
                            onDelete = if (!item.isBuiltIn) {
                                { onDeleteProfile(item.titleId) }
                            } else {
                                null
                            },
                        )
                    }
                }
            }

            Surface(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = tokens.colors.surfaceElevated,
                border = BorderStroke(1.dp, tokens.colors.borderSubtle),
            ) {
                Text(
                    text = "You never need to switch profiles to play different built games—every imported profile stays live at once. Saves, Vulkan pipeline caches, translated shader libraries, and logs are isolated per Title ID.",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.colors.textSecondary,
                    modifier = Modifier.padding(14.dp),
                )
            }
        }
    }
}

@Composable
private fun ProfileRowCard(
    item: ProfileLibraryItem,
    onClick: () -> Unit,
    onDelete: (() -> Unit)?,
) {
    val tokens = LocalPeanutsTheme.current
    val borderColor = if (item.isActive) {
        tokens.colors.accent.copy(alpha = 0.7f)
    } else {
        tokens.colors.borderSubtle
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (item.isActive) tokens.colors.surfaceElevated else tokens.colors.surface,
        border = BorderStroke(if (item.isActive) 1.5.dp else 1.dp, borderColor),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = null,
                tint = if (item.isActive) tokens.colors.accent else tokens.colors.textSecondary.copy(alpha = 0.3f),
                modifier = Modifier.size(22.dp),
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = tokens.colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val statusTag = buildString {
                    append(item.titleId)
                    append("  •  ")
                    append(if (item.isBuiltIn) "APK Default" else "Imported")
                    if (item.isReadyToPlay) {
                        append("  •  Ready")
                    } else {
                        append("  •  Needs Setup")
                    }
                    if (item.isActive) {
                        append("  •  Setup Target")
                    } else if (!item.isBuiltIn) {
                        append("  •  Active")
                    }
                }
                Text(
                    text = statusTag,
                    style = tokens.telemetrySmallStyle,
                    color = if (item.isActive) tokens.colors.accent else tokens.colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (onDelete != null) {
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = "Remove profile",
                        tint = tokens.colors.textSecondary,
                    )
                }
            }
        }
    }
}

package com.nexvault.files.ui.screens.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nexvault.files.data.local.FileUtils
import com.nexvault.files.domain.model.CleanupCategory
import com.nexvault.files.domain.model.FileTypeFilter
import com.nexvault.files.domain.model.StorageAccessState
import com.nexvault.files.domain.model.ThemeMode
import com.nexvault.files.ui.components.ExecutiveCard
import com.nexvault.files.ui.components.HairlineDivider
import com.nexvault.files.ui.components.IconBadge
import com.nexvault.files.ui.components.SectionHeader
import com.nexvault.files.ui.components.StatusPill
import com.nexvault.files.ui.theme.NexVaultTheme

@Composable
fun ToolsScreen(
    viewModel: ToolsViewModel,
    themeMode: ThemeMode,
    accessState: StorageAccessState,
    onSetThemeMode: (ThemeMode) -> Unit,
    onOpenTrash: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenPermissionSheet: () -> Unit,
    onOpenSearch: (FileTypeFilter) -> Unit,
    onMessage: (String) -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val useTrashDefault by viewModel.useTrashByDefault.collectAsState()
    val showHidden by viewModel.showHiddenFiles.collectAsState()
    val extras = NexVaultTheme.extras

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Tools & Preferences",
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        color = extras.textPrimary
                    )
                    Text(
                        text = "Cleanup, Recycle Bin, Archives & Theme",
                        style = MaterialTheme.typography.bodySmall,
                        color = extras.textSecondary
                    )
                }
                IconButton(onClick = { viewModel.scanCleanup() }) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Rescan", tint = extras.textPrimary)
                }
            }
        }

        // Theme Mode Switcher Card
        item {
            ExecutiveCard {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(
                            icon = Icons.Rounded.DarkMode,
                            tint = MaterialTheme.colorScheme.primary,
                            background = extras.accentTint
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text("Appearance", style = MaterialTheme.typography.titleMedium, color = extras.textPrimary)
                            Text("Light or true zero-pixel AMOLED Dark", style = MaterialTheme.typography.bodySmall, color = extras.textSecondary)
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        ThemeMode.entries.forEachIndexed { idx, mode ->
                            SegmentedButton(
                                selected = themeMode == mode,
                                onClick = { onSetThemeMode(mode) },
                                shape = SegmentedButtonDefaults.itemShape(index = idx, count = ThemeMode.entries.size),
                                label = {
                                    Text(
                                        text = when (mode) {
                                            ThemeMode.SYSTEM -> "System"
                                            ThemeMode.LIGHT -> "Light"
                                            ThemeMode.AMOLED_DARK -> "AMOLED"
                                        },
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }

        // Core Utilities
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionHeader(title = "Utilities")
                ExecutiveCard {
                    Column {
                        ToolRow(
                            icon = Icons.Rounded.DeleteSweep,
                            iconTint = extras.danger,
                            iconBg = extras.dangerTint,
                            title = "Recycle Bin",
                            subtitle = "${state.trashEntries.size} recoverable item(s) · ${
                                FileUtils.formatBytes(state.trashEntries.sumOf { it.sizeBytes })
                            }",
                            onClick = onOpenTrash
                        )
                        HairlineDivider(modifier = Modifier.padding(start = 66.dp))
                        ToolRow(
                            icon = Icons.Rounded.SwapHoriz,
                            iconTint = MaterialTheme.colorScheme.primary,
                            iconBg = extras.accentTint,
                            title = "Background Queue",
                            subtitle = "Monitor active copy, move, compress & vault tasks",
                            onClick = onOpenQueue
                        )
                        HairlineDivider(modifier = Modifier.padding(start = 66.dp))
                        ToolRow(
                            icon = Icons.Rounded.FolderZip,
                            iconTint = extras.warning,
                            iconBg = extras.warningTint,
                            title = "Browse Archives & APKs",
                            subtitle = "Filter ZIP, TAR, TAR.GZ & installer packages",
                            onClick = { onOpenSearch(FileTypeFilter.ARCHIVES) }
                        )
                        HairlineDivider(modifier = Modifier.padding(start = 66.dp))
                        ToolRow(
                            icon = Icons.Rounded.VerifiedUser,
                            iconTint = extras.success,
                            iconBg = extras.successTint,
                            title = "Storage Access Status",
                            subtitle = when (accessState) {
                                StorageAccessState.ALL_FILES_GRANTED -> "All Files Access enabled"
                                StorageAccessState.LEGACY_GRANTED -> "Storage permission granted"
                                StorageAccessState.SAF_ONLY -> "SAF scoped access active"
                                StorageAccessState.NEEDS_PERMISSION -> "Action needed: tap to grant access"
                            },
                            onClick = onOpenPermissionSheet
                        )
                    }
                }
            }
        }

        // Smart Cleanup Report
        item {
            SectionHeader(title = "Smart Cleanup Recommendations")
            if (state.isScanningCleanup) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
            }
        }

        val items = state.cleanupReport?.items.orEmpty()
        if (items.isEmpty() && !state.isScanningCleanup) {
            item {
                ExecutiveCard {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconBadge(Icons.Rounded.AutoAwesome, extras.success, extras.successTint)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text("All Clear", style = MaterialTheme.typography.titleMedium, color = extras.textPrimary)
                            Text("No clutter, APKs, or empty folders detected.", style = MaterialTheme.typography.bodySmall, color = extras.textSecondary)
                        }
                    }
                }
            }
        } else {
            items(items, key = { it.id }) { item ->
                ExecutiveCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconBadge(
                            icon = Icons.Rounded.CleaningServices,
                            tint = MaterialTheme.colorScheme.primary,
                            background = extras.accentTint
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.title, style = MaterialTheme.typography.titleSmall, color = extras.textPrimary)
                            Text(item.subtitle, style = MaterialTheme.typography.bodySmall, color = extras.textSecondary)
                            if (item.bytes > 0L) {
                                Spacer(modifier = Modifier.height(4.dp))
                                StatusPill(
                                    label = FileUtils.formatBytes(item.bytes),
                                    tint = MaterialTheme.colorScheme.primary,
                                    background = extras.accentTint
                                )
                            }
                        }
                        if (item.category == CleanupCategory.LARGE_FILES) {
                            IconButton(onClick = { onOpenSearch(FileTypeFilter.ALL) }) {
                                Icon(Icons.Rounded.Search, contentDescription = "Inspect", tint = MaterialTheme.colorScheme.primary)
                            }
                        } else {
                            Button(
                                onClick = { viewModel.cleanItem(item, onMessage) },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text("Clean", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
        }

        // Settings Toggles
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionHeader(title = "Behavior")
                ExecutiveCard {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Use Recycle Bin by default", style = MaterialTheme.typography.titleSmall, color = extras.textPrimary)
                                Text("Protect against accidental deletion", style = MaterialTheme.typography.bodySmall, color = extras.textSecondary)
                            }
                            Switch(checked = useTrashDefault, onCheckedChange = { viewModel.setUseTrashByDefault(it) })
                        }
                        HairlineDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Show hidden dotfiles", style = MaterialTheme.typography.titleSmall, color = extras.textPrimary)
                                Text("Display files starting with a period (.)", style = MaterialTheme.typography.bodySmall, color = extras.textSecondary)
                            }
                            Switch(checked = showHidden, onCheckedChange = { viewModel.setShowHiddenFiles(it) })
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
private fun ToolRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: androidx.compose.ui.graphics.Color,
    iconBg: androidx.compose.ui.graphics.Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val extras = NexVaultTheme.extras
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBadge(icon = icon, tint = iconTint, background = iconBg)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = extras.textPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = extras.textSecondary)
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = extras.textTertiary)
    }
}

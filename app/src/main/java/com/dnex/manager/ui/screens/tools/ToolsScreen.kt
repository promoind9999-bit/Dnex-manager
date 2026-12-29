package com.dnex.manager.ui.screens.tools

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Label
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dnex.manager.data.local.FileUtils
import com.dnex.manager.data.local.ShizukuHelper
import com.dnex.manager.data.local.ShizukuStatus
import com.dnex.manager.domain.model.AppLanguage
import com.dnex.manager.domain.model.CleanupCategory
import com.dnex.manager.domain.model.FileTypeFilter
import com.dnex.manager.domain.model.StorageAccessState
import com.dnex.manager.domain.model.ThemePreset
import com.dnex.manager.ui.components.ExecutiveCard
import com.dnex.manager.ui.components.HairlineDivider
import com.dnex.manager.ui.components.IconBadge
import com.dnex.manager.ui.components.SectionHeader
import com.dnex.manager.ui.components.StatusPill
import com.dnex.manager.ui.components.tvFocusable
import com.dnex.manager.ui.i18n.strings
import com.dnex.manager.ui.theme.DnexTheme

@Composable
fun ToolsScreen(
    viewModel: ToolsViewModel,
    themePreset: ThemePreset,
    appLanguage: AppLanguage,
    accessState: StorageAccessState,
    shizukuStatus: ShizukuStatus,
    onSetThemePreset: (ThemePreset) -> Unit,
    onSetLanguage: (AppLanguage) -> Unit,
    onOpenTrash: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenTransfer: () -> Unit,
    onOpenDuplicates: () -> Unit,
    onOpenBatchRename: () -> Unit,
    onOpenTags: () -> Unit,
    onOpenPermissionSheet: () -> Unit,
    onOpenSearch: (FileTypeFilter) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsState()
    val useTrashDefault by viewModel.useTrashByDefault.collectAsState()
    val showHidden by viewModel.showHiddenFiles.collectAsState()
    val extras = DnexTheme.extras
    val s = strings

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
                    Text(s.toolsTitle, style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold), color = extras.textPrimary)
                    Text(s.toolsSubtitle, style = MaterialTheme.typography.bodySmall, color = extras.textSecondary)
                }
                IconButton(onClick = { viewModel.scanCleanup() }, modifier = Modifier.tvFocusable(shape = CircleShape)) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Rescan", tint = extras.textPrimary)
                }
            }
        }

        // 4 Curated Theme Presets
        item {
            ExecutiveCard {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(Icons.Rounded.Palette, MaterialTheme.colorScheme.primary, extras.accentTint)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(s.appearance, style = MaterialTheme.typography.titleMedium, color = extras.textPrimary)
                            Text("Executive Slate · Obsidian Gold · Pearl Light · AMOLED", style = MaterialTheme.typography.bodySmall, color = extras.textSecondary)
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    val rows = ThemePreset.entries.chunked(2)
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        rows.forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                pair.forEach { preset ->
                                    val selected = preset == themePreset
                                    Surface(
                                        onClick = { onSetThemePreset(preset) },
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (selected) extras.accentTint else extras.surfaceSubtle,
                                        border = BorderStroke(
                                            width = if (selected) 1.5.dp else 1.dp,
                                            color = if (selected) MaterialTheme.colorScheme.primary else extras.hairline
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .tvFocusable(shape = RoundedCornerShape(14.dp))
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(28.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(preset.previewBgHex)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(12.dp)
                                                        .clip(CircleShape)
                                                        .background(Color(preset.previewPrimaryHex))
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(9.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = preset.label,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = extras.textPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = preset.subtitle,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = extras.textSecondary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            if (selected) {
                                                Icon(
                                                    Icons.Rounded.CheckCircle,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(16.dp)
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
        }

        // Instant English / Sinhala (සිංහල) Switcher
        item {
            ExecutiveCard {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(Icons.Rounded.Translate, extras.goldAccent, extras.goldAccent.copy(alpha = 0.14f))
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(s.language, style = MaterialTheme.typography.titleMedium, color = extras.textPrimary)
                            Text("Switch instantly without restarting", style = MaterialTheme.typography.bodySmall, color = extras.textSecondary)
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        AppLanguage.entries.forEachIndexed { idx, lang ->
                            SegmentedButton(
                                selected = appLanguage == lang,
                                onClick = { onSetLanguage(lang) },
                                shape = SegmentedButtonDefaults.itemShape(index = idx, count = AppLanguage.entries.size),
                                label = { Text(lang.nativeLabel, style = MaterialTheme.typography.labelLarge) }
                            )
                        }
                    }
                }
            }
        }

        // Power Suite Utilities
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionHeader(title = s.utilities)
                ExecutiveCard {
                    Column {
                        ToolRow(Icons.Rounded.Wifi, MaterialTheme.colorScheme.primary, extras.accentTint, s.wifiTransfer, s.wifiTransferSub, onOpenTransfer)
                        HairlineDivider(modifier = Modifier.padding(start = 66.dp))
                        ToolRow(Icons.Rounded.ContentCopy, extras.goldAccent, extras.goldAccent.copy(alpha = 0.14f), s.duplicateFinder, s.duplicateFinderSub, onOpenDuplicates)
                        HairlineDivider(modifier = Modifier.padding(start = 66.dp))
                        ToolRow(Icons.Rounded.DriveFileRenameOutline, Color(0xFF7C3AED), Color(0xFF7C3AED).copy(alpha = 0.12f), s.batchRename, s.batchRenameSub, onOpenBatchRename)
                        HairlineDivider(modifier = Modifier.padding(start = 66.dp))
                        ToolRow(Icons.Rounded.Label, extras.success, extras.successTint, s.smartTags, s.smartTagsSub, onOpenTags)
                        HairlineDivider(modifier = Modifier.padding(start = 66.dp))
                        ToolRow(
                            Icons.Rounded.DeleteSweep, extras.danger, extras.dangerTint, s.recycleBin,
                            "${state.trashEntries.size} recoverable · ${FileUtils.formatBytes(state.trashEntries.sumOf { it.sizeBytes })}",
                            onOpenTrash
                        )
                        HairlineDivider(modifier = Modifier.padding(start = 66.dp))
                        ToolRow(Icons.Rounded.SwapHoriz, MaterialTheme.colorScheme.primary, extras.accentTint, s.backgroundQueue, "Live copy, move, compress & vault tasks", onOpenQueue)
                        HairlineDivider(modifier = Modifier.padding(start = 66.dp))
                        ToolRow(Icons.Rounded.FolderZip, extras.warning, extras.warningTint, "Archives & APKs", "Browse ZIP, TAR, TAR.GZ & APK files") {
                            onOpenSearch(FileTypeFilter.ARCHIVES)
                        }
                        HairlineDivider(modifier = Modifier.padding(start = 66.dp))
                        ToolRow(
                            Icons.Rounded.Security,
                            if (shizukuStatus == ShizukuStatus.READY) extras.success else extras.textSecondary,
                            if (shizukuStatus == ShizukuStatus.READY) extras.successTint else extras.surfaceSubtle,
                            "${s.shizukuMode} · ${shizukuStatus.label}",
                            shizukuStatus.detail
                        ) {
                            val intent = ShizukuHelper.createLaunchIntent(context)
                            if (intent != null) {
                                runCatching { context.startActivity(intent) }
                            } else {
                                onMessage("Shizuku not installed. Standard Scoped Storage & SAF remain active.")
                            }
                        }
                        HairlineDivider(modifier = Modifier.padding(start = 66.dp))
                        ToolRow(
                            Icons.Rounded.VerifiedUser, extras.success, extras.successTint, s.storageAccessStatus,
                            when (accessState) {
                                StorageAccessState.ALL_FILES_GRANTED -> "All Files Access enabled"
                                StorageAccessState.LEGACY_GRANTED -> "Storage permission granted"
                                StorageAccessState.SAF_ONLY -> "SAF scoped access active"
                                StorageAccessState.NEEDS_PERMISSION -> "Action needed: tap to grant access"
                            },
                            onOpenPermissionSheet
                        )
                    }
                }
            }
        }

        // Smart Cleanup Advisor
        item {
            SectionHeader(title = s.smartInsights)
            if (state.isScanningCleanup) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
            }
        }

        val items = state.cleanupReport?.items.orEmpty()
        if (items.isEmpty() && !state.isScanningCleanup) {
            item {
                ExecutiveCard {
                    Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(Icons.Rounded.AutoAwesome, extras.success, extras.successTint)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text("All Clear", style = MaterialTheme.typography.titleMedium, color = extras.textPrimary)
                            Text("No clutter, leftover APKs, or empty folders detected.", style = MaterialTheme.typography.bodySmall, color = extras.textSecondary)
                        }
                    }
                }
            }
        } else {
            items(items, key = { it.id }) { item ->
                ExecutiveCard {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconBadge(Icons.Rounded.CleaningServices, MaterialTheme.colorScheme.primary, extras.accentTint)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.title, style = MaterialTheme.typography.titleSmall, color = extras.textPrimary)
                            Text(item.subtitle, style = MaterialTheme.typography.bodySmall, color = extras.textSecondary)
                            if (item.bytes > 0L) {
                                Spacer(modifier = Modifier.height(4.dp))
                                StatusPill(FileUtils.formatBytes(item.bytes), MaterialTheme.colorScheme.primary, extras.accentTint)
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
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.tvFocusable(shape = RoundedCornerShape(10.dp))
                            ) {
                                Text("Clean", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
        }

        // Behavior toggles
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionHeader(title = s.behavior)
                ExecutiveCard {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(s.useTrashDefault, style = MaterialTheme.typography.titleSmall, color = extras.textPrimary)
                                Text("Protect against accidental deletion", style = MaterialTheme.typography.bodySmall, color = extras.textSecondary)
                            }
                            Switch(checked = useTrashDefault, onCheckedChange = { viewModel.setUseTrashByDefault(it) })
                        }
                        HairlineDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(s.showHiddenDotfiles, style = MaterialTheme.typography.titleSmall, color = extras.textPrimary)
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
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val extras = DnexTheme.extras
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .tvFocusable(shape = RoundedCornerShape(10.dp), scaleOnFocus = 1.01f)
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

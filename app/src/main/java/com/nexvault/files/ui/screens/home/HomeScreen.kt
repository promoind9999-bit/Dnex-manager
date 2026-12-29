package com.nexvault.files.ui.screens.home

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nexvault.files.data.cache.ThumbnailCache
import com.nexvault.files.data.local.FileUtils
import com.nexvault.files.domain.model.FileCategory
import com.nexvault.files.domain.model.FileItem
import com.nexvault.files.domain.model.FileTypeFilter
import com.nexvault.files.domain.model.PinnedFolder
import com.nexvault.files.domain.model.StorageAccessState
import com.nexvault.files.domain.model.StorageCategory
import com.nexvault.files.domain.model.ThemeMode
import com.nexvault.files.ui.components.ExecutiveCard
import com.nexvault.files.ui.components.FileThumbnail
import com.nexvault.files.ui.components.FileTypeIcon
import com.nexvault.files.ui.components.IconBadge
import com.nexvault.files.ui.components.SectionHeader
import com.nexvault.files.ui.components.StatusPill
import com.nexvault.files.ui.components.StorageBreakdownCard
import com.nexvault.files.ui.theme.NexVaultTheme

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    thumbnailCache: ThumbnailCache,
    themeMode: ThemeMode,
    accessState: StorageAccessState,
    activeOperationsCount: Int,
    onCycleTheme: () -> Unit,
    onOpenPermissionSheet: () -> Unit,
    onOpenQueueSheet: () -> Unit,
    onOpenSearch: (FileTypeFilter) -> Unit,
    onOpenFolder: (String) -> Unit,
    onOpenFile: (FileItem) -> Unit,
    onOpenCleanup: () -> Unit,
    onOpenVault: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val pinned by viewModel.pinnedFolders.collectAsState()
    val extras = NexVaultTheme.extras

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Executive Top Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "NexVault",
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                            color = extras.textPrimary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        StatusPill(
                            label = "PRO",
                            tint = MaterialTheme.colorScheme.primary,
                            background = extras.accentTint
                        )
                    }
                    Text(
                        text = "Executive Workspace Storage",
                        style = MaterialTheme.typography.bodySmall,
                        color = extras.textSecondary
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onOpenQueueSheet) {
                        BadgedBox(
                            badge = {
                                if (activeOperationsCount > 0) {
                                    Badge(containerColor = MaterialTheme.colorScheme.primary) {
                                        Text("$activeOperationsCount")
                                    }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SwapVert,
                                contentDescription = "Operations Queue",
                                tint = extras.textPrimary
                            )
                        }
                    }
                    IconButton(onClick = { viewModel.refresh() }) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Refresh Dashboard",
                            tint = extras.textPrimary
                        )
                    }
                    IconButton(onClick = onCycleTheme) {
                        Icon(
                            imageVector = if (extras.isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                            contentDescription = "Toggle Theme (${themeMode.label})",
                            tint = extras.textPrimary
                        )
                    }
                }
            }
        }

        // Instant Search Bar CTA
        item {
            ExecutiveCard(onClick = { onOpenSearch(FileTypeFilter.ALL) }) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = extras.textTertiary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Deep search files, extensions, size…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = extras.textTertiary,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(extras.surfaceSubtle)
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "FILTER",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = extras.textSecondary
                        )
                    }
                }
            }
        }

        // Permission Prompt Banner (if needed)
        if (accessState == StorageAccessState.NEEDS_PERMISSION) {
            item {
                ExecutiveCard(onClick = onOpenPermissionSheet) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(extras.warningTint)
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconBadge(
                            icon = Icons.Rounded.WarningAmber,
                            tint = extras.warning,
                            background = extras.warning.copy(alpha = 0.14f)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Storage Access Required",
                                style = MaterialTheme.typography.titleSmall,
                                color = extras.textPrimary
                            )
                            Text(
                                text = "Enable All Files Access or choose a SAF folder",
                                style = MaterialTheme.typography.bodySmall,
                                color = extras.textSecondary
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = extras.warning
                        )
                    }
                }
            }
        }

        // Interactive Storage Donut & Bar Card
        item {
            StorageBreakdownCard(
                summary = state.storageSummary,
                onCategoryClick = { category ->
                    val filter = when (category) {
                        StorageCategory.IMAGES -> FileTypeFilter.IMAGES
                        StorageCategory.VIDEOS -> FileTypeFilter.VIDEOS
                        StorageCategory.AUDIO -> FileTypeFilter.AUDIO
                        StorageCategory.DOCUMENTS -> FileTypeFilter.DOCUMENTS
                        StorageCategory.APKS -> FileTypeFilter.APKS
                        StorageCategory.ARCHIVES -> FileTypeFilter.ARCHIVES
                        StorageCategory.SYSTEM_OTHER -> FileTypeFilter.ALL
                    }
                    onOpenSearch(filter)
                }
            )
        }

        // Smart Cleanup Card
        item {
            val report = state.cleanupReport
            val reclaimable = report?.totalReclaimableBytes ?: 0L
            val issuesCount = report?.items?.size ?: 0
            ExecutiveCard(onClick = onOpenCleanup) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconBadge(
                        icon = Icons.Rounded.AutoAwesome,
                        tint = if (reclaimable > 0L) MaterialTheme.colorScheme.primary else extras.success,
                        background = if (reclaimable > 0L) extras.accentTint else extras.successTint
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Smart Cleanup",
                            style = MaterialTheme.typography.titleMedium,
                            color = extras.textPrimary
                        )
                        Text(
                            text = when {
                                report == null -> "Scanning storage hygiene…"
                                reclaimable > 0L -> "${FileUtils.formatBytes(reclaimable)} reclaimable across $issuesCount category group(s)"
                                else -> "Storage looks clean and well organized"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = extras.textSecondary
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(extras.accentTint)
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = "Review",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // Quick Access Pinned Folders
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionHeader(title = "Quick Access")
                val rows = pinned.chunked(2)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    rows.forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            pair.forEach { folder ->
                                PinnedFolderCard(
                                    folder = folder,
                                    onClick = { onOpenFolder(folder.path) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (pair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        // Recent Files Carousel
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionHeader(
                    title = "Recent Files",
                    actionLabel = "See all",
                    onAction = { onOpenSearch(FileTypeFilter.ALL) }
                )
                if (state.recentFiles.isEmpty()) {
                    ExecutiveCard {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Recent documents and media will appear here once storage access is enabled.",
                                style = MaterialTheme.typography.bodySmall,
                                color = extras.textSecondary
                            )
                        }
                    }
                } else {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(state.recentFiles, key = { it.path }) { item ->
                            RecentFileCard(
                                item = item,
                                thumbnailCache = thumbnailCache,
                                onClick = { onOpenFile(item) }
                            )
                        }
                    }
                }
            }
        }

        // Encrypted Vault Security Card
        item {
            ExecutiveCard(onClick = onOpenVault) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF0F172A)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = Color(0xFF60A5FA),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "NexVault Encrypted Container",
                            style = MaterialTheme.typography.titleMedium,
                            color = extras.textPrimary
                        )
                        Text(
                            text = "AES-256-GCM authenticated protection for confidential files",
                            style = MaterialTheme.typography.bodySmall,
                            color = extras.textSecondary
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = extras.textTertiary
                    )
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun PinnedFolderCard(
    folder: PinnedFolder,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extras = NexVaultTheme.extras
    ExecutiveCard(modifier = modifier, onClick = onClick) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FileTypeIcon(
                category = FileCategory.FOLDER,
                size = 38.dp,
                folderTint = Color(folder.accentHex)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = folder.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = extras.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Pinned",
                    style = MaterialTheme.typography.labelSmall,
                    color = extras.textTertiary
                )
            }
        }
    }
}

@Composable
private fun RecentFileCard(
    item: FileItem,
    thumbnailCache: ThumbnailCache,
    onClick: () -> Unit
) {
    val extras = NexVaultTheme.extras
    ExecutiveCard(
        modifier = Modifier.width(142.dp),
        onClick = onClick
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            FileThumbnail(
                item = item,
                thumbnailCache = thumbnailCache,
                size = 122.dp,
                cornerRadius = 10.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(86.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = item.name,
                style = MaterialTheme.typography.labelLarge,
                color = extras.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${FileUtils.formatBytes(item.sizeBytes)} · ${FileUtils.formatDate(item.lastModifiedMillis)}",
                style = MaterialTheme.typography.labelSmall,
                color = extras.textTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

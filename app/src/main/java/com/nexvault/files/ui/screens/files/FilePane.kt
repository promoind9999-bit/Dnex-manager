package com.nexvault.files.ui.screens.files

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nexvault.files.data.cache.ThumbnailCache
import com.nexvault.files.data.local.FileUtils
import com.nexvault.files.domain.model.FileItem
import com.nexvault.files.domain.model.ViewMode
import com.nexvault.files.ui.components.EmptyStateView
import com.nexvault.files.ui.components.FileThumbnail
import com.nexvault.files.ui.components.HairlineDivider
import com.nexvault.files.ui.theme.NexVaultTheme

@Composable
fun FilePane(
    pane: PaneState,
    rootPath: String,
    isActivePane: Boolean,
    showPaneBorder: Boolean,
    viewMode: ViewMode,
    thumbnailCache: ThumbnailCache,
    onFocusPane: () -> Unit,
    onBreadcrumbClick: (String) -> Unit,
    onItemClick: (FileItem) -> Unit,
    onItemLongClick: (FileItem) -> Unit,
    onItemMenuClick: (FileItem) -> Unit,
    onRequestPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extras = NexVaultTheme.extras
    val borderStroke = if (showPaneBorder) {
        BorderStroke(
            width = if (isActivePane) 1.5.dp else 1.dp,
            color = if (isActivePane) MaterialTheme.colorScheme.primary else extras.hairline
        )
    } else null

    Surface(
        modifier = modifier
            .fillMaxSize()
            .clickable(enabled = showPaneBorder && !isActivePane) { onFocusPane() },
        color = MaterialTheme.colorScheme.background,
        shape = if (showPaneBorder) RoundedCornerShape(14.dp) else RoundedCornerShape(0.dp),
        border = borderStroke
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Breadcrumbs bar
            val segments = if (pane.isSaf) {
                listOf(com.nexvault.files.domain.model.BreadcrumbSegment("SAF Folder", pane.currentPath))
            } else {
                FileUtils.buildBreadcrumbs(pane.currentPath, rootPath)
            }
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(extras.surfaceElevated)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(segments.indices.toList()) { idx ->
                    val seg = segments[idx]
                    val isLast = idx == segments.lastIndex
                    Text(
                        text = seg.label,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (isLast) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (isLast) MaterialTheme.colorScheme.primary else extras.textSecondary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable {
                                onFocusPane()
                                onBreadcrumbClick(seg.path)
                            }
                            .padding(horizontal = 6.dp, vertical = 3.dp)
                    )
                    if (!isLast) {
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = extras.textTertiary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
            HairlineDivider()

            when {
                pane.isLoading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(strokeWidth = 2.5.dp)
                    }
                }
                pane.error != null -> {
                    EmptyStateView(
                        icon = Icons.Rounded.LockOpen,
                        title = "Cannot Open Folder",
                        subtitle = pane.error,
                        actionLabel = "Grant Access",
                        onAction = onRequestPermission,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                pane.items.isEmpty() -> {
                    EmptyStateView(
                        icon = Icons.Rounded.FolderOpen,
                        title = "Empty Folder",
                        subtitle = "Tap + to create a new folder or file here.",
                        modifier = Modifier.fillMaxSize()
                    )
                }
                viewMode == ViewMode.GRID -> {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 104.dp),
                        contentPadding = PaddingValues(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(pane.items, key = { it.path }) { item ->
                            FileGridTile(
                                item = item,
                                selected = item.path in pane.selectedPaths,
                                thumbnailCache = thumbnailCache,
                                onClick = {
                                    onFocusPane()
                                    onItemClick(item)
                                },
                                onLongClick = {
                                    onFocusPane()
                                    onItemLongClick(item)
                                }
                            )
                        }
                    }
                }
                else -> {
                    val isCompact = viewMode == ViewMode.COMPACT
                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 96.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(pane.items, key = { it.path }) { item ->
                            FileListRow(
                                item = item,
                                selected = item.path in pane.selectedPaths,
                                compact = isCompact,
                                thumbnailCache = thumbnailCache,
                                onClick = {
                                    onFocusPane()
                                    onItemClick(item)
                                },
                                onLongClick = {
                                    onFocusPane()
                                    onItemLongClick(item)
                                },
                                onMoreClick = {
                                    onFocusPane()
                                    onItemMenuClick(item)
                                }
                            )
                            HairlineDivider(modifier = Modifier.padding(start = if (isCompact) 54.dp else 70.dp))
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FileListRow(
    item: FileItem,
    selected: Boolean,
    compact: Boolean,
    thumbnailCache: ThumbnailCache,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onMoreClick: () -> Unit
) {
    val extras = NexVaultTheme.extras
    val haptic = LocalHapticFeedback.current
    val bg = if (selected) extras.accentTint else Color.Transparent

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(bg)
            .combinedClickable(
                onClick = onClick,
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongClick()
                }
            )
            .padding(
                horizontal = 14.dp,
                vertical = if (compact) 7.dp else 11.dp
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box {
            FileThumbnail(
                item = item,
                thumbnailCache = thumbnailCache,
                size = if (compact) 32.dp else 44.dp,
                cornerRadius = if (compact) 8.dp else 11.dp
            )
            if (selected) {
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .align(Alignment.BottomEnd)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.name,
                style = if (compact) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.titleMedium,
                color = extras.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!compact) {
                Spacer(modifier = Modifier.height(2.dp))
                val meta = if (item.isDirectory) {
                    "${item.childCount} item${if (item.childCount == 1) "" else "s"} · ${FileUtils.formatDate(item.lastModifiedMillis)}"
                } else {
                    "${FileUtils.formatBytes(item.sizeBytes)} · ${FileUtils.formatDate(item.lastModifiedMillis)}"
                }
                Text(
                    text = meta,
                    style = MaterialTheme.typography.bodySmall,
                    color = extras.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (compact) {
            Text(
                text = if (item.isDirectory) "${item.childCount}" else FileUtils.formatBytes(item.sizeBytes),
                style = MaterialTheme.typography.labelSmall,
                color = extras.textTertiary,
                modifier = Modifier.padding(end = 6.dp)
            )
        }

        IconButton(onClick = onMoreClick, modifier = Modifier.size(34.dp)) {
            Icon(
                imageVector = Icons.Rounded.MoreVert,
                contentDescription = "More options",
                tint = extras.textTertiary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FileGridTile(
    item: FileItem,
    selected: Boolean,
    thumbnailCache: ThumbnailCache,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val extras = NexVaultTheme.extras
    val haptic = LocalHapticFeedback.current

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongClick()
                }
            ),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) extras.accentTint else extras.surfaceElevated,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else extras.hairline
        )
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box {
                FileThumbnail(
                    item = item,
                    thumbnailCache = thumbnailCache,
                    size = 64.dp,
                    cornerRadius = 12.dp
                )
                if (selected) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .size(20.dp)
                            .align(Alignment.TopEnd)
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = item.name,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                color = extras.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.height(30.dp)
            )
            Text(
                text = if (item.isDirectory) "${item.childCount} items" else FileUtils.formatBytes(item.sizeBytes),
                style = MaterialTheme.typography.labelSmall,
                color = extras.textTertiary,
                maxLines = 1
            )
        }
    }
}

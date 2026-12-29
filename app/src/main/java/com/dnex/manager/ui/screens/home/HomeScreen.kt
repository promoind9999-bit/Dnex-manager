package com.dnex.manager.ui.screens.home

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
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dnex.manager.data.cache.ThumbnailCache
import com.dnex.manager.data.local.DeviceProfile
import com.dnex.manager.data.local.FileUtils
import com.dnex.manager.domain.model.AppLanguage
import com.dnex.manager.domain.model.FileCategory
import com.dnex.manager.domain.model.FileItem
import com.dnex.manager.domain.model.FileTypeFilter
import com.dnex.manager.domain.model.PinnedFolder
import com.dnex.manager.domain.model.StorageAccessState
import com.dnex.manager.domain.model.StorageCategory
import com.dnex.manager.domain.model.ThemePreset
import com.dnex.manager.ui.components.ExecutiveCard
import com.dnex.manager.ui.components.FileThumbnail
import com.dnex.manager.ui.components.FileTypeIcon
import com.dnex.manager.ui.components.IconBadge
import com.dnex.manager.ui.components.SectionHeader
import com.dnex.manager.ui.components.StatusPill
import com.dnex.manager.ui.components.StorageBreakdownCard
import com.dnex.manager.ui.components.tvFocusable
import com.dnex.manager.ui.i18n.strings
import com.dnex.manager.ui.theme.DnexTheme

private data class SmartPillItem(
    val label: String,
    val icon: ImageVector,
    val color: Color,
    val query: String,
    val filter: FileTypeFilter
)

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    thumbnailCache: ThumbnailCache,
    deviceProfile: DeviceProfile,
    themePreset: ThemePreset,
    appLanguage: AppLanguage,
    accessState: StorageAccessState,
    activeOperationsCount: Int,
    onCycleThemePreset: () -> Unit,
    onToggleLanguage: () -> Unit,
    onOpenPermissionSheet: () -> Unit,
    onOpenQueueSheet: () -> Unit,
    onOpenSearch: (FileTypeFilter, String) -> Unit,
    onOpenFolder: (String) -> Unit,
    onOpenFile: (FileItem) -> Unit,
    onOpenDuplicates: () -> Unit,
    onOpenTransfer: () -> Unit,
    onOpenVault: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val pinned by viewModel.pinnedFolders.collectAsState()
    val extras = DnexTheme.extras
    val s = strings

    val smartPills = listOf(
        SmartPillItem(s.catDocs, Icons.Rounded.Description, Color(0xFF2563EB), "", FileTypeFilter.DOCUMENTS),
        SmartPillItem(s.catInvoices, Icons.Rounded.ReceiptLong, Color(0xFFD4AF37), "invoice", FileTypeFilter.ALL),
        SmartPillItem(s.catMedia, Icons.Rounded.Image, Color(0xFF7C3AED), "", FileTypeFilter.IMAGES),
        SmartPillItem(s.catApks, Icons.Rounded.Android, Color(0xFF16A34A), "", FileTypeFilter.APKS),
        SmartPillItem(s.catArchives, Icons.Rounded.FolderZip, Color(0xFFD97706), "", FileTypeFilter.ARCHIVES),
        SmartPillItem(s.catLarge, Icons.Rounded.Storage, Color(0xFFDC2626), "large > 50mb", FileTypeFilter.ALL),
        SmartPillItem(s.catScreenshots, Icons.Rounded.Screenshot, Color(0xFF0891B2), "screenshots", FileTypeFilter.IMAGES)
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(
            horizontal = if (deviceProfile.isTv) 28.dp else 16.dp,
            vertical = if (deviceProfile.isTv) 20.dp else 14.dp
        ),
        verticalArrangement = Arrangement.spacedBy(if (deviceProfile.isTv) 20.dp else 16.dp)
    ) {
        // Luxury Header Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = s.appTitle,
                            style = if (deviceProfile.isTv) MaterialTheme.typography.displaySmall else MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                            color = extras.textPrimary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        StatusPill(
                            label = if (deviceProfile.isTv) "TV" else "PRO",
                            tint = extras.goldAccent,
                            background = extras.goldAccent.copy(alpha = 0.14f)
                        )
                    }
                    Text(
                        text = if (deviceProfile.isTv) s.tvRemoteHint else "${s.appSubtitle} · ${themePreset.label}",
                        style = MaterialTheme.typography.bodySmall,
                        color = extras.textSecondary
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onToggleLanguage, modifier = Modifier.tvFocusable(shape = CircleShape)) {
                        Icon(
                            imageVector = Icons.Rounded.Translate,
                            contentDescription = "Language (${appLanguage.nativeLabel})",
                            tint = extras.textPrimary
                        )
                    }
                    IconButton(onClick = onOpenQueueSheet, modifier = Modifier.tvFocusable(shape = CircleShape)) {
                        BadgedBox(
                            badge = {
                                if (activeOperationsCount > 0) {
                                    Badge(containerColor = MaterialTheme.colorScheme.primary) {
                                        Text("$activeOperationsCount")
                                    }
                                }
                            }
                        ) {
                            Icon(Icons.Rounded.SwapVert, contentDescription = "Queue", tint = extras.textPrimary)
                        }
                    }
                    IconButton(onClick = { viewModel.refresh() }, modifier = Modifier.tvFocusable(shape = CircleShape)) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = extras.textPrimary)
                    }
                    IconButton(onClick = onCycleThemePreset, modifier = Modifier.tvFocusable(shape = CircleShape)) {
                        Icon(Icons.Rounded.Palette, contentDescription = "Switch Theme", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        // Natural-Language Smart Search Bar CTA
        item {
            ExecutiveCard(
                onClick = { onOpenSearch(FileTypeFilter.ALL, "") },
                modifier = Modifier.tvFocusable(shape = MaterialTheme.shapes.large)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = if (deviceProfile.isTv) 16.dp else 13.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = s.searchPlaceholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = extras.textTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    StatusPill(
                        label = "AI",
                        tint = MaterialTheme.colorScheme.primary,
                        background = extras.accentTint
                    )
                }
            }
        }

        // Permission Prompt Banner (if needed)
        if (accessState == StorageAccessState.NEEDS_PERMISSION) {
            item {
                ExecutiveCard(
                    onClick = onOpenPermissionSheet,
                    modifier = Modifier.tvFocusable(shape = MaterialTheme.shapes.large)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(extras.warningTint)
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconBadge(Icons.Rounded.WarningAmber, extras.warning, extras.warning.copy(alpha = 0.14f))
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Storage Access Required", style = MaterialTheme.typography.titleSmall, color = extras.textPrimary)
                            Text("Grant All Files Access or choose a SAF folder", style = MaterialTheme.typography.bodySmall, color = extras.textSecondary)
                        }
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = extras.warning)
                    }
                }
            }
        }

        // One-Tap Smart Category Pills
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionHeader(title = s.smartCategories)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(smartPills) { pill ->
                        Surface(
                            onClick = { onOpenSearch(pill.filter, pill.query) },
                            shape = RoundedCornerShape(14.dp),
                            color = extras.surfaceElevated,
                            border = androidx.compose.foundation.BorderStroke(1.dp, extras.hairline),
                            modifier = Modifier.tvFocusable(shape = RoundedCornerShape(14.dp))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = if (deviceProfile.isTv) 13.dp else 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(pill.icon, contentDescription = null, tint = pill.color, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = pill.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = extras.textPrimary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Interactive Storage Ring & Bar Card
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
                    onOpenSearch(filter, "")
                }
            )
        }

        // Smart Insights + Wireless Transfer Dual Cards
        item {
            val report = state.cleanupReport
            val reclaimable = report?.totalReclaimableBytes ?: 0L
            val issuesCount = report?.items?.size ?: 0
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ExecutiveCard(
                    onClick = onOpenDuplicates,
                    modifier = Modifier
                        .weight(1f)
                        .tvFocusable(shape = MaterialTheme.shapes.large)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        IconBadge(
                            icon = Icons.Rounded.AutoAwesome,
                            tint = if (reclaimable > 0L) extras.goldAccent else extras.success,
                            background = if (reclaimable > 0L) extras.goldAccent.copy(alpha = 0.14f) else extras.successTint
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(s.smartInsights, style = MaterialTheme.typography.titleSmall, color = extras.textPrimary)
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (reclaimable > 0L) "${FileUtils.formatBytes(reclaimable)} reclaimable · $issuesCount tips"
                            else "Find exact SHA-256 duplicates",
                            style = MaterialTheme.typography.labelSmall,
                            color = extras.textSecondary,
                            maxLines = 2
                        )
                    }
                }

                ExecutiveCard(
                    onClick = onOpenTransfer,
                    modifier = Modifier
                        .weight(1f)
                        .tvFocusable(shape = MaterialTheme.shapes.large)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        IconBadge(
                            icon = Icons.Rounded.Wifi,
                            tint = MaterialTheme.colorScheme.primary,
                            background = extras.accentTint
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(s.wifiTransfer, style = MaterialTheme.typography.titleSmall, color = extras.textPrimary)
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "QR code · Phone ↔ TV ↔ PC",
                            style = MaterialTheme.typography.labelSmall,
                            color = extras.textSecondary,
                            maxLines = 2
                        )
                    }
                }
            }
        }

        // Pinned Workspaces
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionHeader(title = s.pinnedWorkspaces)
                val columns = if (deviceProfile.isWide || deviceProfile.isTv) 3 else 2
                val rows = pinned.chunked(columns)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    rows.forEach { group ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            group.forEach { folder ->
                                PinnedFolderCard(
                                    folder = folder,
                                    onClick = { onOpenFolder(folder.path) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            repeat(columns - group.size) {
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
                    title = s.recentFiles,
                    actionLabel = s.seeAll,
                    onAction = { onOpenSearch(FileTypeFilter.ALL, "") }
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
                                isTv = deviceProfile.isTv,
                                onClick = { onOpenFile(item) }
                            )
                        }
                    }
                }
            }
        }

        // Encrypted Vault Security Banner
        item {
            ExecutiveCard(
                onClick = onOpenVault,
                modifier = Modifier.tvFocusable(shape = MaterialTheme.shapes.large)
            ) {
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
                            .background(Color(0xFF0B0D12)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = extras.goldAccent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(s.vaultTitle, style = MaterialTheme.typography.titleMedium, color = extras.textPrimary)
                        Text(
                            text = "AES-256-GCM · Biometrics + Auto-Lock",
                            style = MaterialTheme.typography.bodySmall,
                            color = extras.textSecondary
                        )
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = extras.textTertiary)
                }
            }
        }

        item { Spacer(modifier = Modifier.height(14.dp)) }
    }
}

@Composable
private fun PinnedFolderCard(
    folder: PinnedFolder,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extras = DnexTheme.extras
    ExecutiveCard(
        modifier = modifier.tvFocusable(shape = MaterialTheme.shapes.large),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FileTypeIcon(category = FileCategory.FOLDER, size = 38.dp, folderTint = Color(folder.accentHex))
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
                    text = "Workspace",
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
    isTv: Boolean,
    onClick: () -> Unit
) {
    val extras = DnexTheme.extras
    ExecutiveCard(
        modifier = Modifier
            .width(if (isTv) 174.dp else 144.dp)
            .tvFocusable(shape = MaterialTheme.shapes.large),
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
                    .height(if (isTv) 104.dp else 86.dp)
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

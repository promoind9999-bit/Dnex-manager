package com.dnex.manager.ui.screens.files

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.Splitscreen
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.ViewList
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.dnex.manager.data.cache.ThumbnailCache
import com.dnex.manager.data.local.FileUtils
import com.dnex.manager.domain.model.ClipboardAction
import com.dnex.manager.domain.model.FileClipboard
import com.dnex.manager.domain.model.FileItem
import com.dnex.manager.domain.model.ViewMode
import com.dnex.manager.ui.components.CompressArchiveDialog
import com.dnex.manager.ui.components.DeleteConfirmDialog
import com.dnex.manager.ui.components.HairlineDivider
import com.dnex.manager.ui.components.PropertiesDialog
import com.dnex.manager.ui.components.SortOptionsDialog
import com.dnex.manager.ui.components.TextInputDialog
import com.dnex.manager.ui.theme.DnexTheme

@Composable
fun FilesScreen(
    viewModel: FilesViewModel,
    thumbnailCache: ThumbnailCache,
    clipboard: FileClipboard?,
    onSetClipboard: (ClipboardAction, List<FileItem>) -> Unit,
    onClearClipboard: () -> Unit,
    onOpenFile: (FileItem) -> Unit,
    onShareItems: (List<FileItem>) -> Unit,
    onSetWallpaper: (FileItem) -> Unit = {},
    onOpenSearch: () -> Unit,
    onRequestPermission: () -> Unit,
    onNavigateToVault: () -> Unit,
    onMessage: (String) -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val viewMode by viewModel.viewMode.collectAsState()
    val sortOption by viewModel.sortOption.collectAsState()
    val showHidden by viewModel.showHidden.collectAsState()
    val useTrashDefault by viewModel.useTrashByDefault.collectAsState()
    val extras = DnexTheme.extras
    val config = LocalConfiguration.current
    val isLandscape = config.screenWidthDp >= 640

    var showCreateMenu by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var showNewFileDialog by remember { mutableStateOf(false) }
    var showSortDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<FileItem?>(null) }
    var propertiesTarget by remember { mutableStateOf<FileItem?>(null) }
    var deleteTargets by remember { mutableStateOf<List<FileItem>?>(null) }
    var compressTargets by remember { mutableStateOf<List<FileItem>?>(null) }
    var itemMenuTarget by remember { mutableStateOf<FileItem?>(null) }

    val selectedItems = state.selectedItems
    val isSelecting = selectedItems.isNotEmpty()

    BackHandler(enabled = isSelecting || state.activePane.currentPath != state.rootPath) {
        viewModel.navigateUp()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Toolbar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(extras.surfaceElevated)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isSelecting) "${selectedItems.size} selected" else "Files",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = extras.textPrimary,
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 4.dp)
                )

                if (isSelecting) {
                    IconButton(onClick = { viewModel.selectAll() }) {
                        Icon(Icons.Rounded.SelectAll, contentDescription = "Select All", tint = extras.textPrimary)
                    }
                    IconButton(onClick = { viewModel.clearSelection() }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear Selection", tint = extras.textPrimary)
                    }
                } else {
                    IconButton(onClick = onOpenSearch) {
                        Icon(Icons.Rounded.Search, contentDescription = "Search", tint = extras.textPrimary)
                    }
                    IconButton(onClick = { viewModel.cycleViewMode() }) {
                        val icon = when (viewMode) {
                            ViewMode.LIST -> Icons.Rounded.GridView
                            ViewMode.GRID -> Icons.Rounded.ViewAgenda
                            ViewMode.COMPACT -> Icons.Rounded.ViewList
                        }
                        Icon(icon, contentDescription = "Switch View Mode", tint = extras.textPrimary)
                    }
                    IconButton(onClick = { viewModel.toggleDualPane() }) {
                        Icon(
                            imageVector = Icons.Rounded.Splitscreen,
                            contentDescription = "Toggle Dual Pane",
                            tint = if (state.isDualPane) MaterialTheme.colorScheme.primary else extras.textPrimary
                        )
                    }
                    Box {
                        IconButton(onClick = { showOverflowMenu = true }) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = "Options", tint = extras.textPrimary)
                        }
                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Sort by ${sortOption.field.label}") },
                                leadingIcon = { Icon(Icons.Rounded.Sort, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    showSortDialog = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(if (showHidden) "Hide dotfiles" else "Show hidden files") },
                                leadingIcon = {
                                    Icon(
                                        if (showHidden) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = null
                                    )
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    viewModel.toggleShowHidden()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Pin folder to Home") },
                                leadingIcon = { Icon(Icons.Rounded.PushPin, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    viewModel.pinCurrentFolder(onMessage)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Refresh") },
                                leadingIcon = { Icon(Icons.Rounded.Refresh, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    viewModel.refreshAllVisiblePanes()
                                }
                            )
                        }
                    }
                }
            }

            // Multi-Tab Strip
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(extras.surfaceElevated)
                    .padding(bottom = 8.dp),
                contentPadding = PaddingValues(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                itemsIndexed(state.tabs) { index, tab ->
                    val active = index == state.activeTabIndex
                    Surface(
                        onClick = { viewModel.selectTab(index) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (active) extras.accentTint else extras.surfaceSubtle,
                        border = BorderStroke(
                            1.dp,
                            if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f) else Color.Transparent
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 12.dp, end = if (state.tabs.size > 1) 4.dp else 12.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = tab.title,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (active) MaterialTheme.colorScheme.primary else extras.textSecondary,
                                maxLines = 1
                            )
                            if (state.tabs.size > 1) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Close Tab",
                                    tint = if (active) MaterialTheme.colorScheme.primary else extras.textTertiary,
                                    modifier = Modifier
                                        .padding(start = 4.dp)
                                        .size(16.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .clickable { viewModel.closeTab(index) }
                                )
                            }
                        }
                    }
                }
                item {
                    Surface(
                        onClick = { viewModel.addTab() },
                        shape = RoundedCornerShape(10.dp),
                        color = extras.surfaceSubtle
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "New Tab",
                            tint = extras.textSecondary,
                            modifier = Modifier
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                .size(18.dp)
                        )
                    }
                }
            }
            HairlineDivider()

            // Pending Clipboard Paste Banner
            if (clipboard != null) {
                Surface(
                    color = extras.accentTint,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentPaste,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${clipboard.items.size} item(s) ready to ${if (clipboard.action == ClipboardAction.COPY) "copy" else "move"}",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onClearClipboard) {
                            Text("Cancel")
                        }
                        Button(
                            onClick = {
                                viewModel.pasteClipboard(
                                    clipboard = clipboard,
                                    onDone = onClearClipboard,
                                    onMessage = onMessage
                                )
                            },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Text("Paste")
                        }
                    }
                }
                HairlineDivider()
            }

            // Single or Dual-Pane Content
            val paneContent: @Composable (Int, Modifier) -> Unit = { paneId, mod ->
                val pane = if (paneId == 0) state.primaryPane else state.secondaryPane
                FilePane(
                    pane = pane,
                    rootPath = state.rootPath,
                    isActivePane = state.activePaneId == paneId,
                    showPaneBorder = state.isDualPane,
                    viewMode = viewMode,
                    thumbnailCache = thumbnailCache,
                    onFocusPane = { viewModel.setActivePane(paneId) },
                    onBreadcrumbClick = { path -> viewModel.openPath(path, isSaf = pane.isSaf, paneId = paneId) },
                    onItemClick = { item ->
                        if (pane.selectedPaths.isNotEmpty()) {
                            viewModel.toggleSelection(item.path, paneId)
                        } else if (item.isDirectory) {
                            viewModel.openPath(item.path, isSaf = item.isSafUri, paneId = paneId)
                        } else {
                            onOpenFile(item)
                        }
                    },
                    onItemLongClick = { item -> viewModel.toggleSelection(item.path, paneId) },
                    onItemMenuClick = { item -> itemMenuTarget = item },
                    onRequestPermission = onRequestPermission,
                    modifier = mod
                )
            }

            if (state.isDualPane) {
                if (isLandscape) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        paneContent(0, Modifier.weight(1f))
                        paneContent(1, Modifier.weight(1f))
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        paneContent(0, Modifier.weight(1f))
                        paneContent(1, Modifier.weight(1f))
                    }
                }
            } else {
                paneContent(0, Modifier.weight(1f))
            }
        }

        // Create Folder / File FAB
        if (!isSelecting) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(18.dp)
            ) {
                FloatingActionButton(
                    onClick = { showCreateMenu = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = Color.White,
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Create New")
                }
                DropdownMenu(
                    expanded = showCreateMenu,
                    onDismissRequest = { showCreateMenu = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("New Folder") },
                        leadingIcon = { Icon(Icons.Rounded.CreateNewFolder, contentDescription = null) },
                        onClick = {
                            showCreateMenu = false
                            showNewFolderDialog = true
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("New File") },
                        leadingIcon = { Icon(Icons.Rounded.NoteAdd, contentDescription = null) },
                        onClick = {
                            showCreateMenu = false
                            showNewFileDialog = true
                        }
                    )
                }
            }
        }

        // Multi-Select Floating Action Bar
        AnimatedVisibility(
            visible = isSelecting,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 12.dp, vertical = 14.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color(0xFF0F172A),
                shadowElevation = 10.dp,
                border = BorderStroke(1.dp, Color(0xFF334155))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ActionBarButton(Icons.Rounded.ContentCopy, "Copy") {
                        onSetClipboard(ClipboardAction.COPY, selectedItems)
                        viewModel.clearSelection()
                    }
                    ActionBarButton(Icons.Rounded.ContentCut, "Move") {
                        onSetClipboard(ClipboardAction.MOVE, selectedItems)
                        viewModel.clearSelection()
                    }
                    ActionBarButton(Icons.Rounded.FolderZip, "Zip") {
                        compressTargets = selectedItems
                    }
                    ActionBarButton(Icons.Rounded.Lock, "Vault") {
                        viewModel.encryptToVault(selectedItems, onMessage, onNavigateToVault)
                    }
                    if (selectedItems.size == 1) {
                        ActionBarButton(Icons.Rounded.DriveFileRenameOutline, "Rename") {
                            renameTarget = selectedItems.first()
                        }
                    }
                    ActionBarButton(Icons.Rounded.DeleteOutline, "Delete", tint = Color(0xFFFCA5A5)) {
                        deleteTargets = selectedItems
                    }
                }
            }
        }
    }

    // Per-item action sheet dialog
    itemMenuTarget?.let { item ->
        ItemQuickMenuDialog(
            item = item,
            onDismiss = { itemMenuTarget = null },
            onOpen = {
                itemMenuTarget = null
                if (item.isDirectory) viewModel.openPath(item.path, isSaf = item.isSafUri)
                else onOpenFile(item)
            },
            onCopy = {
                itemMenuTarget = null
                onSetClipboard(ClipboardAction.COPY, listOf(item))
            },
            onMove = {
                itemMenuTarget = null
                onSetClipboard(ClipboardAction.MOVE, listOf(item))
            },
            onRename = {
                itemMenuTarget = null
                renameTarget = item
            },
            onCompress = {
                itemMenuTarget = null
                compressTargets = listOf(item)
            },
            onExtract = if (!item.isDirectory && FileUtils.isArchiveFile(item.name)) {
                {
                    itemMenuTarget = null
                    viewModel.extractArchive(item, onMessage)
                }
            } else null,
            onEncrypt = if (!item.isDirectory) {
                {
                    itemMenuTarget = null
                    viewModel.encryptToVault(listOf(item), onMessage, onNavigateToVault)
                }
            } else null,
            onWallpaper = if (!item.isDirectory && item.category == com.dnex.manager.domain.model.FileCategory.IMAGE) {
                {
                    itemMenuTarget = null
                    onSetWallpaper(item)
                }
            } else null,
            onShare = if (!item.isDirectory) {
                {
                    itemMenuTarget = null
                    onShareItems(listOf(item))
                }
            } else null,
            onProperties = {
                itemMenuTarget = null
                propertiesTarget = item
            },
            onDelete = {
                itemMenuTarget = null
                deleteTargets = listOf(item)
            }
        )
    }

    if (showNewFolderDialog) {
        TextInputDialog(
            title = "New Folder",
            label = "Folder name",
            confirmLabel = "Create",
            onConfirm = {
                showNewFolderDialog = false
                viewModel.createFolder(it, onMessage)
            },
            onDismiss = { showNewFolderDialog = false }
        )
    }

    if (showNewFileDialog) {
        TextInputDialog(
            title = "New File",
            label = "File name (e.g. notes.txt)",
            confirmLabel = "Create",
            onConfirm = {
                showNewFileDialog = false
                viewModel.createFile(it, onMessage)
            },
            onDismiss = { showNewFileDialog = false }
        )
    }

    if (showSortDialog) {
        SortOptionsDialog(
            current = sortOption,
            onApply = {
                showSortDialog = false
                viewModel.applySort(it)
            },
            onDismiss = { showSortDialog = false }
        )
    }

    renameTarget?.let { target ->
        TextInputDialog(
            title = "Rename",
            label = "New name",
            initialValue = target.name,
            confirmLabel = "Rename",
            onConfirm = {
                renameTarget = null
                viewModel.renameItem(target, it, onMessage)
            },
            onDismiss = { renameTarget = null }
        )
    }

    deleteTargets?.let { targets ->
        DeleteConfirmDialog(
            itemCount = targets.size,
            itemPreviewName = targets.firstOrNull()?.name,
            defaultMoveToTrash = useTrashDefault,
            onConfirm = { trash ->
                deleteTargets = null
                viewModel.deleteItems(targets, trash, onMessage)
            },
            onDismiss = { deleteTargets = null }
        )
    }

    compressTargets?.let { targets ->
        val defaultName = if (targets.size == 1) {
            targets.first().name.substringBeforeLast('.')
        } else {
            "DNEX_Archive"
        }
        CompressArchiveDialog(
            defaultName = defaultName,
            onConfirm = { name, format ->
                compressTargets = null
                viewModel.compressItems(targets, name, format, onMessage)
            },
            onDismiss = { compressTargets = null }
        )
    }

    propertiesTarget?.let { target ->
        PropertiesDialog(item = target, onDismiss = { propertiesTarget = null })
    }
}

@Composable
private fun ActionBarButton(
    icon: ImageVector,
    label: String,
    tint: Color = Color.White,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(imageVector = icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.height(2.dp))
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = tint)
    }
}

@Composable
private fun ItemQuickMenuDialog(
    item: FileItem,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onCopy: () -> Unit,
    onMove: () -> Unit,
    onRename: () -> Unit,
    onCompress: () -> Unit,
    onExtract: (() -> Unit)?,
    onEncrypt: (() -> Unit)?,
    onWallpaper: (() -> Unit)?,
    onShare: (() -> Unit)?,
    onProperties: () -> Unit,
    onDelete: () -> Unit
) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = item.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                QuickMenuRow(Icons.Rounded.FolderOpen, if (item.isDirectory) "Open folder" else "Open", onOpen)
                QuickMenuRow(Icons.Rounded.ContentCopy, "Copy", onCopy)
                QuickMenuRow(Icons.Rounded.ContentCut, "Move", onMove)
                QuickMenuRow(Icons.Rounded.DriveFileRenameOutline, "Rename", onRename)
                if (onExtract != null) {
                    QuickMenuRow(Icons.Rounded.Unarchive, "Extract here", onExtract)
                }
                QuickMenuRow(Icons.Rounded.FolderZip, "Compress (ZIP / TAR.GZ)", onCompress)
                if (onWallpaper != null) {
                    QuickMenuRow(Icons.Rounded.Wallpaper, "Set as Wallpaper", onWallpaper)
                }
                if (onEncrypt != null) {
                    QuickMenuRow(Icons.Rounded.Lock, "Encrypt to Vault", onEncrypt)
                }
                if (onShare != null) {
                    QuickMenuRow(Icons.Rounded.Share, "Share", onShare)
                }
                QuickMenuRow(Icons.Rounded.Info, "Properties", onProperties)
                HairlineDivider(modifier = Modifier.padding(vertical = 4.dp))
                QuickMenuRow(Icons.Rounded.DeleteOutline, "Delete", onDelete, tint = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
private fun QuickMenuRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    tint: Color? = null
) {
    val contentTint = tint ?: DnexTheme.extras.textPrimary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = contentTint, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(12.dp))
        Text(text = label, style = MaterialTheme.typography.bodyMedium, color = contentTint)
    }
}

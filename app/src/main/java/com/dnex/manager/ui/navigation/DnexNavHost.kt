package com.dnex.manager.ui.navigation

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.dnex.manager.data.local.DeviceProfile
import com.dnex.manager.data.local.FileUtils
import com.dnex.manager.data.media.WallpaperHelper
import com.dnex.manager.domain.model.FileCategory
import com.dnex.manager.domain.model.FileItem
import com.dnex.manager.domain.model.FileTypeFilter
import com.dnex.manager.domain.model.PickerRequest
import com.dnex.manager.ui.components.HairlineDivider
import com.dnex.manager.ui.components.MiniAudioPlayerBar
import com.dnex.manager.ui.components.OperationQueueSheet
import com.dnex.manager.ui.components.PermissionOnboardingSheet
import com.dnex.manager.ui.components.WallpaperTargetDialog
import com.dnex.manager.ui.components.tvFocusable
import com.dnex.manager.ui.i18n.strings
import com.dnex.manager.ui.screens.files.FilesScreen
import com.dnex.manager.ui.screens.files.FilesViewModel
import com.dnex.manager.ui.screens.home.HomeScreen
import com.dnex.manager.ui.screens.home.HomeViewModel
import com.dnex.manager.ui.screens.intelligence.BatchRenameScreen
import com.dnex.manager.ui.screens.intelligence.DuplicateFinderScreen
import com.dnex.manager.ui.screens.intelligence.TagsScreen
import com.dnex.manager.ui.screens.search.SearchScreen
import com.dnex.manager.ui.screens.search.SearchViewModel
import com.dnex.manager.ui.screens.tools.ToolsScreen
import com.dnex.manager.ui.screens.tools.ToolsViewModel
import com.dnex.manager.ui.screens.tools.TrashScreen
import com.dnex.manager.ui.screens.transfer.TransferServerScreen
import com.dnex.manager.ui.screens.vault.VaultScreen
import com.dnex.manager.ui.screens.vault.VaultViewModel
import com.dnex.manager.ui.screens.viewer.ApkInspectorScreen
import com.dnex.manager.ui.screens.viewer.AudioPlayerScreen
import com.dnex.manager.ui.screens.viewer.ImageViewerScreen
import com.dnex.manager.ui.screens.viewer.PdfViewerScreen
import com.dnex.manager.ui.screens.viewer.TextViewerScreen
import com.dnex.manager.ui.screens.viewer.VideoPlayerScreen
import com.dnex.manager.ui.screens.viewer.ViewerViewModel
import com.dnex.manager.ui.state.MainViewModel
import com.dnex.manager.ui.theme.DnexTheme
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun DnexApp(
    mainViewModel: MainViewModel,
    deviceProfile: DeviceProfile,
    pickerRequest: PickerRequest = PickerRequest(active = false),
    onPickFile: (File) -> Unit = {},
    onCancelPicker: () -> Unit = {},
    onRequestAllFilesAccess: () -> Unit,
    onLaunchSafPicker: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val extras = DnexTheme.extras
    val s = strings

    val container = mainViewModel.container
    val homeViewModel: HomeViewModel = viewModel(factory = HomeViewModel.Factory(container))
    val filesViewModel: FilesViewModel = viewModel(factory = FilesViewModel.Factory(container))
    val searchViewModel: SearchViewModel = viewModel(factory = SearchViewModel.Factory(container))
    val vaultViewModel: VaultViewModel = viewModel(factory = VaultViewModel.Factory(container))
    val toolsViewModel: ToolsViewModel = viewModel(factory = ToolsViewModel.Factory(container))
    val viewerViewModel: ViewerViewModel = viewModel(factory = ViewerViewModel.Factory(container))

    val themePreset by mainViewModel.themePreset.collectAsState()
    val appLanguage by mainViewModel.appLanguage.collectAsState()
    val accessState by mainViewModel.accessState.collectAsState()
    val shizukuStatus by mainViewModel.shizukuStatus.collectAsState()
    val tasks by mainViewModel.operationTasks.collectAsState()
    val clipboard by mainViewModel.clipboard.collectAsState()
    val showPermissionSheet by mainViewModel.showPermissionSheet.collectAsState()
    val showQueueSheet by mainViewModel.showQueueSheet.collectAsState()
    val audioState by container.mediaPlaybackManager.state.collectAsState()

    var wallpaperTargetPath by remember { mutableStateOf<String?>(null) }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val isInFullScreenMedia = currentRoute?.startsWith("viewer/image") == true ||
        currentRoute?.startsWith("viewer/video") == true ||
        currentRoute?.startsWith("viewer/audio") == true
    val showTopLevelNav = currentRoute in listOf(Routes.HOME, Routes.FILES, Routes.VAULT, Routes.TOOLS)

    LaunchedEffect(Unit) {
        mainViewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(accessState) {
        homeViewModel.refresh()
        filesViewModel.refreshAllVisiblePanes()
    }

    // If launched as an external Picker for images/videos/audio/files, open Files straight away
    LaunchedEffect(pickerRequest.active) {
        if (pickerRequest.active && currentRoute == Routes.HOME) {
            navController.navigate(Routes.FILES) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    val navigateToTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    val openFile: (FileItem, Boolean) -> Unit = { item, isFromVault ->
        if (item.isDirectory) {
            filesViewModel.openPath(item.path, isSaf = item.isSafUri, paneId = 0)
            navigateToTab(Routes.FILES)
        } else if (pickerRequest.active && !isFromVault) {
            if (pickerRequest.matches(item.mimeType, false)) {
                onPickFile(File(item.path))
            } else {
                mainViewModel.emitMessage("Please ${pickerRequest.label.lowercase()} (${pickerRequest.mimeType})")
            }
        } else {
            when {
                item.category == FileCategory.IMAGE ->
                    navController.navigate(Routes.imageViewer(item.path, isVault = isFromVault))
                item.category == FileCategory.VIDEO ->
                    navController.navigate(Routes.videoPlayer(item.path, isVault = isFromVault))
                item.category == FileCategory.AUDIO ->
                    navController.navigate(Routes.audioPlayer(item.path, isVault = isFromVault))
                item.category == FileCategory.PDF ->
                    navController.navigate(Routes.pdfViewer(item.path))
                item.category == FileCategory.APK ->
                    navController.navigate(Routes.apkInspector(item.path))
                FileUtils.isTextReadable(item.category, item.extension) ->
                    navController.navigate(Routes.textViewer(item.path))
                else -> openExternalFile(context, item.path, item.mimeType) { msg ->
                    mainViewModel.emitMessage(msg)
                }
            }
        }
    }

    val localizedLabel: (BottomNavTab) -> String = { tab ->
        when (tab) {
            BottomNavTab.HOME -> s.navHome
            BottomNavTab.FILES -> s.navFiles
            BottomNavTab.VAULT -> s.navVault
            BottomNavTab.TOOLS -> s.navTools
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            if (pickerRequest.active && !isInFullScreenMedia) {
                Surface(
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FileOpen,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = pickerRequest.label,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "Tap a file to return it securely via FileProvider",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                        IconButton(onClick = onCancelPicker) {
                            Icon(Icons.Rounded.Close, contentDescription = "Cancel picker")
                        }
                    }
                }
            }
        },
        bottomBar = {
            Column {
                MiniAudioPlayerBar(
                    state = audioState,
                    visible = !isInFullScreenMedia && !pickerRequest.active,
                    onOpenPlayer = {
                        if (audioState.currentPath.isNotBlank()) {
                            navController.navigate(
                                Routes.audioPlayer(audioState.currentPath, isVault = audioState.isVaultMedia)
                            )
                        }
                    },
                    onTogglePlay = { container.mediaPlaybackManager.togglePlayPause() },
                    onNext = { container.mediaPlaybackManager.nextTrack() },
                    onClose = { container.mediaPlaybackManager.stopAndRelease() }
                )
                if (showTopLevelNav && !deviceProfile.useSideRail) {
                    Box {
                        NavigationBar(containerColor = extras.surfaceElevated, tonalElevation = 0.dp) {
                            BottomNavTab.entries.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateToTab(tab.route) },
                                    icon = { Icon(tab.icon, contentDescription = localizedLabel(tab)) },
                                    label = {
                                        Text(
                                            text = localizedLabel(tab),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                            )
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = extras.accentTint,
                                        unselectedIconColor = extras.textTertiary,
                                        unselectedTextColor = extras.textTertiary
                                    )
                                )
                            }
                        }
                        HairlineDivider()
                    }
                }
            }
        }
    ) { innerPadding ->
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(if (isInFullScreenMedia) androidx.compose.foundation.layout.PaddingValues(0.dp) else innerPadding)
        ) {
            if (showTopLevelNav && deviceProfile.useSideRail) {
                if (deviceProfile.isTv) {
                    Column(
                        modifier = Modifier
                            .width(196.dp)
                            .fillMaxHeight()
                            .background(extras.surfaceElevated)
                            .padding(horizontal = 14.dp, vertical = 22.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "DNEX",
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                            color = extras.goldAccent,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        )
                        Text(
                            text = "TV EXECUTIVE",
                            style = MaterialTheme.typography.labelSmall,
                            color = extras.textTertiary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        BottomNavTab.entries.forEach { tab ->
                            val selected = currentRoute == tab.route
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (selected) extras.accentTint else androidx.compose.ui.graphics.Color.Transparent)
                                    .tvFocusable(shape = RoundedCornerShape(14.dp))
                                    .clickable { navigateToTab(tab.route) }
                                    .padding(horizontal = 14.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = localizedLabel(tab),
                                    tint = if (selected) MaterialTheme.colorScheme.primary else extras.textSecondary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = localizedLabel(tab),
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (selected) MaterialTheme.colorScheme.primary else extras.textPrimary
                                )
                            }
                        }
                    }
                } else {
                    NavigationRail(containerColor = extras.surfaceElevated) {
                        Spacer(modifier = Modifier.height(12.dp))
                        BottomNavTab.entries.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = { Icon(tab.icon, contentDescription = localizedLabel(tab)) },
                                label = { Text(localizedLabel(tab), style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = extras.accentTint,
                                    unselectedIconColor = extras.textTertiary,
                                    unselectedTextColor = extras.textTertiary
                                )
                            )
                        }
                    }
                }
                VerticalDivider(color = extras.hairline, thickness = 1.dp)
            }

            NavHost(
                navController = navController,
                startDestination = Routes.HOME,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                composable(Routes.HOME) {
                    HomeScreen(
                        viewModel = homeViewModel,
                        thumbnailCache = container.thumbnailCache,
                        deviceProfile = deviceProfile,
                        themePreset = themePreset,
                        appLanguage = appLanguage,
                        accessState = accessState,
                        activeOperationsCount = tasks.count { it.isActive },
                        onCycleThemePreset = { mainViewModel.cycleThemePreset() },
                        onToggleLanguage = { mainViewModel.toggleLanguage() },
                        onOpenPermissionSheet = { mainViewModel.openPermissionSheet() },
                        onOpenQueueSheet = { mainViewModel.openQueueSheet() },
                        onOpenSearch = { filter, query -> navController.navigate(Routes.search(filter, query)) },
                        onOpenFolder = { path ->
                            filesViewModel.openPath(path, paneId = 0)
                            navigateToTab(Routes.FILES)
                        },
                        onOpenFile = { item -> openFile(item, false) },
                        onOpenDuplicates = { navController.navigate(Routes.DUPLICATES) },
                        onOpenTransfer = { navController.navigate(Routes.TRANSFER) },
                        onOpenVault = { navigateToTab(Routes.VAULT) }
                    )
                }

                composable(Routes.FILES) {
                    FilesScreen(
                        viewModel = filesViewModel,
                        thumbnailCache = container.thumbnailCache,
                        clipboard = clipboard,
                        onSetClipboard = { action, items -> mainViewModel.setClipboard(action, items) },
                        onClearClipboard = { mainViewModel.clearClipboard() },
                        onOpenFile = { item -> openFile(item, false) },
                        onShareItems = { items -> shareFiles(context, items) { mainViewModel.emitMessage(it) } },
                        onSetWallpaper = { item -> wallpaperTargetPath = item.path },
                        onOpenSearch = { navController.navigate(Routes.search(FileTypeFilter.ALL)) },
                        onRequestPermission = { mainViewModel.openPermissionSheet() },
                        onNavigateToVault = { navigateToTab(Routes.VAULT) },
                        onMessage = { mainViewModel.emitMessage(it) }
                    )
                }

                composable(Routes.VAULT) {
                    VaultScreen(
                        viewModel = vaultViewModel,
                        isTv = deviceProfile.isTv,
                        onOpenDecryptedFile = { item -> openFile(item, true) },
                        onGoToFiles = { navigateToTab(Routes.FILES) },
                        onMessage = { mainViewModel.emitMessage(it) }
                    )
                }

                composable(Routes.TOOLS) {
                    ToolsScreen(
                        viewModel = toolsViewModel,
                        themePreset = themePreset,
                        appLanguage = appLanguage,
                        accessState = accessState,
                        shizukuStatus = shizukuStatus,
                        onSetThemePreset = { mainViewModel.setThemePreset(it) },
                        onSetLanguage = { mainViewModel.setAppLanguage(it) },
                        onOpenTrash = { navController.navigate(Routes.TRASH) },
                        onOpenQueue = { mainViewModel.openQueueSheet() },
                        onOpenTransfer = { navController.navigate(Routes.TRANSFER) },
                        onOpenDuplicates = { navController.navigate(Routes.DUPLICATES) },
                        onOpenBatchRename = {
                            navController.navigate(Routes.batchRename(filesViewModel.uiState.value.activePane.currentPath))
                        },
                        onOpenTags = { navController.navigate(Routes.TAGS) },
                        onOpenPermissionSheet = { mainViewModel.openPermissionSheet() },
                        onOpenSearch = { filter -> navController.navigate(Routes.search(filter)) },
                        onMessage = { mainViewModel.emitMessage(it) }
                    )
                }

                composable(Routes.TRASH) {
                    TrashScreen(
                        viewModel = toolsViewModel,
                        onBack = { navController.popBackStack() },
                        onMessage = { mainViewModel.emitMessage(it) }
                    )
                }

                composable(Routes.TRANSFER) {
                    TransferServerScreen(
                        onBack = { navController.popBackStack() },
                        onMessage = { mainViewModel.emitMessage(it) }
                    )
                }

                composable(Routes.DUPLICATES) {
                    DuplicateFinderScreen(
                        container = container,
                        onBack = { navController.popBackStack() },
                        onMessage = { mainViewModel.emitMessage(it) }
                    )
                }

                composable(
                    route = Routes.BATCH_RENAME,
                    arguments = listOf(navArgument("path") {
                        type = NavType.StringType
                        defaultValue = ""
                    })
                ) { entry ->
                    val folderPath = entry.arguments?.getString("path")
                    BatchRenameScreen(
                        container = container,
                        initialFolderPath = folderPath,
                        onBack = { navController.popBackStack() },
                        onMessage = { mainViewModel.emitMessage(it) }
                    )
                }

                composable(Routes.TAGS) {
                    TagsScreen(
                        container = container,
                        onBack = { navController.popBackStack() },
                        onMessage = { mainViewModel.emitMessage(it) }
                    )
                }

                composable(
                    route = Routes.SEARCH,
                    arguments = listOf(
                        navArgument("filter") {
                            type = NavType.StringType
                            defaultValue = FileTypeFilter.ALL.name
                        },
                        navArgument("query") {
                            type = NavType.StringType
                            defaultValue = ""
                        }
                    )
                ) { entry ->
                    val filterName = entry.arguments?.getString("filter") ?: FileTypeFilter.ALL.name
                    val query = entry.arguments?.getString("query").orEmpty()
                    val initialFilter = runCatching { FileTypeFilter.valueOf(filterName) }
                        .getOrDefault(FileTypeFilter.ALL)
                    SearchScreen(
                        viewModel = searchViewModel,
                        initialFilter = initialFilter,
                        initialQuery = query,
                        thumbnailCache = container.thumbnailCache,
                        onBack = { navController.popBackStack() },
                        onOpenItem = { item -> openFile(item, false) }
                    )
                }

                composable(
                    route = Routes.IMAGE_VIEWER,
                    arguments = listOf(
                        navArgument("path") { type = NavType.StringType },
                        navArgument("vault") {
                            type = NavType.BoolType
                            defaultValue = false
                        }
                    )
                ) { entry ->
                    val path = entry.arguments?.getString("path").orEmpty()
                    val isVault = entry.arguments?.getBoolean("vault") ?: false
                    ImageViewerScreen(
                        filePath = path,
                        isVaultMedia = isVault,
                        isTv = deviceProfile.isTv,
                        container = container,
                        onBack = {
                            filesViewModel.refreshAllVisiblePanes()
                            navController.popBackStack()
                        },
                        onShare = { p -> shareSinglePath(context, p) { mainViewModel.emitMessage(it) } },
                        onOpenWith = { p ->
                            openExternalFile(context, p, FileUtils.getMimeType(File(p).name, false)) {
                                mainViewModel.emitMessage(it)
                            }
                        },
                        onMessage = { mainViewModel.emitMessage(it) }
                    )
                }

                composable(
                    route = Routes.VIDEO_PLAYER,
                    arguments = listOf(
                        navArgument("path") { type = NavType.StringType },
                        navArgument("vault") {
                            type = NavType.BoolType
                            defaultValue = false
                        }
                    )
                ) { entry ->
                    val path = entry.arguments?.getString("path").orEmpty()
                    val isVault = entry.arguments?.getBoolean("vault") ?: false
                    VideoPlayerScreen(
                        filePath = path,
                        isVaultMedia = isVault,
                        isTv = deviceProfile.isTv,
                        container = container,
                        onBack = { navController.popBackStack() },
                        onOpenWith = { p ->
                            openExternalFile(context, p, FileUtils.getMimeType(File(p).name, false)) {
                                mainViewModel.emitMessage(it)
                            }
                        },
                        onMessage = { mainViewModel.emitMessage(it) }
                    )
                }

                composable(
                    route = Routes.AUDIO_PLAYER,
                    arguments = listOf(
                        navArgument("path") { type = NavType.StringType },
                        navArgument("vault") {
                            type = NavType.BoolType
                            defaultValue = false
                        }
                    )
                ) { entry ->
                    val path = entry.arguments?.getString("path").orEmpty()
                    val isVault = entry.arguments?.getBoolean("vault") ?: false
                    AudioPlayerScreen(
                        filePath = path,
                        isVaultMedia = isVault,
                        playbackManager = container.mediaPlaybackManager,
                        onBack = { navController.popBackStack() },
                        onOpenWith = { p ->
                            openExternalFile(context, p, FileUtils.getMimeType(File(p).name, false)) {
                                mainViewModel.emitMessage(it)
                            }
                        }
                    )
                }

                composable(
                    route = Routes.TEXT_VIEWER,
                    arguments = listOf(navArgument("path") { type = NavType.StringType })
                ) { entry ->
                    val path = entry.arguments?.getString("path").orEmpty()
                    TextViewerScreen(
                        filePath = path,
                        viewModel = viewerViewModel,
                        onBack = { navController.popBackStack() },
                        onMessage = { mainViewModel.emitMessage(it) }
                    )
                }

                composable(
                    route = Routes.PDF_VIEWER,
                    arguments = listOf(navArgument("path") { type = NavType.StringType })
                ) { entry ->
                    val path = entry.arguments?.getString("path").orEmpty()
                    PdfViewerScreen(
                        filePath = path,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = Routes.APK_INSPECTOR,
                    arguments = listOf(navArgument("path") { type = NavType.StringType })
                ) { entry ->
                    val path = entry.arguments?.getString("path").orEmpty()
                    ApkInspectorScreen(
                        filePath = path,
                        viewModel = viewerViewModel,
                        onBack = { navController.popBackStack() },
                        onInstallApk = { apkPath -> installApk(context, apkPath) { mainViewModel.emitMessage(it) } }
                    )
                }
            }
        }
    }

    wallpaperTargetPath?.let { path ->
        WallpaperTargetDialog(
            isTv = deviceProfile.isTv,
            onSelect = { target ->
                wallpaperTargetPath = null
                scope.launch {
                    WallpaperHelper.setWallpaper(context, path, target).fold(
                        onSuccess = { mainViewModel.emitMessage("Wallpaper updated (${target.label})") },
                        onFailure = { mainViewModel.emitMessage(it.message ?: "Failed to set wallpaper") }
                    )
                }
            },
            onDismiss = { wallpaperTargetPath = null }
        )
    }

    if (showPermissionSheet) {
        PermissionOnboardingSheet(
            onGrantAllFiles = {
                mainViewModel.dismissPermissionSheet(markDismissed = false)
                onRequestAllFilesAccess()
            },
            onUseSafFallback = {
                mainViewModel.dismissPermissionSheet(markDismissed = false)
                onLaunchSafPicker()
            },
            onDismiss = { mainViewModel.dismissPermissionSheet(markDismissed = true) }
        )
    }

    if (showQueueSheet) {
        OperationQueueSheet(
            tasks = tasks,
            onCancelTask = { mainViewModel.cancelTask(it) },
            onClearFinished = { mainViewModel.clearFinishedTasks() },
            onDismiss = { mainViewModel.closeQueueSheet() }
        )
    }
}

private fun openExternalFile(context: Context, path: String, mimeType: String, onError: (String) -> Unit) {
    try {
        val file = File(path)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mimeType)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Open with"))
    } catch (_: Exception) {
        onError("No installed app can open this file type.")
    }
}

private fun shareSinglePath(context: Context, path: String, onError: (String) -> Unit) {
    try {
        val file = File(path)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = FileUtils.getMimeType(file.name, false)
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share file"))
    } catch (_: Exception) {
        onError("Unable to share this file.")
    }
}

private fun shareFiles(context: Context, items: List<FileItem>, onError: (String) -> Unit) {
    val files = items.filter { !it.isDirectory }.map { File(it.path) }
    if (files.isEmpty()) {
        onError("Select files to share.")
        return
    }
    if (files.size == 1) {
        shareSinglePath(context, files.first().absolutePath, onError)
        return
    }
    try {
        val uris = ArrayList(files.map {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", it)
        })
        val intent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = "*/*"
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share ${files.size} files"))
    } catch (_: Exception) {
        onError("Unable to share selected files.")
    }
}

private fun installApk(context: Context, path: String, onError: (String) -> Unit) {
    try {
        val file = File(path)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    } catch (_: Exception) {
        onError("Enable 'Install unknown apps' to install this APK.")
    }
}

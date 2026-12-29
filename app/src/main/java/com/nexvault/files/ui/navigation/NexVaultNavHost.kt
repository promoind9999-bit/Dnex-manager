package com.nexvault.files.ui.navigation

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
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
import com.nexvault.files.data.local.FileUtils
import com.nexvault.files.domain.model.FileCategory
import com.nexvault.files.domain.model.FileItem
import com.nexvault.files.domain.model.FileTypeFilter
import com.nexvault.files.ui.components.HairlineDivider
import com.nexvault.files.ui.components.OperationQueueSheet
import com.nexvault.files.ui.components.PermissionOnboardingSheet
import com.nexvault.files.ui.screens.files.FilesScreen
import com.nexvault.files.ui.screens.files.FilesViewModel
import com.nexvault.files.ui.screens.home.HomeScreen
import com.nexvault.files.ui.screens.home.HomeViewModel
import com.nexvault.files.ui.screens.search.SearchScreen
import com.nexvault.files.ui.screens.search.SearchViewModel
import com.nexvault.files.ui.screens.tools.ToolsScreen
import com.nexvault.files.ui.screens.tools.ToolsViewModel
import com.nexvault.files.ui.screens.tools.TrashScreen
import com.nexvault.files.ui.screens.vault.VaultScreen
import com.nexvault.files.ui.screens.vault.VaultViewModel
import com.nexvault.files.ui.screens.viewer.ApkInspectorScreen
import com.nexvault.files.ui.screens.viewer.ImageViewerScreen
import com.nexvault.files.ui.screens.viewer.PdfViewerScreen
import com.nexvault.files.ui.screens.viewer.TextViewerScreen
import com.nexvault.files.ui.screens.viewer.ViewerViewModel
import com.nexvault.files.ui.state.MainViewModel
import com.nexvault.files.ui.theme.NexVaultTheme
import java.io.File

@Composable
fun NexVaultApp(
    mainViewModel: MainViewModel,
    onRequestAllFilesAccess: () -> Unit,
    onLaunchSafPicker: () -> Unit
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val extras = NexVaultTheme.extras

    val container = mainViewModel.container
    val homeViewModel: HomeViewModel = viewModel(factory = HomeViewModel.Factory(container))
    val filesViewModel: FilesViewModel = viewModel(factory = FilesViewModel.Factory(container))
    val searchViewModel: SearchViewModel = viewModel(factory = SearchViewModel.Factory(container))
    val vaultViewModel: VaultViewModel = viewModel(factory = VaultViewModel.Factory(container))
    val toolsViewModel: ToolsViewModel = viewModel(factory = ToolsViewModel.Factory(container))
    val viewerViewModel: ViewerViewModel = viewModel(factory = ViewerViewModel.Factory(container))

    val themeMode by mainViewModel.themeMode.collectAsState()
    val accessState by mainViewModel.accessState.collectAsState()
    val tasks by mainViewModel.operationTasks.collectAsState()
    val clipboard by mainViewModel.clipboard.collectAsState()
    val showPermissionSheet by mainViewModel.showPermissionSheet.collectAsState()
    val showQueueSheet by mainViewModel.showQueueSheet.collectAsState()

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = currentRoute in listOf(Routes.HOME, Routes.FILES, Routes.VAULT, Routes.TOOLS)

    LaunchedEffect(Unit) {
        mainViewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(accessState) {
        homeViewModel.refresh()
        filesViewModel.refreshAllVisiblePanes()
    }

    val openFile: (FileItem) -> Unit = { item ->
        if (item.isDirectory) {
            filesViewModel.openPath(item.path, isSaf = item.isSafUri, paneId = 0)
            navController.navigate(Routes.FILES) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        } else {
            when {
                item.category == FileCategory.IMAGE -> navController.navigate(Routes.imageViewer(item.path))
                item.category == FileCategory.PDF -> navController.navigate(Routes.pdfViewer(item.path))
                item.category == FileCategory.APK -> navController.navigate(Routes.apkInspector(item.path))
                FileUtils.isTextReadable(item.category, item.extension) -> navController.navigate(Routes.textViewer(item.path))
                else -> openExternalFile(context, item.path, item.mimeType) { msg ->
                    mainViewModel.emitMessage(msg)
                }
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

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            if (showBottomBar) {
                Box {
                    NavigationBar(
                        containerColor = extras.surfaceElevated,
                        tonalElevation = 0.dp
                    ) {
                        BottomNavTab.entries.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(imageVector = tab.icon, contentDescription = tab.label)
                                },
                                label = {
                                    Text(
                                        text = tab.label,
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
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Routes.HOME,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            composable(Routes.HOME) {
                HomeScreen(
                    viewModel = homeViewModel,
                    thumbnailCache = container.thumbnailCache,
                    themeMode = themeMode,
                    accessState = accessState,
                    activeOperationsCount = tasks.count { it.isActive },
                    onCycleTheme = { mainViewModel.cycleTheme() },
                    onOpenPermissionSheet = { mainViewModel.openPermissionSheet() },
                    onOpenQueueSheet = { mainViewModel.openQueueSheet() },
                    onOpenSearch = { filter -> navController.navigate(Routes.search(filter)) },
                    onOpenFolder = { path ->
                        filesViewModel.openPath(path, paneId = 0)
                        navigateToTab(Routes.FILES)
                    },
                    onOpenFile = openFile,
                    onOpenCleanup = { navigateToTab(Routes.TOOLS) },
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
                    onOpenFile = openFile,
                    onShareItems = { items -> shareFiles(context, items) { mainViewModel.emitMessage(it) } },
                    onOpenSearch = { navController.navigate(Routes.search(FileTypeFilter.ALL)) },
                    onRequestPermission = { mainViewModel.openPermissionSheet() },
                    onNavigateToVault = { navigateToTab(Routes.VAULT) },
                    onMessage = { mainViewModel.emitMessage(it) }
                )
            }

            composable(Routes.VAULT) {
                VaultScreen(
                    viewModel = vaultViewModel,
                    onOpenDecryptedFile = openFile,
                    onGoToFiles = { navigateToTab(Routes.FILES) },
                    onMessage = { mainViewModel.emitMessage(it) }
                )
            }

            composable(Routes.TOOLS) {
                ToolsScreen(
                    viewModel = toolsViewModel,
                    themeMode = themeMode,
                    accessState = accessState,
                    onSetThemeMode = { mainViewModel.setThemeMode(it) },
                    onOpenTrash = { navController.navigate(Routes.TRASH) },
                    onOpenQueue = { mainViewModel.openQueueSheet() },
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

            composable(
                route = Routes.SEARCH,
                arguments = listOf(navArgument("filter") {
                    type = NavType.StringType
                    defaultValue = FileTypeFilter.ALL.name
                })
            ) { entry ->
                val filterName = entry.arguments?.getString("filter") ?: FileTypeFilter.ALL.name
                val initialFilter = runCatching { FileTypeFilter.valueOf(filterName) }
                    .getOrDefault(FileTypeFilter.ALL)
                SearchScreen(
                    viewModel = searchViewModel,
                    initialFilter = initialFilter,
                    thumbnailCache = container.thumbnailCache,
                    onBack = { navController.popBackStack() },
                    onOpenItem = openFile
                )
            }

            composable(
                route = Routes.IMAGE_VIEWER,
                arguments = listOf(navArgument("path") { type = NavType.StringType })
            ) { entry ->
                val path = entry.arguments?.getString("path").orEmpty()
                ImageViewerScreen(
                    filePath = path,
                    onBack = { navController.popBackStack() },
                    onShare = { p ->
                        shareSinglePath(context, p) { mainViewModel.emitMessage(it) }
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
                    onInstallApk = { apkPath ->
                        installApk(context, apkPath) { mainViewModel.emitMessage(it) }
                    }
                )
            }
        }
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

private fun openExternalFile(
    context: Context,
    path: String,
    mimeType: String,
    onError: (String) -> Unit
) {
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

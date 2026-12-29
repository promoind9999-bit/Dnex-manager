package com.nexvault.files.ui.screens.files

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.nexvault.files.data.local.FileUtils
import com.nexvault.files.di.AppContainer
import com.nexvault.files.domain.model.ArchiveFormat
import com.nexvault.files.domain.model.ClipboardAction
import com.nexvault.files.domain.model.FileClipboard
import com.nexvault.files.domain.model.FileItem
import com.nexvault.files.domain.model.FileTab
import com.nexvault.files.domain.model.OperationType
import com.nexvault.files.domain.model.PinnedFolder
import com.nexvault.files.domain.model.SortOption
import com.nexvault.files.domain.model.ViewMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class PaneState(
    val id: Int,
    val currentPath: String,
    val isSaf: Boolean = false,
    val items: List<FileItem> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
    val selectedPaths: Set<String> = emptySet()
)

data class FilesUiState(
    val rootPath: String,
    val tabs: List<FileTab> = emptyList(),
    val activeTabIndex: Int = 0,
    val isDualPane: Boolean = false,
    val activePaneId: Int = 0,
    val primaryPane: PaneState,
    val secondaryPane: PaneState
) {
    val activePane: PaneState
        get() = if (isDualPane && activePaneId == 1) secondaryPane else primaryPane

    val selectedItems: List<FileItem>
        get() = activePane.items.filter { it.path in activePane.selectedPaths }
}

class FilesViewModel(private val container: AppContainer) : ViewModel() {

    private val rootPath: String = container.fileRepository.getPrimaryStorageRoot().absolutePath

    val viewMode: StateFlow<ViewMode> = container.preferencesRepository.viewMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ViewMode.LIST)

    val sortOption: StateFlow<SortOption> = container.preferencesRepository.sortOption
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SortOption())

    val showHidden: StateFlow<Boolean> = container.preferencesRepository.showHiddenFiles
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val useTrashByDefault: StateFlow<Boolean> = container.preferencesRepository.useTrashByDefault
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    private val _uiState = MutableStateFlow(
        FilesUiState(
            rootPath = rootPath,
            tabs = listOf(FileTab(title = "Storage", path = rootPath)),
            activeTabIndex = 0,
            primaryPane = PaneState(id = 0, currentPath = rootPath),
            secondaryPane = PaneState(id = 1, currentPath = defaultSecondaryPath(rootPath))
        )
    )
    val uiState: StateFlow<FilesUiState> = _uiState.asStateFlow()

    init {
        refreshPane(0)
        viewModelScope.launch {
            container.operationQueue.completedEvents.collect {
                refreshAllVisiblePanes()
            }
        }
    }

    fun openPath(path: String, isSaf: Boolean = false, paneId: Int = _uiState.value.activePaneId) {
        val label = if (isSaf) "SAF Folder" else {
            val file = File(path)
            if (file.absolutePath == rootPath) "Storage" else file.name.ifBlank { "Storage" }
        }
        _uiState.update { state ->
            if (paneId == 0) {
                val updatedTabs = state.tabs.mapIndexed { idx, tab ->
                    if (idx == state.activeTabIndex) {
                        tab.copy(
                            title = label,
                            path = path,
                            isSaf = isSaf,
                            historyBack = (tab.historyBack + tab.path).takeLast(25),
                            historyForward = emptyList()
                        )
                    } else tab
                }
                state.copy(
                    tabs = updatedTabs,
                    primaryPane = state.primaryPane.copy(
                        currentPath = path,
                        isSaf = isSaf,
                        selectedPaths = emptySet()
                    )
                )
            } else {
                state.copy(
                    secondaryPane = state.secondaryPane.copy(
                        currentPath = path,
                        isSaf = isSaf,
                        selectedPaths = emptySet()
                    )
                )
            }
        }
        refreshPane(paneId)
    }

    fun navigateUp(paneId: Int = _uiState.value.activePaneId): Boolean {
        val pane = if (paneId == 0) _uiState.value.primaryPane else _uiState.value.secondaryPane
        if (pane.selectedPaths.isNotEmpty()) {
            clearSelection(paneId)
            return true
        }
        if (pane.isSaf) return false
        val current = File(pane.currentPath)
        val parent = current.parentFile ?: return false
        if (current.absolutePath == rootPath) return false
        openPath(parent.absolutePath, isSaf = false, paneId = paneId)
        return true
    }

    fun addTab(path: String = rootPath, isSaf: Boolean = false) {
        val label = if (isSaf) "SAF" else {
            val file = File(path)
            if (file.absolutePath == rootPath) "Storage" else file.name.ifBlank { "Tab" }
        }
        val newTab = FileTab(title = label, path = path, isSaf = isSaf)
        _uiState.update { state ->
            val newTabs = state.tabs + newTab
            state.copy(
                tabs = newTabs,
                activeTabIndex = newTabs.lastIndex,
                activePaneId = 0,
                primaryPane = state.primaryPane.copy(
                    currentPath = path,
                    isSaf = isSaf,
                    selectedPaths = emptySet()
                )
            )
        }
        refreshPane(0)
    }

    fun selectTab(index: Int) {
        val tabs = _uiState.value.tabs
        if (index !in tabs.indices) return
        val tab = tabs[index]
        _uiState.update { state ->
            state.copy(
                activeTabIndex = index,
                activePaneId = 0,
                primaryPane = state.primaryPane.copy(
                    currentPath = tab.path,
                    isSaf = tab.isSaf,
                    selectedPaths = emptySet()
                )
            )
        }
        refreshPane(0)
    }

    fun closeTab(index: Int) {
        val currentTabs = _uiState.value.tabs
        if (currentTabs.size <= 1 || index !in currentTabs.indices) return
        val newTabs = currentTabs.filterIndexed { i, _ -> i != index }
        val newIndex = _uiState.value.activeTabIndex.coerceAtMost(newTabs.lastIndex)
        val target = newTabs[newIndex]
        _uiState.update { state ->
            state.copy(
                tabs = newTabs,
                activeTabIndex = newIndex,
                primaryPane = state.primaryPane.copy(
                    currentPath = target.path,
                    isSaf = target.isSaf,
                    selectedPaths = emptySet()
                )
            )
        }
        refreshPane(0)
    }

    fun toggleDualPane() {
        val next = !_uiState.value.isDualPane
        _uiState.update { it.copy(isDualPane = next, activePaneId = if (next) it.activePaneId else 0) }
        if (next) refreshPane(1)
    }

    fun setActivePane(paneId: Int) {
        _uiState.update { it.copy(activePaneId = paneId) }
    }

    fun refreshPane(paneId: Int = _uiState.value.activePaneId) {
        viewModelScope.launch {
            val sort = container.preferencesRepository.sortOption.first()
            val hidden = container.preferencesRepository.showHiddenFiles.first()
            val pane = if (paneId == 0) _uiState.value.primaryPane else _uiState.value.secondaryPane

            updatePane(paneId) { it.copy(isLoading = true, error = null) }
            val result = if (pane.isSaf) {
                container.fileRepository.listSafDirectory(pane.currentPath, sort, hidden)
            } else {
                container.fileRepository.listDirectory(pane.currentPath, sort, hidden)
            }
            result.fold(
                onSuccess = { list ->
                    updatePane(paneId) {
                        it.copy(
                            items = list,
                            isLoading = false,
                            error = null,
                            selectedPaths = it.selectedPaths.intersect(list.map { f -> f.path }.toSet())
                        )
                    }
                },
                onFailure = { err ->
                    updatePane(paneId) {
                        it.copy(
                            items = emptyList(),
                            isLoading = false,
                            error = err.message ?: "Unable to read directory"
                        )
                    }
                }
            )
        }
    }

    fun refreshAllVisiblePanes() {
        refreshPane(0)
        if (_uiState.value.isDualPane) refreshPane(1)
    }

    fun toggleSelection(path: String, paneId: Int = _uiState.value.activePaneId) {
        updatePane(paneId) { pane ->
            val next = if (path in pane.selectedPaths) pane.selectedPaths - path else pane.selectedPaths + path
            pane.copy(selectedPaths = next)
        }
    }

    fun selectAll(paneId: Int = _uiState.value.activePaneId) {
        updatePane(paneId) { pane ->
            val allPaths = pane.items.map { it.path }.toSet()
            val next = if (pane.selectedPaths.size == allPaths.size) emptySet() else allPaths
            pane.copy(selectedPaths = next)
        }
    }

    fun clearSelection(paneId: Int = _uiState.value.activePaneId) {
        updatePane(paneId) { it.copy(selectedPaths = emptySet()) }
    }

    fun cycleViewMode() {
        viewModelScope.launch {
            val next = when (viewMode.value) {
                ViewMode.LIST -> ViewMode.GRID
                ViewMode.GRID -> ViewMode.COMPACT
                ViewMode.COMPACT -> ViewMode.LIST
            }
            container.preferencesRepository.setViewMode(next)
        }
    }

    fun applySort(option: SortOption) {
        viewModelScope.launch {
            container.preferencesRepository.setSortOption(option)
            refreshAllVisiblePanes()
        }
    }

    fun toggleShowHidden() {
        viewModelScope.launch {
            container.preferencesRepository.setShowHiddenFiles(!showHidden.value)
            refreshAllVisiblePanes()
        }
    }

    fun createFolder(name: String, onMessage: (String) -> Unit) {
        val pane = _uiState.value.activePane
        if (pane.isSaf) {
            onMessage("Creating folders is available on direct storage paths.")
            return
        }
        viewModelScope.launch {
            container.fileRepository.createFolder(pane.currentPath, name).fold(
                onSuccess = {
                    onMessage("Folder \"${it.name}\" created")
                    refreshAllVisiblePanes()
                },
                onFailure = { onMessage(it.message ?: "Failed to create folder") }
            )
        }
    }

    fun createFile(name: String, onMessage: (String) -> Unit) {
        val pane = _uiState.value.activePane
        if (pane.isSaf) {
            onMessage("Creating files is available on direct storage paths.")
            return
        }
        viewModelScope.launch {
            container.fileRepository.createFile(pane.currentPath, name).fold(
                onSuccess = {
                    onMessage("File \"${it.name}\" created")
                    refreshAllVisiblePanes()
                },
                onFailure = { onMessage(it.message ?: "Failed to create file") }
            )
        }
    }

    fun renameItem(item: FileItem, newName: String, onMessage: (String) -> Unit) {
        viewModelScope.launch {
            container.fileRepository.rename(item.path, newName).fold(
                onSuccess = {
                    clearSelection()
                    onMessage("Renamed to \"${it.name}\"")
                    refreshAllVisiblePanes()
                },
                onFailure = { onMessage(it.message ?: "Rename failed") }
            )
        }
    }

    fun deleteItems(items: List<FileItem>, moveToTrash: Boolean, onMessage: (String) -> Unit) {
        if (items.isEmpty()) return
        val paths = items.map { it.path }
        clearSelection()
        if (moveToTrash) {
            container.operationQueue.enqueue(
                type = OperationType.TRASH,
                title = "Moving ${paths.size} item(s) to Trash",
                totalItems = paths.size
            ) { progress ->
                val result = container.fileRepository.moveToTrash(paths)
                progress("Recycle Bin", paths.size, paths.size, 1L, 1L)
                result
            }
        } else {
            container.operationQueue.enqueue(
                type = OperationType.DELETE,
                title = "Deleting ${paths.size} item(s)",
                totalItems = paths.size
            ) { progress ->
                container.fileRepository.deletePermanently(paths) { name, done, total ->
                    progress(name, done, total, done.toLong(), total.toLong())
                }
            }
        }
        onMessage(if (moveToTrash) "Moving to Recycle Bin…" else "Deleting permanently…")
    }

    fun pasteClipboard(clipboard: FileClipboard, onDone: () -> Unit, onMessage: (String) -> Unit) {
        val destPane = _uiState.value.activePane
        if (destPane.isSaf) {
            onMessage("Cannot paste directly into SAF view.")
            return
        }
        val sources = clipboard.items.map { it.path }
        val isMove = clipboard.action == ClipboardAction.MOVE
        container.operationQueue.enqueue(
            type = if (isMove) OperationType.MOVE else OperationType.COPY,
            title = "${if (isMove) "Moving" else "Copying"} ${sources.size} item(s)",
            totalItems = sources.size
        ) { progress ->
            if (isMove) {
                container.fileRepository.move(sources, destPane.currentPath, progress)
            } else {
                container.fileRepository.copy(sources, destPane.currentPath, progress)
            }
        }
        if (isMove) onDone()
        onMessage("${if (isMove) "Move" else "Copy"} queued in background")
    }

    fun compressItems(items: List<FileItem>, archiveBaseName: String, format: ArchiveFormat, onMessage: (String) -> Unit) {
        if (items.isEmpty()) return
        val parentDir = _uiState.value.activePane.currentPath
        val safeBase = archiveBaseName.removeSuffix(".${format.extension}")
        val target = FileUtils.resolveUniqueFile(File(parentDir), "$safeBase.${format.extension}")
        val sources = items.map { it.path }
        clearSelection()

        container.operationQueue.enqueue(
            type = if (format == ArchiveFormat.ZIP) OperationType.COMPRESS_ZIP else OperationType.COMPRESS_TAR_GZ,
            title = "Compressing ${target.name}",
            totalItems = sources.size
        ) { progress ->
            container.archiveRepository.compress(sources, target.absolutePath, format, progress)
        }
        onMessage("Compressing to ${target.name}…")
    }

    fun extractArchive(item: FileItem, onMessage: (String) -> Unit) {
        val parent = File(item.path).parentFile ?: File(_uiState.value.activePane.currentPath)
        val baseName = item.name
            .removeSuffix(".tar.gz")
            .removeSuffix(".tgz")
            .removeSuffix(".tar")
            .removeSuffix(".zip")
            .removeSuffix(".gz")
            .ifBlank { "Extracted" }
        val destDir = FileUtils.resolveUniqueFile(parent, baseName)
        container.operationQueue.enqueue(
            type = OperationType.EXTRACT,
            title = "Extracting ${item.name}",
            totalItems = 1
        ) { progress ->
            container.archiveRepository.extract(item.path, destDir.absolutePath, progress)
        }
        onMessage("Extracting to ${destDir.name}…")
    }

    fun encryptToVault(items: List<FileItem>, onMessage: (String) -> Unit, onNeedVaultSetup: () -> Unit) {
        if (!container.vaultRepository.isVaultInitialized()) {
            onNeedVaultSetup()
            onMessage("Set up your Vault PIN first to encrypt files.")
            return
        }
        val filesOnly = items.filter { !it.isDirectory }
        if (filesOnly.isEmpty()) {
            onMessage("Select one or more files (folders can be compressed first).")
            return
        }
        clearSelection()
        container.operationQueue.enqueue(
            type = OperationType.VAULT_ENCRYPT,
            title = "Encrypting ${filesOnly.size} file(s)",
            totalItems = filesOnly.size
        ) { progress ->
            container.vaultRepository.importAndEncrypt(
                sourcePaths = filesOnly.map { it.path },
                deleteOriginal = false,
                onProgress = progress
            )
        }
        onMessage("Encrypting into NexVault…")
    }

    fun pinCurrentFolder(onMessage: (String) -> Unit) {
        val pane = _uiState.value.activePane
        if (pane.isSaf) return
        val dir = File(pane.currentPath)
        val name = if (dir.absolutePath == rootPath) "Storage" else dir.name.ifBlank { "Folder" }
        viewModelScope.launch {
            container.preferencesRepository.addPinnedFolder(PinnedFolder(name, dir.absolutePath))
            onMessage("Pinned \"$name\" to Home")
        }
    }

    private fun updatePane(paneId: Int, transform: (PaneState) -> PaneState) {
        _uiState.update { state ->
            if (paneId == 0) state.copy(primaryPane = transform(state.primaryPane))
            else state.copy(secondaryPane = transform(state.secondaryPane))
        }
    }

    private fun defaultSecondaryPath(root: String): String {
        val downloads = File(root, "Download")
        return if (downloads.exists() && downloads.isDirectory) downloads.absolutePath else root
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return FilesViewModel(container) as T
        }
    }
}

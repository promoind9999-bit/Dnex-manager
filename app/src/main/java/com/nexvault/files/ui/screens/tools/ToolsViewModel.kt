package com.nexvault.files.ui.screens.tools

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.nexvault.files.di.AppContainer
import com.nexvault.files.domain.model.CleanupItem
import com.nexvault.files.domain.model.OperationType
import com.nexvault.files.domain.model.SmartCleanupReport
import com.nexvault.files.domain.model.TrashEntry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ToolsUiState(
    val trashEntries: List<TrashEntry> = emptyList(),
    val cleanupReport: SmartCleanupReport? = null,
    val isScanningCleanup: Boolean = false
)

class ToolsViewModel(private val container: AppContainer) : ViewModel() {

    private val _uiState = MutableStateFlow(ToolsUiState())
    val uiState: StateFlow<ToolsUiState> = _uiState.asStateFlow()

    val useTrashByDefault: StateFlow<Boolean> = container.preferencesRepository.useTrashByDefault
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val showHiddenFiles: StateFlow<Boolean> = container.preferencesRepository.showHiddenFiles
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    init {
        refreshTrash()
        scanCleanup()
        viewModelScope.launch {
            container.operationQueue.completedEvents.collect {
                refreshTrash()
            }
        }
    }

    fun refreshTrash() {
        viewModelScope.launch {
            val list = container.fileRepository.listTrash()
            _uiState.update { it.copy(trashEntries = list) }
        }
    }

    fun scanCleanup() {
        viewModelScope.launch {
            _uiState.update { it.copy(isScanningCleanup = true) }
            val report = runCatching { container.fileRepository.scanSmartCleanup() }.getOrNull()
            _uiState.update { it.copy(cleanupReport = report, isScanningCleanup = false) }
        }
    }

    fun cleanItem(item: CleanupItem, onMessage: (String) -> Unit) {
        if (item.paths.isEmpty()) return
        container.operationQueue.enqueue(
            type = OperationType.TRASH,
            title = "Cleaning ${item.title}",
            totalItems = item.paths.size
        ) { progress ->
            val res = container.fileRepository.moveToTrash(item.paths)
            progress(item.title, item.paths.size, item.paths.size, 1L, 1L)
            scanCleanup()
            res
        }
        onMessage("Moving ${item.title} to Recycle Bin…")
    }

    fun restoreEntry(entry: TrashEntry, onMessage: (String) -> Unit) {
        viewModelScope.launch {
            container.fileRepository.restoreFromTrash(listOf(entry)).fold(
                onSuccess = {
                    refreshTrash()
                    onMessage("Restored \"${entry.originalName}\"")
                },
                onFailure = { onMessage(it.message ?: "Restore failed") }
            )
        }
    }

    fun deleteEntryForever(entry: TrashEntry, onMessage: (String) -> Unit) {
        viewModelScope.launch {
            container.fileRepository.deleteFromTrash(listOf(entry)).fold(
                onSuccess = {
                    refreshTrash()
                    onMessage("Deleted permanently")
                },
                onFailure = { onMessage(it.message ?: "Delete failed") }
            )
        }
    }

    fun emptyTrash(onMessage: (String) -> Unit) {
        viewModelScope.launch {
            container.fileRepository.emptyTrash().fold(
                onSuccess = { count ->
                    refreshTrash()
                    onMessage("Emptied Recycle Bin ($count item(s))")
                },
                onFailure = { onMessage(it.message ?: "Failed to empty trash") }
            )
        }
    }

    fun setUseTrashByDefault(enabled: Boolean) {
        viewModelScope.launch {
            container.preferencesRepository.setUseTrashByDefault(enabled)
        }
    }

    fun setShowHiddenFiles(show: Boolean) {
        viewModelScope.launch {
            container.preferencesRepository.setShowHiddenFiles(show)
        }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ToolsViewModel(container) as T
        }
    }
}

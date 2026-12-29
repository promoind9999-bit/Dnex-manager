package com.nexvault.files.ui.screens.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.nexvault.files.di.AppContainer
import com.nexvault.files.domain.model.FileItem
import com.nexvault.files.domain.model.PinnedFolder
import com.nexvault.files.domain.model.SmartCleanupReport
import com.nexvault.files.domain.model.StorageSummary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HomeUiState(
    val storageSummary: StorageSummary = StorageSummary(
        totalBytes = 1L,
        usedBytes = 0L,
        freeBytes = 0L,
        categories = emptyList(),
        rootPath = "",
        isScanning = true
    ),
    val recentFiles: List<FileItem> = emptyList(),
    val cleanupReport: SmartCleanupReport? = null,
    val isRefreshing: Boolean = false
)

class HomeViewModel(private val container: AppContainer) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    val pinnedFolders: StateFlow<List<PinnedFolder>> = container.preferencesRepository.pinnedFolders
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isRefreshing = true,
                    storageSummary = it.storageSummary.copy(isScanning = true)
                )
            }
            val summary = runCatching { container.fileRepository.analyzeStorage() }.getOrNull()
            val recents = runCatching { container.fileRepository.getRecentFiles(16) }.getOrDefault(emptyList())
            val cleanup = runCatching { container.fileRepository.scanSmartCleanup() }.getOrNull()

            _uiState.update { current ->
                current.copy(
                    storageSummary = summary ?: current.storageSummary.copy(isScanning = false),
                    recentFiles = recents,
                    cleanupReport = cleanup,
                    isRefreshing = false
                )
            }
        }
    }

    fun removePinnedFolder(path: String) {
        viewModelScope.launch {
            container.preferencesRepository.removePinnedFolder(path)
        }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return HomeViewModel(container) as T
        }
    }
}

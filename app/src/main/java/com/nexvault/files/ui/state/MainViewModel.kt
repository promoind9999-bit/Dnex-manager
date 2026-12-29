package com.nexvault.files.ui.state

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.nexvault.files.data.local.StoragePermissionHelper
import com.nexvault.files.di.AppContainer
import com.nexvault.files.domain.model.ClipboardAction
import com.nexvault.files.domain.model.FileClipboard
import com.nexvault.files.domain.model.FileItem
import com.nexvault.files.domain.model.FileOperationTask
import com.nexvault.files.domain.model.StorageAccessState
import com.nexvault.files.domain.model.ThemeMode
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(
    private val appContext: Context,
    val container: AppContainer
) : ViewModel() {

    val themeMode: StateFlow<ThemeMode> = container.preferencesRepository.themeMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ThemeMode.SYSTEM)

    val operationTasks: StateFlow<List<FileOperationTask>> = container.operationQueue.tasks

    private val _accessState = MutableStateFlow(StorageAccessState.NEEDS_PERMISSION)
    val accessState: StateFlow<StorageAccessState> = _accessState.asStateFlow()

    private val _showPermissionSheet = MutableStateFlow(false)
    val showPermissionSheet: StateFlow<Boolean> = _showPermissionSheet.asStateFlow()

    private val _showQueueSheet = MutableStateFlow(false)
    val showQueueSheet: StateFlow<Boolean> = _showQueueSheet.asStateFlow()

    private val _clipboard = MutableStateFlow<FileClipboard?>(null)
    val clipboard: StateFlow<FileClipboard?> = _clipboard.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    init {
        refreshPermissionState(promptIfMissing = true)
        viewModelScope.launch {
            container.operationQueue.completedEvents.collect { task ->
                when (task.status) {
                    com.nexvault.files.domain.model.OperationStatus.COMPLETED ->
                        _messages.tryEmit("${task.title} completed")
                    com.nexvault.files.domain.model.OperationStatus.FAILED ->
                        _messages.tryEmit("${task.title}: ${task.errorMessage ?: "failed"}")
                    com.nexvault.files.domain.model.OperationStatus.CANCELLED ->
                        _messages.tryEmit("${task.title} cancelled")
                    else -> Unit
                }
            }
        }
    }

    fun refreshPermissionState(promptIfMissing: Boolean = false) {
        viewModelScope.launch {
            val safUri = container.preferencesRepository.safTreeUri.first()
            val state = StoragePermissionHelper.checkAccessState(appContext, safUri)
            _accessState.value = state
            val dismissed = container.preferencesRepository.onboardingDismissed.first()
            if (promptIfMissing && state == StorageAccessState.NEEDS_PERMISSION && !dismissed) {
                _showPermissionSheet.value = true
            } else if (state != StorageAccessState.NEEDS_PERMISSION) {
                _showPermissionSheet.value = false
            }
        }
    }

    fun openPermissionSheet() {
        _showPermissionSheet.value = true
    }

    fun dismissPermissionSheet(markDismissed: Boolean = true) {
        _showPermissionSheet.value = false
        if (markDismissed) {
            viewModelScope.launch {
                container.preferencesRepository.setOnboardingDismissed(true)
            }
        }
    }

    fun saveSafTreeUri(uriString: String) {
        viewModelScope.launch {
            container.preferencesRepository.setSafTreeUri(uriString)
            refreshPermissionState(promptIfMissing = false)
            _messages.tryEmit("SAF folder access enabled")
        }
    }

    fun cycleTheme() {
        viewModelScope.launch {
            val next = when (themeMode.value) {
                ThemeMode.SYSTEM -> ThemeMode.LIGHT
                ThemeMode.LIGHT -> ThemeMode.AMOLED_DARK
                ThemeMode.AMOLED_DARK -> ThemeMode.SYSTEM
            }
            container.preferencesRepository.setThemeMode(next)
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            container.preferencesRepository.setThemeMode(mode)
        }
    }

    fun openQueueSheet() {
        _showQueueSheet.value = true
    }

    fun closeQueueSheet() {
        _showQueueSheet.value = false
    }

    fun cancelTask(taskId: String) {
        container.operationQueue.cancel(taskId)
    }

    fun clearFinishedTasks() {
        container.operationQueue.clearFinished()
    }

    fun setClipboard(action: ClipboardAction, items: List<FileItem>) {
        if (items.isEmpty()) return
        _clipboard.value = FileClipboard(action, items)
        val verb = if (action == ClipboardAction.COPY) "copied" else "cut"
        _messages.tryEmit("${items.size} item(s) $verb. Open destination & tap Paste.")
    }

    fun clearClipboard() {
        _clipboard.value = null
    }

    fun emitMessage(text: String) {
        _messages.tryEmit(text)
    }

    class Factory(
        private val appContext: Context,
        private val container: AppContainer
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(appContext, container) as T
        }
    }
}

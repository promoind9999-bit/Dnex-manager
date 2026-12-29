package com.dnex.manager.ui.state

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.dnex.manager.data.local.ShizukuHelper
import com.dnex.manager.data.local.ShizukuStatus
import com.dnex.manager.data.local.StoragePermissionHelper
import com.dnex.manager.di.AppContainer
import com.dnex.manager.domain.model.AppLanguage
import com.dnex.manager.domain.model.ClipboardAction
import com.dnex.manager.domain.model.FileClipboard
import com.dnex.manager.domain.model.FileItem
import com.dnex.manager.domain.model.FileOperationTask
import com.dnex.manager.domain.model.OperationStatus
import com.dnex.manager.domain.model.StorageAccessState
import com.dnex.manager.domain.model.ThemeMode
import com.dnex.manager.domain.model.ThemePreset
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

    val themePreset: StateFlow<ThemePreset> = container.preferencesRepository.themePreset
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ThemePreset.EXECUTIVE_SLATE)

    val appLanguage: StateFlow<AppLanguage> = container.preferencesRepository.appLanguage
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppLanguage.ENGLISH)

    val operationTasks: StateFlow<List<FileOperationTask>> = container.operationQueue.tasks

    private val _accessState = MutableStateFlow(StorageAccessState.NEEDS_PERMISSION)
    val accessState: StateFlow<StorageAccessState> = _accessState.asStateFlow()

    private val _shizukuStatus = MutableStateFlow(ShizukuStatus.NOT_INSTALLED)
    val shizukuStatus: StateFlow<ShizukuStatus> = _shizukuStatus.asStateFlow()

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
        refreshShizukuStatus()
        viewModelScope.launch {
            container.operationQueue.completedEvents.collect { task ->
                when (task.status) {
                    OperationStatus.COMPLETED -> _messages.tryEmit("${task.title} completed")
                    OperationStatus.FAILED -> _messages.tryEmit("${task.title}: ${task.errorMessage ?: "failed"}")
                    OperationStatus.CANCELLED -> _messages.tryEmit("${task.title} cancelled")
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

    fun refreshShizukuStatus() {
        _shizukuStatus.value = ShizukuHelper.checkStatus(appContext)
    }

    fun autoLockVaultOnBackground() {
        container.vaultRepository.lock()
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

    fun setThemePreset(preset: ThemePreset) {
        viewModelScope.launch {
            container.preferencesRepository.setThemePreset(preset)
        }
    }

    fun cycleThemePreset() {
        val entries = ThemePreset.entries
        val next = entries[(entries.indexOf(themePreset.value) + 1) % entries.size]
        setThemePreset(next)
        _messages.tryEmit("Theme: ${next.label}")
    }

    fun setAppLanguage(language: AppLanguage) {
        viewModelScope.launch {
            container.preferencesRepository.setAppLanguage(language)
        }
    }

    fun toggleLanguage() {
        val next = if (appLanguage.value == AppLanguage.ENGLISH) AppLanguage.SINHALA else AppLanguage.ENGLISH
        setAppLanguage(next)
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

package com.nexvault.files.ui.screens.viewer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.nexvault.files.di.AppContainer
import com.nexvault.files.domain.model.ApkInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface TextLoadState {
    data object Loading : TextLoadState
    data class Success(val content: String, val truncated: Boolean) : TextLoadState
    data class Error(val message: String) : TextLoadState
}

sealed interface ApkLoadState {
    data object Loading : ApkLoadState
    data class Success(val info: ApkInfo) : ApkLoadState
    data class Error(val message: String) : ApkLoadState
}

class ViewerViewModel(private val container: AppContainer) : ViewModel() {

    private val _textState = MutableStateFlow<TextLoadState>(TextLoadState.Loading)
    val textState: StateFlow<TextLoadState> = _textState.asStateFlow()

    private val _apkState = MutableStateFlow<ApkLoadState>(ApkLoadState.Loading)
    val apkState: StateFlow<ApkLoadState> = _apkState.asStateFlow()

    fun loadText(path: String) {
        viewModelScope.launch {
            _textState.value = TextLoadState.Loading
            container.viewerRepository.readTextFile(path).fold(
                onSuccess = { (content, truncated) ->
                    _textState.value = TextLoadState.Success(content, truncated)
                },
                onFailure = { err ->
                    _textState.value = TextLoadState.Error(err.message ?: "Unable to read file.")
                }
            )
        }
    }

    fun inspectApk(path: String) {
        viewModelScope.launch {
            _apkState.value = ApkLoadState.Loading
            container.viewerRepository.inspectApk(path).fold(
                onSuccess = { info -> _apkState.value = ApkLoadState.Success(info) },
                onFailure = { err -> _apkState.value = ApkLoadState.Error(err.message ?: "Failed to parse APK.") }
            )
        }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ViewerViewModel(container) as T
        }
    }
}

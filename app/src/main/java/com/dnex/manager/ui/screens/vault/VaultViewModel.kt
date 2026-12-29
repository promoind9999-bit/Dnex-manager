package com.dnex.manager.ui.screens.vault

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.dnex.manager.di.AppContainer
import com.dnex.manager.domain.model.OperationType
import com.dnex.manager.domain.model.VaultEntry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class VaultUiState(
    val isInitialized: Boolean = false,
    val isUnlocked: Boolean = false,
    val entries: List<VaultEntry> = emptyList(),
    val error: String? = null,
    val isBusy: Boolean = false
)

class VaultViewModel(private val container: AppContainer) : ViewModel() {

    private val _uiState = MutableStateFlow(
        VaultUiState(isInitialized = container.vaultRepository.isVaultInitialized())
    )
    val uiState: StateFlow<VaultUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            container.vaultRepository.isUnlocked().collect { unlocked ->
                _uiState.update {
                    it.copy(
                        isInitialized = container.vaultRepository.isVaultInitialized(),
                        isUnlocked = unlocked
                    )
                }
                if (unlocked) refreshEntries()
            }
        }
        viewModelScope.launch {
            container.operationQueue.completedEvents.collect { task ->
                if (task.type == OperationType.VAULT_ENCRYPT || task.type == OperationType.VAULT_DECRYPT) {
                    refreshEntries()
                }
            }
        }
    }

    fun setupPin(pin: String, confirmPin: String) {
        if (pin.length < 4) {
            _uiState.update { it.copy(error = "PIN must be at least 4 characters.") }
            return
        }
        if (pin != confirmPin) {
            _uiState.update { it.copy(error = "PINs do not match.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, error = null) }
            container.vaultRepository.setupPin(pin).fold(
                onSuccess = {
                    _uiState.update { it.copy(isInitialized = true, isUnlocked = true, isBusy = false, error = null) }
                    refreshEntries()
                },
                onFailure = { err -> _uiState.update { it.copy(isBusy = false, error = err.message) } }
            )
        }
    }

    fun unlock(pin: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, error = null) }
            container.vaultRepository.unlock(pin).fold(
                onSuccess = { ok ->
                    if (ok) {
                        _uiState.update { it.copy(isUnlocked = true, isBusy = false, error = null) }
                        refreshEntries()
                    } else {
                        _uiState.update { it.copy(isBusy = false, error = "Incorrect PIN. Try again.") }
                    }
                },
                onFailure = { err -> _uiState.update { it.copy(isBusy = false, error = err.message) } }
            )
        }
    }

    fun unlockWithBiometric(onMessage: (String) -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, error = null) }
            container.vaultRepository.unlockWithBiometric().fold(
                onSuccess = { ok ->
                    if (ok) {
                        _uiState.update { it.copy(isUnlocked = true, isBusy = false, error = null) }
                        refreshEntries()
                    } else {
                        _uiState.update { it.copy(isBusy = false, error = "Use your PIN once to enable biometric unlock.") }
                        onMessage("Unlock once with PIN to enroll biometrics.")
                    }
                },
                onFailure = { err -> _uiState.update { it.copy(isBusy = false, error = err.message) } }
            )
        }
    }

    fun lock() {
        container.vaultRepository.lock()
        _uiState.update { it.copy(isUnlocked = false, entries = emptyList(), error = null) }
    }

    fun refreshEntries() {
        viewModelScope.launch {
            val list = container.vaultRepository.listEntries()
            _uiState.update { it.copy(entries = list) }
        }
    }

    fun exportEntry(entry: VaultEntry, onMessage: (String) -> Unit) {
        val root = container.fileRepository.getPrimaryStorageRoot()
        val exportDir = File(root, "Documents/DNEX_Exported").absolutePath
        container.operationQueue.enqueue(
            type = OperationType.VAULT_DECRYPT,
            title = "Exporting ${entry.originalName}",
            totalItems = 1
        ) { progress ->
            val result = container.vaultRepository.exportAndDecrypt(
                entries = listOf(entry),
                destinationDir = exportDir,
                deleteFromVault = false
            )
            progress(entry.originalName, 1, 1, entry.originalSizeBytes, entry.originalSizeBytes)
            result
        }
        onMessage("Decrypting to Documents/DNEX_Exported…")
    }

    fun deleteEntry(entry: VaultEntry, onMessage: (String) -> Unit) {
        viewModelScope.launch {
            container.vaultRepository.deleteEntries(listOf(entry)).fold(
                onSuccess = {
                    refreshEntries()
                    onMessage("Removed from encrypted vault")
                },
                onFailure = { onMessage(it.message ?: "Failed to remove item") }
            )
        }
    }

    fun previewEntry(entry: VaultEntry, onReady: (File) -> Unit, onMessage: (String) -> Unit) {
        viewModelScope.launch {
            container.vaultRepository.decryptToTempFile(entry).fold(
                onSuccess = onReady,
                onFailure = { onMessage(it.message ?: "Failed to decrypt preview") }
            )
        }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return VaultViewModel(container) as T
        }
    }
}

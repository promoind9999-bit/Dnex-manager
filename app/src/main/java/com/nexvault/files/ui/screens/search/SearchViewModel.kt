package com.nexvault.files.ui.screens.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.nexvault.files.di.AppContainer
import com.nexvault.files.domain.model.DateRangeFilter
import com.nexvault.files.domain.model.FileItem
import com.nexvault.files.domain.model.FileTypeFilter
import com.nexvault.files.domain.model.SearchCriteria
import com.nexvault.files.domain.model.SizeRangeFilter
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SearchUiState(
    val criteria: SearchCriteria = SearchCriteria(),
    val results: List<FileItem> = emptyList(),
    val isSearching: Boolean = false
)

class SearchViewModel(private val container: AppContainer) : ViewModel() {

    private val rootPath = container.fileRepository.getPrimaryStorageRoot().absolutePath
    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    private var searchJob: Job? = null

    fun applyInitialFilter(filter: FileTypeFilter) {
        _uiState.update { it.copy(criteria = it.criteria.copy(typeFilter = filter)) }
        executeSearch(immediate = true)
    }

    fun updateQuery(query: String) {
        _uiState.update { it.copy(criteria = it.criteria.copy(query = query)) }
        executeSearch(immediate = false)
    }

    fun updateType(type: FileTypeFilter) {
        _uiState.update { it.copy(criteria = it.criteria.copy(typeFilter = type)) }
        executeSearch(immediate = true)
    }

    fun updateExtension(ext: String) {
        _uiState.update { it.copy(criteria = it.criteria.copy(extensionFilter = ext)) }
        executeSearch(immediate = false)
    }

    fun updateSize(size: SizeRangeFilter) {
        _uiState.update { it.copy(criteria = it.criteria.copy(sizeFilter = size)) }
        executeSearch(immediate = true)
    }

    fun updateDate(date: DateRangeFilter) {
        _uiState.update { it.copy(criteria = it.criteria.copy(dateFilter = date)) }
        executeSearch(immediate = true)
    }

    fun resetFilters() {
        _uiState.value = SearchUiState()
    }

    private fun executeSearch(immediate: Boolean) {
        searchJob?.cancel()
        val criteria = _uiState.value.criteria
        val hasAnyFilter = criteria.query.isNotBlank() ||
            criteria.typeFilter != FileTypeFilter.ALL ||
            criteria.extensionFilter.isNotBlank() ||
            criteria.sizeFilter != SizeRangeFilter.ANY ||
            criteria.dateFilter != DateRangeFilter.ANY

        if (!hasAnyFilter) {
            _uiState.update { it.copy(results = emptyList(), isSearching = false) }
            return
        }

        searchJob = viewModelScope.launch {
            if (!immediate) delay(220L)
            _uiState.update { it.copy(isSearching = true) }
            container.fileRepository.search(rootPath, criteria).collect { list ->
                _uiState.update { it.copy(results = list) }
            }
            _uiState.update { it.copy(isSearching = false) }
        }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SearchViewModel(container) as T
        }
    }
}

package com.dnex.manager.ui.screens.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.dnex.manager.data.intelligence.NaturalLanguageSearchParser
import com.dnex.manager.data.intelligence.ParsedSmartQuery
import com.dnex.manager.data.intelligence.SmartClassifier
import com.dnex.manager.di.AppContainer
import com.dnex.manager.domain.model.DateRangeFilter
import com.dnex.manager.domain.model.FileItem
import com.dnex.manager.domain.model.FileTypeFilter
import com.dnex.manager.domain.model.SearchCriteria
import com.dnex.manager.domain.model.SizeRangeFilter
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SearchUiState(
    val criteria: SearchCriteria = SearchCriteria(),
    val parsed: ParsedSmartQuery = ParsedSmartQuery("", ""),
    val results: List<FileItem> = emptyList(),
    val isSearching: Boolean = false
)

class SearchViewModel(private val container: AppContainer) : ViewModel() {

    private val rootPath = container.fileRepository.getPrimaryStorageRoot().absolutePath
    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    private var searchJob: Job? = null

    fun applyInitial(filter: FileTypeFilter, initialQuery: String) {
        val parsed = NaturalLanguageSearchParser.parse(initialQuery)
        _uiState.update {
            it.copy(
                criteria = it.criteria.copy(query = initialQuery, typeFilter = filter),
                parsed = parsed
            )
        }
        executeSearch(immediate = true)
    }

    fun updateQuery(query: String) {
        val parsed = NaturalLanguageSearchParser.parse(query)
        _uiState.update {
            it.copy(
                criteria = it.criteria.copy(query = query),
                parsed = parsed
            )
        }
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
        val state = _uiState.value
        val base = state.criteria
        val parsed = state.parsed

        val effectiveCriteria = SearchCriteria(
            query = parsed.keywordQuery,
            typeFilter = if (base.typeFilter != FileTypeFilter.ALL) base.typeFilter else (parsed.typeFilter ?: FileTypeFilter.ALL),
            extensionFilter = base.extensionFilter.ifBlank { parsed.extensionHint.orEmpty() },
            sizeFilter = if (base.sizeFilter != SizeRangeFilter.ANY) base.sizeFilter else (parsed.sizeFilter ?: SizeRangeFilter.ANY),
            dateFilter = if (base.dateFilter != DateRangeFilter.ANY) base.dateFilter else (parsed.dateFilter ?: DateRangeFilter.ANY),
            includeHidden = base.includeHidden
        )

        val hasAnyFilter = base.query.isNotBlank() ||
            effectiveCriteria.typeFilter != FileTypeFilter.ALL ||
            effectiveCriteria.extensionFilter.isNotBlank() ||
            effectiveCriteria.sizeFilter != SizeRangeFilter.ANY ||
            effectiveCriteria.dateFilter != DateRangeFilter.ANY ||
            parsed.smartGroup != null

        if (!hasAnyFilter) {
            _uiState.update { it.copy(results = emptyList(), isSearching = false) }
            return
        }

        searchJob = viewModelScope.launch {
            if (!immediate) delay(220L)
            _uiState.update { it.copy(isSearching = true) }
            val now = System.currentTimeMillis()
            container.fileRepository.search(rootPath, effectiveCriteria).collect { rawList ->
                val refined = rawList.filter { item ->
                    val sizeMinOk = parsed.minSizeBytes == null || (!item.isDirectory && item.sizeBytes >= parsed.minSizeBytes)
                    val sizeMaxOk = parsed.maxSizeBytes == null || (!item.isDirectory && item.sizeBytes <= parsed.maxSizeBytes)
                    val oldOk = parsed.minAgeMillis == null || (now - item.lastModifiedMillis) >= parsed.minAgeMillis
                    val folderOk = parsed.folderHint == null || item.path.contains(parsed.folderHint, ignoreCase = true)
                    val groupOk = parsed.smartGroup == null || SmartClassifier.matchesGroup(item, parsed.smartGroup)
                    sizeMinOk && sizeMaxOk && oldOk && folderOk && groupOk
                }
                _uiState.update { it.copy(results = refined) }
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

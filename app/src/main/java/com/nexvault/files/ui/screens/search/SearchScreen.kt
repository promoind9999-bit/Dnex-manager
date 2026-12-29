package com.nexvault.files.ui.screens.search

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nexvault.files.data.cache.ThumbnailCache
import com.nexvault.files.data.local.FileUtils
import com.nexvault.files.domain.model.DateRangeFilter
import com.nexvault.files.domain.model.FileItem
import com.nexvault.files.domain.model.FileTypeFilter
import com.nexvault.files.domain.model.SizeRangeFilter
import com.nexvault.files.ui.components.EmptyStateView
import com.nexvault.files.ui.components.FileThumbnail
import com.nexvault.files.ui.components.HairlineDivider
import com.nexvault.files.ui.theme.NexVaultTheme

@Composable
fun SearchScreen(
    viewModel: SearchViewModel,
    initialFilter: FileTypeFilter,
    thumbnailCache: ThumbnailCache,
    onBack: () -> Unit,
    onOpenItem: (FileItem) -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val extras = NexVaultTheme.extras
    var showAdvanced by remember { mutableStateOf(false) }

    LaunchedEffect(initialFilter) {
        if (initialFilter != FileTypeFilter.ALL) {
            viewModel.applyInitialFilter(initialFilter)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Search Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(extras.surfaceElevated)
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = extras.textPrimary)
            }
            OutlinedTextField(
                value = state.criteria.query,
                onValueChange = { viewModel.updateQuery(it) },
                placeholder = { Text("Search files & folders…") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (state.criteria.query.isNotEmpty()) {
                        IconButton(onClick = { viewModel.updateQuery("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = { showAdvanced = !showAdvanced }) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = "Advanced Filters",
                    tint = if (showAdvanced) MaterialTheme.colorScheme.primary else extras.textPrimary
                )
            }
        }

        // File Type Filter Chips
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .background(extras.surfaceElevated)
                .padding(bottom = 8.dp),
            contentPadding = PaddingValues(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(FileTypeFilter.entries) { filter ->
                FilterChip(
                    selected = state.criteria.typeFilter == filter,
                    onClick = { viewModel.updateType(filter) },
                    label = { Text(filter.label) }
                )
            }
        }

        // Advanced Filter Drawer (Extension, Size, Modified Date)
        if (showAdvanced) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(extras.surfaceElevated)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = state.criteria.extensionFilter,
                    onValueChange = { viewModel.updateExtension(it) },
                    label = { Text("Extension filter (e.g. pdf, apk, kt, zip)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Size range", style = MaterialTheme.typography.labelMedium, color = extras.textSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(SizeRangeFilter.entries) { size ->
                        FilterChip(
                            selected = state.criteria.sizeFilter == size,
                            onClick = { viewModel.updateSize(size) },
                            label = { Text(size.label) }
                        )
                    }
                }
                Text("Modified date", style = MaterialTheme.typography.labelMedium, color = extras.textSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(DateRangeFilter.entries) { date ->
                        FilterChip(
                            selected = state.criteria.dateFilter == date,
                            onClick = { viewModel.updateDate(date) },
                            label = { Text(date.label) }
                        )
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { viewModel.resetFilters() }) {
                        Text("Reset all filters")
                    }
                }
            }
        }

        if (state.isSearching) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
        HairlineDivider()

        if (state.results.isEmpty()) {
            EmptyStateView(
                icon = Icons.Rounded.Search,
                title = if (state.isSearching) "Searching storage…" else "Deep File Search",
                subtitle = "Combine keywords, file types, extensions, size ranges, and date windows for instant results.",
                modifier = Modifier.fillMaxSize()
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                item {
                    Text(
                        text = "${state.results.size} result(s)",
                        style = MaterialTheme.typography.labelMedium,
                        color = extras.textSecondary,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                }
                items(state.results, key = { it.path }) { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenItem(item) }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FileThumbnail(
                            item = item,
                            thumbnailCache = thumbnailCache,
                            size = 42.dp,
                            cornerRadius = 11.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = extras.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (item.isDirectory) item.path
                                else "${FileUtils.formatBytes(item.sizeBytes)} · ${FileUtils.formatDate(item.lastModifiedMillis)} · ${item.path.substringBeforeLast('/')}",
                                style = MaterialTheme.typography.bodySmall,
                                color = extras.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    HairlineDivider(modifier = Modifier.padding(start = 70.dp))
                }
            }
        }
    }
}

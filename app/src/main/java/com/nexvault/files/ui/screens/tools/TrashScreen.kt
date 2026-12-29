package com.nexvault.files.ui.screens.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nexvault.files.data.local.FileUtils
import com.nexvault.files.ui.components.EmptyStateView
import com.nexvault.files.ui.components.ExecutiveCard
import com.nexvault.files.ui.components.FileTypeIcon
import com.nexvault.files.ui.components.HairlineDivider
import com.nexvault.files.ui.theme.NexVaultTheme

@Composable
fun TrashScreen(
    viewModel: ToolsViewModel,
    onBack: () -> Unit,
    onMessage: (String) -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val extras = NexVaultTheme.extras

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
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
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Recycle Bin",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = extras.textPrimary
                )
                Text(
                    text = "${state.trashEntries.size} item(s)",
                    style = MaterialTheme.typography.bodySmall,
                    color = extras.textSecondary
                )
            }
            if (state.trashEntries.isNotEmpty()) {
                TextButton(onClick = { viewModel.emptyTrash(onMessage) }) {
                    Text("Empty", color = extras.danger)
                }
            }
        }
        HairlineDivider()

        if (state.trashEntries.isEmpty()) {
            EmptyStateView(
                icon = Icons.Rounded.DeleteOutline,
                title = "Recycle Bin is Empty",
                subtitle = "Deleted items sent to Trash can be restored here at any time.",
                modifier = Modifier.fillMaxSize()
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(state.trashEntries, key = { it.id }) { entry ->
                    ExecutiveCard {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FileTypeIcon(category = entry.category, size = 40.dp)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.originalName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = extras.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${FileUtils.formatBytes(entry.sizeBytes)} · ${FileUtils.formatDateTime(entry.trashedAtMillis)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = extras.textSecondary,
                                    maxLines = 1
                                )
                            }
                            IconButton(onClick = { viewModel.restoreEntry(entry, onMessage) }) {
                                Icon(Icons.Rounded.RestoreFromTrash, contentDescription = "Restore", tint = MaterialTheme.colorScheme.primary)
                            }
                            IconButton(onClick = { viewModel.deleteEntryForever(entry, onMessage) }) {
                                Icon(Icons.Rounded.DeleteForever, contentDescription = "Delete Forever", tint = extras.danger)
                            }
                        }
                    }
                }
            }
        }
    }
}

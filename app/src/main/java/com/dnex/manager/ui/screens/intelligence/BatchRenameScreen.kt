package com.dnex.manager.ui.screens.intelligence

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dnex.manager.data.intelligence.BatchRenameEngine
import com.dnex.manager.data.intelligence.BatchRenameRule
import com.dnex.manager.di.AppContainer
import com.dnex.manager.domain.model.FileItem
import com.dnex.manager.ui.components.EmptyStateView
import com.dnex.manager.ui.components.ExecutiveCard
import com.dnex.manager.ui.components.HairlineDivider
import com.dnex.manager.ui.components.tvFocusable
import com.dnex.manager.ui.i18n.strings
import com.dnex.manager.ui.theme.DnexTheme
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun BatchRenameScreen(
    container: AppContainer,
    initialFolderPath: String?,
    onBack: () -> Unit,
    onMessage: (String) -> Unit
) {
    val extras = DnexTheme.extras
    val s = strings
    val scope = rememberCoroutineScope()

    val targetFolder = initialFolderPath?.takeIf { it.isNotBlank() }
        ?: File(container.fileRepository.getPrimaryStorageRoot(), "Download").let {
            if (it.exists()) it.absolutePath else container.fileRepository.getPrimaryStorageRoot().absolutePath
        }

    var files by remember { mutableStateOf<List<FileItem>>(emptyList()) }
    var rule by remember { mutableStateOf(BatchRenameRule(cleanFilename = true)) }

    LaunchedEffect(targetFolder) {
        container.fileRepository.listDirectory(targetFolder).onSuccess { list ->
            files = list.filter { !it.isDirectory }
        }
    }

    val previews = remember(files, rule) {
        BatchRenameEngine.preview(files.map { it.path to it.name }, rule)
    }
    val changedCount = previews.count { it.hasChanged }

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
            IconButton(onClick = onBack, modifier = Modifier.tvFocusable(shape = RoundedCornerShape(12.dp))) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = extras.textPrimary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(s.batchRename, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), color = extras.textPrimary)
                Text(
                    text = "${File(targetFolder).name} · $changedCount change(s) ready",
                    style = MaterialTheme.typography.bodySmall,
                    color = extras.textSecondary
                )
            }
        }
        HairlineDivider()

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                ExecutiveCard {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = rule.prefix,
                                onValueChange = { rule = rule.copy(prefix = it) },
                                label = { Text("Prefix") },
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = rule.suffix,
                                onValueChange = { rule = rule.copy(suffix = it) },
                                label = { Text("Suffix") },
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = rule.findText,
                                onValueChange = { rule = rule.copy(findText = it) },
                                label = { Text("Find") },
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = rule.replaceText,
                                onValueChange = { rule = rule.copy(replaceText = it) },
                                label = { Text("Replace") },
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        ToggleRow("Clean messy underscores & symbols", rule.cleanFilename) {
                            rule = rule.copy(cleanFilename = it)
                        }
                        ToggleRow("Add sequential numbering (_001)", rule.useSequential) {
                            rule = rule.copy(useSequential = it)
                        }
                        ToggleRow("Prepend ISO date stamp (YYYY-MM-DD)", rule.prependDateStamp) {
                            rule = rule.copy(prependDateStamp = it)
                        }
                    }
                }
            }

            if (previews.isEmpty()) {
                item {
                    EmptyStateView(
                        icon = Icons.Rounded.DriveFileRenameOutline,
                        title = "No Files to Rename",
                        subtitle = "Choose a folder containing files to preview batch rename rules."
                    )
                }
            } else {
                items(previews, key = { it.originalPath }) { p ->
                    ExecutiveCard {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = p.originalName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = extras.textTertiary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.AutoMirrored.Rounded.ArrowForward,
                                        contentDescription = null,
                                        tint = if (p.hasChanged) MaterialTheme.colorScheme.primary else extras.textTertiary,
                                        modifier = Modifier.padding(end = 4.dp).height(14.dp)
                                    )
                                    Text(
                                        text = p.newName,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (p.hasChanged) MaterialTheme.colorScheme.primary else extras.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        HairlineDivider()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(extras.surfaceElevated)
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = {
                    val pending = previews.filter { it.hasChanged }
                    scope.launch {
                        var renamed = 0
                        pending.forEach { item ->
                            if (container.fileRepository.rename(item.originalPath, item.newName).isSuccess) {
                                renamed++
                            }
                        }
                        onMessage("Batch renamed $renamed file(s)")
                        container.fileRepository.listDirectory(targetFolder).onSuccess { list ->
                            files = list.filter { !it.isDirectory }
                        }
                    }
                },
                enabled = changedCount > 0,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .tvFocusable(shape = RoundedCornerShape(12.dp)),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Apply Rename ($changedCount)")
            }
        }
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = DnexTheme.extras.textPrimary)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

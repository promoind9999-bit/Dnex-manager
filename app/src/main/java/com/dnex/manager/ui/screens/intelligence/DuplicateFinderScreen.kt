package com.dnex.manager.ui.screens.intelligence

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.dnex.manager.data.intelligence.DuplicateFinderEngine
import com.dnex.manager.data.local.FileUtils
import com.dnex.manager.di.AppContainer
import com.dnex.manager.domain.model.DuplicateGroup
import com.dnex.manager.ui.components.EmptyStateView
import com.dnex.manager.ui.components.ExecutiveCard
import com.dnex.manager.ui.components.HairlineDivider
import com.dnex.manager.ui.components.StatusPill
import com.dnex.manager.ui.components.tvFocusable
import com.dnex.manager.ui.i18n.strings
import com.dnex.manager.ui.theme.DnexTheme
import kotlinx.coroutines.launch

@Composable
fun DuplicateFinderScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onMessage: (String) -> Unit
) {
    val extras = DnexTheme.extras
    val s = strings
    val scope = rememberCoroutineScope()

    var groups by remember { mutableStateOf<List<DuplicateGroup>>(emptyList()) }
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }
    var isScanning by remember { mutableStateOf(false) }
    var stageText by remember { mutableStateOf("Initializing scan…") }

    fun runScan() {
        scope.launch {
            isScanning = true
            selected = emptySet()
            stageText = "Scanning file sizes…"
            val found = runCatching {
                DuplicateFinderEngine.findDuplicates(container.fileRepository.getPrimaryStorageRoot()) { stage, count ->
                    stageText = "$stage ($count files)"
                }
            }.getOrDefault(emptyList())
            groups = found
            selected = DuplicateFinderEngine.selectKeepNewest(found)
            isScanning = false
        }
    }

    LaunchedEffect(Unit) { runScan() }

    val totalReclaimable = groups.sumOf { it.reclaimableBytes }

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
                Text(s.duplicateFinder, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), color = extras.textPrimary)
                Text(
                    text = if (isScanning) stageText else "${groups.size} group(s) · ${FileUtils.formatBytes(totalReclaimable)} reclaimable",
                    style = MaterialTheme.typography.bodySmall,
                    color = extras.textSecondary
                )
            }
            IconButton(onClick = { runScan() }, enabled = !isScanning) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Rescan", tint = extras.textPrimary)
            }
        }
        if (isScanning) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        HairlineDivider()

        if (!isScanning && groups.isEmpty()) {
            EmptyStateView(
                icon = Icons.Rounded.AutoAwesome,
                title = "No Exact Duplicates Found",
                subtitle = "Every file checked with SHA-256 verification is unique.",
                modifier = Modifier.fillMaxSize()
            )
            return@Column
        }

        if (groups.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { selected = DuplicateFinderEngine.selectKeepNewest(groups) },
                    modifier = Modifier.weight(1f).tvFocusable(shape = RoundedCornerShape(10.dp)),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Keep Newest", style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = { selected = DuplicateFinderEngine.selectKeepOldest(groups) },
                    modifier = Modifier.weight(1f).tvFocusable(shape = RoundedCornerShape(10.dp)),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Keep Oldest", style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(groups, key = { it.sha256 }) { group ->
                ExecutiveCard {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${group.items.size} exact copies · ${FileUtils.formatBytes(group.sizeBytes)} each",
                                style = MaterialTheme.typography.titleSmall,
                                color = extras.textPrimary
                            )
                            StatusPill(
                                label = "SHA-256",
                                tint = MaterialTheme.colorScheme.primary,
                                background = extras.accentTint
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        group.items.forEach { item ->
                            val isChecked = item.path in selected
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selected = if (isChecked) selected - item.path else selected + item.path
                                    }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = isChecked,
                                    onCheckedChange = {
                                        selected = if (isChecked) selected - item.path else selected + item.path
                                    }
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = extras.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${FileUtils.formatDate(item.lastModifiedMillis)} · ${item.path.substringBeforeLast('/')}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = extras.textSecondary,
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

        if (selected.isNotEmpty()) {
            HairlineDivider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(extras.surfaceElevated)
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${selected.size} selected for Recycle Bin",
                    style = MaterialTheme.typography.titleSmall,
                    color = extras.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        val toTrash = selected.toList()
                        scope.launch {
                            container.fileRepository.moveToTrash(toTrash).fold(
                                onSuccess = {
                                    onMessage("Moved $it duplicate(s) to Recycle Bin")
                                    runScan()
                                },
                                onFailure = { onMessage(it.message ?: "Cleanup failed") }
                            )
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = extras.danger),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Clean")
                }
            }
        }
    }
}

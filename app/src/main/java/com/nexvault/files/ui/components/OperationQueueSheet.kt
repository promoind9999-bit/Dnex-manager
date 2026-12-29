package com.nexvault.files.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nexvault.files.data.local.FileUtils
import com.nexvault.files.domain.model.FileOperationTask
import com.nexvault.files.domain.model.OperationStatus
import com.nexvault.files.ui.theme.NexVaultTheme

@Composable
fun OperationQueueSheet(
    tasks: List<FileOperationTask>,
    onCancelTask: (String) -> Unit,
    onClearFinished: () -> Unit,
    onDismiss: () -> Unit
) {
    val extras = NexVaultTheme.extras
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = extras.surfaceElevated,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Operation Queue",
                        style = MaterialTheme.typography.headlineSmall,
                        color = extras.textPrimary
                    )
                    val activeCount = tasks.count { it.isActive }
                    Text(
                        text = if (activeCount > 0) "$activeCount active background task(s)"
                        else "All background tasks finished",
                        style = MaterialTheme.typography.bodySmall,
                        color = extras.textSecondary
                    )
                }
                if (tasks.any { !it.isActive }) {
                    TextButton(onClick = onClearFinished) {
                        Text("Clear history")
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            HairlineDivider()
            Spacer(modifier = Modifier.height(12.dp))

            if (tasks.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Rounded.SwapHoriz,
                    title = "No Active Transfers",
                    subtitle = "Copy, move, archive, and vault tasks will stream live progress, speed, and ETA here."
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(tasks, key = { it.id }) { task ->
                        OperationTaskCard(task = task, onCancel = { onCancelTask(task.id) })
                    }
                }
            }
        }
    }
}

@Composable
private fun OperationTaskCard(
    task: FileOperationTask,
    onCancel: () -> Unit
) {
    val extras = NexVaultTheme.extras
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(extras.surfaceSubtle)
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            when (task.status) {
                OperationStatus.COMPLETED -> Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = extras.success,
                    modifier = Modifier.size(20.dp)
                )
                OperationStatus.FAILED, OperationStatus.CANCELLED -> Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = extras.danger,
                    modifier = Modifier.size(20.dp)
                )
                else -> Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(RoundedCornerShape(99.dp))
                        .background(MaterialTheme.colorScheme.primary)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = extras.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val subtitle = when (task.status) {
                    OperationStatus.RUNNING -> task.currentItemName.ifBlank { "Processing…" }
                    OperationStatus.QUEUED -> "Queued…"
                    OperationStatus.COMPLETED -> "Completed (${task.totalItems} item(s))"
                    OperationStatus.CANCELLED -> "Cancelled by user"
                    OperationStatus.FAILED -> task.errorMessage ?: "Failed"
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = extras.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (task.isActive) {
                IconButton(onClick = onCancel, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Cancel",
                        tint = extras.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        if (task.isActive) {
            Spacer(modifier = Modifier.height(10.dp))
            if (task.totalBytes > 0L || task.totalItems > 0) {
                LinearProgressIndicator(
                    progress = { task.progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(99.dp))
                )
            } else {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(99.dp))
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${(task.progress * 100).toInt()}% · ${task.processedItems}/${task.totalItems.coerceAtLeast(1)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = extras.textSecondary
                )
                Text(
                    text = "${FileUtils.formatSpeed(task.speedBytesPerSec)} · ${FileUtils.formatEta(task.etaSeconds)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = extras.textSecondary
                )
            }
        }
    }
}

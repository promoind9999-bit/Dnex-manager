package com.nexvault.files.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nexvault.files.data.local.FileUtils
import com.nexvault.files.domain.model.ArchiveFormat
import com.nexvault.files.domain.model.FileItem
import com.nexvault.files.domain.model.SortField
import com.nexvault.files.domain.model.SortOption
import com.nexvault.files.ui.theme.NexVaultTheme

@Composable
fun TextInputDialog(
    title: String,
    label: String,
    initialValue: String = "",
    confirmLabel: String = "Confirm",
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var value by remember { mutableStateOf(initialValue) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.headlineSmall) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                label = { Text(label) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(value.trim()) },
                enabled = value.trim().isNotEmpty(),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun DeleteConfirmDialog(
    itemCount: Int,
    itemPreviewName: String?,
    defaultMoveToTrash: Boolean,
    onConfirm: (moveToTrash: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var moveToTrash by remember { mutableStateOf(defaultMoveToTrash) }
    val targetText = if (itemCount == 1 && !itemPreviewName.isNullOrBlank()) {
        "\"$itemPreviewName\""
    } else {
        "$itemCount selected items"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete Items", style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column {
                Text(
                    text = "Remove $targetText?",
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { moveToTrash = !moveToTrash },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = moveToTrash, onCheckedChange = { moveToTrash = it })
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Move to Recycle Bin (recoverable)",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(moveToTrash) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (moveToTrash) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.error
                ),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(if (moveToTrash) "Move to Trash" else "Delete Forever")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun SortOptionsDialog(
    current: SortOption,
    onApply: (SortOption) -> Unit,
    onDismiss: () -> Unit
) {
    var field by remember { mutableStateOf(current.field) }
    var ascending by remember { mutableStateOf(current.ascending) }
    var foldersFirst by remember { mutableStateOf(current.foldersFirst) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Sort Items", style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column {
                SortField.entries.forEach { option ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { field = option }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = field == option, onClick = { field = option })
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(option.label, style = MaterialTheme.typography.bodyLarge)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                HairlineDivider()
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Ascending order", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = ascending, onCheckedChange = { ascending = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Folders first", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = foldersFirst, onCheckedChange = { foldersFirst = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onApply(SortOption(field, ascending, foldersFirst)) },
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("Apply")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun CompressArchiveDialog(
    defaultName: String,
    onConfirm: (name: String, format: ArchiveFormat) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(defaultName) }
    var format by remember { mutableStateOf(ArchiveFormat.ZIP) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Compress to Archive", style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Archive name") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Format",
                    style = MaterialTheme.typography.labelLarge,
                    color = NexVaultTheme.extras.textSecondary
                )
                ArchiveFormat.entries.forEach { fmt ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { format = fmt }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = format == fmt, onClick = { format = fmt })
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(fmt.label, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name.trim(), format) },
                enabled = name.trim().isNotEmpty(),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("Compress")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun PropertiesDialog(
    item: FileItem,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Properties", style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PropertyRow("Name", item.name)
                PropertyRow("Type", if (item.isDirectory) "Folder" else "${item.category.name} (${item.mimeType})")
                PropertyRow(
                    "Size",
                    if (item.isDirectory) "${item.childCount} items" else "${FileUtils.formatBytes(item.sizeBytes)} (${item.sizeBytes} bytes)"
                )
                PropertyRow("Modified", FileUtils.formatDateTime(item.lastModifiedMillis))
                PropertyRow("Access", buildString {
                    append(if (item.canRead) "Read" else "No Read")
                    append(" · ")
                    append(if (item.canWrite) "Write" else "Read-Only")
                })
                PropertyRow("Location", item.path)
            }
        },
        confirmButton = {
            Button(onClick = onDismiss, shape = RoundedCornerShape(10.dp)) { Text("Done") }
        }
    )
}

@Composable
private fun PropertyRow(label: String, value: String) {
    val extras = NexVaultTheme.extras
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = extras.textSecondary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = extras.textPrimary
        )
    }
}

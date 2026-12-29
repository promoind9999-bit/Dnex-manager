package com.nexvault.files.ui.screens.vault

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nexvault.files.data.local.FileUtils
import com.nexvault.files.domain.model.FileItem
import com.nexvault.files.domain.model.VaultEntry
import com.nexvault.files.ui.components.EmptyStateView
import com.nexvault.files.ui.components.ExecutiveCard
import com.nexvault.files.ui.components.FileTypeIcon
import com.nexvault.files.ui.components.HairlineDivider
import com.nexvault.files.ui.components.StatusPill
import com.nexvault.files.ui.theme.NexVaultTheme

@Composable
fun VaultScreen(
    viewModel: VaultViewModel,
    onOpenDecryptedFile: (FileItem) -> Unit,
    onGoToFiles: () -> Unit,
    onMessage: (String) -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val extras = NexVaultTheme.extras

    if (!state.isUnlocked) {
        VaultAuthView(
            isInitialized = state.isInitialized,
            error = state.error,
            isBusy = state.isBusy,
            onSetupPin = { pin, confirm -> viewModel.setupPin(pin, confirm) },
            onUnlock = { pin -> viewModel.unlock(pin) }
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Unlocked header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(extras.surfaceElevated)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF0F172A)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.LockOpen, contentDescription = null, tint = Color(0xFF60A5FA), modifier = Modifier.size(20.dp))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Encrypted Vault",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = extras.textPrimary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    StatusPill("AES-256", extras.success, extras.successTint)
                }
                val totalBytes = state.entries.sumOf { it.encryptedSizeBytes }
                Text(
                    text = "${state.entries.size} protected file(s) · ${FileUtils.formatBytes(totalBytes)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = extras.textSecondary
                )
            }
            IconButton(onClick = { viewModel.lock() }) {
                Icon(Icons.Rounded.Lock, contentDescription = "Lock Vault", tint = extras.textPrimary)
            }
        }
        HairlineDivider()

        if (state.entries.isEmpty()) {
            EmptyStateView(
                icon = Icons.Rounded.Shield,
                title = "Your Vault is Empty",
                subtitle = "Long-press any file inside Files and tap Vault to encrypt it with AES-256-GCM authenticated encryption.",
                actionLabel = "Browse Files",
                onAction = onGoToFiles,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(state.entries, key = { it.id }) { entry ->
                    VaultEntryRow(
                        entry = entry,
                        onOpen = {
                            viewModel.previewEntry(
                                entry = entry,
                                onReady = { tempFile ->
                                    onOpenDecryptedFile(
                                        FileItem(
                                            path = tempFile.absolutePath,
                                            name = entry.originalName,
                                            isDirectory = false,
                                            sizeBytes = tempFile.length(),
                                            lastModifiedMillis = entry.addedAtMillis,
                                            extension = FileUtils.getExtension(entry.originalName),
                                            mimeType = entry.mimeType,
                                            category = entry.category
                                        )
                                    )
                                },
                                onMessage = onMessage
                            )
                        },
                        onExport = { viewModel.exportEntry(entry, onMessage) },
                        onDelete = { viewModel.deleteEntry(entry, onMessage) }
                    )
                }
            }
        }
    }
}

@Composable
private fun VaultAuthView(
    isInitialized: Boolean,
    error: String?,
    isBusy: Boolean,
    onSetupPin: (String, String) -> Unit,
    onUnlock: (String) -> Unit
) {
    val extras = NexVaultTheme.extras
    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(Color(0xFF0F172A)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Shield,
                contentDescription = null,
                tint = Color(0xFF60A5FA),
                modifier = Modifier.size(34.dp)
            )
        }
        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = if (isInitialized) "Unlock NexVault" else "Create Vault PIN",
            style = MaterialTheme.typography.headlineMedium,
            color = extras.textPrimary
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = if (isInitialized) "Enter your Vault passphrase to decrypt and inspect protected files."
            else "Files stored here are encrypted locally with PBKDF2 + AES-256-GCM. Keep your PIN safe.",
            style = MaterialTheme.typography.bodyMedium,
            color = extras.textSecondary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(22.dp))

        OutlinedTextField(
            value = pin,
            onValueChange = { pin = it },
            label = { Text(if (isInitialized) "Vault PIN" else "New PIN (min 4 chars)") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )
        if (!isInitialized) {
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = confirmPin,
                onValueChange = { confirmPin = it },
                label = { Text("Confirm PIN") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (!error.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = error,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }

        Spacer(modifier = Modifier.height(20.dp))
        Button(
            onClick = {
                if (isInitialized) onUnlock(pin) else onSetupPin(pin, confirmPin)
            },
            enabled = !isBusy && pin.length >= 4 && (isInitialized || confirmPin.isNotEmpty()),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text(if (isBusy) "Verifying…" else if (isInitialized) "Unlock Vault" else "Initialize Encrypted Vault")
        }
    }
}

@Composable
private fun VaultEntryRow(
    entry: VaultEntry,
    onOpen: () -> Unit,
    onExport: () -> Unit,
    onDelete: () -> Unit
) {
    val extras = NexVaultTheme.extras
    ExecutiveCard(onClick = onOpen) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FileTypeIcon(category = entry.category, size = 42.dp)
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
                    text = "${FileUtils.formatBytes(entry.originalSizeBytes)} · Added ${FileUtils.formatDate(entry.addedAtMillis)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = extras.textSecondary,
                    maxLines = 1
                )
            }
            IconButton(onClick = onExport) {
                Icon(Icons.Rounded.Download, contentDescription = "Decrypt & Export", tint = MaterialTheme.colorScheme.primary)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = extras.danger)
            }
        }
    }
}

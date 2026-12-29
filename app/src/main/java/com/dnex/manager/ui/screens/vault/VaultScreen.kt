package com.dnex.manager.ui.screens.vault

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.Backspace
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.dnex.manager.data.local.FileUtils
import com.dnex.manager.domain.model.FileItem
import com.dnex.manager.domain.model.VaultEntry
import com.dnex.manager.ui.components.EmptyStateView
import com.dnex.manager.ui.components.ExecutiveCard
import com.dnex.manager.ui.components.FileTypeIcon
import com.dnex.manager.ui.components.HairlineDivider
import com.dnex.manager.ui.components.StatusPill
import com.dnex.manager.ui.components.tvFocusable
import com.dnex.manager.ui.i18n.strings
import com.dnex.manager.ui.theme.DnexTheme

@Composable
fun VaultScreen(
    viewModel: VaultViewModel,
    isTv: Boolean,
    onOpenDecryptedFile: (FileItem) -> Unit,
    onGoToFiles: () -> Unit,
    onMessage: (String) -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val extras = DnexTheme.extras
    val s = strings
    val context = LocalContext.current

    val canUseBiometric = remember(context) {
        val mgr = BiometricManager.from(context)
        mgr.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK) ==
            BiometricManager.BIOMETRIC_SUCCESS
    }

    val launchBiometric: () -> Unit = {
        val activity = context as? FragmentActivity
        if (activity != null) {
            val executor = ContextCompat.getMainExecutor(context)
            val prompt = BiometricPrompt(
                activity,
                executor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                        viewModel.unlockWithBiometric(onMessage)
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                        if (errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
                            errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON
                        ) {
                            onMessage(errString.toString())
                        }
                    }
                }
            )
            val info = BiometricPrompt.PromptInfo.Builder()
                .setTitle("Unlock DNEX Vault")
                .setSubtitle("Authenticate to access AES-256-GCM encrypted files")
                .setNegativeButtonText("Use PIN")
                .build()
            prompt.authenticate(info)
        }
    }

    if (!state.isUnlocked) {
        VaultAuthView(
            isInitialized = state.isInitialized,
            isTv = isTv,
            canUseBiometric = canUseBiometric && state.isInitialized && !isTv,
            error = state.error,
            isBusy = state.isBusy,
            onSetupPin = { pin, confirm -> viewModel.setupPin(pin, confirm) },
            onUnlock = { pin -> viewModel.unlock(pin) },
            onBiometricClick = launchBiometric
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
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
                    .background(Color(0xFF0B0D12)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.LockOpen, contentDescription = null, tint = extras.goldAccent, modifier = Modifier.size(20.dp))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = s.vaultTitle,
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = extras.textPrimary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    StatusPill("AES-256", extras.success, extras.successTint)
                }
                val totalBytes = state.entries.sumOf { it.encryptedSizeBytes }
                Text(
                    text = "${state.entries.size} file(s) · ${FileUtils.formatBytes(totalBytes)} · Auto-locks on exit",
                    style = MaterialTheme.typography.bodySmall,
                    color = extras.textSecondary
                )
            }
            IconButton(onClick = { viewModel.lock() }, modifier = Modifier.tvFocusable(shape = CircleShape)) {
                Icon(Icons.Rounded.Lock, contentDescription = s.lockVault, tint = extras.textPrimary)
            }
        }
        HairlineDivider()

        if (state.entries.isEmpty()) {
            EmptyStateView(
                icon = Icons.Rounded.Shield,
                title = "Your Vault is Empty",
                subtitle = "Select any file inside Files and tap Vault to encrypt it locally with AES-256-GCM.",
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
    isTv: Boolean,
    canUseBiometric: Boolean,
    error: String?,
    isBusy: Boolean,
    onSetupPin: (String, String) -> Unit,
    onUnlock: (String) -> Unit,
    onBiometricClick: () -> Unit
) {
    val extras = DnexTheme.extras
    val s = strings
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
                .size(68.dp)
                .clip(CircleShape)
                .background(Color(0xFF0B0D12)),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.Shield, contentDescription = null, tint = extras.goldAccent, modifier = Modifier.size(32.dp))
        }
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = if (isInitialized) s.unlockVault else s.createVaultPin,
            style = MaterialTheme.typography.headlineMedium,
            color = extras.textPrimary
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = if (isInitialized) "AES-256-GCM authenticated protection · Auto-locks in background"
            else "Set a PIN (min 4 digits) to initialize your encrypted vault.",
            style = MaterialTheme.typography.bodySmall,
            color = extras.textSecondary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(18.dp))

        if (isTv && isInitialized) {
            // D-Pad Friendly Numeric PIN Pad for Android TV
            Text(
                text = "●".repeat(pin.length).padEnd(4, '○'),
                style = MaterialTheme.typography.headlineMedium,
                color = extras.goldAccent
            )
            Spacer(modifier = Modifier.height(14.dp))
            val keys = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9"),
                listOf("C", "0", "⌫")
            )
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                keys.forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        row.forEach { key ->
                            Surface(
                                onClick = {
                                    when (key) {
                                        "C" -> pin = ""
                                        "⌫" -> if (pin.isNotEmpty()) pin = pin.dropLast(1)
                                        else -> if (pin.length < 8) pin += key
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = extras.surfaceElevated,
                                modifier = Modifier
                                    .size(width = 76.dp, height = 52.dp)
                                    .tvFocusable(shape = RoundedCornerShape(14.dp))
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    if (key == "⌫") {
                                        Icon(Icons.AutoMirrored.Rounded.Backspace, contentDescription = "Backspace", tint = extras.textPrimary)
                                    } else {
                                        Text(key, style = MaterialTheme.typography.titleLarge, color = extras.textPrimary)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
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
                Spacer(modifier = Modifier.height(10.dp))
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
        }

        if (!error.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(text = error, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }

        Spacer(modifier = Modifier.height(18.dp))
        Button(
            onClick = { if (isInitialized) onUnlock(pin) else onSetupPin(pin, confirmPin) },
            enabled = !isBusy && pin.length >= 4 && (isInitialized || confirmPin.isNotEmpty()),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .tvFocusable(shape = RoundedCornerShape(14.dp)),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text(if (isBusy) "Verifying…" else if (isInitialized) s.unlockVault else "Initialize Vault")
        }

        if (canUseBiometric) {
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = onBiometricClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.Fingerprint, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(s.useBiometric)
            }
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
    val extras = DnexTheme.extras
    ExecutiveCard(onClick = onOpen, modifier = Modifier.tvFocusable(shape = MaterialTheme.shapes.large)) {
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

package com.nexvault.files.ui.screens.viewer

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nexvault.files.data.local.FileUtils
import com.nexvault.files.domain.model.FileCategory
import com.nexvault.files.ui.components.ExecutiveCard
import com.nexvault.files.ui.components.FileTypeIcon
import com.nexvault.files.ui.components.HairlineDivider
import com.nexvault.files.ui.components.SectionHeader
import com.nexvault.files.ui.theme.NexVaultTheme

@Composable
fun ApkInspectorScreen(
    filePath: String,
    viewModel: ViewerViewModel,
    onBack: () -> Unit,
    onInstallApk: (String) -> Unit
) {
    val state by viewModel.apkState.collectAsState()
    val extras = NexVaultTheme.extras

    LaunchedEffect(filePath) {
        viewModel.inspectApk(filePath)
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
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = extras.textPrimary)
            }
            Text(
                text = "APK Inspector",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = extras.textPrimary
            )
        }
        HairlineDivider()

        when (val current = state) {
            ApkLoadState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            is ApkLoadState.Error -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(current.message, color = MaterialTheme.colorScheme.error)
            }
            is ApkLoadState.Success -> {
                val info = current.info
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    item {
                        ExecutiveCard {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FileTypeIcon(category = FileCategory.APK, size = 56.dp)
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = info.appName,
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = extras.textPrimary
                                    )
                                    Text(
                                        text = info.packageName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = extras.textSecondary
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "v${info.versionName} (${info.versionCode}) · ${FileUtils.formatBytes(info.fileSizeBytes)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }

                    item {
                        Button(
                            onClick = { onInstallApk(info.filePath) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.InstallMobile, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Install Package")
                        }
                    }

                    item {
                        ExecutiveCard {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                InfoLine("Minimum SDK", "API ${info.minSdk}")
                                HairlineDivider()
                                InfoLine("Target SDK", "API ${info.targetSdk}")
                                HairlineDivider()
                                InfoLine("Declared Activities", "${info.activitiesCount}")
                                HairlineDivider()
                                Column {
                                    Text("SHA-256 Digest", style = MaterialTheme.typography.labelMedium, color = extras.textSecondary)
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = info.sha256,
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                        color = extras.textPrimary
                                    )
                                }
                            }
                        }
                    }

                    item {
                        SectionHeader(title = "Permissions (${info.permissions.size})")
                    }

                    if (info.permissions.isEmpty()) {
                        item {
                            ExecutiveCard {
                                Text(
                                    text = "No permissions requested by this package.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = extras.textSecondary,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                    } else {
                        items(info.permissions) { perm ->
                            ExecutiveCard {
                                Text(
                                    text = perm.removePrefix("android.permission."),
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                    color = extras.textPrimary,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    val extras = NexVaultTheme.extras
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = extras.textSecondary)
        Text(value, style = MaterialTheme.typography.titleSmall, color = extras.textPrimary)
    }
}

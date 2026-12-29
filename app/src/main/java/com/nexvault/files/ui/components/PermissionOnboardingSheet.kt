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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nexvault.files.ui.theme.NexVaultTheme

@Composable
fun PermissionOnboardingSheet(
    onGrantAllFiles: () -> Unit,
    onUseSafFallback: () -> Unit,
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
                .padding(horizontal = 24.dp, vertical = 8.dp)
                .padding(bottom = 24.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(extras.accentTint),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.VerifiedUser,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(30.dp)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Enable Full Storage Access",
                style = MaterialTheme.typography.headlineMedium,
                color = extras.textPrimary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "NexVault operates entirely on-device. Granting All Files Access unlocks instant browsing, archives, storage analytics, and encrypted vault transfers across Android 11–15.",
                style = MaterialTheme.typography.bodyMedium,
                color = extras.textSecondary
            )

            Spacer(modifier = Modifier.height(18.dp))

            FeatureBenefitRow(
                icon = Icons.Rounded.Speed,
                title = "Instant Directory Engine",
                subtitle = "Fast indexing, thumbnails, and deep search across folders"
            )
            Spacer(modifier = Modifier.height(12.dp))
            FeatureBenefitRow(
                icon = Icons.Rounded.Security,
                title = "100% Local & Private",
                subtitle = "Zero cloud telemetry or background uploads. Your files stay yours."
            )
            Spacer(modifier = Modifier.height(12.dp))
            FeatureBenefitRow(
                icon = Icons.Rounded.FolderOpen,
                title = "Flexible SAF Fallback",
                subtitle = "Prefer scoped access? Choose a specific folder via System Picker."
            )

            Spacer(modifier = Modifier.height(22.dp))

            Button(
                onClick = onGrantAllFiles,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary
                )
            ) {
                Text(
                    text = "Allow All Files Access",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedButton(
                onClick = onUseSafFallback,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(
                    text = "Choose Folder via SAF Picker",
                    style = MaterialTheme.typography.labelLarge
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.Center
            ) {
                TextButton(onClick = onDismiss) {
                    Text(text = "Continue later", color = extras.textSecondary)
                }
            }
        }
    }
}

@Composable
private fun FeatureBenefitRow(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    val extras = NexVaultTheme.extras
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconBadge(
            icon = icon,
            tint = MaterialTheme.colorScheme.primary,
            background = extras.accentTint
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = extras.textPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = extras.textSecondary
            )
        }
    }
}

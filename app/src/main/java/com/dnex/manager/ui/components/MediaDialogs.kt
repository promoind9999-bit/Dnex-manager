package com.dnex.manager.ui.components

import android.app.Activity
import android.view.WindowManager
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import com.dnex.manager.data.media.WallpaperTarget
import com.dnex.manager.ui.theme.DnexTheme
import java.io.File

/**
 * Enforces FLAG_SECURE while viewing encrypted Vault media so screenshots & recents
 * cannot leak private files, and auto-deletes the decrypted temp file immediately on close.
 */
@Composable
fun SecureMediaEffect(
    isVaultMedia: Boolean,
    tempFilePathToDelete: String? = null
) {
    val view = LocalView.current
    DisposableEffect(isVaultMedia, tempFilePathToDelete) {
        val window = (view.context as? Activity)?.window
        if (isVaultMedia && window != null) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        onDispose {
            if (isVaultMedia && window != null) {
                window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
            if (isVaultMedia && !tempFilePathToDelete.isNullOrBlank()) {
                runCatching {
                    val f = File(tempFilePathToDelete)
                    if (f.exists()) f.delete()
                }
            }
        }
    }
}

@Composable
fun WallpaperTargetDialog(
    isTv: Boolean,
    onSelect: (WallpaperTarget) -> Unit,
    onDismiss: () -> Unit
) {
    val extras = DnexTheme.extras
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Set as Wallpaper",
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (isTv) {
                    WallpaperOptionRow(
                        icon = Icons.Rounded.Wallpaper,
                        label = "Home / TV Wallpaper",
                        onClick = { onSelect(WallpaperTarget.HOME) }
                    )
                } else {
                    WallpaperOptionRow(
                        icon = Icons.Rounded.Wallpaper,
                        label = WallpaperTarget.HOME.label,
                        onClick = { onSelect(WallpaperTarget.HOME) }
                    )
                    WallpaperOptionRow(
                        icon = Icons.Rounded.Lock,
                        label = WallpaperTarget.LOCK.label,
                        onClick = { onSelect(WallpaperTarget.LOCK) }
                    )
                    WallpaperOptionRow(
                        icon = Icons.Rounded.PhoneAndroid,
                        label = WallpaperTarget.BOTH.label,
                        onClick = { onSelect(WallpaperTarget.BOTH) }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = extras.textSecondary)
            }
        }
    )
}

@Composable
private fun WallpaperOptionRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    val extras = DnexTheme.extras
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .tvFocusable(shape = RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            color = extras.textPrimary
        )
    }
}

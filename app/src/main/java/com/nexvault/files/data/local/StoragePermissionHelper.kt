package com.nexvault.files.data.local

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.nexvault.files.domain.model.StorageAccessState

object StoragePermissionHelper {

    fun checkAccessState(context: Context, safTreeUri: String?): StorageAccessState {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            when {
                Environment.isExternalStorageManager() -> StorageAccessState.ALL_FILES_GRANTED
                !safTreeUri.isNullOrBlank() && hasPersistedUriPermission(context, safTreeUri) ->
                    StorageAccessState.SAF_ONLY
                else -> StorageAccessState.NEEDS_PERMISSION
            }
        } else {
            val readGranted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
            val writeGranted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.WRITE_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
            if (readGranted && writeGranted) {
                StorageAccessState.LEGACY_GRANTED
            } else if (!safTreeUri.isNullOrBlank() && hasPersistedUriPermission(context, safTreeUri)) {
                StorageAccessState.SAF_ONLY
            } else {
                StorageAccessState.NEEDS_PERMISSION
            }
        }
    }

    fun hasFullFileAccess(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE
                ) == PackageManager.PERMISSION_GRANTED
        }
    }

    fun createAllFilesAccessIntent(context: Context): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                Intent(
                    Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                    Uri.parse("package:${context.packageName}")
                )
            } catch (_: Exception) {
                Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
            }
        } else {
            Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:${context.packageName}")
            )
        }
    }

    fun hasPersistedUriPermission(context: Context, uriString: String): Boolean {
        return try {
            val target = Uri.parse(uriString)
            context.contentResolver.persistedUriPermissions.any { it.uri == target && it.isReadPermission }
        } catch (_: Exception) {
            false
        }
    }
}

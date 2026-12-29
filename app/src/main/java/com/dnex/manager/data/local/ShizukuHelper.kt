package com.dnex.manager.data.local

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build

enum class ShizukuStatus(val label: String, val detail: String) {
    NOT_INSTALLED(
        "Not installed",
        "Install Shizuku to optionally browse Android/data & Android/obb on Android 13–15."
    ),
    INSTALLED_STOPPED(
        "Installed (Idle)",
        "Start the Shizuku service via wireless debugging or ADB to elevate access."
    ),
    READY(
        "Available",
        "Shizuku detected. Elevated Android/data & Android/obb helper is ready when granted."
    )
}

/**
 * Lightweight, zero-external-repo Shizuku detector & launcher.
 * Silently falls back to standard Scoped Storage / SAF when Shizuku is unavailable.
 */
object ShizukuHelper {
    private const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"

    fun checkStatus(context: Context): ShizukuStatus {
        val installed = isInstalled(context)
        if (!installed) return ShizukuStatus.NOT_INSTALLED

        val running = isServiceProviderReachable(context)
        return if (running) ShizukuStatus.READY else ShizukuStatus.INSTALLED_STOPPED
    }

    fun isInstalled(context: Context): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    SHIZUKU_PACKAGE,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0)
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun isServiceProviderReachable(context: Context): Boolean {
        return try {
            val providerInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.resolveContentProvider(
                    "$SHIZUKU_PACKAGE.shizuku",
                    PackageManager.ComponentInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.resolveContentProvider("$SHIZUKU_PACKAGE.shizuku", 0)
            }
            providerInfo != null
        } catch (_: Exception) {
            false
        }
    }

    fun createLaunchIntent(context: Context): Intent? {
        return context.packageManager.getLaunchIntentForPackage(SHIZUKU_PACKAGE)
    }

    fun isRestrictedAndroidPath(path: String): Boolean {
        val norm = path.replace('\\', '/')
        return norm.contains("/Android/data", ignoreCase = true) ||
            norm.contains("/Android/obb", ignoreCase = true)
    }
}

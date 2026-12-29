package com.nexvault.files.data.repository

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.nexvault.files.domain.model.ApkInfo
import com.nexvault.files.domain.repository.ViewerRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest

class LocalViewerRepository(private val context: Context) : ViewerRepository {

    override suspend fun readTextFile(path: String, maxBytes: Long): Result<Pair<String, Boolean>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val file = File(path)
                if (!file.exists()) throw IllegalArgumentException("File does not exist.")
                val truncated = file.length() > maxBytes
                val toRead = minOf(file.length(), maxBytes).toInt()
                val buffer = ByteArray(toRead)
                FileInputStream(file).use { fis ->
                    var offset = 0
                    while (offset < toRead) {
                        val read = fis.read(buffer, offset, toRead - offset)
                        if (read == -1) break
                        offset += read
                    }
                    String(buffer, 0, offset, Charsets.UTF_8) to truncated
                }
            }
        }

    override suspend fun inspectApk(path: String): Result<ApkInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(path)
            if (!file.exists()) throw IllegalArgumentException("APK file does not exist.")
            val pm = context.packageManager
            val flags = PackageManager.GET_PERMISSIONS or PackageManager.GET_ACTIVITIES
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageArchiveInfo(file.absolutePath, PackageManager.PackageInfoFlags.of(flags.toLong()))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageArchiveInfo(file.absolutePath, flags)
            } ?: throw IllegalStateException("Unable to parse APK manifest.")

            val appInfo = info.applicationInfo
            val appName = if (appInfo != null) {
                appInfo.sourceDir = file.absolutePath
                appInfo.publicSourceDir = file.absolutePath
                pm.getApplicationLabel(appInfo).toString()
            } else {
                file.nameWithoutExtension
            }

            val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                info.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                info.versionCode.toLong()
            }

            val minSdk = appInfo?.minSdkVersion ?: 0
            val targetSdk = appInfo?.targetSdkVersion ?: 0
            val permissions = info.requestedPermissions?.toList()?.sorted() ?: emptyList()
            val activitiesCount = info.activities?.size ?: 0
            val sha256 = computeSha256(file.absolutePath)

            ApkInfo(
                filePath = file.absolutePath,
                appName = appName,
                packageName = info.packageName ?: "unknown",
                versionName = info.versionName ?: "—",
                versionCode = versionCode,
                minSdk = minSdk,
                targetSdk = targetSdk,
                fileSizeBytes = file.length(),
                sha256 = sha256,
                permissions = permissions,
                activitiesCount = activitiesCount
            )
        }
    }

    override suspend fun computeSha256(path: String): String = withContext(Dispatchers.IO) {
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            val buffer = ByteArray(16 * 1024)
            FileInputStream(File(path)).use { fis ->
                var read: Int
                while (fis.read(buffer).also { read = it } != -1) {
                    digest.update(buffer, 0, read)
                }
            }
            digest.digest().joinToString("") { "%02x".format(it) }
        } catch (_: Exception) {
            "Unavailable"
        }
    }
}

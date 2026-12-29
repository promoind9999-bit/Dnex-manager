package com.nexvault.files.domain.model

data class VaultEntry(
    val id: String,
    val originalName: String,
    val originalPath: String,
    val originalSizeBytes: Long,
    val encryptedSizeBytes: Long,
    val mimeType: String,
    val category: FileCategory,
    val addedAtMillis: Long
)

data class TrashEntry(
    val id: String,
    val originalName: String,
    val originalPath: String,
    val trashedPath: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val trashedAtMillis: Long,
    val category: FileCategory
)

data class ApkInfo(
    val filePath: String,
    val appName: String,
    val packageName: String,
    val versionName: String,
    val versionCode: Long,
    val minSdk: Int,
    val targetSdk: Int,
    val fileSizeBytes: Long,
    val sha256: String,
    val permissions: List<String>,
    val activitiesCount: Int
)

enum class StorageAccessState {
    ALL_FILES_GRANTED,
    LEGACY_GRANTED,
    SAF_ONLY,
    NEEDS_PERMISSION
}

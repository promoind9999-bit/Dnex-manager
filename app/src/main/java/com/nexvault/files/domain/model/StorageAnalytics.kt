package com.nexvault.files.domain.model

enum class StorageCategory(val label: String, val colorHex: Long) {
    IMAGES("Images", 0xFF2563EB),
    VIDEOS("Videos", 0xFF7C3AED),
    AUDIO("Audio", 0xFF0891B2),
    DOCUMENTS("Docs", 0xFF059669),
    APKS("APKs", 0xFFD97706),
    ARCHIVES("Archives", 0xFFDC2626),
    SYSTEM_OTHER("System & Other", 0xFF64748B)
}

data class CategoryUsage(
    val category: StorageCategory,
    val bytes: Long,
    val fileCount: Int,
    val fraction: Float
)

data class StorageSummary(
    val totalBytes: Long,
    val usedBytes: Long,
    val freeBytes: Long,
    val categories: List<CategoryUsage>,
    val rootPath: String,
    val isScanning: Boolean = false,
    val scannedAtMillis: Long = 0L
) {
    val usedFraction: Float
        get() = if (totalBytes > 0L) (usedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
}

data class CleanupItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val bytes: Long,
    val paths: List<String>,
    val category: CleanupCategory
)

enum class CleanupCategory {
    EMPTY_FOLDERS,
    LARGE_FILES,
    APK_INSTALLERS,
    TEMP_LOGS,
    DUPLICATE_CANDIDATES
}

data class SmartCleanupReport(
    val totalReclaimableBytes: Long,
    val items: List<CleanupItem>,
    val largeFiles: List<FileItem>,
    val duplicateGroups: List<List<FileItem>>
)

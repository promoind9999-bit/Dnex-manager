package com.nexvault.files.domain.model

import java.util.UUID

enum class OperationType(val label: String) {
    COPY("Copy"),
    MOVE("Move"),
    DELETE("Delete"),
    TRASH("Move to Trash"),
    RESTORE("Restore"),
    COMPRESS_ZIP("Compress ZIP"),
    COMPRESS_TAR_GZ("Compress TAR.GZ"),
    EXTRACT("Extract Archive"),
    VAULT_ENCRYPT("Encrypt to Vault"),
    VAULT_DECRYPT("Decrypt from Vault")
}

enum class OperationStatus {
    QUEUED,
    RUNNING,
    COMPLETED,
    FAILED,
    CANCELLED
}

enum class ArchiveFormat(val extension: String, val label: String) {
    ZIP("zip", "ZIP (.zip)"),
    TAR("tar", "TAR (.tar)"),
    TAR_GZ("tar.gz", "TAR.GZ (.tar.gz)")
}

data class FileOperationTask(
    val id: String = UUID.randomUUID().toString(),
    val type: OperationType,
    val title: String,
    val currentItemName: String = "",
    val processedItems: Int = 0,
    val totalItems: Int = 0,
    val processedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val speedBytesPerSec: Long = 0L,
    val etaSeconds: Long? = null,
    val status: OperationStatus = OperationStatus.QUEUED,
    val errorMessage: String? = null,
    val createdAtMillis: Long = System.currentTimeMillis()
) {
    val progress: Float
        get() = when {
            totalBytes > 0L -> (processedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
            totalItems > 0 -> (processedItems.toFloat() / totalItems.toFloat()).coerceIn(0f, 1f)
            status == OperationStatus.COMPLETED -> 1f
            else -> 0f
        }

    val isActive: Boolean
        get() = status == OperationStatus.QUEUED || status == OperationStatus.RUNNING
}

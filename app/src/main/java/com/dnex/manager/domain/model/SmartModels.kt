package com.dnex.manager.domain.model

enum class SmartGroup(val label: String, val colorHex: Long) {
    INVOICES("Invoices & Receipts", 0xFFD4AF37),
    SCREENSHOTS("Screenshots", 0xFF7C3AED),
    MESSAGING_MEDIA("Messaging Media", 0xFF059669),
    DOWNLOADS_CLUTTER("Downloads", 0xFFD97706),
    CODE_PROJECTS("Code & Projects", 0xFF0F172A),
    APK_INSTALLERS("APKs", 0xFF16A34A),
    DOCUMENTS("Documents", 0xFF2563EB),
    MEDIA("Media", 0xFF0891B2),
    ARCHIVES("Archives", 0xFFEA580C),
    LARGE_FILES("Large Files", 0xFFDC2626)
}

data class DuplicateGroup(
    val sha256: String,
    val sizeBytes: Long,
    val items: List<FileItem>
) {
    val reclaimableBytes: Long
        get() = sizeBytes * (items.size - 1).coerceAtLeast(0)
}

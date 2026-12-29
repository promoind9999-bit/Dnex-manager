package com.dnex.manager.data.intelligence

import com.dnex.manager.data.local.FileUtils
import com.dnex.manager.domain.model.FileCategory
import com.dnex.manager.domain.model.FileItem
import com.dnex.manager.domain.model.SmartGroup
import java.io.File
import java.util.Locale

/**
 * 100% offline, deterministic smart classification engine using filename,
 * folder path, and MIME/category heuristics.
 */
object SmartClassifier {

    private val invoiceKeywords = listOf(
        "invoice", "receipt", "bill", "bank", "slip", "statement", "tax",
        "payment", "payslip", "salary", "order", "quotation", "quote", "vat",
        "voucher", "remittance", "ledger", "finance", "expense", "cheque"
    )

    private val screenshotKeywords = listOf(
        "screenshot", "screen_shot", "screen-shot", "scr_", "screengrab", "capture_"
    )

    private val messagingKeywords = listOf(
        "whatsapp", "telegram", "viber", "signal", "messenger", "wechat", "img-", "vid-", "ptt-"
    )

    fun classifyGroup(item: FileItem): SmartGroup? {
        if (item.isDirectory) return null
        val lowerName = item.name.lowercase(Locale.ROOT)
        val lowerPath = item.path.lowercase(Locale.ROOT)

        return when {
            isInvoiceOrReceipt(lowerName, lowerPath, item.category) -> SmartGroup.INVOICES
            isScreenshot(lowerName, lowerPath) -> SmartGroup.SCREENSHOTS
            isMessagingMedia(lowerName, lowerPath) -> SmartGroup.MESSAGING_MEDIA
            item.category == FileCategory.APK -> SmartGroup.APK_INSTALLERS
            item.category == FileCategory.CODE -> SmartGroup.CODE_PROJECTS
            item.category == FileCategory.ARCHIVE -> SmartGroup.ARCHIVES
            item.sizeBytes >= 100L * 1024L * 1024L -> SmartGroup.LARGE_FILES
            lowerPath.contains("/download/") || lowerPath.contains("/downloads/") -> SmartGroup.DOWNLOADS_CLUTTER
            item.category in setOf(FileCategory.PDF, FileCategory.WORD, FileCategory.SPREADSHEET, FileCategory.PRESENTATION, FileCategory.TEXT) -> SmartGroup.DOCUMENTS
            item.category in setOf(FileCategory.IMAGE, FileCategory.VIDEO, FileCategory.AUDIO) -> SmartGroup.MEDIA
            else -> null
        }
    }

    fun matchesGroup(item: FileItem, group: SmartGroup): Boolean {
        if (item.isDirectory) return false
        val lowerName = item.name.lowercase(Locale.ROOT)
        val lowerPath = item.path.lowercase(Locale.ROOT)
        return when (group) {
            SmartGroup.INVOICES -> isInvoiceOrReceipt(lowerName, lowerPath, item.category)
            SmartGroup.SCREENSHOTS -> isScreenshot(lowerName, lowerPath)
            SmartGroup.MESSAGING_MEDIA -> isMessagingMedia(lowerName, lowerPath)
            SmartGroup.DOWNLOADS_CLUTTER -> lowerPath.contains("/download") && !item.isDirectory
            SmartGroup.CODE_PROJECTS -> item.category == FileCategory.CODE
            SmartGroup.APK_INSTALLERS -> item.category == FileCategory.APK
            SmartGroup.DOCUMENTS -> item.category in setOf(
                FileCategory.PDF, FileCategory.WORD, FileCategory.SPREADSHEET,
                FileCategory.PRESENTATION, FileCategory.TEXT
            )
            SmartGroup.MEDIA -> item.category in setOf(FileCategory.IMAGE, FileCategory.VIDEO, FileCategory.AUDIO)
            SmartGroup.ARCHIVES -> item.category == FileCategory.ARCHIVE
            SmartGroup.LARGE_FILES -> item.sizeBytes >= 50L * 1024L * 1024L
        }
    }

    fun scanByGroup(rootDir: File, group: SmartGroup, limit: Int = 200): List<FileItem> {
        if (!rootDir.exists()) return emptyList()
        val results = mutableListOf<FileItem>()
        val stack = ArrayDeque<Pair<File, Int>>()
        stack.add(rootDir to 0)
        var visited = 0

        while (stack.isNotEmpty() && visited < 15000 && results.size < limit) {
            val (dir, depth) = stack.removeFirst()
            val children = dir.listFiles() ?: continue
            for (child in children) {
                if (child.name.startsWith(".")) continue
                val abs = child.absolutePath
                if (abs.contains("/Android/data", ignoreCase = true) ||
                    abs.contains("/Android/obb", ignoreCase = true)
                ) continue
                visited++
                if (child.isDirectory) {
                    if (depth < 6) stack.add(child to depth + 1)
                } else {
                    val item = with(FileUtils) { child.toFileItem() }
                    if (matchesGroup(item, group)) {
                        results.add(item)
                    }
                }
            }
        }
        return if (group == SmartGroup.LARGE_FILES) {
            results.sortedByDescending { it.sizeBytes }
        } else {
            results.sortedByDescending { it.lastModifiedMillis }
        }
    }

    private fun isInvoiceOrReceipt(name: String, path: String, category: FileCategory): Boolean {
        val docLike = category in setOf(
            FileCategory.PDF, FileCategory.IMAGE, FileCategory.WORD,
            FileCategory.SPREADSHEET, FileCategory.TEXT
        )
        if (!docLike) return false
        return invoiceKeywords.any { name.contains(it) } ||
            path.contains("/invoices") || path.contains("/receipts")
    }

    private fun isScreenshot(name: String, path: String): Boolean {
        return screenshotKeywords.any { name.contains(it) } || path.contains("/screenshots")
    }

    private fun isMessagingMedia(name: String, path: String): Boolean {
        return messagingKeywords.any { path.contains(it) || name.startsWith(it) }
    }
}

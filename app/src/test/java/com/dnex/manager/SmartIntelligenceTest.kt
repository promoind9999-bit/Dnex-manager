package com.dnex.manager

import com.dnex.manager.data.intelligence.BatchRenameEngine
import com.dnex.manager.data.intelligence.BatchRenameRule
import com.dnex.manager.data.intelligence.NaturalLanguageSearchParser
import com.dnex.manager.data.intelligence.SmartClassifier
import com.dnex.manager.domain.model.FileCategory
import com.dnex.manager.domain.model.FileItem
import com.dnex.manager.domain.model.FileTypeFilter
import com.dnex.manager.domain.model.SmartGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartIntelligenceTest {

    @Test
    fun parseLargeVideosQuery() {
        val parsed = NaturalLanguageSearchParser.parse("large videos > 100mb")
        assertEquals(FileTypeFilter.VIDEOS, parsed.typeFilter)
        assertEquals(100L * 1024L * 1024L, parsed.minSizeBytes)
        assertTrue(parsed.badges.isNotEmpty())
    }

    @Test
    fun parsePdfThisWeekQuery() {
        val parsed = NaturalLanguageSearchParser.parse("pdf this week")
        assertEquals("pdf", parsed.extensionHint)
        assertNotNull(parsed.dateFilter)
    }

    @Test
    fun parseApkDownloadsQuery() {
        val parsed = NaturalLanguageSearchParser.parse("apk downloads")
        assertEquals(FileTypeFilter.APKS, parsed.typeFilter)
        assertEquals("download", parsed.folderHint)
    }

    @Test
    fun smartClassifierGroupsInvoicesAndScreenshots() {
        val invoice = FileItem(
            path = "/storage/emulated/0/Documents/INV_2026_invoice.pdf",
            name = "INV_2026_invoice.pdf",
            isDirectory = false,
            sizeBytes = 250_000L,
            lastModifiedMillis = 1L,
            extension = "pdf",
            mimeType = "application/pdf",
            category = FileCategory.PDF
        )
        assertEquals(SmartGroup.INVOICES, SmartClassifier.classifyGroup(invoice))

        val screenshot = FileItem(
            path = "/storage/emulated/0/Pictures/Screenshots/Screenshot_20261229.png",
            name = "Screenshot_20261229.png",
            isDirectory = false,
            sizeBytes = 400_000L,
            lastModifiedMillis = 1L,
            extension = "png",
            mimeType = "image/png",
            category = FileCategory.IMAGE
        )
        assertEquals(SmartGroup.SCREENSHOTS, SmartClassifier.classifyGroup(screenshot))
    }

    @Test
    fun batchRenameCleansAndNumbersFiles() {
        val files = listOf(
            "/tmp/my__messy___file!.pdf" to "my__messy___file!.pdf",
            "/tmp/second_doc.pdf" to "second_doc.pdf"
        )
        val preview = BatchRenameEngine.preview(
            files = files,
            rule = BatchRenameRule(
                prefix = "INV_",
                cleanFilename = true,
                useSequential = true,
                startNumber = 1,
                numberPadding = 3
            )
        )
        assertEquals("INV_my messy file_001.pdf", preview[0].newName)
        assertEquals("INV_second doc_002.pdf", preview[1].newName)
        assertTrue(preview.all { it.hasChanged })
    }
}

package com.nexvault.files

import com.nexvault.files.data.local.FileUtils
import com.nexvault.files.domain.model.FileCategory
import com.nexvault.files.domain.model.FileItem
import com.nexvault.files.domain.model.SortField
import com.nexvault.files.domain.model.SortOption
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class FileUtilsTest {

    @Test
    fun classifyFileExtensionsAccurately() {
        assertEquals(FileCategory.FOLDER, FileUtils.classify("Documents", true))
        assertEquals(FileCategory.PDF, FileUtils.classify("Q4_Report.pdf", false))
        assertEquals(FileCategory.WORD, FileUtils.classify("contract.docx", false))
        assertEquals(FileCategory.SPREADSHEET, FileUtils.classify("budget.xlsx", false))
        assertEquals(FileCategory.APK, FileUtils.classify("NexVault.apk", false))
        assertEquals(FileCategory.ARCHIVE, FileUtils.classify("backup.tar.gz", false))
        assertEquals(FileCategory.CODE, FileUtils.classify("MainActivity.kt", false))
        assertEquals(FileCategory.IMAGE, FileUtils.classify("banner.webp", false))
        assertEquals(FileCategory.VIDEO, FileUtils.classify("demo.mp4", false))
        assertEquals(FileCategory.AUDIO, FileUtils.classify("podcast.flac", false))
    }

    @Test
    fun formatBytesReadable() {
        assertEquals("0 B", FileUtils.formatBytes(0L))
        assertEquals("512 B", FileUtils.formatBytes(512L))
        assertEquals("1.0 KB", FileUtils.formatBytes(1024L))
        assertEquals("2.5 MB", FileUtils.formatBytes((2.5 * 1024 * 1024).toLong()))
    }

    @Test
    fun sortFoldersFirstByName() {
        val items = listOf(
            FileItem("/a/zebra.txt", "zebra.txt", false, 10, 1, "txt", "text/plain", FileCategory.TEXT),
            FileItem("/a/Alpha", "Alpha", true, 0, 1, "", "resource/folder", FileCategory.FOLDER),
            FileItem("/a/apple.pdf", "apple.pdf", false, 20, 1, "pdf", "application/pdf", FileCategory.PDF),
            FileItem("/a/Beta", "Beta", true, 0, 1, "", "resource/folder", FileCategory.FOLDER)
        )
        val sorted = FileUtils.sortItems(items, SortOption(SortField.NAME, ascending = true, foldersFirst = true))
        assertEquals(listOf("Alpha", "Beta", "apple.pdf", "zebra.txt"), sorted.map { it.name })
    }

    @Test
    fun buildBreadcrumbsProducesHierarchy() {
        val segments = FileUtils.buildBreadcrumbs("/storage/emulated/0/Documents/Work", "/storage/emulated/0")
        assertEquals(listOf("Storage", "Documents", "Work"), segments.map { it.label })
        assertEquals("/storage/emulated/0/Documents", segments[1].path)
    }

    @Test
    fun safeNameRejectsPathSeparators() {
        assertTrue(FileUtils.isSafeName("report_2026.pdf"))
        assertFalse(FileUtils.isSafeName("../secret"))
        assertFalse(FileUtils.isSafeName("a/b.txt"))
        assertFalse(FileUtils.isSafeName(".."))
    }

    @Test(expected = SecurityException::class)
    fun safeChildFileBlocksZipSlip() {
        val dest = File(System.getProperty("java.io.tmpdir"), "nexvault_zipslip_test")
        FileUtils.safeChildFile(dest, "../../etc/passwd")
    }
}

package com.dnex.manager

import com.dnex.manager.data.repository.LocalArchiveRepository
import com.dnex.manager.domain.model.ArchiveFormat
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ArchiveEngineTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val repo = LocalArchiveRepository()

    @Test
    fun zipRoundTripPreservesFilesAndFolders() = runTest {
        val sourceDir = tempFolder.newFolder("src_zip")
        File(sourceDir, "hello.txt").writeText("Hello DNEX Manager ZIP!")
        val nested = File(sourceDir, "nested").apply { mkdirs() }
        File(nested, "data.json").writeText("{\"ok\":true}")

        val archiveFile = File(tempFolder.root, "bundle.zip")
        val compressed = repo.compress(listOf(sourceDir.absolutePath), archiveFile.absolutePath, ArchiveFormat.ZIP)
        assertTrue(compressed.isSuccess)
        assertTrue(archiveFile.exists() && archiveFile.length() > 0L)

        val outDir = tempFolder.newFolder("out_zip")
        val extracted = repo.extract(archiveFile.absolutePath, outDir.absolutePath)
        assertTrue(extracted.isSuccess)
        assertEquals("Hello DNEX Manager ZIP!", File(outDir, "src_zip/hello.txt").readText())
        assertEquals("{\"ok\":true}", File(outDir, "src_zip/nested/data.json").readText())
    }

    @Test
    fun tarGzRoundTripPreservesFilesAndFolders() = runTest {
        val sourceDir = tempFolder.newFolder("src_tar")
        File(sourceDir, "report.log").writeText("DNEX Manager TAR.GZ Verified")
        val sub = File(sourceDir, "docs").apply { mkdirs() }
        File(sub, "notes.md").writeText("# Notes\nAll systems operational.")

        val archiveFile = File(tempFolder.root, "bundle.tar.gz")
        val compressed = repo.compress(listOf(sourceDir.absolutePath), archiveFile.absolutePath, ArchiveFormat.TAR_GZ)
        assertTrue(compressed.isSuccess)
        assertTrue(archiveFile.exists() && archiveFile.length() > 0L)

        val entries = repo.listArchiveEntries(archiveFile.absolutePath).getOrThrow()
        assertTrue(entries.any { it.endsWith("report.log") })

        val outDir = tempFolder.newFolder("out_tar")
        val extracted = repo.extract(archiveFile.absolutePath, outDir.absolutePath)
        assertTrue(extracted.isSuccess)
        assertEquals("DNEX Manager TAR.GZ Verified", File(outDir, "src_tar/report.log").readText())
        assertEquals("# Notes\nAll systems operational.", File(outDir, "src_tar/docs/notes.md").readText())
    }
}

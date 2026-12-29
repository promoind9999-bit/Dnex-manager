package com.nexvault.files.data.repository

import com.nexvault.files.data.local.FileUtils
import com.nexvault.files.data.local.TarArchiveEngine
import com.nexvault.files.domain.model.ArchiveFormat
import com.nexvault.files.domain.repository.ArchiveRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Locale
import java.util.zip.GZIPInputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class LocalArchiveRepository : ArchiveRepository {

    override suspend fun compress(
        sources: List<String>,
        destinationArchivePath: String,
        format: ArchiveFormat,
        onProgress: (itemName: String, processedItems: Int, totalItems: Int, processedBytes: Long, totalBytes: Long) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val sourceFiles = sources.map { File(it) }.filter { it.exists() }
            if (sourceFiles.isEmpty()) throw IllegalArgumentException("No valid files selected to compress.")
            val outputFile = File(destinationArchivePath)
            outputFile.parentFile?.mkdirs()

            when (format) {
                ArchiveFormat.ZIP -> createZip(sourceFiles, outputFile, onProgress)
                ArchiveFormat.TAR -> TarArchiveEngine.createTar(sourceFiles, outputFile, gzip = false, onProgress)
                ArchiveFormat.TAR_GZ -> TarArchiveEngine.createTar(sourceFiles, outputFile, gzip = true, onProgress)
            }
            outputFile
        }
    }

    override suspend fun extract(
        archivePath: String,
        destinationDir: String,
        onProgress: (itemName: String, processedItems: Int, totalItems: Int, processedBytes: Long, totalBytes: Long) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val archive = File(archivePath)
            if (!archive.exists()) throw IllegalArgumentException("Archive file does not exist.")
            val dest = File(destinationDir)
            dest.mkdirs()

            val lower = archive.name.lowercase(Locale.ROOT)
            when {
                lower.endsWith(".zip") || lower.endsWith(".jar") || lower.endsWith(".aar") -> {
                    extractZip(archive, dest, onProgress)
                }
                lower.endsWith(".tar.gz") || lower.endsWith(".tgz") -> {
                    TarArchiveEngine.extractTar(archive, dest, gzip = true, onProgress)
                }
                lower.endsWith(".tar") -> {
                    TarArchiveEngine.extractTar(archive, dest, gzip = false, onProgress)
                }
                lower.endsWith(".gz") -> {
                    val outName = archive.name.removeSuffix(".gz").removeSuffix(".GZ").ifBlank { "extracted_file" }
                    val outFile = FileUtils.safeChildFile(dest, outName)
                    GZIPInputStream(BufferedInputStream(FileInputStream(archive))).use { input ->
                        FileOutputStream(outFile).use { output ->
                            input.copyTo(output)
                        }
                    }
                    onProgress(outFile.name, 1, 1, outFile.length(), outFile.length())
                }
                else -> throw IllegalArgumentException("Unsupported archive format: ${archive.name}")
            }
            dest
        }
    }

    override suspend fun listArchiveEntries(archivePath: String): Result<List<String>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val archive = File(archivePath)
                if (!archive.exists()) throw IllegalArgumentException("Archive not found.")
                val lower = archive.name.lowercase(Locale.ROOT)
                when {
                    lower.endsWith(".zip") || lower.endsWith(".jar") -> listZipEntries(archive)
                    lower.endsWith(".tar.gz") || lower.endsWith(".tgz") -> TarArchiveEngine.listEntries(archive, gzip = true)
                    lower.endsWith(".tar") -> TarArchiveEngine.listEntries(archive, gzip = false)
                    else -> emptyList()
                }
            }
        }

    private suspend fun createZip(
        sources: List<File>,
        outputFile: File,
        onProgress: (String, Int, Int, Long, Long) -> Unit
    ) {
        val entries = mutableListOf<Pair<File, String>>()
        var totalBytes = 0L
        sources.forEach { root ->
            val parent = root.parentFile ?: root
            collectFiles(root, parent, entries) { file ->
                if (file.isFile) totalBytes += file.length()
            }
        }
        val totalItems = entries.size.coerceAtLeast(1)
        var processedItems = 0
        var processedBytes = 0L
        val buffer = ByteArray(16 * 1024)

        ZipOutputStream(BufferedOutputStream(FileOutputStream(outputFile))).use { zos ->
            for ((file, relName) in entries) {
                currentCoroutineContext().ensureActive()
                val normalized = relName.replace('\\', '/').trimStart('/')
                if (file.isDirectory) {
                    val dirEntry = if (normalized.endsWith("/")) normalized else "$normalized/"
                    zos.putNextEntry(ZipEntry(dirEntry))
                    zos.closeEntry()
                } else {
                    zos.putNextEntry(ZipEntry(normalized))
                    FileInputStream(file).use { fis ->
                        var read: Int
                        while (fis.read(buffer).also { read = it } != -1) {
                            currentCoroutineContext().ensureActive()
                            zos.write(buffer, 0, read)
                            processedBytes += read
                            onProgress(file.name, processedItems, totalItems, processedBytes, totalBytes)
                        }
                    }
                    zos.closeEntry()
                }
                processedItems++
                onProgress(file.name, processedItems, totalItems, processedBytes, totalBytes)
            }
        }
    }

    private suspend fun extractZip(
        archiveFile: File,
        destDir: File,
        onProgress: (String, Int, Int, Long, Long) -> Unit
    ) {
        val totalBytes = archiveFile.length().coerceAtLeast(1L)
        var processedBytes = 0L
        var processedItems = 0
        val buffer = ByteArray(16 * 1024)

        ZipInputStream(BufferedInputStream(FileInputStream(archiveFile))).use { zis ->
            var entry: ZipEntry? = zis.nextEntry
            while (entry != null) {
                currentCoroutineContext().ensureActive()
                val outFile = FileUtils.safeChildFile(destDir, entry.name)
                if (entry.isDirectory) {
                    outFile.mkdirs()
                } else {
                    outFile.parentFile?.mkdirs()
                    FileOutputStream(outFile).use { fos ->
                        var read: Int
                        while (zis.read(buffer).also { read = it } != -1) {
                            fos.write(buffer, 0, read)
                            processedBytes += read
                        }
                    }
                }
                zis.closeEntry()
                processedItems++
                onProgress(outFile.name, processedItems, processedItems, processedBytes, totalBytes)
                entry = zis.nextEntry
            }
        }
    }

    private fun listZipEntries(archiveFile: File): List<String> {
        val list = mutableListOf<String>()
        ZipInputStream(BufferedInputStream(FileInputStream(archiveFile))).use { zis ->
            var entry: ZipEntry? = zis.nextEntry
            while (entry != null && list.size < 500) {
                list.add(entry.name)
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        return list
    }

    private fun collectFiles(
        file: File,
        baseParent: File,
        out: MutableList<Pair<File, String>>,
        onFile: (File) -> Unit
    ) {
        val rel = file.toRelativeString(baseParent).replace('\\', '/')
        out.add(file to rel)
        onFile(file)
        if (file.isDirectory) {
            file.listFiles()?.sortedBy { it.name }?.forEach { child ->
                collectFiles(child, baseParent, out, onFile)
            }
        }
    }
}

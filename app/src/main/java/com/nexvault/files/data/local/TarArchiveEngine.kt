package com.nexvault.files.data.local

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/**
 * Lightweight, dependency-free POSIX USTAR TAR reader and writer supporting
 * both raw `.tar` and gzipped `.tar.gz` / `.tgz` archives with Zip-Slip protection.
 */
object TarArchiveEngine {

    private const val BLOCK_SIZE = 512
    private const val NAME_OFFSET = 0
    private const val NAME_LENGTH = 100
    private const val MODE_OFFSET = 100
    private const val UID_OFFSET = 108
    private const val GID_OFFSET = 116
    private const val SIZE_OFFSET = 124
    private const val MTIME_OFFSET = 136
    private const val CHKSUM_OFFSET = 148
    private const val TYPEFLAG_OFFSET = 156
    private const val MAGIC_OFFSET = 257
    private const val PREFIX_OFFSET = 345
    private const val PREFIX_LENGTH = 155

    fun createTar(
        sources: List<File>,
        outputFile: File,
        gzip: Boolean,
        onProgress: (itemName: String, processedItems: Int, totalItems: Int, processedBytes: Long, totalBytes: Long) -> Unit = { _, _, _, _, _ -> }
    ) {
        val entries = mutableListOf<Pair<File, String>>()
        var totalBytes = 0L
        sources.forEach { root ->
            if (!root.exists()) return@forEach
            val baseParent = root.parentFile ?: root
            collectFiles(root, baseParent, entries) { file ->
                if (file.isFile) totalBytes += file.length()
            }
        }
        val totalItems = entries.size.coerceAtLeast(1)
        var processedItems = 0
        var processedBytes = 0L

        outputFile.parentFile?.mkdirs()
        FileOutputStream(outputFile).use { fos ->
            val targetOut: OutputStream = if (gzip) {
                GZIPOutputStream(BufferedOutputStream(fos))
            } else {
                BufferedOutputStream(fos)
            }
            targetOut.use { out ->
                val buffer = ByteArray(16 * 1024)
                for ((file, entryName) in entries) {
                    val safeName = entryName.replace('\\', '/').trimStart('/')
                    if (file.isDirectory) {
                        val dirName = if (safeName.endsWith("/")) safeName else "$safeName/"
                        out.write(buildHeader(dirName, 0L, file.lastModified() / 1000L, isDir = true))
                    } else {
                        val size = file.length()
                        out.write(buildHeader(safeName, size, file.lastModified() / 1000L, isDir = false))
                        FileInputStream(file).use { fis ->
                            var read: Int
                            while (fis.read(buffer).also { read = it } != -1) {
                                out.write(buffer, 0, read)
                                processedBytes += read
                                onProgress(file.name, processedItems, totalItems, processedBytes, totalBytes)
                            }
                        }
                        val remainder = (BLOCK_SIZE - (size % BLOCK_SIZE).toInt()) % BLOCK_SIZE
                        if (remainder > 0) {
                            out.write(ByteArray(remainder))
                        }
                    }
                    processedItems++
                    onProgress(file.name, processedItems, totalItems, processedBytes, totalBytes)
                }
                // Two zero 512-byte blocks mark end-of-archive
                out.write(ByteArray(BLOCK_SIZE * 2))
                out.flush()
            }
        }
    }

    fun extractTar(
        archiveFile: File,
        destDir: File,
        gzip: Boolean,
        onProgress: (itemName: String, processedItems: Int, totalItems: Int, processedBytes: Long, totalBytes: Long) -> Unit = { _, _, _, _, _ -> }
    ) {
        destDir.mkdirs()
        val totalBytes = archiveFile.length().coerceAtLeast(1L)
        var processedBytes = 0L
        var processedItems = 0

        FileInputStream(archiveFile).use { fis ->
            val stream: InputStream = if (gzip) {
                GZIPInputStream(BufferedInputStream(fis))
            } else {
                BufferedInputStream(fis)
            }
            stream.use { input ->
                val header = ByteArray(BLOCK_SIZE)
                val buffer = ByteArray(16 * 1024)
                var pendingLongName: String? = null

                while (readFully(input, header) == BLOCK_SIZE) {
                    if (header.all { it == 0.toByte() }) break

                    val name = readString(header, NAME_OFFSET, NAME_LENGTH)
                    val prefix = readString(header, PREFIX_OFFSET, PREFIX_LENGTH)
                    val size = parseOctal(header, SIZE_OFFSET, 12)
                    val typeFlag = header[TYPEFLAG_OFFSET].toInt().toChar()

                    // GNU long name extension
                    if (typeFlag == 'L') {
                        val nameBytes = ByteArray(size.toInt().coerceAtLeast(0))
                        if (nameBytes.isNotEmpty()) readFully(input, nameBytes)
                        skipPadding(input, size)
                        pendingLongName = String(nameBytes, StandardCharsets.UTF_8).trimEnd('\u0000')
                        continue
                    }

                    val fullName = pendingLongName ?: if (prefix.isNotEmpty()) "$prefix/$name" else name
                    pendingLongName = null

                    if (fullName.isBlank() || typeFlag == 'x' || typeFlag == 'g') {
                        skipBytesAndPadding(input, size)
                        continue
                    }

                    val outFile = FileUtils.safeChildFile(destDir, fullName)
                    if (typeFlag == '5' || fullName.endsWith("/")) {
                        outFile.mkdirs()
                        skipBytesAndPadding(input, size)
                    } else {
                        outFile.parentFile?.mkdirs()
                        FileOutputStream(outFile).use { fos ->
                            var remaining = size
                            while (remaining > 0L) {
                                val toRead = minOf(remaining, buffer.size.toLong()).toInt()
                                val read = input.read(buffer, 0, toRead)
                                if (read == -1) break
                                fos.write(buffer, 0, read)
                                remaining -= read
                                processedBytes += read
                            }
                        }
                        skipPadding(input, size)
                    }
                    processedItems++
                    onProgress(outFile.name, processedItems, processedItems, processedBytes, totalBytes)
                }
            }
        }
    }

    fun listEntries(archiveFile: File, gzip: Boolean, maxEntries: Int = 500): List<String> {
        val result = mutableListOf<String>()
        FileInputStream(archiveFile).use { fis ->
            val stream: InputStream = if (gzip) {
                GZIPInputStream(BufferedInputStream(fis))
            } else {
                BufferedInputStream(fis)
            }
            stream.use { input ->
                val header = ByteArray(BLOCK_SIZE)
                var pendingLongName: String? = null
                while (result.size < maxEntries && readFully(input, header) == BLOCK_SIZE) {
                    if (header.all { it == 0.toByte() }) break
                    val name = readString(header, NAME_OFFSET, NAME_LENGTH)
                    val prefix = readString(header, PREFIX_OFFSET, PREFIX_LENGTH)
                    val size = parseOctal(header, SIZE_OFFSET, 12)
                    val typeFlag = header[TYPEFLAG_OFFSET].toInt().toChar()

                    if (typeFlag == 'L') {
                        val nameBytes = ByteArray(size.toInt().coerceAtLeast(0))
                        if (nameBytes.isNotEmpty()) readFully(input, nameBytes)
                        skipPadding(input, size)
                        pendingLongName = String(nameBytes, StandardCharsets.UTF_8).trimEnd('\u0000')
                        continue
                    }

                    val fullName = pendingLongName ?: if (prefix.isNotEmpty()) "$prefix/$name" else name
                    pendingLongName = null
                    if (fullName.isNotBlank() && typeFlag != 'x' && typeFlag != 'g') {
                        result.add(fullName)
                    }
                    skipBytesAndPadding(input, size)
                }
            }
        }
        return result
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

    private fun buildHeader(rawName: String, size: Long, mtimeSeconds: Long, isDir: Boolean): ByteArray {
        val header = ByteArray(BLOCK_SIZE)
        var namePart = rawName
        var prefixPart = ""
        if (rawName.toByteArray(StandardCharsets.UTF_8).size > NAME_LENGTH) {
            val idx = rawName.lastIndexOf('/')
            if (idx > 0) {
                prefixPart = rawName.substring(0, idx)
                namePart = rawName.substring(idx + 1)
            }
        }

        writeString(header, namePart, NAME_OFFSET, NAME_LENGTH)
        writeString(header, prefixPart, PREFIX_OFFSET, PREFIX_LENGTH)
        writeOctal(header, if (isDir) 0b111_101_101L else 0b110_100_100L, MODE_OFFSET, 8)
        writeOctal(header, 0L, UID_OFFSET, 8)
        writeOctal(header, 0L, GID_OFFSET, 8)
        writeOctal(header, size, SIZE_OFFSET, 12)
        writeOctal(header, mtimeSeconds.coerceAtLeast(0L), MTIME_OFFSET, 12)
        header[TYPEFLAG_OFFSET] = if (isDir) '5'.code.toByte() else '0'.code.toByte()
        writeString(header, "ustar", MAGIC_OFFSET, 6)
        header[263] = '0'.code.toByte()
        header[264] = '0'.code.toByte()

        // Fill checksum field with spaces to compute checksum
        for (i in CHKSUM_OFFSET until CHKSUM_OFFSET + 8) {
            header[i] = ' '.code.toByte()
        }
        var sum = 0L
        for (b in header) {
            sum += (b.toInt() and 0xFF)
        }
        val checksumStr = sum.toString(8).padStart(6, '0')
        checksumStr.toByteArray(StandardCharsets.US_ASCII).copyInto(header, CHKSUM_OFFSET)
        header[CHKSUM_OFFSET + 6] = 0
        header[CHKSUM_OFFSET + 7] = ' '.code.toByte()
        return header
    }

    private fun writeString(dst: ByteArray, value: String, offset: Int, length: Int) {
        val bytes = value.toByteArray(StandardCharsets.UTF_8)
        val count = minOf(bytes.size, length)
        bytes.copyInto(dst, offset, 0, count)
    }

    private fun writeOctal(dst: ByteArray, value: Long, offset: Int, length: Int) {
        val octal = value.toString(8).padStart(length - 1, '0').takeLast(length - 1)
        val bytes = octal.toByteArray(StandardCharsets.US_ASCII)
        bytes.copyInto(dst, offset, 0, bytes.size)
        dst[offset + length - 1] = 0
    }

    private fun readString(src: ByteArray, offset: Int, length: Int): String {
        var end = offset
        val limit = offset + length
        while (end < limit && src[end] != 0.toByte()) end++
        return String(src, offset, end - offset, StandardCharsets.UTF_8).trim()
    }

    private fun parseOctal(src: ByteArray, offset: Int, length: Int): Long {
        var result = 0L
        val end = offset + length
        var started = false
        for (i in offset until end) {
            val b = src[i].toInt() and 0xFF
            if (b == 0) break
            if (b == ' '.code) {
                if (started) break
                continue
            }
            if (b in '0'.code..'7'.code) {
                started = true
                result = (result shl 3) + (b - '0'.code)
            }
        }
        return result
    }

    private fun readFully(input: InputStream, buffer: ByteArray): Int {
        var total = 0
        while (total < buffer.size) {
            val read = input.read(buffer, total, buffer.size - total)
            if (read == -1) return total
            total += read
        }
        return total
    }

    private fun skipBytesAndPadding(input: InputStream, size: Long) {
        skipExact(input, size)
        skipPadding(input, size)
    }

    private fun skipPadding(input: InputStream, size: Long) {
        val remainder = (BLOCK_SIZE - (size % BLOCK_SIZE)) % BLOCK_SIZE
        if (remainder > 0L) skipExact(input, remainder)
    }

    private fun skipExact(input: InputStream, count: Long) {
        var remaining = count
        while (remaining > 0L) {
            val skipped = input.skip(remaining)
            if (skipped <= 0L) {
                if (input.read() == -1) break
                remaining--
            } else {
                remaining -= skipped
            }
        }
    }
}

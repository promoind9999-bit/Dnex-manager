package com.dnex.manager.data.intelligence

import com.dnex.manager.data.local.FileUtils.toFileItem
import com.dnex.manager.domain.model.DuplicateGroup
import com.dnex.manager.domain.model.FileItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.RandomAccessFile
import java.security.MessageDigest

/**
 * High-speed exact duplicate finder using a 3-stage pipeline:
 * 1) Group by exact byte size
 * 2) Partial hash (first 64KB + last 64KB)
 * 3) Full SHA-256 verification
 */
object DuplicateFinderEngine {

    private const val SAMPLE_BYTES = 64 * 1024
    private const val MIN_FILE_SIZE = 1024L

    suspend fun findDuplicates(
        rootDir: File,
        onProgress: (stage: String, scanned: Int) -> Unit = { _, _ -> }
    ): List<DuplicateGroup> = withContext(Dispatchers.IO) {
        if (!rootDir.exists()) return@withContext emptyList()

        // Stage 1: Group by exact byte size
        val bySize = mutableMapOf<Long, MutableList<File>>()
        val stack = ArrayDeque<Pair<File, Int>>()
        stack.add(rootDir to 0)
        var scanned = 0

        while (stack.isNotEmpty() && scanned < 20000) {
            currentCoroutineContext().ensureActive()
            val (dir, depth) = stack.removeLast()
            val children = dir.listFiles() ?: continue
            for (child in children) {
                if (child.name.startsWith(".")) continue
                val abs = child.absolutePath
                if (abs.contains("/Android/data", ignoreCase = true) ||
                    abs.contains("/Android/obb", ignoreCase = true)
                ) continue
                if (child.isDirectory) {
                    if (depth < 7) stack.add(child to depth + 1)
                } else {
                    scanned++
                    val len = child.length()
                    if (len >= MIN_FILE_SIZE) {
                        bySize.getOrPut(len) { mutableListOf() }.add(child)
                    }
                    if (scanned % 250 == 0) onProgress("Scanning sizes…", scanned)
                }
            }
        }

        val sizeCollisions = bySize.values.filter { it.size > 1 }
        if (sizeCollisions.isEmpty()) return@withContext emptyList()

        // Stage 2: Partial hash (first 64KB + last 64KB)
        onProgress("Computing partial hashes…", scanned)
        val byPartial = mutableMapOf<String, MutableList<File>>()
        for (group in sizeCollisions) {
            for (file in group) {
                currentCoroutineContext().ensureActive()
                val partial = partialHash(file) ?: continue
                val key = "${file.length()}:$partial"
                byPartial.getOrPut(key) { mutableListOf() }.add(file)
            }
        }

        val partialCollisions = byPartial.values.filter { it.size > 1 }
        if (partialCollisions.isEmpty()) return@withContext emptyList()

        // Stage 3: Full SHA-256 verification
        onProgress("Verifying SHA-256 digests…", scanned)
        val byFullHash = mutableMapOf<String, MutableList<File>>()
        for (group in partialCollisions) {
            for (file in group) {
                currentCoroutineContext().ensureActive()
                val digest = fullSha256(file) ?: continue
                byFullHash.getOrPut(digest) { mutableListOf() }.add(file)
            }
        }

        byFullHash.entries
            .filter { it.value.size > 1 }
            .map { (hash, files) ->
                val items = files.map { it.toFileItem() }.sortedByDescending { it.lastModifiedMillis }
                DuplicateGroup(
                    sha256 = hash,
                    sizeBytes = items.first().sizeBytes,
                    items = items
                )
            }
            .sortedByDescending { it.reclaimableBytes }
    }

    fun selectKeepNewest(groups: List<DuplicateGroup>): Set<String> {
        return groups.flatMap { group ->
            group.items.sortedByDescending { it.lastModifiedMillis }.drop(1).map { it.path }
        }.toSet()
    }

    fun selectKeepOldest(groups: List<DuplicateGroup>): Set<String> {
        return groups.flatMap { group ->
            group.items.sortedBy { it.lastModifiedMillis }.drop(1).map { it.path }
        }.toSet()
    }

    private fun partialHash(file: File): String? {
        return try {
            val md = MessageDigest.getInstance("SHA-256")
            RandomAccessFile(file, "r").use { raf ->
                val len = raf.length()
                val buf = ByteArray(SAMPLE_BYTES)
                val firstRead = raf.read(buf, 0, minOf(len, SAMPLE_BYTES.toLong()).toInt())
                if (firstRead > 0) md.update(buf, 0, firstRead)
                if (len > SAMPLE_BYTES * 2L) {
                    raf.seek(len - SAMPLE_BYTES)
                    val tailRead = raf.read(buf, 0, SAMPLE_BYTES)
                    if (tailRead > 0) md.update(buf, 0, tailRead)
                }
            }
            md.digest().joinToString("") { "%02x".format(it) }
        } catch (_: Exception) {
            null
        }
    }

    private fun fullSha256(file: File): String? {
        return try {
            val md = MessageDigest.getInstance("SHA-256")
            val buf = ByteArray(32 * 1024)
            FileInputStream(file).use { fis ->
                var read: Int
                while (fis.read(buf).also { read = it } != -1) {
                    md.update(buf, 0, read)
                }
            }
            md.digest().joinToString("") { "%02x".format(it) }
        } catch (_: Exception) {
            null
        }
    }
}

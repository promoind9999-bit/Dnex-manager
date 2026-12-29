package com.nexvault.files.data.repository

import android.content.Context
import android.net.Uri
import android.os.Environment
import android.os.StatFs
import androidx.documentfile.provider.DocumentFile
import com.nexvault.files.data.local.FileUtils
import com.nexvault.files.data.local.FileUtils.toFileItem
import com.nexvault.files.domain.model.CategoryUsage
import com.nexvault.files.domain.model.CleanupCategory
import com.nexvault.files.domain.model.CleanupItem
import com.nexvault.files.domain.model.FileCategory
import com.nexvault.files.domain.model.FileItem
import com.nexvault.files.domain.model.FileTypeFilter
import com.nexvault.files.domain.model.SearchCriteria
import com.nexvault.files.domain.model.SizeRangeFilter
import com.nexvault.files.domain.model.SmartCleanupReport
import com.nexvault.files.domain.model.SortOption
import com.nexvault.files.domain.model.StorageCategory
import com.nexvault.files.domain.model.StorageSummary
import com.nexvault.files.domain.model.TrashEntry
import com.nexvault.files.domain.repository.FileRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID

class LocalFileRepository(private val context: Context) : FileRepository {

    private val trashDir: File by lazy {
        File(context.filesDir, "nexvault_trash").apply { mkdirs() }
    }
    private val trashIndexFile: File by lazy {
        File(trashDir, "index.json")
    }

    override fun getPrimaryStorageRoot(): File {
        val ext = Environment.getExternalStorageDirectory()
        return if (ext != null && ext.exists()) ext else context.filesDir
    }

    override fun getAvailableStorageRoots(): List<File> {
        val roots = mutableListOf<File>()
        val primary = Environment.getExternalStorageDirectory()
        if (primary != null && primary.exists()) {
            roots.add(primary)
        }
        val appExternal = context.getExternalFilesDirs(null)
        appExternal.filterNotNull().forEach { dir ->
            val path = dir.absolutePath
            val marker = "/Android/data/"
            if (path.contains(marker)) {
                val rootCandidate = File(path.substringBefore(marker))
                if (rootCandidate.exists() && roots.none { it.absolutePath == rootCandidate.absolutePath }) {
                    roots.add(rootCandidate)
                }
            }
        }
        if (roots.isEmpty()) roots.add(context.filesDir)
        return roots
    }

    override suspend fun listDirectory(
        path: String,
        sortOption: SortOption,
        showHidden: Boolean
    ): Result<List<FileItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(path)
            if (!dir.exists()) throw IllegalArgumentException("Folder does not exist: $path")
            if (!dir.isDirectory) throw IllegalArgumentException("Not a folder: $path")
            val children = dir.listFiles()
                ?: throw SecurityException("Storage permission is required to read this folder.")
            val mapped = children
                .filter { showHidden || !it.name.startsWith(".") }
                .map { it.toFileItem() }
            FileUtils.sortItems(mapped, sortOption)
        }
    }

    override suspend fun listSafDirectory(
        treeUriString: String,
        sortOption: SortOption,
        showHidden: Boolean
    ): Result<List<FileItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val uri = Uri.parse(treeUriString)
            val doc = DocumentFile.fromTreeUri(context, uri)
                ?: DocumentFile.fromSingleUri(context, uri)
                ?: throw IllegalArgumentException("Unable to access SAF directory.")
            val mapped = doc.listFiles()
                .mapNotNull { child ->
                    val name = child.name ?: return@mapNotNull null
                    if (!showHidden && name.startsWith(".")) return@mapNotNull null
                    val isDir = child.isDirectory
                    FileItem(
                        path = child.uri.toString(),
                        name = name,
                        isDirectory = isDir,
                        sizeBytes = if (isDir) 0L else child.length(),
                        lastModifiedMillis = child.lastModified(),
                        extension = if (isDir) "" else FileUtils.getExtension(name),
                        mimeType = child.type ?: FileUtils.getMimeType(name, isDir),
                        category = FileUtils.classify(name, isDir),
                        isHidden = name.startsWith("."),
                        childCount = 0,
                        canRead = child.canRead(),
                        canWrite = child.canWrite(),
                        isSafUri = true
                    )
                }
            FileUtils.sortItems(mapped, sortOption)
        }
    }

    override suspend fun createFolder(parentPath: String, name: String): Result<FileItem> =
        withContext(Dispatchers.IO) {
            runCatching {
                val trimmed = name.trim()
                if (!FileUtils.isSafeName(trimmed)) {
                    throw IllegalArgumentException("Invalid folder name.")
                }
                val parent = File(parentPath)
                if (!parent.exists() || !parent.isDirectory) {
                    throw IllegalArgumentException("Destination folder does not exist.")
                }
                val target = File(parent, trimmed)
                if (target.exists()) throw IllegalStateException("A file or folder with that name already exists.")
                if (!target.mkdir()) throw IllegalStateException("Unable to create folder. Check storage permissions.")
                target.toFileItem()
            }
        }

    override suspend fun createFile(
        parentPath: String,
        name: String,
        initialContent: String
    ): Result<FileItem> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmed = name.trim()
            if (!FileUtils.isSafeName(trimmed)) {
                throw IllegalArgumentException("Invalid file name.")
            }
            val parent = File(parentPath)
            if (!parent.exists() || !parent.isDirectory) {
                throw IllegalArgumentException("Destination folder does not exist.")
            }
            val target = File(parent, trimmed)
            if (target.exists()) throw IllegalStateException("A file with that name already exists.")
            if (!target.createNewFile()) throw IllegalStateException("Unable to create file. Check storage permissions.")
            if (initialContent.isNotEmpty()) {
                target.writeText(initialContent)
            }
            target.toFileItem()
        }
    }

    override suspend fun rename(path: String, newName: String): Result<FileItem> =
        withContext(Dispatchers.IO) {
            runCatching {
                val trimmed = newName.trim()
                if (!FileUtils.isSafeName(trimmed)) {
                    throw IllegalArgumentException("Invalid name.")
                }
                val source = File(path)
                if (!source.exists()) throw IllegalArgumentException("Item no longer exists.")
                val parent = source.parentFile ?: throw IllegalArgumentException("Cannot rename root.")
                val destination = File(parent, trimmed)
                if (destination.exists() && destination.absolutePath != source.absolutePath) {
                    throw IllegalStateException("An item named \"$trimmed\" already exists.")
                }
                if (!source.renameTo(destination)) {
                    throw IllegalStateException("Rename failed. Check storage permissions.")
                }
                destination.toFileItem()
            }
        }

    override suspend fun copy(
        sources: List<String>,
        destinationDir: String,
        onProgress: (itemName: String, processedItems: Int, totalItems: Int, processedBytes: Long, totalBytes: Long) -> Unit
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val destFolder = File(destinationDir)
            if (!destFolder.exists() && !destFolder.mkdirs()) {
                throw IllegalStateException("Destination folder could not be created.")
            }

            val allSources = sources.map { File(it) }.filter { it.exists() }
            val totalBytes = allSources.sumOf { FileUtils.directorySize(it) }
            val totalItems = allSources.sumOf { countFiles(it) }.coerceAtLeast(1)
            var processedItems = 0
            var processedBytes = 0L

            for (source in allSources) {
                currentCoroutineContext().ensureActive()
                val target = if (source.parentFile?.absolutePath == destFolder.absolutePath) {
                    FileUtils.resolveUniqueFile(destFolder, source.name)
                } else {
                    FileUtils.resolveUniqueFile(destFolder, source.name)
                }
                if (source.isDirectory && isDescendant(source, destFolder)) {
                    throw IllegalArgumentException("Cannot copy folder \"${source.name}\" into itself.")
                }
                copyRecursive(source, target) { fileName, deltaBytes, finishedFile ->
                    processedBytes += deltaBytes
                    if (finishedFile) processedItems++
                    onProgress(fileName, processedItems, totalItems, processedBytes, totalBytes)
                }
            }
            allSources.size
        }
    }

    override suspend fun move(
        sources: List<String>,
        destinationDir: String,
        onProgress: (itemName: String, processedItems: Int, totalItems: Int, processedBytes: Long, totalBytes: Long) -> Unit
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val destFolder = File(destinationDir)
            if (!destFolder.exists() && !destFolder.mkdirs()) {
                throw IllegalStateException("Destination folder could not be created.")
            }
            val allSources = sources.map { File(it) }.filter { it.exists() }
            val totalBytes = allSources.sumOf { FileUtils.directorySize(it) }
            val totalItems = allSources.sumOf { countFiles(it) }.coerceAtLeast(1)
            var processedItems = 0
            var processedBytes = 0L

            for (source in allSources) {
                currentCoroutineContext().ensureActive()
                if (source.parentFile?.absolutePath == destFolder.absolutePath) {
                    processedItems += countFiles(source)
                    continue
                }
                if (source.isDirectory && isDescendant(source, destFolder)) {
                    throw IllegalArgumentException("Cannot move folder \"${source.name}\" into itself.")
                }
                val target = FileUtils.resolveUniqueFile(destFolder, source.name)
                if (source.renameTo(target)) {
                    val size = FileUtils.directorySize(target)
                    processedBytes += size
                    processedItems += countFiles(target)
                    onProgress(source.name, processedItems, totalItems, processedBytes, totalBytes)
                } else {
                    copyRecursive(source, target) { fileName, deltaBytes, finishedFile ->
                        processedBytes += deltaBytes
                        if (finishedFile) processedItems++
                        onProgress(fileName, processedItems, totalItems, processedBytes, totalBytes)
                    }
                    source.deleteRecursively()
                }
            }
            allSources.size
        }
    }

    override suspend fun deletePermanently(
        paths: List<String>,
        onProgress: (itemName: String, processedItems: Int, totalItems: Int) -> Unit
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val total = paths.size.coerceAtLeast(1)
            var deleted = 0
            paths.forEachIndexed { idx, path ->
                currentCoroutineContext().ensureActive()
                val file = File(path)
                if (file.exists()) {
                    val ok = if (file.isDirectory) file.deleteRecursively() else file.delete()
                    if (!ok) throw IllegalStateException("Failed to delete \"${file.name}\".")
                    deleted++
                }
                onProgress(file.name, idx + 1, total)
            }
            deleted
        }
    }

    override suspend fun moveToTrash(paths: List<String>): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val entries = loadTrashEntries().toMutableList()
            var count = 0
            for (path in paths) {
                currentCoroutineContext().ensureActive()
                val source = File(path)
                if (!source.exists()) continue
                val id = UUID.randomUUID().toString()
                val trashed = File(trashDir, "$id.bin")
                val size = FileUtils.directorySize(source)
                val moved = source.renameTo(trashed)
                if (!moved) {
                    if (source.isDirectory) {
                        source.copyRecursively(trashed, overwrite = true)
                    } else {
                        source.copyTo(trashed, overwrite = true)
                    }
                    source.deleteRecursively()
                }
                entries.add(
                    0,
                    TrashEntry(
                        id = id,
                        originalName = source.name,
                        originalPath = source.absolutePath,
                        trashedPath = trashed.absolutePath,
                        isDirectory = trashed.isDirectory,
                        sizeBytes = size,
                        trashedAtMillis = System.currentTimeMillis(),
                        category = FileUtils.classify(source.name, trashed.isDirectory)
                    )
                )
                count++
            }
            saveTrashEntries(entries)
            count
        }
    }

    override suspend fun listTrash(): List<TrashEntry> = withContext(Dispatchers.IO) {
        val entries = loadTrashEntries().filter { File(it.trashedPath).exists() }
        saveTrashEntries(entries)
        entries.sortedByDescending { it.trashedAtMillis }
    }

    override suspend fun restoreFromTrash(entries: List<TrashEntry>): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                val remaining = loadTrashEntries().toMutableList()
                var restored = 0
                for (entry in entries) {
                    val trashedFile = File(entry.trashedPath)
                    if (!trashedFile.exists()) {
                        remaining.removeAll { it.id == entry.id }
                        continue
                    }
                    val originalParent = File(entry.originalPath).parentFile ?: getPrimaryStorageRoot()
                    originalParent.mkdirs()
                    val dest = FileUtils.resolveUniqueFile(originalParent, entry.originalName)
                    val ok = trashedFile.renameTo(dest)
                    if (!ok) {
                        if (trashedFile.isDirectory) trashedFile.copyRecursively(dest, overwrite = true)
                        else trashedFile.copyTo(dest, overwrite = true)
                        trashedFile.deleteRecursively()
                    }
                    remaining.removeAll { it.id == entry.id }
                    restored++
                }
                saveTrashEntries(remaining)
                restored
            }
        }

    override suspend fun deleteFromTrash(entries: List<TrashEntry>): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                val remaining = loadTrashEntries().toMutableList()
                var deleted = 0
                for (entry in entries) {
                    val file = File(entry.trashedPath)
                    if (file.exists()) {
                        if (file.isDirectory) file.deleteRecursively() else file.delete()
                        deleted++
                    }
                    remaining.removeAll { it.id == entry.id }
                }
                saveTrashEntries(remaining)
                deleted
            }
        }

    override suspend fun emptyTrash(): Result<Int> = withContext(Dispatchers.IO) {
        val entries = loadTrashEntries()
        deleteFromTrash(entries)
    }

    override suspend fun getRecentFiles(limit: Int): List<FileItem> = withContext(Dispatchers.IO) {
        val root = getPrimaryStorageRoot()
        val results = mutableListOf<File>()
        val stack = ArrayDeque<Pair<File, Int>>()
        val preferredFolders = listOf("Download", "Downloads", "Documents", "DCIM", "Pictures", "Music", "Movies")
        val initialDirs = preferredFolders
            .map { File(root, it) }
            .filter { it.exists() && it.isDirectory && it.canRead() }
        if (initialDirs.isEmpty()) {
            stack.add(root to 0)
        } else {
            initialDirs.forEach { stack.add(it to 0) }
        }

        var scanned = 0
        while (stack.isNotEmpty() && scanned < 2500) {
            currentCoroutineContext().ensureActive()
            val (dir, depth) = stack.removeFirst()
            if (depth > 3) continue
            val children = dir.listFiles() ?: continue
            for (child in children) {
                if (child.name.startsWith(".")) continue
                if (child.absolutePath.contains("/Android/data", ignoreCase = true) ||
                    child.absolutePath.contains("/Android/obb", ignoreCase = true)
                ) continue
                scanned++
                if (child.isFile) {
                    results.add(child)
                } else if (child.isDirectory && depth < 3) {
                    stack.add(child to depth + 1)
                }
            }
        }
        results.sortedByDescending { it.lastModified() }
            .take(limit)
            .map { it.toFileItem() }
    }

    override suspend fun analyzeStorage(): StorageSummary = withContext(Dispatchers.IO) {
        val root = getPrimaryStorageRoot()
        val statFs = try {
            StatFs(root.absolutePath)
        } catch (_: Exception) {
            StatFs(context.filesDir.absolutePath)
        }
        val totalBytes = statFs.totalBytes.coerceAtLeast(1L)
        val freeBytes = statFs.availableBytes.coerceAtLeast(0L)
        val usedBytes = (totalBytes - freeBytes).coerceAtLeast(0L)

        val buckets = StorageCategory.entries.associateWith { 0L }.toMutableMap()
        val counts = StorageCategory.entries.associateWith { 0 }.toMutableMap()

        val stack = ArrayDeque<Pair<File, Int>>()
        stack.add(root to 0)
        var scannedFiles = 0

        while (stack.isNotEmpty() && scannedFiles < 12000) {
            currentCoroutineContext().ensureActive()
            val (dir, depth) = stack.removeLast()
            val children = dir.listFiles() ?: continue
            for (child in children) {
                if (child.name == "." || child.name == "..") continue
                val abs = child.absolutePath
                if (abs.contains("/Android/data", ignoreCase = true) ||
                    abs.contains("/Android/obb", ignoreCase = true)
                ) continue
                if (child.isDirectory) {
                    if (depth < 6) stack.add(child to depth + 1)
                } else {
                    scannedFiles++
                    val cat = FileUtils.toStorageCategory(FileUtils.classify(child.name, false))
                    buckets[cat] = (buckets[cat] ?: 0L) + child.length()
                    counts[cat] = (counts[cat] ?: 0) + 1
                }
            }
        }

        val knownSum = buckets.entries
            .filter { it.key != StorageCategory.SYSTEM_OTHER }
            .sumOf { it.value }
        val systemEstimated = (usedBytes - knownSum).coerceAtLeast(buckets[StorageCategory.SYSTEM_OTHER] ?: 0L)
        buckets[StorageCategory.SYSTEM_OTHER] = systemEstimated

        val categoryList = StorageCategory.entries.map { cat ->
            val bytes = buckets[cat] ?: 0L
            CategoryUsage(
                category = cat,
                bytes = bytes,
                fileCount = counts[cat] ?: 0,
                fraction = if (totalBytes > 0L) (bytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
            )
        }

        StorageSummary(
            totalBytes = totalBytes,
            usedBytes = usedBytes,
            freeBytes = freeBytes,
            categories = categoryList,
            rootPath = root.absolutePath,
            isScanning = false,
            scannedAtMillis = System.currentTimeMillis()
        )
    }

    override suspend fun scanSmartCleanup(): SmartCleanupReport = withContext(Dispatchers.IO) {
        val root = getPrimaryStorageRoot()
        val emptyFolders = mutableListOf<File>()
        val largeFiles = mutableListOf<File>()
        val apkFiles = mutableListOf<File>()
        val tempLogFiles = mutableListOf<File>()
        val bySizeAndName = mutableMapOf<String, MutableList<File>>()

        val stack = ArrayDeque<Pair<File, Int>>()
        stack.add(root to 0)
        var scanned = 0

        while (stack.isNotEmpty() && scanned < 10000) {
            currentCoroutineContext().ensureActive()
            val (dir, depth) = stack.removeLast()
            val abs = dir.absolutePath
            if (abs.contains("/Android/data", ignoreCase = true) ||
                abs.contains("/Android/obb", ignoreCase = true)
            ) continue
            val children = dir.listFiles() ?: continue
            if (children.isEmpty() && depth > 0 && !dir.name.startsWith(".")) {
                emptyFolders.add(dir)
                continue
            }
            for (child in children) {
                if (child.name.startsWith(".")) continue
                scanned++
                if (child.isDirectory) {
                    if (depth < 5) stack.add(child to depth + 1)
                } else {
                    val len = child.length()
                    val ext = FileUtils.getExtension(child.name)
                    if (len >= 50L * 1024L * 1024L) {
                        largeFiles.add(child)
                    }
                    if (ext == "apk") {
                        apkFiles.add(child)
                    }
                    if (ext in setOf("tmp", "temp", "log", "bak", "cache")) {
                        tempLogFiles.add(child)
                    }
                    if (len > 256L * 1024L) {
                        val key = "${child.name.lowercase(Locale.ROOT)}:$len"
                        bySizeAndName.getOrPut(key) { mutableListOf() }.add(child)
                    }
                }
            }
        }

        val duplicateGroups = bySizeAndName.values
            .filter { it.size > 1 }
            .map { group -> group.map { it.toFileItem() } }

        val cleanupItems = mutableListOf<CleanupItem>()
        if (apkFiles.isNotEmpty()) {
            cleanupItems.add(
                CleanupItem(
                    id = "apks",
                    title = "APK Installers",
                    subtitle = "${apkFiles.size} package files ready to review",
                    bytes = apkFiles.sumOf { it.length() },
                    paths = apkFiles.map { it.absolutePath },
                    category = CleanupCategory.APK_INSTALLERS
                )
            )
        }
        if (tempLogFiles.isNotEmpty()) {
            cleanupItems.add(
                CleanupItem(
                    id = "temp",
                    title = "Logs & Temporary Files",
                    subtitle = "${tempLogFiles.size} residual files (.log, .tmp, .bak)",
                    bytes = tempLogFiles.sumOf { it.length() },
                    paths = tempLogFiles.map { it.absolutePath },
                    category = CleanupCategory.TEMP_LOGS
                )
            )
        }
        if (emptyFolders.isNotEmpty()) {
            cleanupItems.add(
                CleanupItem(
                    id = "empty",
                    title = "Empty Folders",
                    subtitle = "${emptyFolders.size} unused directories",
                    bytes = 0L,
                    paths = emptyFolders.map { it.absolutePath },
                    category = CleanupCategory.EMPTY_FOLDERS
                )
            )
        }
        if (duplicateGroups.isNotEmpty()) {
            val dupPaths = duplicateGroups.flatMap { group -> group.drop(1).map { it.path } }
            val dupBytes = duplicateGroups.sumOf { group -> group.drop(1).sumOf { it.sizeBytes } }
            cleanupItems.add(
                CleanupItem(
                    id = "dups",
                    title = "Duplicate Candidates",
                    subtitle = "${duplicateGroups.size} groups sharing name & exact size",
                    bytes = dupBytes,
                    paths = dupPaths,
                    category = CleanupCategory.DUPLICATE_CANDIDATES
                )
            )
        }
        if (largeFiles.isNotEmpty()) {
            cleanupItems.add(
                CleanupItem(
                    id = "large",
                    title = "Large Files (> 50 MB)",
                    subtitle = "${largeFiles.size} space-heavy items",
                    bytes = largeFiles.sumOf { it.length() },
                    paths = largeFiles.sortedByDescending { it.length() }.map { it.absolutePath },
                    category = CleanupCategory.LARGE_FILES
                )
            )
        }

        val reclaimable = cleanupItems
            .filter { it.category != CleanupCategory.LARGE_FILES }
            .sumOf { it.bytes }

        SmartCleanupReport(
            totalReclaimableBytes = reclaimable,
            items = cleanupItems,
            largeFiles = largeFiles.sortedByDescending { it.length() }.take(30).map { it.toFileItem() },
            duplicateGroups = duplicateGroups.take(20)
        )
    }

    override fun search(rootPath: String, criteria: SearchCriteria): Flow<List<FileItem>> = flow {
        val root = File(rootPath)
        if (!root.exists() || !root.isDirectory) {
            emit(emptyList())
            return@flow
        }

        val queryLower = criteria.query.trim().lowercase(Locale.ROOT)
        val extFilter = criteria.extensionFilter.trim().trimStart('.').lowercase(Locale.ROOT)
        val now = System.currentTimeMillis()
        val results = mutableListOf<FileItem>()
        val stack = ArrayDeque<Pair<File, Int>>()
        stack.add(root to 0)
        var lastEmitCount = 0
        var visited = 0

        while (stack.isNotEmpty() && visited < 15000 && results.size < 300) {
            currentCoroutineContext().ensureActive()
            val (dir, depth) = stack.removeFirst()
            val children = dir.listFiles() ?: continue
            for (child in children) {
                if (!criteria.includeHidden && child.name.startsWith(".")) continue
                val abs = child.absolutePath
                if (abs.contains("/Android/data", ignoreCase = true) ||
                    abs.contains("/Android/obb", ignoreCase = true)
                ) continue
                visited++
                if (child.isDirectory && depth < 6) {
                    stack.add(child to depth + 1)
                }

                if (matchesCriteria(child, queryLower, extFilter, criteria, now)) {
                    results.add(child.toFileItem())
                    if (results.size - lastEmitCount >= 12) {
                        lastEmitCount = results.size
                        emit(results.toList())
                    }
                }
            }
        }
        emit(results.sortedWith(compareByDescending<FileItem> { it.isDirectory }.thenByDescending { it.lastModifiedMillis }))
    }.flowOn(Dispatchers.IO)

    private fun matchesCriteria(
        file: File,
        queryLower: String,
        extFilter: String,
        criteria: SearchCriteria,
        now: Long
    ): Boolean {
        val nameLower = file.name.lowercase(Locale.ROOT)
        if (queryLower.isNotEmpty() && !nameLower.contains(queryLower)) return false

        val isDir = file.isDirectory
        val ext = if (isDir) "" else FileUtils.getExtension(file.name)
        if (extFilter.isNotEmpty() && ext != extFilter) return false

        val cat = FileUtils.classify(file.name, isDir)
        val typeOk = when (criteria.typeFilter) {
            FileTypeFilter.ALL -> true
            FileTypeFilter.FOLDERS -> isDir
            FileTypeFilter.IMAGES -> cat == FileCategory.IMAGE
            FileTypeFilter.VIDEOS -> cat == FileCategory.VIDEO
            FileTypeFilter.AUDIO -> cat == FileCategory.AUDIO
            FileTypeFilter.DOCUMENTS -> cat in setOf(
                FileCategory.PDF, FileCategory.WORD, FileCategory.SPREADSHEET,
                FileCategory.PRESENTATION, FileCategory.TEXT
            )
            FileTypeFilter.ARCHIVES -> cat == FileCategory.ARCHIVE
            FileTypeFilter.APKS -> cat == FileCategory.APK
            FileTypeFilter.CODE -> cat == FileCategory.CODE
        }
        if (!typeOk) return false

        if (criteria.sizeFilter != SizeRangeFilter.ANY) {
            if (isDir) return false
            val size = file.length()
            if (size < criteria.sizeFilter.minBytes || size > criteria.sizeFilter.maxBytes) return false
        }

        val maxAge = criteria.dateFilter.maxAgeMillis
        if (maxAge != null && (now - file.lastModified()) > maxAge) return false

        return true
    }

    private suspend fun copyRecursive(
        source: File,
        dest: File,
        onChunk: (fileName: String, deltaBytes: Long, finishedFile: Boolean) -> Unit
    ) {
        currentCoroutineContext().ensureActive()
        if (source.isDirectory) {
            dest.mkdirs()
            val children = source.listFiles() ?: emptyArray()
            for (child in children) {
                copyRecursive(child, File(dest, child.name), onChunk)
            }
            onChunk(source.name, 0L, true)
        } else {
            dest.parentFile?.mkdirs()
            val buffer = ByteArray(32 * 1024)
            FileInputStream(source).use { input ->
                FileOutputStream(dest).use { output ->
                    var read: Int
                    while (input.read(buffer).also { read = it } != -1) {
                        currentCoroutineContext().ensureActive()
                        output.write(buffer, 0, read)
                        onChunk(source.name, read.toLong(), false)
                    }
                    output.flush()
                }
            }
            dest.setLastModified(source.lastModified())
            onChunk(source.name, 0L, true)
        }
    }

    private fun countFiles(file: File): Int {
        if (file.isFile) return 1
        var count = 1
        val children = file.listFiles() ?: return count
        for (child in children) {
            count += countFiles(child)
        }
        return count
    }

    private fun isDescendant(parent: File, potentialChild: File): Boolean {
        val parentPath = parent.canonicalPath.trimEnd(File.separatorChar) + File.separator
        val childPath = potentialChild.canonicalPath
        return childPath == parent.canonicalPath || childPath.startsWith(parentPath)
    }

    private fun loadTrashEntries(): List<TrashEntry> {
        if (!trashIndexFile.exists()) return emptyList()
        return try {
            val array = JSONArray(trashIndexFile.readText())
            (0 until array.length()).mapNotNull { i ->
                val obj = array.optJSONObject(i) ?: return@mapNotNull null
                TrashEntry(
                    id = obj.getString("id"),
                    originalName = obj.getString("originalName"),
                    originalPath = obj.getString("originalPath"),
                    trashedPath = obj.getString("trashedPath"),
                    isDirectory = obj.optBoolean("isDirectory", false),
                    sizeBytes = obj.optLong("sizeBytes", 0L),
                    trashedAtMillis = obj.optLong("trashedAtMillis", 0L),
                    category = runCatching {
                        FileCategory.valueOf(obj.optString("category", FileCategory.OTHER.name))
                    }.getOrDefault(FileCategory.OTHER)
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveTrashEntries(entries: List<TrashEntry>) {
        val array = JSONArray()
        entries.forEach { entry ->
            array.put(
                JSONObject().apply {
                    put("id", entry.id)
                    put("originalName", entry.originalName)
                    put("originalPath", entry.originalPath)
                    put("trashedPath", entry.trashedPath)
                    put("isDirectory", entry.isDirectory)
                    put("sizeBytes", entry.sizeBytes)
                    put("trashedAtMillis", entry.trashedAtMillis)
                    put("category", entry.category.name)
                }
            )
        }
        trashIndexFile.writeText(array.toString())
    }
}

package com.nexvault.files.data.local

import android.webkit.MimeTypeMap
import com.nexvault.files.domain.model.BreadcrumbSegment
import com.nexvault.files.domain.model.FileCategory
import com.nexvault.files.domain.model.FileItem
import com.nexvault.files.domain.model.SortField
import com.nexvault.files.domain.model.SortOption
import com.nexvault.files.domain.model.StorageCategory
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.log10
import kotlin.math.pow

object FileUtils {

    private val imageExts = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "heif", "avif", "svg", "dng", "raw")
    private val videoExts = setOf("mp4", "mkv", "avi", "mov", "wmv", "flv", "webm", "m4v", "3gp", "ts")
    private val audioExts = setOf("mp3", "wav", "flac", "aac", "ogg", "m4a", "wma", "opus", "mid", "midi")
    private val wordExts = setOf("doc", "docx", "odt", "rtf")
    private val sheetExts = setOf("xls", "xlsx", "ods", "csv", "tsv")
    private val slideExts = setOf("ppt", "pptx", "odp")
    private val textExts = setOf("txt", "log", "md", "markdown", "ini", "cfg", "conf", "properties", "env", "nfo")
    private val codeExts = setOf(
        "kt", "kts", "java", "py", "js", "ts", "tsx", "jsx", "json", "xml", "yaml", "yml",
        "html", "htm", "css", "scss", "sql", "sh", "bash", "zsh", "c", "cpp", "h", "hpp",
        "rs", "go", "swift", "dart", "gradle", "toml", "rb", "php"
    )
    private val archiveExts = setOf("zip", "tar", "gz", "tgz", "bz2", "xz", "7z", "rar", "jar", "war", "aar")
    private val apkExts = setOf("apk", "apks", "xapk", "apkm")

    fun getExtension(name: String): String {
        val lower = name.lowercase(Locale.ROOT)
        if (lower.endsWith(".tar.gz")) return "tar.gz"
        if (lower.endsWith(".tar.bz2")) return "tar.bz2"
        val dot = lower.lastIndexOf('.')
        return if (dot > 0 && dot < lower.length - 1) lower.substring(dot + 1) else ""
    }

    fun classify(name: String, isDirectory: Boolean): FileCategory {
        if (isDirectory) return FileCategory.FOLDER
        val ext = getExtension(name)
        return when {
            ext == "pdf" -> FileCategory.PDF
            ext in imageExts -> FileCategory.IMAGE
            ext in videoExts -> FileCategory.VIDEO
            ext in audioExts -> FileCategory.AUDIO
            ext in wordExts -> FileCategory.WORD
            ext in sheetExts -> FileCategory.SPREADSHEET
            ext in slideExts -> FileCategory.PRESENTATION
            ext in codeExts -> FileCategory.CODE
            ext in textExts -> FileCategory.TEXT
            ext in archiveExts || ext == "tar.gz" || ext == "tar.bz2" -> FileCategory.ARCHIVE
            ext in apkExts -> FileCategory.APK
            ext == "nvault" -> FileCategory.VAULT
            else -> FileCategory.OTHER
        }
    }

    fun toStorageCategory(category: FileCategory): StorageCategory = when (category) {
        FileCategory.IMAGE -> StorageCategory.IMAGES
        FileCategory.VIDEO -> StorageCategory.VIDEOS
        FileCategory.AUDIO -> StorageCategory.AUDIO
        FileCategory.PDF, FileCategory.WORD, FileCategory.SPREADSHEET,
        FileCategory.PRESENTATION, FileCategory.TEXT, FileCategory.CODE -> StorageCategory.DOCUMENTS
        FileCategory.APK -> StorageCategory.APKS
        FileCategory.ARCHIVE -> StorageCategory.ARCHIVES
        else -> StorageCategory.SYSTEM_OTHER
    }

    fun getMimeType(name: String, isDirectory: Boolean = false): String {
        if (isDirectory) return "resource/folder"
        val ext = getExtension(name)
        if (ext == "tar.gz" || ext == "tgz") return "application/gzip"
        if (ext == "apk") return "application/vnd.android.package-archive"
        if (ext == "log" || ext == "md" || ext == "kt" || ext == "kts" || ext == "json" || ext == "yaml" || ext == "yml") {
            return "text/plain"
        }
        val mapped = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
        if (!mapped.isNullOrBlank()) return mapped
        return when (classify(name, false)) {
            FileCategory.IMAGE -> "image/*"
            FileCategory.VIDEO -> "video/*"
            FileCategory.AUDIO -> "audio/*"
            FileCategory.PDF -> "application/pdf"
            FileCategory.TEXT, FileCategory.CODE -> "text/plain"
            FileCategory.ARCHIVE -> "application/zip"
            else -> "application/octet-stream"
        }
    }

    fun File.toFileItem(): FileItem {
        val dir = isDirectory
        val children = if (dir) (list()?.size ?: 0) else 0
        val ext = if (dir) "" else getExtension(name)
        return FileItem(
            path = absolutePath,
            name = name,
            isDirectory = dir,
            sizeBytes = if (dir) 0L else length(),
            lastModifiedMillis = lastModified(),
            extension = ext,
            mimeType = getMimeType(name, dir),
            category = classify(name, dir),
            isHidden = name.startsWith("."),
            childCount = children,
            canRead = canRead(),
            canWrite = canWrite()
        )
    }

    fun sortItems(items: List<FileItem>, option: SortOption): List<FileItem> {
        val baseComparator: Comparator<FileItem> = when (option.field) {
            SortField.NAME -> compareBy { it.name.lowercase(Locale.ROOT) }
            SortField.DATE -> compareBy { it.lastModifiedMillis }
            SortField.SIZE -> compareBy { if (it.isDirectory) it.childCount.toLong() else it.sizeBytes }
            SortField.TYPE -> compareBy<FileItem> { it.extension.lowercase(Locale.ROOT) }
                .thenBy { it.name.lowercase(Locale.ROOT) }
        }
        val directed = if (option.ascending) baseComparator else baseComparator.reversed()
        return if (option.foldersFirst) {
            items.sortedWith(compareByDescending<FileItem> { it.isDirectory }.then(directed))
        } else {
            items.sortedWith(directed)
        }
    }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        val digitGroups = (log10(bytes.toDouble()) / log10(1024.0)).toInt().coerceIn(0, units.lastIndex)
        val value = bytes / 1024.0.pow(digitGroups.toDouble())
        return if (digitGroups == 0) {
            "$bytes B"
        } else {
            String.format(Locale.US, if (value >= 100) "%.0f %s" else "%.1f %s", value, units[digitGroups])
        }
    }

    fun formatSpeed(bytesPerSec: Long): String {
        if (bytesPerSec <= 0L) return "—"
        return "${formatBytes(bytesPerSec)}/s"
    }

    fun formatEta(seconds: Long?): String {
        if (seconds == null || seconds < 0L) return "—"
        return when {
            seconds < 60L -> "${seconds}s left"
            seconds < 3600L -> "${seconds / 60}m ${seconds % 60}s left"
            else -> "${seconds / 3600}h ${(seconds % 3600) / 60}m left"
        }
    }

    fun formatDate(millis: Long): String {
        if (millis <= 0L) return "—"
        return SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(millis))
    }

    fun formatDateTime(millis: Long): String {
        if (millis <= 0L) return "—"
        return SimpleDateFormat("MMM d, yyyy · HH:mm", Locale.getDefault()).format(Date(millis))
    }

    fun buildBreadcrumbs(path: String, rootPath: String): List<BreadcrumbSegment> {
        val normalizedRoot = File(rootPath).absolutePath.trimEnd('/')
        val normalizedPath = File(path).absolutePath.trimEnd('/')
        val segments = mutableListOf(BreadcrumbSegment("Storage", normalizedRoot))
        if (normalizedPath == normalizedRoot || !normalizedPath.startsWith(normalizedRoot)) {
            if (normalizedPath != normalizedRoot) {
                val file = File(normalizedPath)
                segments.add(BreadcrumbSegment(file.name.ifBlank { normalizedPath }, normalizedPath))
            }
            return segments
        }
        val relative = normalizedPath.removePrefix(normalizedRoot).trimStart('/')
        if (relative.isNotEmpty()) {
            var current = normalizedRoot
            for (part in relative.split('/')) {
                if (part.isBlank()) continue
                current = "$current/$part"
                segments.add(BreadcrumbSegment(part, current))
            }
        }
        return segments
    }

    fun resolveUniqueFile(directory: File, desiredName: String): File {
        var candidate = File(directory, desiredName)
        if (!candidate.exists()) return candidate
        val dot = desiredName.lastIndexOf('.')
        val base = if (dot > 0) desiredName.substring(0, dot) else desiredName
        val ext = if (dot > 0) desiredName.substring(dot) else ""
        var index = 1
        while (candidate.exists()) {
            candidate = File(directory, "$base ($index)$ext")
            index++
        }
        return candidate
    }

    /** Prevents Zip-Slip / Tar path traversal vulnerabilities. */
    fun safeChildFile(destDir: File, entryName: String): File {
        val canonicalDest = destDir.canonicalFile
        val outFile = File(canonicalDest, entryName).canonicalFile
        val destPrefix = canonicalDest.path.trimEnd(File.separatorChar) + File.separator
        if (outFile.path != canonicalDest.path && !outFile.path.startsWith(destPrefix)) {
            throw SecurityException("Blocked unsafe archive entry path: $entryName")
        }
        return outFile
    }

    fun isSafeName(name: String): Boolean {
        return name.isNotBlank() &&
            !name.contains('/') &&
            !name.contains('\\') &&
            name != "." &&
            name != ".." &&
            !name.contains('\u0000')
    }

    fun isArchiveFile(name: String): Boolean {
        val lower = name.lowercase(Locale.ROOT)
        return lower.endsWith(".zip") ||
            lower.endsWith(".tar") ||
            lower.endsWith(".tar.gz") ||
            lower.endsWith(".tgz") ||
            lower.endsWith(".gz")
    }

    fun isTextReadable(category: FileCategory, extension: String): Boolean {
        return category == FileCategory.TEXT ||
            category == FileCategory.CODE ||
            extension in textExts ||
            extension in codeExts ||
            extension == "csv" ||
            extension == "tsv"
    }

    fun directorySize(file: File): Long {
        if (!file.exists()) return 0L
        if (file.isFile) return file.length()
        var total = 0L
        val stack = ArrayDeque<File>()
        stack.add(file)
        while (stack.isNotEmpty()) {
            val current = stack.removeLast()
            val children = current.listFiles() ?: continue
            for (child in children) {
                if (child.isFile) total += child.length()
                else if (child.isDirectory) stack.add(child)
            }
        }
        return total
    }
}

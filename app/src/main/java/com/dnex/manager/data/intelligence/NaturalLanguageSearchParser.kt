package com.dnex.manager.data.intelligence

import com.dnex.manager.domain.model.DateRangeFilter
import com.dnex.manager.domain.model.FileTypeFilter
import com.dnex.manager.domain.model.SizeRangeFilter
import com.dnex.manager.domain.model.SmartGroup
import java.util.Locale

data class ParsedSmartQuery(
    val rawQuery: String,
    val keywordQuery: String,
    val typeFilter: FileTypeFilter? = null,
    val extensionHint: String? = null,
    val smartGroup: SmartGroup? = null,
    val minSizeBytes: Long? = null,
    val maxSizeBytes: Long? = null,
    val sizeFilter: SizeRangeFilter? = null,
    val dateFilter: DateRangeFilter? = null,
    val minAgeMillis: Long? = null,
    val folderHint: String? = null,
    val badges: List<String> = emptyList()
)

/**
 * Parses natural-language human queries such as:
 * - "large videos > 100mb"
 * - "pdf this week"
 * - "apk downloads"
 * - "old screenshots"
 * - "invoice"
 */
object NaturalLanguageSearchParser {

    private val sizeComparisonRegex = Regex("""([><]=?)\s*(\d+(?:\.\d+)?)\s*(kb|mb|gb|b)""", RegexOption.IGNORE_CASE)
    private val stopWords = setOf("in", "from", "on", "the", "my", "all", "files", "file", "find", "show", "with", "that", "are", "this", "last", "past")

    fun parse(input: String): ParsedSmartQuery {
        val raw = input.trim()
        if (raw.isEmpty()) return ParsedSmartQuery(rawQuery = "", keywordQuery = "")

        var working = raw.lowercase(Locale.ROOT)
        var typeFilter: FileTypeFilter? = null
        var extHint: String? = null
        var smartGroup: SmartGroup? = null
        var minSize: Long? = null
        var maxSize: Long? = null
        var sizeFilter: SizeRangeFilter? = null
        var dateFilter: DateRangeFilter? = null
        var minAge: Long? = null
        var folderHint: String? = null
        val badges = mutableListOf<String>()

        // Size comparison e.g. "> 100mb"
        sizeComparisonRegex.find(working)?.let { match ->
            val op = match.groupValues[1]
            val num = match.groupValues[2].toDoubleOrNull() ?: 0.0
            val unit = match.groupValues[3].lowercase(Locale.ROOT)
            val multiplier = when (unit) {
                "gb" -> 1024L * 1024L * 1024L
                "mb" -> 1024L * 1024L
                "kb" -> 1024L
                else -> 1L
            }
            val bytes = (num * multiplier).toLong()
            if (op.startsWith(">")) {
                minSize = bytes
                badges.add("> ${match.groupValues[2]}${unit.uppercase(Locale.ROOT)}")
            } else {
                maxSize = bytes
                badges.add("< ${match.groupValues[2]}${unit.uppercase(Locale.ROOT)}")
            }
            working = working.replace(match.value, " ")
        }

        // Size adjectives
        if (working.contains("large") || working.contains("big") || working.contains("huge")) {
            if (minSize == null) {
                minSize = 50L * 1024L * 1024L
                sizeFilter = SizeRangeFilter.LARGE
                badges.add("Large (>50 MB)")
            }
            working = working.replace(Regex("""\b(large|big|huge)\b"""), " ")
        } else if (working.contains("tiny") || working.contains("small")) {
            if (maxSize == null) {
                maxSize = 1024L * 1024L
                sizeFilter = SizeRangeFilter.TINY
                badges.add("Small (<1 MB)")
            }
            working = working.replace(Regex("""\b(tiny|small)\b"""), " ")
        }

        // Date windows
        when {
            working.contains("today") || working.contains("24h") -> {
                dateFilter = DateRangeFilter.TODAY
                badges.add("Today")
                working = working.replace(Regex("""\b(today|24h)\b"""), " ")
            }
            working.contains("this week") || working.contains("last week") || working.contains("week") -> {
                dateFilter = DateRangeFilter.WEEK
                badges.add("This week")
                working = working.replace(Regex("""\b(this week|last week|week)\b"""), " ")
            }
            working.contains("this month") || working.contains("month") -> {
                dateFilter = DateRangeFilter.MONTH
                badges.add("This month")
                working = working.replace(Regex("""\b(this month|month)\b"""), " ")
            }
            working.contains("old") || working.contains("older") -> {
                minAge = 90L * 24L * 60L * 60L * 1000L
                badges.add("Older than 90d")
                working = working.replace(Regex("""\b(old|older)\b"""), " ")
            }
        }

        // Folder hints
        when {
            working.contains("downloads") || working.contains("download") -> {
                folderHint = "download"
                badges.add("In Downloads")
                working = working.replace(Regex("""\bdownloads?\b"""), " ")
            }
            working.contains("whatsapp") -> {
                smartGroup = SmartGroup.MESSAGING_MEDIA
                folderHint = "whatsapp"
                badges.add("WhatsApp")
                working = working.replace(Regex("""\bwhatsapp\b"""), " ")
            }
            working.contains("telegram") -> {
                smartGroup = SmartGroup.MESSAGING_MEDIA
                folderHint = "telegram"
                badges.add("Telegram")
                working = working.replace(Regex("""\btelegram\b"""), " ")
            }
        }

        // Smart groups & File types
        when {
            working.contains("invoice") || working.contains("receipt") || working.contains("bank slip") -> {
                smartGroup = SmartGroup.INVOICES
                badges.add("Invoices & Receipts")
            }
            working.contains("screenshot") -> {
                smartGroup = SmartGroup.SCREENSHOTS
                typeFilter = FileTypeFilter.IMAGES
                badges.add("Screenshots")
                working = working.replace(Regex("""\bscreenshots?\b"""), " ")
            }
            working.contains("pdf") -> {
                extHint = "pdf"
                typeFilter = FileTypeFilter.DOCUMENTS
                badges.add("PDF")
                working = working.replace(Regex("""\bpdfs?\b"""), " ")
            }
            working.contains("apk") -> {
                typeFilter = FileTypeFilter.APKS
                smartGroup = SmartGroup.APK_INSTALLERS
                badges.add("APKs")
                working = working.replace(Regex("""\bapks?\b"""), " ")
            }
            working.contains("video") || working.contains("movie") -> {
                typeFilter = FileTypeFilter.VIDEOS
                badges.add("Videos")
                working = working.replace(Regex("""\b(videos?|movies?)\b"""), " ")
            }
            working.contains("image") || working.contains("photo") || working.contains("picture") -> {
                typeFilter = FileTypeFilter.IMAGES
                badges.add("Images")
                working = working.replace(Regex("""\b(images?|photos?|pictures?)\b"""), " ")
            }
            working.contains("audio") || working.contains("music") || working.contains("song") -> {
                typeFilter = FileTypeFilter.AUDIO
                badges.add("Audio")
                working = working.replace(Regex("""\b(audio|music|songs?)\b"""), " ")
            }
            working.contains("archive") || working.contains("zip") -> {
                typeFilter = FileTypeFilter.ARCHIVES
                badges.add("Archives")
                working = working.replace(Regex("""\b(archives?|zips?)\b"""), " ")
            }
            working.contains("code") || working.contains("script") -> {
                typeFilter = FileTypeFilter.CODE
                badges.add("Code")
                working = working.replace(Regex("""\b(code|scripts?)\b"""), " ")
            }
            working.contains("doc") -> {
                typeFilter = FileTypeFilter.DOCUMENTS
                badges.add("Docs")
                working = working.replace(Regex("""\bdocs?\b"""), " ")
            }
        }

        val remainingTokens = working
            .split(Regex("""\s+"""))
            .map { it.trim() }
            .filter { it.isNotEmpty() && it !in stopWords }

        return ParsedSmartQuery(
            rawQuery = raw,
            keywordQuery = remainingTokens.joinToString(" "),
            typeFilter = typeFilter,
            extensionHint = extHint,
            smartGroup = smartGroup,
            minSizeBytes = minSize,
            maxSizeBytes = maxSize,
            sizeFilter = sizeFilter,
            dateFilter = dateFilter,
            minAgeMillis = minAge,
            folderHint = folderHint,
            badges = badges
        )
    }
}

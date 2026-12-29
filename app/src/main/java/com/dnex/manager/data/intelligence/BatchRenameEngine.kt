package com.dnex.manager.data.intelligence

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class BatchRenameRule(
    val prefix: String = "",
    val suffix: String = "",
    val findText: String = "",
    val replaceText: String = "",
    val useSequential: Boolean = false,
    val startNumber: Int = 1,
    val numberPadding: Int = 3,
    val prependDateStamp: Boolean = false,
    val cleanFilename: Boolean = false
)

data class RenamePreviewItem(
    val originalPath: String,
    val originalName: String,
    val newName: String,
    val hasChanged: Boolean
)

/**
 * Pure-Kotlin live-preview batch rename engine supporting Prefix/Suffix,
 * Find & Replace, Sequential Numbering, Date Stamp, and Clean Filename formatting.
 */
object BatchRenameEngine {

    private val messySeparatorRegex = Regex("""[_\-\.]{2,}|\s{2,}""")
    private val unsafeCharsRegex = Regex("""[^\p{L}\p{N}\s\-_().,]""")

    fun preview(
        files: List<Pair<String, String>>,
        rule: BatchRenameRule,
        dateMillis: Long = System.currentTimeMillis()
    ): List<RenamePreviewItem> {
        val dateStamp = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(dateMillis))
        val usedNames = mutableSetOf<String>()

        return files.mapIndexed { index, (path, originalName) ->
            val dotIndex = originalName.lastIndexOf('.')
            val hasExt = dotIndex > 0 && dotIndex < originalName.length - 1
            var base = if (hasExt) originalName.substring(0, dotIndex) else originalName
            val ext = if (hasExt) originalName.substring(dotIndex) else ""

            if (rule.findText.isNotEmpty()) {
                base = base.replace(rule.findText, rule.replaceText, ignoreCase = false)
            }

            if (rule.cleanFilename) {
                base = base
                    .replace('_', ' ')
                    .replace(unsafeCharsRegex, "")
                    .replace(messySeparatorRegex, " ")
                    .trim()
                    .ifBlank { "File" }
            }

            if (rule.prefix.isNotEmpty()) {
                base = "${rule.prefix}$base"
            }

            if (rule.prependDateStamp) {
                base = "${dateStamp}_$base"
            }

            if (rule.useSequential) {
                val num = (rule.startNumber + index).toString().padStart(rule.numberPadding.coerceIn(1, 6), '0')
                base = "${base}_$num"
            }

            if (rule.suffix.isNotEmpty()) {
                base = "$base${rule.suffix}"
            }

            var candidate = "$base$ext".trim().ifBlank { originalName }
            if (candidate in usedNames) {
                var dup = 1
                while ("${base}_($dup)$ext" in usedNames) dup++
                candidate = "${base}_($dup)$ext"
            }
            usedNames.add(candidate)

            RenamePreviewItem(
                originalPath = path,
                originalName = originalName,
                newName = candidate,
                hasChanged = candidate != originalName
            )
        }
    }
}

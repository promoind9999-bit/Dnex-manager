package com.nexvault.files.domain.model

enum class FileTypeFilter(val label: String) {
    ALL("All"),
    FOLDERS("Folders"),
    IMAGES("Images"),
    VIDEOS("Videos"),
    AUDIO("Audio"),
    DOCUMENTS("Docs"),
    ARCHIVES("Archives"),
    APKS("APKs"),
    CODE("Code")
}

enum class SizeRangeFilter(val label: String, val minBytes: Long, val maxBytes: Long) {
    ANY("Any size", 0L, Long.MAX_VALUE),
    TINY("< 100 KB", 0L, 100L * 1024L),
    SMALL("100 KB – 5 MB", 100L * 1024L, 5L * 1024L * 1024L),
    MEDIUM("5 MB – 100 MB", 5L * 1024L * 1024L, 100L * 1024L * 1024L),
    LARGE("> 100 MB", 100L * 1024L * 1024L, Long.MAX_VALUE)
}

enum class DateRangeFilter(val label: String, val maxAgeMillis: Long?) {
    ANY("Any time", null),
    TODAY("24 hours", 24L * 60L * 60L * 1000L),
    WEEK("7 days", 7L * 24L * 60L * 60L * 1000L),
    MONTH("30 days", 30L * 24L * 60L * 60L * 1000L),
    YEAR("1 year", 365L * 24L * 60L * 60L * 1000L)
}

data class SearchCriteria(
    val query: String = "",
    val typeFilter: FileTypeFilter = FileTypeFilter.ALL,
    val extensionFilter: String = "",
    val sizeFilter: SizeRangeFilter = SizeRangeFilter.ANY,
    val dateFilter: DateRangeFilter = DateRangeFilter.ANY,
    val includeHidden: Boolean = false
)

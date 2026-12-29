package com.dnex.manager.domain.model

import java.util.UUID

enum class FileCategory {
    FOLDER,
    IMAGE,
    VIDEO,
    AUDIO,
    PDF,
    WORD,
    SPREADSHEET,
    PRESENTATION,
    TEXT,
    CODE,
    ARCHIVE,
    APK,
    VAULT,
    OTHER
}

enum class SortField(val label: String) {
    NAME("Name"),
    DATE("Date modified"),
    SIZE("Size"),
    TYPE("Type")
}

data class SortOption(
    val field: SortField = SortField.NAME,
    val ascending: Boolean = true,
    val foldersFirst: Boolean = true
)

enum class ViewMode(val label: String) {
    LIST("List"),
    GRID("Grid"),
    COMPACT("Compact")
}

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    AMOLED_DARK("AMOLED Dark")
}

enum class ThemePreset(
    val label: String,
    val subtitle: String,
    val previewPrimaryHex: Long,
    val previewBgHex: Long,
    val isDark: Boolean
) {
    EXECUTIVE_SLATE(
        label = "Executive Slate",
        subtitle = "Navy & Electric Blue",
        previewPrimaryHex = 0xFF2563EB,
        previewBgHex = 0xFF0F172A,
        isDark = false
    ),
    OBSIDIAN_GOLD(
        label = "Obsidian Gold",
        subtitle = "Ultra-luxury Champagne Gold",
        previewPrimaryHex = 0xFFD4AF37,
        previewBgHex = 0xFF0B0D12,
        isDark = true
    ),
    PEARL_LIGHT(
        label = "Pearl Light",
        subtitle = "Bright minimal iOS-grade white",
        previewPrimaryHex = 0xFF1D4ED8,
        previewBgHex = 0xFFF5F6F8,
        isDark = false
    ),
    AMOLED_MIDNIGHT(
        label = "AMOLED Midnight",
        subtitle = "True #000000 power saver",
        previewPrimaryHex = 0xFF3B82F6,
        previewBgHex = 0xFF000000,
        isDark = true
    )
}

enum class AppLanguage(val code: String, val nativeLabel: String) {
    ENGLISH("en", "English"),
    SINHALA("si", "සිංහල")
}

data class FileItem(
    val path: String,
    val name: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val lastModifiedMillis: Long,
    val extension: String,
    val mimeType: String,
    val category: FileCategory,
    val isHidden: Boolean = false,
    val childCount: Int = 0,
    val canRead: Boolean = true,
    val canWrite: Boolean = true,
    val isSafUri: Boolean = false
)

data class BreadcrumbSegment(
    val label: String,
    val path: String
)

data class FileTab(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val path: String,
    val isSaf: Boolean = false,
    val historyBack: List<String> = emptyList(),
    val historyForward: List<String> = emptyList()
)

data class PinnedFolder(
    val name: String,
    val path: String,
    val accentHex: Long = 0xFF2563EB
)

enum class ClipboardAction {
    COPY,
    MOVE
}

data class FileClipboard(
    val action: ClipboardAction,
    val items: List<FileItem>
)

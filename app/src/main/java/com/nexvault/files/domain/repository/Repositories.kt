package com.nexvault.files.domain.repository

import com.nexvault.files.domain.model.ArchiveFormat
import com.nexvault.files.domain.model.ApkInfo
import com.nexvault.files.domain.model.FileItem
import com.nexvault.files.domain.model.PinnedFolder
import com.nexvault.files.domain.model.SearchCriteria
import com.nexvault.files.domain.model.SmartCleanupReport
import com.nexvault.files.domain.model.SortOption
import com.nexvault.files.domain.model.StorageSummary
import com.nexvault.files.domain.model.ThemeMode
import com.nexvault.files.domain.model.TrashEntry
import com.nexvault.files.domain.model.VaultEntry
import com.nexvault.files.domain.model.ViewMode
import kotlinx.coroutines.flow.Flow
import java.io.File

interface FileRepository {
    fun getPrimaryStorageRoot(): File
    fun getAvailableStorageRoots(): List<File>
    suspend fun listDirectory(
        path: String,
        sortOption: SortOption = SortOption(),
        showHidden: Boolean = false
    ): Result<List<FileItem>>

    suspend fun listSafDirectory(
        treeUriString: String,
        sortOption: SortOption = SortOption(),
        showHidden: Boolean = false
    ): Result<List<FileItem>>

    suspend fun createFolder(parentPath: String, name: String): Result<FileItem>
    suspend fun createFile(parentPath: String, name: String, initialContent: String = ""): Result<FileItem>
    suspend fun rename(path: String, newName: String): Result<FileItem>
    suspend fun copy(
        sources: List<String>,
        destinationDir: String,
        onProgress: (itemName: String, processedItems: Int, totalItems: Int, processedBytes: Long, totalBytes: Long) -> Unit = { _, _, _, _, _ -> }
    ): Result<Int>

    suspend fun move(
        sources: List<String>,
        destinationDir: String,
        onProgress: (itemName: String, processedItems: Int, totalItems: Int, processedBytes: Long, totalBytes: Long) -> Unit = { _, _, _, _, _ -> }
    ): Result<Int>

    suspend fun deletePermanently(
        paths: List<String>,
        onProgress: (itemName: String, processedItems: Int, totalItems: Int) -> Unit = { _, _, _ -> }
    ): Result<Int>

    suspend fun moveToTrash(paths: List<String>): Result<Int>
    suspend fun listTrash(): List<TrashEntry>
    suspend fun restoreFromTrash(entries: List<TrashEntry>): Result<Int>
    suspend fun deleteFromTrash(entries: List<TrashEntry>): Result<Int>
    suspend fun emptyTrash(): Result<Int>

    suspend fun getRecentFiles(limit: Int = 20): List<FileItem>
    suspend fun analyzeStorage(): StorageSummary
    suspend fun scanSmartCleanup(): SmartCleanupReport
    fun search(rootPath: String, criteria: SearchCriteria): Flow<List<FileItem>>
}

interface ArchiveRepository {
    suspend fun compress(
        sources: List<String>,
        destinationArchivePath: String,
        format: ArchiveFormat,
        onProgress: (itemName: String, processedItems: Int, totalItems: Int, processedBytes: Long, totalBytes: Long) -> Unit = { _, _, _, _, _ -> }
    ): Result<File>

    suspend fun extract(
        archivePath: String,
        destinationDir: String,
        onProgress: (itemName: String, processedItems: Int, totalItems: Int, processedBytes: Long, totalBytes: Long) -> Unit = { _, _, _, _, _ -> }
    ): Result<File>

    suspend fun listArchiveEntries(archivePath: String): Result<List<String>>
}

interface VaultRepository {
    fun isVaultInitialized(): Boolean
    fun isUnlocked(): Flow<Boolean>
    suspend fun setupPin(pin: String): Result<Unit>
    suspend fun unlock(pin: String): Result<Boolean>
    fun lock()
    suspend fun listEntries(): List<VaultEntry>
    suspend fun importAndEncrypt(
        sourcePaths: List<String>,
        deleteOriginal: Boolean,
        onProgress: (itemName: String, processedItems: Int, totalItems: Int, processedBytes: Long, totalBytes: Long) -> Unit = { _, _, _, _, _ -> }
    ): Result<Int>
    suspend fun exportAndDecrypt(
        entries: List<VaultEntry>,
        destinationDir: String,
        deleteFromVault: Boolean
    ): Result<Int>
    suspend fun decryptToTempFile(entry: VaultEntry): Result<File>
    suspend fun deleteEntries(entries: List<VaultEntry>): Result<Int>
    fun clearTempDecryptedFiles()
}

interface PreferencesRepository {
    val themeMode: Flow<ThemeMode>
    val viewMode: Flow<ViewMode>
    val sortOption: Flow<SortOption>
    val showHiddenFiles: Flow<Boolean>
    val pinnedFolders: Flow<List<PinnedFolder>>
    val safTreeUri: Flow<String?>
    val onboardingDismissed: Flow<Boolean>
    val useTrashByDefault: Flow<Boolean>

    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun setViewMode(mode: ViewMode)
    suspend fun setSortOption(option: SortOption)
    suspend fun setShowHiddenFiles(show: Boolean)
    suspend fun addPinnedFolder(folder: PinnedFolder)
    suspend fun removePinnedFolder(path: String)
    suspend fun setSafTreeUri(uri: String?)
    suspend fun setOnboardingDismissed(dismissed: Boolean)
    suspend fun setUseTrashByDefault(useTrash: Boolean)
}

interface ViewerRepository {
    suspend fun readTextFile(path: String, maxBytes: Long = 2L * 1024L * 1024L): Result<Pair<String, Boolean>>
    suspend fun inspectApk(path: String): Result<ApkInfo>
    suspend fun computeSha256(path: String): String
}

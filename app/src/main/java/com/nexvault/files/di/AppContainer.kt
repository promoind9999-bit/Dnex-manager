package com.nexvault.files.di

import android.content.Context
import com.nexvault.files.data.cache.ThumbnailCache
import com.nexvault.files.data.local.FileOperationQueue
import com.nexvault.files.data.repository.DataStorePreferencesRepository
import com.nexvault.files.data.repository.EncryptedVaultRepository
import com.nexvault.files.data.repository.LocalArchiveRepository
import com.nexvault.files.data.repository.LocalFileRepository
import com.nexvault.files.data.repository.LocalViewerRepository
import com.nexvault.files.domain.repository.ArchiveRepository
import com.nexvault.files.domain.repository.FileRepository
import com.nexvault.files.domain.repository.PreferencesRepository
import com.nexvault.files.domain.repository.VaultRepository
import com.nexvault.files.domain.repository.ViewerRepository

/**
 * Clean manual dependency injection container scoped to Application lifecycle.
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val thumbnailCache: ThumbnailCache by lazy { ThumbnailCache(appContext) }
    val operationQueue: FileOperationQueue by lazy { FileOperationQueue(appContext) }
    val fileRepository: FileRepository by lazy { LocalFileRepository(appContext) }
    val archiveRepository: ArchiveRepository by lazy { LocalArchiveRepository() }
    val vaultRepository: VaultRepository by lazy { EncryptedVaultRepository(appContext) }
    val preferencesRepository: PreferencesRepository by lazy { DataStorePreferencesRepository(appContext) }
    val viewerRepository: ViewerRepository by lazy { LocalViewerRepository(appContext) }
}

package com.dnex.manager.di

import android.content.Context
import com.dnex.manager.data.cache.ThumbnailCache
import com.dnex.manager.data.db.DnexDatabase
import com.dnex.manager.data.local.FileOperationQueue
import com.dnex.manager.data.media.MediaPlaybackManager
import com.dnex.manager.data.repository.DataStorePreferencesRepository
import com.dnex.manager.data.repository.EncryptedVaultRepository
import com.dnex.manager.data.repository.LocalArchiveRepository
import com.dnex.manager.data.repository.LocalFileRepository
import com.dnex.manager.data.repository.LocalViewerRepository
import com.dnex.manager.domain.repository.ArchiveRepository
import com.dnex.manager.domain.repository.FileRepository
import com.dnex.manager.domain.repository.PreferencesRepository
import com.dnex.manager.domain.repository.VaultRepository
import com.dnex.manager.domain.repository.ViewerRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Clean manual dependency injection container scoped to Application lifecycle.
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val initScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database: DnexDatabase by lazy { DnexDatabase.getInstance(appContext) }
    val thumbnailCache: ThumbnailCache by lazy { ThumbnailCache(appContext) }
    val operationQueue: FileOperationQueue by lazy { FileOperationQueue(appContext) }
    val mediaPlaybackManager: MediaPlaybackManager by lazy { MediaPlaybackManager(appContext) }
    val fileRepository: FileRepository by lazy { LocalFileRepository(appContext) }
    val archiveRepository: ArchiveRepository by lazy { LocalArchiveRepository() }
    val vaultRepository: VaultRepository by lazy { EncryptedVaultRepository(appContext) }
    val preferencesRepository: PreferencesRepository by lazy { DataStorePreferencesRepository(appContext) }
    val viewerRepository: ViewerRepository by lazy { LocalViewerRepository(appContext) }

    init {
        initScope.launch {
            runCatching {
                val dao = database.dnexDao()
                if (dao.tagCount() == 0) {
                    dao.insertTags(DnexDatabase.defaultTags)
                }
            }
        }
    }
}

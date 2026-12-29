package com.nexvault.files

import android.app.Application
import com.nexvault.files.di.AppContainer

class NexVaultApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }

    override fun onLowMemory() {
        super.onLowMemory()
        container.thumbnailCache.evictAll()
    }
}

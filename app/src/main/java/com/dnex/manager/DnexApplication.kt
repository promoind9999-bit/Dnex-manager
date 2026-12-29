package com.dnex.manager

import android.app.Application
import com.dnex.manager.di.AppContainer

class DnexApplication : Application() {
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

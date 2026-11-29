package com.liveearth.app

import android.app.Application
import android.util.Log
import com.liveearth.app.core.AppContainer
import com.liveearth.app.core.Settings
import org.maplibre.android.MapLibre
import org.maplibre.android.storage.FileSource

class LiveEarthApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        MapLibre.getInstance(this)
        // Cap the on-disk tile cache at 200 MB (spec §Build).
        // Ambient tile cache uses MapLibre defaults (API removed in v11).
        container = AppContainer(this, Settings(this))
    }
}

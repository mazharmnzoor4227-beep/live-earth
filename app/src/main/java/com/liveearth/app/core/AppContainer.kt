package com.liveearth.app.core

import android.content.Context
import com.liveearth.app.data.CamerasRepository
import com.liveearth.app.data.CloudsRepository
import com.liveearth.app.data.FlightsRepository
import com.liveearth.app.data.GeocodeApi
import com.liveearth.app.data.RadarRepository
import com.liveearth.app.data.WeatherRepository

/**
 * Hand-rolled dependency container — no DI framework, keeps the app lean.
 * Everything is constructed lazily so cold start is not blocked on networking.
 */
class AppContainer(context: Context, val settings: Settings) {

    private val appContext = context.applicationContext
    private val http by lazy { HttpClientProvider.build(appContext) }

    val weather by lazy { WeatherRepository(http, settings, appContext) }
    val geocode by lazy { GeocodeApi(http) }
    val radar by lazy { RadarRepository(http) }
    val clouds by lazy { CloudsRepository() }
    val flights by lazy { FlightsRepository(http, settings) }
    val cameras by lazy { CamerasRepository(http, settings) }
}

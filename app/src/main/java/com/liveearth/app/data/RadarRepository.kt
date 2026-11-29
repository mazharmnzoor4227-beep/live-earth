package com.liveearth.app.data

import com.liveearth.app.core.AppJson
import com.liveearth.app.core.getJson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * RainViewer — free global rain radar tiles (https://www.rainviewer.com/api.html).
 * Returns the last ~2 h of frames plus a short nowcast. Tiles are colour PNGs;
 * a tile URL is {host}{path}/256/{z}/{x}/{y}/2/1_1.png (or /color/... depending
 * on version — we use the 256-colour scheme documented for the public API).
 */
class RadarRepository(private val http: OkHttpClient) {

    suspend fun fetchPlayback(): Result<RadarPlayback> = withContext(Dispatchers.IO) {
        try {
            val resp = AppJson.decodeFromString(
                RainViewerResponse.serializer(),
                http.getJson("https://api.rainviewer.com/public/weather-maps.json")
            )
            val host = resp.host
            val frames = buildList {
                resp.radar.past.forEach { add(RadarFrame(it.path, it.time, isNowcast = false)) }
                resp.radar.nowcast.forEach { add(RadarFrame(it.path, it.time, isNowcast = true)) }
            }
            if (frames.isEmpty()) return@withContext Result.failure(IllegalStateException("No radar frames"))
            Result.success(RadarPlayback(host, frames, System.currentTimeMillis()))
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    fun tileUrl(playback: RadarPlayback, frame: RadarFrame, z: Int, x: Int, y: Int): String =
        "${playback.host}${frame.path}/256/$z/$x/$y/2/1_1.png"

    fun frameTimeLabel(frame: RadarFrame): String {
        val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())
        fmt.timeZone = TimeZone.getDefault()
        return fmt.format(Date(frame.epochSec * 1000))
    }
}

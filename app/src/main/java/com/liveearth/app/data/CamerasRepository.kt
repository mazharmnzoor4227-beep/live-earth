package com.liveearth.app.data

import com.liveearth.app.core.AppJson
import com.liveearth.app.core.Settings
import com.liveearth.app.core.getJson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Public traffic cameras from two optional free sources (spec §1, hard legal
 * rule in §4: ONLY feeds the owner publishes publicly — never private cameras):
 *
 *  - Windy Webcams API v3 (free personal key): global webcams with previews.
 *  - TfL JamCams (free app_key): London traffic cameras with stills/video.
 *
 * With no key configured the UI opens Settings with an explanation instead of
 * showing fake feeds.
 */
class CamerasRepository(
    private val http: OkHttpClient,
    private val settings: Settings,
) {
    private val json = AppJson
    private val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault())

    val hasAnySource: Boolean get() = settings.hasWindyKey || settings.hasTflKey

    suspend fun fetchNearby(lat: Double, lon: Double, radiusKm: Int = 75): Result<List<CameraFeed>> =
        withContext(Dispatchers.IO) {
            val feeds = mutableListOf<CameraFeed>()
            val errors = mutableListOf<Throwable>()

            val windy = async {
                if (settings.hasWindyKey) runCatching { windyNearby(lat, lon, radiusKm) }
                    .onFailure { errors.add(it) }.getOrElse { emptyList() } else emptyList()
            }
            val tfl = async {
                if (settings.hasTflKey) runCatching { tflJamCams() }
                    .onFailure { errors.add(it) }.getOrElse { emptyList() } else emptyList()
            }
            feeds += windy.await()
            feeds += tfl.await()

            if (feeds.isEmpty() && errors.isNotEmpty()) Result.failure(errors.first())
            else Result.success(feeds.distinctBy { it.id }.take(120))
        }

    private fun windyNearby(lat: Double, lon: Double, radiusKm: Int): List<CameraFeed> {
        val url = "https://api.windy.com/webcams/api/v3/webcams" +
            "?limit=50&nearby=$lat,$lon,$radiusKm&include=images,location"
        val raw = http.getJson(url, mapOf("x-windy-api-key" to settings.windyKey))
        val resp = json.decodeFromString(WindyResponse.serializer(), raw)
        val now = System.currentTimeMillis()
        return resp.webcams.orEmpty().mapNotNull { w ->
            val la = w.location?.latitude ?: return@mapNotNull null
            val lo = w.location?.longitude ?: return@mapNotNull null
            val image = w.images?.current?.preview ?: return@mapNotNull null
            CameraFeed(
                id = w.webcamId ?: return@mapNotNull null,
                title = w.title ?: "Webcam",
                city = w.location.city ?: w.location.country ?: "",
                lat = la,
                lon = lo,
                imageUrl = image,
                playerUrl = w.player?.day?.embed ?: w.player?.day?.live,
                source = CameraSource.WINDY,
                updatedAtMillis = now,
            )
        }
    }

    private fun tflJamCams(): List<CameraFeed> {
        val url = "https://api.tfl.gov.uk/Place/Type/JamCam" +
            (if (settings.hasTflKey) "?app_key=${settings.tflAppKey}" else "")
        val raw = http.getJson(url)
        val places = json.decodeFromString(ListSerializerCompat.tflPlaceList, raw)
        val now = System.currentTimeMillis()
        return places.mapNotNull { p ->
            val props = p.additionalProperties.orEmpty()
            val media = props.firstOrNull { it.key == "imageUrl" || it.key == "videoUrl" }?.value
                ?: return@mapNotNull null
            CameraFeed(
                id = p.id,
                title = p.name.removePrefix("JamCams: ").ifBlank { "TfL camera" },
                city = "London",
                lat = p.lat,
                lon = p.lon,
                imageUrl = media,
                playerUrl = props.firstOrNull { it.key == "videoUrl" }?.value,
                source = CameraSource.TFL,
                updatedAtMillis = now,
            )
        }
    }

    fun updatedLabel(feed: CameraFeed): String = "Updated ${timeFmt.format(Date(feed.updatedAtMillis))}"
}

/** Small helper to avoid a second @Serializable wrapper for a bare list. */
private object ListSerializerCompat {
    val tflPlaceList = kotlinx.serialization.builtins.ListSerializer(TflPlace.serializer())
}

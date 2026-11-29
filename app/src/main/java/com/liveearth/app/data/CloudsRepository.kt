package com.liveearth.app.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin

/**
 * NASA GIBS cloud imagery (https://gibs.earthdata.nasa.gov, WMTS EPSG:3857).
 *
 * Layer selection by solar position at the map centre (spec v3): corrected
 * reflectance during local daytime, the Day/Night Band at night.
 *
 * Honest latency: GIBS near-real-time products lag UTC by roughly 40–120 min
 * depending on satellite pass, so we request the most recent 10-minute slot
 * that is safely published and label the frame time in the UI. Satellite
 * imagery is photography, never labelled "live" (spec §4).
 */
class CloudsRepository {

    fun layerFor(lat: Double, lon: Double, now: Long = System.currentTimeMillis()): CloudLayer {
        val day = isDaylight(lat, lon, now)
        val frame = latestPublishedSlot(now)
        val id = if (day) DAY_LAYER else NIGHT_LAYER
        val ext = if (day) "jpg" else "png"
        return CloudLayer(
            id = id,
            tileUrlTemplate =
                "https://gibs.earthdata.nasa.gov/wmts/epsg3857/best/$id/default/" +
                    "$frame/GoogleMapsCompatible_Level9/{z}/{y}/{x}.$ext",
            frameTimeLabel = utcLabel(frame),
            latencyNote = "Satellite pass · ~40–120 min behind real time",
        )
    }

    /** GIBS publishes 10-minute slots; step back 90 min to stay safely published. */
    private fun latestPublishedSlot(now: Long): String {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        cal.timeInMillis = now - PUBLISH_LAG_MILLIS
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        cal.set(Calendar.MINUTE, cal.get(Calendar.MINUTE) - cal.get(Calendar.MINUTE) % 10)
        return SimpleDateFormat("yyyy-MM-dd'T'HH:mm'Z'", Locale.US).format(cal.time)
    }

    private fun utcLabel(slot: String): String =
        slot.removeSuffix("Z").replace('T', ' ').plus(" UTC")

    /** Sunrise equation approximation: solar elevation > -6° (civil twilight). */
    private fun isDaylight(latDeg: Double, lonDeg: Double, millis: Long): Boolean {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = millis }
        val dayOfYear = cal.get(Calendar.DAY_OF_YEAR)
        val hourUtc = cal.get(Calendar.HOUR_OF_DAY) + cal.get(Calendar.MINUTE) / 60.0

        val lat = Math.toRadians(latDeg)
        val decl = Math.toRadians(-23.44 * cos(2 * Math.PI * (dayOfYear + 10) / 365.0))
        val eqTime = 60.0 * (-0.17 * sin(2 * Math.PI * (dayOfYear - 80) / 365.0)
            - 0.13 * cos(2 * Math.PI * (dayOfYear - 8) / 365.0)) // minutes
        val solarHour = (hourUtc * 60 + lonDeg * 4 + eqTime) / 60.0 - 12.0
        val cosH = cos(Math.toRadians(solarHour * 15.0))
        val sinAlt = sin(lat) * sin(decl) + cos(lat) * cos(decl) * cosH
        val altDeg = Math.toDegrees(asin(sinAlt.coerceIn(-1.0, 1.0)))
        return altDeg > -6.0
    }

    companion object {
        private const val DAY_LAYER = "MODIS_Terra_CorrectedReflectance_TrueColor"
        private const val NIGHT_LAYER = "VIIRS_SNPP_DayNightBand_ENCC"
        private const val PUBLISH_LAG_MILLIS = 90L * 60 * 1000

        fun attribution(): String = "© NASA GIBS"
    }
}

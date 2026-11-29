package com.liveearth.app.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive

// ---------------------------------------------------------------------------
// Open-Meteo forecast
// ---------------------------------------------------------------------------

@Serializable
data class OmCurrent(
    @SerialName("temperature_2m") val temperature: Double = Double.NaN,
    @SerialName("relative_humidity_2m") val humidity: Int? = null,
    @SerialName("apparent_temperature") val feelsLike: Double = Double.NaN,
    @SerialName("is_day") val isDay: Int = 1,
    @SerialName("weather_code") val weatherCode: Int = 0,
    @SerialName("wind_speed_10m") val windKmh: Double = 0.0,
    @SerialName("wind_direction_10m") val windDir: Double? = null,
    @SerialName("surface_pressure") val pressure: Double? = null,
)

@Serializable
data class OmHourly(
    val time: List<String> = emptyList(),
    @SerialName("temperature_2m") val temperature: List<Double> = emptyList(),
    @SerialName("precipitation_probability") val precipChance: List<Int?> = emptyList(),
    @SerialName("weather_code") val weatherCode: List<Int> = emptyList(),
)

@Serializable
data class OmDaily(
    val time: List<String> = emptyList(),
    @SerialName("weather_code") val weatherCode: List<Int> = emptyList(),
    @SerialName("temperature_2m_max") val tMax: List<Double> = emptyList(),
    @SerialName("temperature_2m_min") val tMin: List<Double> = emptyList(),
    val sunrise: List<String> = emptyList(),
    val sunset: List<String> = emptyList(),
)

@Serializable
data class OmResponse(
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val current: OmCurrent = OmCurrent(),
    val hourly: OmHourly = OmHourly(),
    val daily: OmDaily = OmDaily(),
)

// ---------------------------------------------------------------------------
// Open-Meteo geocoding
// ---------------------------------------------------------------------------

@Serializable
data class GeoResultDto(
    val name: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val country: String? = null,
    @SerialName("admin1") val region: String? = null,
)

@Serializable
data class GeocodeResponse(val results: List<GeoResultDto>? = null)

// ---------------------------------------------------------------------------
// BigDataCloud reverse geocode (client-side, no key)
// ---------------------------------------------------------------------------

@Serializable
data class ReverseGeocodeDto(
    val city: String? = null,
    val locality: String? = null,
    val principalSubdivision: String? = null,
    val countryName: String? = null,
)

// ---------------------------------------------------------------------------
// RainViewer
// ---------------------------------------------------------------------------

@Serializable
data class RvFrame(val time: Long = 0, val path: String = "")

@Serializable
data class RvRadar(
    val past: List<RvFrame> = emptyList(),
    val nowcast: List<RvFrame> = emptyList(),
)

@Serializable
data class RainViewerResponse(val host: String = "", val radar: RvRadar = RvRadar())

// ---------------------------------------------------------------------------
// NASA GIBS — selected dynamically, no DTO needed (pure URL construction)
// ---------------------------------------------------------------------------

// ---------------------------------------------------------------------------
// OpenSky — state vectors are ragged arrays; parsed by index, not by DTO.
// Fields: 0 icao24, 1 callsign, 2 origin_country, 3 time_position, 4 last_contact,
//         5 longitude, 6 latitude, 7 baro_altitude, 8 on_ground, 9 velocity,
//         10 true_track, 11 vertical_rate ...
// ---------------------------------------------------------------------------

object OpenskyFields {
    const val ICAO24 = 0
    const val CALLSIGN = 1
    const val ORIGIN = 2
    const val LAST_CONTACT = 4
    const val LON = 5
    const val LAT = 6
    const val BARO_ALT = 7
    const val ON_GROUND = 8
    const val VELOCITY = 9
    const val TRUE_TRACK = 10
}

fun parseStateVectors(states: JsonArray?): List<Flight> {
    if (states == null) return emptyList()
    val out = ArrayList<Flight>(states.size)
    for (row in states) {
        val a = row.jsonArray
        fun d(i: Int): Double? = a.getOrNull(i)?.jsonPrimitive?.content?.toDoubleOrNull()
        fun s(i: Int): String = a.getOrNull(i)?.jsonPrimitive?.content?.trim().orEmpty()
        fun b(i: Int): Boolean = a.getOrNull(i)?.jsonPrimitive?.content == "true"
        val lat = d(OpenskyFields.LAT) ?: continue
        val lon = d(OpenskyFields.LON) ?: continue
        if (lat == 0.0 && lon == 0.0) continue
        out.add(
            Flight(
                icao24 = s(OpenskyFields.ICAO24),
                callsign = s(OpenskyFields.CALLSIGN).ifBlank { s(OpenskyFields.ICAO24) },
                originCountry = s(OpenskyFields.ORIGIN),
                lat = lat,
                lon = lon,
                altitudeM = d(OpenskyFields.BARO_ALT),
                velocityMs = d(OpenskyFields.VELOCITY),
                heading = d(OpenskyFields.TRUE_TRACK),
                onGround = b(OpenskyFields.ON_GROUND),
                lastContact = d(OpenskyFields.LAST_CONTACT)?.toLong() ?: 0L,
            )
        )
    }
    return out
}

// ---------------------------------------------------------------------------
// Windy Webcams API v3
// ---------------------------------------------------------------------------

@Serializable
data class WindyImage(val preview: String? = null)

@Serializable
data class WindyImages(val current: WindyImage? = null)

@Serializable
data class WindyPlayerLink(val embed: String? = null, val live: String? = null)

@Serializable
data class WindyPlayer(val day: WindyPlayerLink? = null)

@Serializable
data class WindyLocation(
    val latitude: Double? = null,
    val longitude: Double? = null,
    val city: String? = null,
    val country: String? = null,
)

@Serializable
data class WindyWebcam(
    val webcamId: String? = null,
    val title: String? = null,
    val status: String? = null,
    val images: WindyImages? = null,
    val player: WindyPlayer? = null,
    val location: WindyLocation? = null,
)

@Serializable
data class WindyResponse(val webcams: List<WindyWebcam>? = null)

// ---------------------------------------------------------------------------
// TfL JamCams — "Place" objects; the camera media URL hides in additionalProperties
// ---------------------------------------------------------------------------

@Serializable
data class TflProperty(val key: String? = null, val value: String? = null)

@Serializable
data class TflPlace(
    val id: String = "",
    @SerialName("commonName") val name: String = "",
    val lat: Double = 0.0,
    val lon: Double = 0.0,
    val additionalProperties: List<TflProperty>? = null,
)

// ---------------------------------------------------------------------------
// Domain models used by the UI
// ---------------------------------------------------------------------------

data class GeoResult(
    val name: String,
    val region: String?,
    val country: String?,
    val lat: Double,
    val lon: Double,
)

data class CurrentWeather(
    val placeName: String,
    val tempC: Double,
    val feelsLikeC: Double,
    val humidity: Int?,
    val windKmh: Double,
    val windDir: Double?,
    val pressure: Double?,
    val code: Int,
    val isDay: Boolean,
    val updatedAtMillis: Long,
)

data class HourPoint(
    val timeLabel: String,   // "14:00"
    val tempC: Double,
    val precipChance: Int?,
    val code: Int,
)

data class DayPoint(
    val dateLabel: String,   // "Mo 30.11"
    val code: Int,
    val tMaxC: Double,
    val tMinC: Double,
    val sunrise: String,
    val sunset: String,
)

data class WeatherBundle(
    val placeName: String,
    val current: CurrentWeather,
    val hourly: List<HourPoint>,
    val daily: List<DayPoint>,
    val fetchedAtMillis: Long,
    val offline: Boolean,
)

data class RadarPlayback(
    val host: String,
    val frames: List<RadarFrame>,
    val generatedAtMillis: Long,
)

data class RadarFrame(
    val path: String,
    val epochSec: Long,
    val isNowcast: Boolean,
)

data class Flight(
    val icao24: String,
    val callsign: String,
    val originCountry: String,
    val lat: Double,
    val lon: Double,
    val altitudeM: Double?,
    val velocityMs: Double?,
    val heading: Double?,
    val onGround: Boolean,
    val lastContact: Long,
)

data class CameraFeed(
    val id: String,
    val title: String,
    val city: String,
    val lat: Double,
    val lon: Double,
    val imageUrl: String,
    val playerUrl: String?,
    val source: CameraSource,
    val updatedAtMillis: Long,
)

enum class CameraSource(val credit: String) {
    WINDY("Windy Webcams"),
    TFL("TfL JamCams"),
}

/** Which GIBS layer to show, chosen by solar position at the map centre. */
data class CloudLayer(
    val id: String,
    val tileUrlTemplate: String,
    val frameTimeLabel: String,
    val latencyNote: String,
)

/** WMO weather-code → short English condition word (day/night aware). */
object Conditions {
    fun word(code: Int, isDay: Boolean = true): String = when (code) {
        0 -> if (isDay) "Clear" else "Clear night"
        1 -> if (isDay) "Mostly clear" else "Mostly clear"
        2 -> "Partly cloudy"
        3 -> "Overcast"
        45, 48 -> "Fog"
        51, 53, 55 -> "Drizzle"
        56, 57 -> "Freezing drizzle"
        61 -> "Light rain"
        63 -> "Rain"
        65 -> "Heavy rain"
        66, 67 -> "Freezing rain"
        71, 73, 75, 77 -> "Snow"
        80, 81, 82 -> "Showers"
        85, 86 -> "Snow showers"
        95 -> "Thunderstorm"
        96, 99 -> "Storm with hail"
        else -> "Unknown"
    }

    /** Glass tint per condition group: clear = deep blue, rain = slate, night = near-black. */
    fun glassTint(code: Int, isDay: Boolean): Long = when {
        !isDay -> 0xFF060A12
        code in 51..67 || code in 80..82 -> 0xFF2A3440 // slate
        code in 95..99 -> 0xFF232A38
        else -> 0xFF0B2547                        // deep blue
    }
}

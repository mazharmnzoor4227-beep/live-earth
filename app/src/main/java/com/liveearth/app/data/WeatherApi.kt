package com.liveearth.app.data

import android.content.Context
import com.liveearth.app.core.AppJson
import com.liveearth.app.core.Settings
import com.liveearth.app.core.getJson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient

/**
 * Open-Meteo — free, keyless weather API (https://open-meteo.com).
 * Current conditions + hourly (24 h) + daily (7 days), metric, local timezone.
 */
class WeatherRepository(
    private val http: OkHttpClient,
    private val settings: Settings,
    private val context: Context,
) {
    private val cachePrefs = context.getSharedPreferences("live_earth_weather_cache", Context.MODE_PRIVATE)

    private fun forecastUrl(lat: Double, lon: Double) =
        "https://api.open-meteo.com/v1/forecast" +
            "?latitude=${lat.round4()}&longitude=${lon.round4()}" +
            "&current=temperature_2m,relative_humidity_2m,apparent_temperature,is_day,weather_code," +
            "wind_speed_10m,wind_direction_10m,surface_pressure" +
            "&hourly=temperature_2m,precipitation_probability,weather_code" +
            "&daily=weather_code,temperature_2m_max,temperature_2m_min,sunrise,sunset" +
            "&forecast_days=7&timezone=auto&wind_speed_unit=kmh"

    /**
     * Fetch weather for a point. On network failure fall back to the last
     * cached response for that point and flag it [WeatherBundle.offline]
     * (spec §4: keep last good data, never invent numbers).
     */
    suspend fun fetch(lat: Double, lon: Double, placeName: String): Result<WeatherBundle> =
        withContext(Dispatchers.IO) {
            val key = cacheKey(lat, lon)
            try {
                val raw = http.getJson(forecastUrl(lat, lon))
                cachePrefs.edit().putString(key, raw).apply()
                Result.success(parse(raw, placeName, System.currentTimeMillis(), offline = false))
            } catch (t: Throwable) {
                val cached = cachePrefs.getString(key, null)
                if (cached != null) {
                    val fetchedAt = cachePrefs.getLong("$key.time", System.currentTimeMillis())
                    Result.success(parse(cached, placeName, fetchedAt, offline = true))
                } else {
                    Result.failure(t)
                }
            }.also {
                it.getOrNull()?.let { b ->
                    cachePrefs.edit().putLong("$key.time", b.fetchedAtMillis).apply()
                }
            }
        }

    private fun parse(raw: String, placeName: String, fetchedAt: Long, offline: Boolean): WeatherBundle {
        val dto = AppJson.decodeFromString(OmResponse.serializer(), raw)
        val c = dto.current
        val isDay = c.isDay == 1
        val hourly = dto.hourly.time.indices.take(24).mapNotNull { i ->
            val time = dto.hourly.time.getOrNull(i) ?: return@mapNotNull null
            val label = time.substringAfter('T', "").take(5)
            if (label.isBlank()) return@mapNotNull null
            HourPoint(
                timeLabel = label,
                tempC = dto.hourly.temperature.getOrNull(i) ?: return@mapNotNull null,
                precipChance = dto.hourly.precipChance.getOrNull(i),
                code = dto.hourly.weatherCode.getOrNull(i) ?: 0,
            )
        }
        val daily = dto.daily.time.indices.take(7).mapNotNull { i ->
            DayPoint(
                dateLabel = dto.daily.time.getOrNull(i) ?: return@mapNotNull null,
                code = dto.daily.weatherCode.getOrNull(i) ?: 0,
                tMaxC = dto.daily.tMax.getOrNull(i) ?: return@mapNotNull null,
                tMinC = dto.daily.tMin.getOrNull(i) ?: return@mapNotNull null,
                sunrise = dto.daily.sunrise.getOrNull(i)?.substringAfter('T', "")?.take(5) ?: "",
                sunset = dto.daily.sunset.getOrNull(i)?.substringAfter('T', "")?.take(5) ?: "",
            )
        }
        return WeatherBundle(
            placeName = placeName,
            current = CurrentWeather(
                placeName = placeName,
                tempC = c.temperature,
                feelsLikeC = c.feelsLike,
                humidity = c.humidity,
                windKmh = c.windKmh,
                windDir = c.windDir,
                pressure = c.pressure,
                code = c.weatherCode,
                isDay = isDay,
                updatedAtMillis = System.currentTimeMillis(),
            ),
            hourly = hourly,
            daily = daily,
            fetchedAtMillis = fetchedAt,
            offline = offline,
        )
    }

    private fun cacheKey(lat: Double, lon: Double) =
        "w_${(lat * 100).toInt()}_${(lon * 100).toInt()}"

    private fun Double.round4(): String = String.format(java.util.Locale.US, "%.4f", this)
}

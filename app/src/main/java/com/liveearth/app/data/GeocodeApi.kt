package com.liveearth.app.data

import com.liveearth.app.core.AppJson
import com.liveearth.app.core.getJson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import java.net.URLEncoder

/**
 * Two geocoding services:
 *  - Forward search: Open-Meteo geocoding API (search only).
 *  - Reverse (tap on map): BigDataCloud free client endpoint — the spec calls
 *    this out explicitly because Open-Meteo cannot reverse-geocode.
 */
class GeocodeApi(private val http: OkHttpClient) {

    suspend fun search(query: String, limit: Int = 8): Result<List<GeoResult>> =
        withContext(Dispatchers.IO) {
            try {
                val url = "https://geocoding-api.open-meteo.com/v1/search" +
                    "?name=${URLEncoder.encode(query, "UTF-8")}&count=$limit&language=en&format=json"
                val resp = AppJson.decodeFromString(GeocodeResponse.serializer(), http.getJson(url))
                Result.success(
                    (resp.results ?: emptyList()).map {
                        GeoResult(
                            name = it.name,
                            region = it.region,
                            country = it.country,
                            lat = it.latitude,
                            lon = it.longitude,
                        )
                    }
                )
            } catch (t: Throwable) {
                Result.failure(t)
            }
        }

    suspend fun reverse(lat: Double, lon: Double): Result<String> =
        withContext(Dispatchers.IO) {
            try {
                val url = "https://api.bigdatacloud.net/data/reverse-geocode-client" +
                    "?latitude=$lat&longitude=$lon&localityLanguage=en"
                val dto = AppJson.decodeFromString(ReverseGeocodeDto.serializer(), http.getJson(url))
                val name = dto.locality ?: dto.city ?: dto.principalSubdivision
                    ?: "%.3f, %.3f".format(lat, lon)
                Result.success(name)
            } catch (t: Throwable) {
                Result.failure(t)
            }
        }
}

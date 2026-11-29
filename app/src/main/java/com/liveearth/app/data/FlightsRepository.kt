package com.liveearth.app.data

import com.liveearth.app.core.AppJson
import com.liveearth.app.core.Settings
import com.liveearth.app.core.getJson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * OpenSky Network live flight states (https://opensky-network.org).
 *
 * Anonymous access is limited to 400 credits/day; a 12 s anonymous poll burns
 * that in ~80 min. The layer therefore:
 *  - polls only while the Flights chip is on,
 *  - polls only when zoomed in (bbox fetch, per spec §4),
 *  - uses a registered OAuth2 client (free) when the user adds credentials in
 *    Settings, raising the budget 10× (4000/day → ~4 s polling is still avoided).
 */
class FlightsRepository(
    private val http: OkHttpClient,
    private val settings: Settings,
) {
    private val json = AppJson
    private var token: String? = null
    private var tokenExpiresAt: Long = 0

    /** Minimum seconds between polls for the anonymous tier. */
    val anonymousPollSeconds = 12
    val registeredPollSeconds = 8

    val pollIntervalSeconds: Int
        get() = if (settings.hasOpenskyCredentials) registeredPollSeconds else anonymousPollSeconds

    /** Hard cap on rendered markers (spec: cap markers when zoomed out). */
    val maxMarkers = 300

    suspend fun fetchBBox(lamin: Double, lomin: Double, lamax: Double, lomax: Double): Result<List<Flight>> =
        withContext(Dispatchers.IO) {
            try {
                val url = "https://opensky-network.org/api/states/all" +
                    "?lamin=$lamin&lomin=$lomin&lamax=$lamax&lomax=$lomax"
                val headers = mutableMapOf<String, String>()
                if (settings.hasOpenskyCredentials) {
                    acquireToken()?.let { headers["Authorization"] = "Bearer $it" }
                }
                val raw = http.getJson(url, headers)
                val root = json.parseToJsonElement(raw).jsonObject
                val states = root["states"]?.jsonArray
                val flights = parseStateVectors(states)
                // Deterministic cap: keep the highest-altitude contacts first so
                // cruising traffic survives the cut, then stable-sort by icao24.
                val capped = if (flights.size > maxMarkers) {
                    flights.sortedByDescending { it.altitudeM ?: 0.0 }.take(maxMarkers)
                } else flights
                Result.success(capped.sortedBy { it.icao24 })
            } catch (t: Throwable) {
                Result.failure(t)
            }
        }

    /** Client-credentials OAuth2 token, cached in memory until ~5 min before expiry. */
    @Synchronized
    private fun acquireToken(): String? {
        val now = System.currentTimeMillis()
        if (token != null && now < tokenExpiresAt - 5 * 60 * 1000) return token
        return try {
            val body = FormBody.Builder()
                .add("grant_type", "client_credentials")
                .build()
            val req = Request.Builder()
                .url("https://opensky-network.org/oauth/token")
                .header("Authorization", okhttp3.Credentials.basic(settings.openskyClientId, settings.openskyClientSecret))
                .post(body)
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val root = json.parseToJsonElement(resp.body?.string() ?: return null).jsonObject
                val access = root["access_token"]?.jsonPrimitive?.content ?: return null
                val expiresIn = root["expires_in"]?.jsonPrimitive?.content?.toLongOrNull() ?: 3600L
                token = access
                tokenExpiresAt = now + expiresIn * 1000
                access
            }
        } catch (t: Throwable) {
            null
        }
    }
}

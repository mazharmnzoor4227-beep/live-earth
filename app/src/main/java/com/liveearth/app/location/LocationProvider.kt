package com.liveearth.app.location

import android.annotation.SuppressLint
import android.content.Context
import android.location.Criteria
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * One-shot user location via the framework LocationManager — no GMS dependency.
 * Falls back gracefully: permission denied or timeout → null, and the app then
 * centres on Karachi (spec §4).
 */
class LocationProvider(private val context: Context) {

    @SuppressLint("MissingPermission")
    suspend fun lastKnownLocation(): Location? = withContext(Dispatchers.Main) {
        withTimeoutOrNull(10_000) {
            suspendCancellableCoroutine { cont ->
                val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
                if (lm == null) { cont.resume(null); return@suspendCancellableCoroutine }

                // Best cached fix first — instant cold start when available.
                val cached = runCatching {
                    val providers = lm.getProviders(true)
                    providers.mapNotNull { p ->
                        runCatching { lm.getLastKnownLocation(p) }.getOrNull()
                    }.maxByOrNull { it.time }
                }.getOrNull()
                if (cached != null && System.currentTimeMillis() - cached.time < 5 * 60_000) {
                    cont.resume(cached)
                    return@suspendCancellableCoroutine
                }

                val criteria = Criteria().apply { accuracy = Criteria.ACCURACY_COARSE }
                val provider = lm.getBestProvider(criteria, true) ?: run {
                    cont.resume(cached)
                    return@suspendCancellableCoroutine
                }
                val listener = object : LocationListener {
                    override fun onLocationChanged(location: Location) {
                        runCatching { lm.removeUpdates(this) }
                        if (cont.isActive) cont.resume(location)
                    }
                    @Deprecated("Deprecated in Java")
                    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
                    override fun onProviderEnabled(provider: String) {}
                    override fun onProviderDisabled(provider: String) {
                        runCatching { lm.removeUpdates(this) }
                        if (cont.isActive) cont.resume(cached)
                    }
                }
                cont.invokeOnCancellation { runCatching { lm.removeUpdates(listener) } }
                runCatching {
                    lm.requestSingleUpdate(provider, listener, Looper.getMainLooper())
                }.onFailure {
                    if (cont.isActive) cont.resume(cached)
                }
            }
        }
    }
}

package com.liveearth.app.core

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import kotlinx.serialization.json.Json
import okhttp3.Cache
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.TimeUnit

/** Shared JSON configuration: strict about our DTOs, lenient about remote oddities. */
val AppJson: Json = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
    isLenient = true
}

/**
 * One OkHttp client for the whole app. The 8 MB cache doubles as the offline
 * cache for API responses (offline rule in spec §4: keep last good data).
 */
object HttpClientProvider {
    private const val CACHE_BYTES = 8L * 1024 * 1024

    val json: Json get() = AppJson

    val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .cache(null) // per-feature caches live in repositories; MapLibre has its own
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .writeTimeout(12, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    fun build(context: Context): OkHttpClient = client.newBuilder()
        .cache(Cache(context.cacheDir.resolve("api_cache"), CACHE_BYTES))
        .build()

    fun isOnline(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return true
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}

/** Blocking GET on a background dispatcher; callers must not call from the main thread. */
fun OkHttpClient.getJson(url: String, headers: Map<String, String> = emptyMap()): String {
    val builder = Request.Builder().url(url).header("Accept", "application/json")
    headers.forEach { (k, v) -> builder.header(k, v) }
    newCall(builder.build()).execute().use { resp ->
        if (!resp.isSuccessful) throw IOException("HTTP ${resp.code} for $url")
        return resp.body?.string() ?: throw IOException("Empty body for $url")
    }
}

/** Simple async GET with callbacks on the OkHttp dispatcher thread. */
fun OkHttpClient.getJsonAsync(
    url: String,
    headers: Map<String, String> = emptyMap(),
    onResult: (Result<String>) -> Unit
) {
    val builder = Request.Builder().url(url).header("Accept", "application/json")
    headers.forEach { (k, v) -> builder.header(k, v) }
    newCall(builder.build()).enqueue(object : Callback {
        override fun onFailure(call: Call, e: IOException) {
            Log.d("Http", "GET failed: $url", e)
            onResult(Result.failure(e))
        }
        override fun onResponse(call: Call, response: Response) {
            response.use {
                if (it.isSuccessful) {
                    onResult(Result.success(it.body?.string() ?: ""))
                } else {
                    onResult(Result.failure(IOException("HTTP ${it.code} for $url")))
                }
            }
        }
    })
}

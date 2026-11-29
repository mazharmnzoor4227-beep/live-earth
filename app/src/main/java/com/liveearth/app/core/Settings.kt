package com.liveearth.app.core

import android.content.Context
import android.content.SharedPreferences

/**
 * On-device settings (spec §2 Settings screen).
 * Unit preferences, radar playback speed and the optional free API keys.
 * Keys are stored on-device only — nothing leaves the phone except to the
 * respective API provider.
 */
class Settings(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("live_earth_settings", Context.MODE_PRIVATE)

    // --- Units ---
    var useFahrenheit: Boolean
        get() = prefs.getBoolean(KEY_FAHRENHEIT, false)
        set(v) = prefs.edit().putBoolean(KEY_FAHRENHEIT, v).apply()

    var useMph: Boolean
        get() = prefs.getBoolean(KEY_MPH, false)
        set(v) = prefs.edit().putBoolean(KEY_MPH, v).apply()

    /** Radar playback speed multiplier: 0.5x, 1x (default), 2x, 4x */
    var radarSpeed: Float
        get() = prefs.getFloat(KEY_RADAR_SPEED, 1f)
        set(v) = prefs.edit().putFloat(KEY_RADAR_SPEED, v).apply()

    // --- Optional free API keys (never bundled; entered by the user) ---
    var openskyClientId: String
        get() = prefs.getString(KEY_OSK_ID, "").orEmpty()
        set(v) = prefs.edit().putString(KEY_OSK_ID, v).apply()

    var openskyClientSecret: String
        get() = prefs.getString(KEY_OSK_SECRET, "").orEmpty()
        set(v) = prefs.edit().putString(KEY_OSK_SECRET, v).apply()

    var windyKey: String
        get() = prefs.getString(KEY_WINDY, "").orEmpty()
        set(v) = prefs.edit().putString(KEY_WINDY, v).apply()

    var tflAppKey: String
        get() = prefs.getString(KEY_TFL, "").orEmpty()
        set(v) = prefs.edit().putString(KEY_TFL, v).apply()

    val hasOpenskyCredentials: Boolean get() = openskyClientId.isNotBlank() && openskyClientSecret.isNotBlank()
    val hasWindyKey: Boolean get() = windyKey.isNotBlank()
    val hasTflKey: Boolean get() = tflAppKey.isNotBlank()

    companion object {
        private const val KEY_FAHRENHEIT = "use_fahrenheit"
        private const val KEY_MPH = "use_mph"
        private const val KEY_RADAR_SPEED = "radar_speed"
        private const val KEY_OSK_ID = "opensky_client_id"
        private const val KEY_OSK_SECRET = "opensky_client_secret"
        private const val KEY_WINDY = "windy_key"
        private const val KEY_TFL = "tfl_app_key"
    }
}

package com.liveearth.app.core

import java.util.Locale

/** Unit formatting helpers honouring the Settings toggles. */
object Units {

    fun temperature(celsius: Double, useF: Boolean): String {
        val v = if (useF) celsius * 9.0 / 5.0 + 32.0 else celsius
        val unit = if (useF) "°F" else "°C"
        return "${v.round1()} $unit"
    }

    fun temperatureValue(celsius: Double, useF: Boolean): Double =
        if (useF) celsius * 9.0 / 5.0 + 32.0 else celsius

    fun temperatureUnit(useF: Boolean): String = if (useF) "°F" else "°C"

    fun speed(kmh: Double, useMph: Boolean): String {
        val v = if (useMph) kmh * 0.621371 else kmh
        val unit = if (useMph) "mph" else "km/h"
        return "${v.round0()} $unit"
    }

    fun altitude(meters: Double?): String = meters?.let { "${(it / 1000.0).round1()} km" } ?: "—"

    fun heading(degrees: Double?): String = degrees?.let {
        val dirs = arrayOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
        val idx = ((it % 360.0) / 45.0).toInt() % 8
        "${dirs[idx]} ${it.round0()}°"
    } ?: "—"

    fun pressure(hpa: Double?): String = hpa?.let { "${it.round0()} hPa" } ?: "—"

    fun percent(v: Int?): String = v?.let { "$it%" } ?: "—"

    fun timeOfDay(isoLocal: String?): String {
        // Open-Meteo returns "2026-11-30T06:41" in local time when timezone=auto
        if (isoLocal.isNullOrBlank()) return "—"
        val time = isoLocal.substringAfter('T', "")
        return time.take(5)
    }

    fun dateLabel(isoDate: String): String = isoDate.substringAfterLast('-') +
            "." + isoDate.substringAfter('-').substringBefore('-') // "30.11"

    private fun Double.round1(): String = String.format(Locale.US, "%.1f", this)
    private fun Double.round0(): String = String.format(Locale.US, "%.0f", this)
}

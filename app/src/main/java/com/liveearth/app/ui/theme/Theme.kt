package com.liveearth.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Spec §3 design tokens. Dark, professional, map-first. */
val Accent = Color(0xFF2FD4C4)
val AccentSoft = Color(0x332FD4C4)
val TextPrimary = Color(0xFFFFFFFF)
val TextSecondary = Color(0xFFB8C0C8)
val GlassBackground = Color(0xD1101418)   // rgba(16,20,24,0.82)
val GlassBorder = Color(0x1FFFFFFF)         // rgba(255,255,255,0.10)
val RadarRed = Color(0xFFE74C3C)
val ClearSkyGlass = Color(0xFF0B2547)
val RainSlateGlass = Color(0xFF2A3440)
val NightGlass = Color(0xFF060A12)

private val DarkScheme = darkColorScheme(
    primary = Accent,
    onPrimary = Color(0xFF062B28),
    secondary = Accent,
    background = Color(0xFF0A0E16),
    surface = GlassBackground,
    onSurface = TextPrimary,
    surfaceVariant = Color(0xFF131A22),
    onSurfaceVariant = TextSecondary,
    outline = GlassBorder,
)

@Composable
fun LiveEarthTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkScheme,
        typography = LiveEarthTypography,
        content = content,
    )
}

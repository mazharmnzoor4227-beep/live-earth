package com.liveearth.app.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AcUnit
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.CloudQueue
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Dehaze
import androidx.compose.material.icons.outlined.Grain
import androidx.compose.material.icons.outlined.Thunderstorm
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.liveearth.app.core.Settings
import com.liveearth.app.core.Units
import com.liveearth.app.data.Conditions
import com.liveearth.app.data.DayPoint
import com.liveearth.app.data.HourPoint
import com.liveearth.app.data.WeatherBundle
import com.liveearth.app.ui.components.CountUpText
import com.liveearth.app.ui.components.SectionLabel
import com.liveearth.app.ui.components.ShimmerBox
import com.liveearth.app.ui.components.StatCell
import com.liveearth.app.ui.components.glassPanel
import com.liveearth.app.ui.theme.Accent
import com.liveearth.app.ui.theme.TextPrimary
import com.liveearth.app.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

enum class SheetValue { Peek, Half, Full }

/**
 * Weather bottom sheet with Peek (96dp) / Half / Full states, spring physics
 * (stiffness ~170, damping ratio 0.85) and velocity-aware fling — per spec §2.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WeatherSheet(
    weather: WeatherBundle?,
    loading: Boolean,
    error: String?,
    settings: Settings,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    onSheetHeightChanged: (Int) -> Unit = {},
) {
    val density = LocalDensity.current
    val peekPx = with(density) { 96.dp.toPx() }

    val offsetAnim = remember { Animatable(Float.MAX_VALUE) }
    var sheetValue by remember { mutableStateOf(SheetValue.Peek) }
    val scope = rememberCoroutineScope()

    BoxWithConstraints(modifier.fillMaxSize()) {
        val maxHeightPx = constraints.maxHeight.toFloat()
        val halfPx = maxHeightPx * 0.55f
        val fullPx = maxHeightPx * 0.92f
        val peekOffset = fullPx - peekPx
        val halfOffset = fullPx - halfPx

        LaunchedEffect(maxHeightPx) {
            if (offsetAnim.value == Float.MAX_VALUE) offsetAnim.snapTo(peekOffset)
        }

        LaunchedEffect(offsetAnim.value) {
            if (offsetAnim.value != Float.MAX_VALUE) {
                onSheetHeightChanged((fullPx - offsetAnim.value).roundToInt().coerceAtLeast(0))
            }
        }

        val dragState = rememberDraggableState { delta ->
            scope.launch {
                val target = (offsetAnim.value + delta).coerceIn(0f, peekOffset)
                offsetAnim.snapTo(target)
            }
        }

        val glassShape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(with(density) { fullPx.toDp() })
                .offset { IntOffset(0, if (offsetAnim.value == Float.MAX_VALUE) peekOffset.roundToInt() else offsetAnim.value.roundToInt()) }
                .glassPanel(glassShape)
                .draggable(
                    state = dragState,
                    orientation = Orientation.Vertical,
                    onDragStopped = { velocity ->
                        val anchors = listOf(0f to SheetValue.Full, halfOffset to SheetValue.Half, peekOffset to SheetValue.Peek)
                        val current = offsetAnim.value
                        val target = when {
                            velocity < -600f -> anchors.firstOrNull { it.first < current - 1f } ?: anchors.first()
                            velocity > 600f -> anchors.lastOrNull { it.first > current + 1f } ?: anchors.last()
                            else -> anchors.minByOrNull { kotlin.math.abs(it.first - current) } ?: anchors.last()
                        }
                        sheetValue = target.second
                        scope.launch { offsetAnim.animateTo(target.first, spring(dampingRatio = 0.85f, stiffness = 170f)) }
                    },
                )
        ) {
            Crossfade(targetState = sheetValue, label = "sheetContent") { value ->
                when (value) {
                    SheetValue.Peek -> PeekContent(weather, loading, settings)
                    SheetValue.Half -> HalfContent(weather, loading, settings)
                    SheetValue.Full -> FullContent(weather, loading, error, settings, onRetry)
                }
            }
        }
    }
}

@Composable
private fun SheetScaffold(
    content: @Composable () -> Unit,
) {
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        // 36×4dp drag handle, centered
        Box(Modifier.fillMaxWidth().padding(top = 8.dp), contentAlignment = Alignment.Center) {
            Box(
                Modifier.size(width = 36.dp, height = 4.dp)
                    .background(TextSecondary.copy(alpha = 0.4f), RoundedCornerShape(2.dp))
            )
        }
        content()
    }
}

@Composable
private fun PeekContent(weather: WeatherBundle?, loading: Boolean, settings: Settings) {
    SheetScaffold {
        Spacer(Modifier.height(12.dp))
        when {
            loading && weather == null -> PeekShimmer()
            weather == null -> EmptyWeather()
            else -> {
                val c = weather.current
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            weather.placeName,
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary,
                            maxLines = 1,
                        )
                        Text(
                            Conditions.word(c.code, c.isDay),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                        )
                        Text(
                            Units.speed(c.windKmh, settings.useMph) +
                                " wind",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }
                    CountUpText(
                        value = Units.temperatureValue(c.tempC, settings.useFahrenheit).toFloat(),
                        format = { v -> "${v.roundToInt()}${Units.temperatureUnit(settings.useFahrenheit)}" },
                        style = MaterialTheme.typography.displayLarge,
                        modifier = Modifier.padding(end = 4.dp),
                    )
                }
                UpdatedLabel(weather)
            }
        }
    }
}

@Composable
private fun HalfContent(weather: WeatherBundle?, loading: Boolean, settings: Settings) {
    SheetScaffold {
        Spacer(Modifier.height(12.dp))
        if (weather == null) {
            if (loading) HalfShimmer() else EmptyWeather()
            return@SheetScaffold
        }
        val c = weather.current
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(weather.placeName, style = MaterialTheme.typography.titleLarge, color = TextPrimary, maxLines = 1)
                Text(Conditions.word(c.code, c.isDay), style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            }
            CountUpText(
                value = Units.temperatureValue(c.tempC, settings.useFahrenheit).toFloat(),
                format = { v -> "${v.roundToInt()}${Units.temperatureUnit(settings.useFahrenheit)}" },
                style = MaterialTheme.typography.displayLarge,
            )
        }
        Spacer(Modifier.height(12.dp))
        SectionLabel("Next 24 hours")
        Spacer(Modifier.height(8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            items(weather.hourly) { h -> HourCell(h, settings) }
        }
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            StatCell("Rain chance", Units.percent(weather.hourly.firstOrNull()?.precipChance), Modifier.weight(1f))
            StatCell("Humidity", Units.percent(c.humidity), Modifier.weight(1f))
            StatCell("Wind", Units.speed(c.windKmh, settings.useMph), Modifier.weight(1f))
        }
        UpdatedLabel(weather)
    }
}

@Composable
private fun FullContent(
    weather: WeatherBundle?,
    loading: Boolean,
    error: String?,
    settings: Settings,
    onRetry: () -> Unit,
) {
    SheetScaffold {
        Spacer(Modifier.height(12.dp))
        when {
            weather == null && loading -> FullShimmer()
            weather == null -> EmptyWeather(error, onRetry)
            else -> {
                val c = weather.current
                LazyColumn(Modifier.fillMaxSize()) {
                    item {
                        Text(weather.placeName, style = MaterialTheme.typography.titleLarge, color = TextPrimary, maxLines = 1)
                        Text(Conditions.word(c.code, c.isDay), style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        Spacer(Modifier.height(4.dp))
                    }
                    item {
                        SectionLabel("7 days")
                        Spacer(Modifier.height(4.dp))
                    }
                    items(weather.daily) { d -> DayRow(d, settings) }
                    item {
                        Spacer(Modifier.height(12.dp))
                        SectionLabel("Details")
                        Spacer(Modifier.height(4.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            StatCell("Feels like", Units.temperature(c.feelsLikeC, settings.useFahrenheit), Modifier.weight(1f))
                            StatCell("Pressure", Units.pressure(c.pressure), Modifier.weight(1f))
                            StatCell("Humidity", Units.percent(c.humidity), Modifier.weight(1f))
                        }
                        val today = weather.daily.firstOrNull()
                        if (today != null) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                StatCell("Sunrise", today.sunrise, Modifier.weight(1f))
                                StatCell("Sunset", today.sunset, Modifier.weight(1f))
                                StatCell("Wind", Units.speed(c.windKmh, settings.useMph), Modifier.weight(1f))
                            }
                        }
                        UpdatedLabel(weather)
                        Spacer(Modifier.height(24.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun HourCell(h: HourPoint, settings: Settings) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(h.timeLabel, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        Icon(conditionIcon(h.code, isDay = true), contentDescription = null, tint = Accent, modifier = Modifier.size(20.dp))
        Text(
            "${Units.temperatureValue(h.tempC, settings.useFahrenheit).roundToInt()}°",
            style = MaterialTheme.typography.bodyMedium,
            color = TextPrimary,
        )
        Text(
            h.precipChance?.let { "$it%" } ?: "",
            style = MaterialTheme.typography.bodySmall,
            color = Accent,
        )
    }
}

@Composable
private fun DayRow(d: DayPoint, settings: Settings) {
    val dayName = try {
        val fmt = SimpleDateFormat("EEE", Locale.getDefault())
        fmt.format(SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(d.dateLabel) ?: Date())
    } catch (e: Exception) { d.dateLabel }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
    ) {
        Text(dayName, style = MaterialTheme.typography.bodyMedium, color = TextPrimary, modifier = Modifier.width(48.dp))
        Icon(conditionIcon(d.code, isDay = true), contentDescription = null, tint = Accent, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Text(
            "${Units.temperatureValue(d.tMinC, settings.useFahrenheit).roundToInt()}° / " +
                "${Units.temperatureValue(d.tMaxC, settings.useFahrenheit).roundToInt()}°",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            modifier = Modifier.weight(1f),
        )
        Text("↑ ${Units.timeOfDay(d.sunrise)}  ↓ ${Units.timeOfDay(d.sunset)}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
    }
}

@Composable
private fun UpdatedLabel(weather: WeatherBundle) {
    val fmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val label = buildString {
        append("Updated ")
        append(fmt.format(Date(weather.fetchedAtMillis)))
        if (weather.offline) append(" · Offline — showing last data")
    }
    Text(
        label,
        style = MaterialTheme.typography.bodySmall,
        color = if (weather.offline) Accent else TextSecondary,
        modifier = Modifier.padding(top = 6.dp),
    )
}

@Composable
private fun EmptyWeather(error: String? = null, onRetry: (() -> Unit)? = null) {
    Column(Modifier.padding(top = 12.dp)) {
        Text(error ?: "Weather unavailable for this location", color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
        if (onRetry != null) {
            Spacer(Modifier.height(8.dp))
            Text(
                "Tap to retry",
                color = Accent,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .glassPanel(RoundedCornerShape(12.dp))
                    .clickable { onRetry() }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
private fun PeekShimmer() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            ShimmerBox(140.dp, 22.dp)
            Spacer(Modifier.height(8.dp))
            ShimmerBox(90.dp, 14.dp)
        }
        ShimmerBox(96.dp, 56.dp, corner = 12.dp)
    }
}

@Composable
private fun HalfShimmer() {
    Column {
        PeekShimmer()
        Spacer(Modifier.height(16.dp))
        ShimmerBox(200.dp, 14.dp)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            repeat(6) { ShimmerBox(44.dp, 64.dp, corner = 10.dp) }
        }
    }
}

@Composable
private fun FullShimmer() {
    Column {
        PeekShimmer()
        Spacer(Modifier.height(16.dp))
        repeat(6) {
            ShimmerBox(300.dp, 28.dp)
            Spacer(Modifier.height(12.dp))
        }
    }
}

/** WMO code → simple line-style icon choice. */
@Composable
fun conditionIcon(code: Int, isDay: Boolean): ImageVector = when (code) {
    0, 1 -> if (isDay) Icons.Outlined.WbSunny else Icons.Outlined.DarkMode
    2 -> Icons.Outlined.CloudQueue
    3 -> Icons.Outlined.Cloud
    45, 48 -> Icons.Outlined.Dehaze
    71, 73, 75, 77, 85, 86 -> Icons.Outlined.AcUnit
    95, 96, 99 -> Icons.Outlined.Thunderstorm
    else -> Icons.Outlined.Grain
}

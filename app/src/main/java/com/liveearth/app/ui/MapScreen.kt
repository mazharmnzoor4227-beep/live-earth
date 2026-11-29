package com.liveearth.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudQueue
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Flight
import androidx.compose.material.icons.outlined.Label
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.liveearth.app.data.GeoResult
import com.liveearth.app.data.RadarFrame
import com.liveearth.app.map.MapController
import com.liveearth.app.ui.components.LayerChip
import com.liveearth.app.ui.components.glassPanel
import com.liveearth.app.ui.theme.Accent
import com.liveearth.app.ui.theme.AccentSoft
import com.liveearth.app.ui.theme.GlassBackground
import com.liveearth.app.ui.theme.GlassBorder
import com.liveearth.app.ui.theme.TextPrimary
import com.liveearth.app.ui.theme.TextSecondary
import org.maplibre.android.maps.MapView

/**
 * Map home screen. Everything floats over the MapLibre surface; the only
 * full screens are Settings and Credits.
 */
@Composable
fun MapScreen(vm: AppViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val density = LocalDensity.current

    val mapController = remember { MapController(context.applicationContext) }
    var mapView by remember { mutableStateOf<MapView?>(null) }
    var sheetHeightPx by remember { mutableIntStateOf(0) }

    val sheetHeightDp = with(density) { sheetHeightPx.toDp() }

    LaunchedEffect(Unit) {
        vm.bindMap(mapController)
    }

    // MapView lifecycle forwarding.
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView?.onStart()
                Lifecycle.Event.ON_RESUME -> mapView?.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView?.onPause()
                Lifecycle.Event.ON_STOP -> mapView?.onStop()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) mapView?.onStart()
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) mapView?.onResume()
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView?.onPause()
            mapView?.onStop()
            mapView?.onDestroy()
            mapController.detach()
            vm.unbindMap()
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(Color(0xFF0A0E16))) {
        val isWide = maxWidth > 600.dp

        // ------------------------------------------------------------- map
        androidx.compose.ui.viewinterop.AndroidView(
            factory = { ctx ->
                MapView(ctx).also { mv ->
                    mapView = mv
                    mapController.attach(mv) { vm.onMapReady() }
                }
            },
            modifier = Modifier.fillMaxSize(),
        )

        // ---------------------------------------------------- search + chips
        Column(
            Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            SearchBar(
                query = state.searchQuery,
                active = state.searchActive,
                onQueryChange = vm::onSearchQueryChange,
                onActiveChange = vm::setSearchActive,
                onMyLocation = vm::myLocationClicked,
            )
            Spacer(Modifier.height(8.dp))
            LayerChipsRow(
                labelsOn = state.labelsOn,
                radarOn = state.radarOn,
                cloudsOn = state.cloudsOn,
                flightsOn = state.flightsOn,
                camerasOn = state.camerasOn,
                onToggle = vm::toggleLayer,
            )
            if (state.cloudsOn && state.cloudInfo != null) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Clouds ${state.cloudInfo!!.frameTimeLabel} · ${state.cloudInfo!!.latencyNote} · © NASA GIBS",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                    color = TextSecondary,
                    maxLines = 1,
                    modifier = Modifier
                        .glassPanel(RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }

        // Search results overlay (staggered in, 40 ms apart).
        if (state.searchActive) {
            SearchResultsOverlay(
                results = state.searchResults,
                loading = state.searchLoading,
                onChosen = vm::onSearchResultChosen,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 76.dp, start = 16.dp, end = 16.dp),
            )
        }

        // ----------------------------------------------------------- tool rail
        val railBottom = sheetHeightDp + if (state.radarOn) 56.dp else 0.dp
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .align(if (isWide) Alignment.CenterEnd else Alignment.BottomEnd)
                .padding(end = 16.dp)
                .then(
                    if (isWide) Modifier.statusBarsPadding().padding(top = 120.dp)
                    else Modifier.offset(y = -(railBottom + 16.dp))
                ),
        ) {
            RailButton(glyph = "+", contentDesc = "Zoom in", onClick = vm::zoomIn)
            RailButton(glyph = "−", contentDesc = "Zoom out", onClick = vm::zoomOut)
            RailButton(
                icon = Icons.Outlined.Explore,
                tint = if (state.bearing != 0f) Accent else TextPrimary,
                rotateDeg = -state.bearing,
                contentDesc = "Compass",
                onClick = vm::resetCompass,
            )
        }

        // Flights note (zoom-in hint / offline label)
        state.flightsNote?.let { note ->
            Text(
                text = note,
                style = MaterialTheme.typography.bodySmall,
                color = TextPrimary,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .offset(y = -(sheetHeightDp + if (state.radarOn) 60.dp else 8.dp))
                    .glassPanel(RoundedCornerShape(999.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }

        // ------------------------------------------------------- radar bar
        if (state.radarOn && state.radar != null) {
            RadarBar(
                playing = state.radarPlaying,
                frame = state.radar!!.frames.getOrNull(state.radarIndex),
                frameIndex = state.radarIndex,
                frameCount = state.radar!!.frames.size,
                onPlayPause = { if (state.radarPlaying) vm.pauseRadar() else vm.playRadar() },
                onScrub = vm::scrubRadar,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .offset(y = -(sheetHeightDp + 4.dp))
                    .padding(horizontal = 12.dp),
            )
        }

        // Esri attribution — bottom-left, above the sheet (Esri terms).
        Text(
            text = "Powered by Esri · Imagery © Esri, Maxar, Earthstar Geographics",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
            color = TextSecondary.copy(alpha = 0.75f),
            maxLines = 1,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .offset(y = -(sheetHeightDp + if (state.radarOn) 56.dp else 6.dp))
                .padding(start = 10.dp)
                .padding(bottom = 4.dp),
        )

        // ------------------------------------------------------- weather sheet
        val settings = (context.applicationContext as com.liveearth.app.LiveEarthApp).container.settings
        if (isWide) {
            // Landscape / large screens: left-side panel, max 380dp.
            Box(
                Modifier
                    .align(Alignment.BottomStart)
                    .width(380.dp)
                    .padding(start = 8.dp, bottom = 8.dp),
            ) {
                WeatherSheet(
                    weather = state.weather,
                    loading = state.weatherLoading,
                    error = state.weatherError,
                    settings = settings,
                    onRetry = vm::retryWeather,
                    onSheetHeightChanged = { sheetHeightPx = 0 },
                )
            }
        } else {
            WeatherSheet(
                weather = state.weather,
                loading = state.weatherLoading,
                error = state.weatherError,
                settings = settings,
                onRetry = vm::retryWeather,
                onSheetHeightChanged = { sheetHeightPx = it },
            )
        }

        // ------------------------------------------------------- detail cards
        AnimatedVisibility(
            visible = state.selectedFlight != null,
            enter = slideInVertically(tween(300)) { it / 2 } + fadeIn(tween(300)),
            exit = slideOutVertically(tween(250)) { it / 2 } + fadeOut(tween(250)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp)
                .offset(y = -(sheetHeightDp + 16.dp)),
        ) {
            state.selectedFlight?.let { f ->
                FlightCard(
                    flight = f,
                    settings = settings,
                    onClose = vm::dismissFlight,
                )
            }
        }

        AnimatedVisibility(
            visible = state.selectedCamera != null,
            enter = slideInVertically(tween(300)) { it / 2 } + fadeIn(tween(300)),
            exit = slideOutVertically(tween(250)) { it / 2 } + fadeOut(tween(250)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp)
                .offset(y = -(sheetHeightDp + 16.dp)),
        ) {
            state.selectedCamera?.let { c ->
                CameraSheet(
                    feed = c,
                    updatedLabel = vm.cameraUpdatedLabel(c),
                    onClose = vm::dismissCamera,
                )
            }
        }
    }
}

// --------------------------------------------------------------------- bits

@Composable
private fun SearchBar(
    query: String,
    active: Boolean,
    onQueryChange: (String) -> Unit,
    onActiveChange: (Boolean) -> Unit,
    onMyLocation: () -> Unit,
) {
    val pill = RoundedCornerShape(26.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .glassPanel(pill),
    ) {
        Icon(
            Icons.Outlined.Search,
            contentDescription = "Search",
            tint = TextSecondary,
            modifier = Modifier.padding(start = 16.dp).size(20.dp),
        )
        BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            singleLine = true,
            textStyle = TextStyle(color = TextPrimary, fontSize = 16.sp),
            cursorBrush = SolidColor(Accent),
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 10.dp)
                .clickable { onActiveChange(true) },
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) {
                        Text(
                            "Search city or place",
                            color = TextSecondary,
                            fontSize = 16.sp,
                        )
                    }
                    inner()
                }
            },
        )
        if (active && query.isNotEmpty()) {
            Icon(
                Icons.Outlined.Close,
                contentDescription = "Clear",
                tint = TextSecondary,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .clickable { onQueryChange("") }
                    .padding(8.dp),
            )
        }
        // Round my-location button, 44dp, inside the bar's right end.
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .padding(end = 6.dp)
                .size(44.dp)
                .clip(CircleShape)
                .background(AccentSoft)
                .clickable { onMyLocation() },
        ) {
            Icon(
                Icons.Outlined.MyLocation,
                contentDescription = "My location",
                tint = Accent,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun LayerChipsRow(
    labelsOn: Boolean,
    radarOn: Boolean,
    cloudsOn: Boolean,
    flightsOn: Boolean,
    camerasOn: Boolean,
    onToggle: (Layer) -> Unit,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        LayerChip("Labels", Icons.Outlined.Label, labelsOn, { onToggle(Layer.LABELS) })
        LayerChip("Radar", Icons.Outlined.WaterDrop, radarOn, { onToggle(Layer.RADAR) })
        LayerChip("Clouds", Icons.Outlined.CloudQueue, cloudsOn, { onToggle(Layer.CLOUDS) })
        LayerChip("Flights", Icons.Outlined.Flight, flightsOn, { onToggle(Layer.FLIGHTS) })
        LayerChip("Cameras", Icons.Outlined.Videocam, camerasOn, { onToggle(Layer.CAMERAS) })
    }
}

@Composable
private fun RailButton(
    glyph: String? = null,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    tint: Color = TextPrimary,
    rotateDeg: Float = 0f,
    contentDesc: String,
    onClick: () -> Unit,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(48.dp)
            .glassPanel(CircleShape)
            .clickable(onClick = onClick),
    ) {
        when {
            glyph != null -> Text(glyph, color = TextPrimary, fontSize = 22.sp)
            icon != null -> Icon(icon, contentDescription = contentDesc, tint = tint, modifier = Modifier.rotate(rotateDeg))
        }
    }
}

@Composable
private fun SearchResultsOverlay(
    results: List<GeoResult>,
    loading: Boolean,
    onChosen: (GeoResult) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .glassPanel(RoundedCornerShape(20.dp))
            .padding(vertical = 8.dp),
    ) {
        if (loading) {
            Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Accent, modifier = Modifier.size(22.dp))
            }
            return@Column
        }
        if (results.isEmpty()) {
            Text(
                "No places found",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                modifier = Modifier.padding(16.dp),
            )
            return@Column
        }
        LazyColumn {
            itemsIndexed(results, key = { _, r -> "${r.lat},${r.lon},${r.name}" }) { index, r ->
                StaggeredResult(index, r, onChosen)
            }
        }
    }
}

/** Results stagger in: 40 ms apart, fade + 8dp rise (spec §Motion). */
@Composable
private fun StaggeredResult(index: Int, result: GeoResult, onChosen: (GeoResult) -> Unit) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(index * 40L)
        visible = true
    }
    val alpha by animateFloatAsState(if (visible) 1f else 0f, tween(200), label = "resAlpha")
    val ty by animateFloatAsState(if (visible) 0f else 8f, tween(200), label = "resTy")
    val density = LocalDensity.current
    Column(
        modifier = Modifier
            .graphicsLayer {
                this.alpha = alpha
                translationY = with(density) { ty.dp.toPx() }
            }
            .clickable { onChosen(result) }
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Text(result.name, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
        val sub = listOfNotNull(result.region, result.country).joinToString(", ")
        if (sub.isNotBlank()) {
            Text(sub, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
    }
}

@Composable
private fun RadarBar(
    playing: Boolean,
    frame: RadarFrame?,
    frameIndex: Int,
    frameCount: Int,
    onPlayPause: () -> Unit,
    onScrub: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val fmt = remember { java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .glassPanel(RoundedCornerShape(14.dp))
            .padding(horizontal = 8.dp),
    ) {
        // Play button morphs to pause (crossfade, 120 ms).
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(40.dp).clip(CircleShape).clickable(onClick = onPlayPause),
        ) {
            androidx.compose.animation.Crossfade(targetState = playing, label = "playPause") { isPlaying ->
                Icon(
                    imageVector = if (isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    tint = Accent,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        // Time label ticks with the frame.
        Text(
            text = frame?.let { fmt.format(java.util.Date(it.epochSec * 1000)) } ?: "--:--",
            style = MaterialTheme.typography.bodyMedium,
            color = TextPrimary,
        )
        Spacer(Modifier.width(12.dp))
        Slider(
            value = if (frameCount > 1) frameIndex.toFloat() / (frameCount - 1) else 0f,
            onValueChange = { v -> onScrub((v * (frameCount - 1)).toInt().coerceIn(0, frameCount - 1)) },
            modifier = Modifier.weight(1f),
            colors = SliderDefaults.colors(
                thumbColor = Accent,
                activeTrackColor = Accent,
                inactiveTrackColor = TextSecondary.copy(alpha = 0.3f),
            ),
        )
    }
}

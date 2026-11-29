package com.liveearth.app.map

import android.animation.ValueAnimator
import android.content.Context
import android.util.Log
import com.liveearth.app.data.CameraFeed
import com.liveearth.app.data.CloudLayer
import com.liveearth.app.data.Flight
import com.liveearth.app.data.RadarFrame
import com.liveearth.app.data.RadarPlayback
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.RasterLayer
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.android.style.sources.RasterSource
import org.maplibre.android.style.sources.TileSet

/**
 * Thin, UI-agnostic wrapper over MapLibre. Owns:
 *  - Esri World Imagery base + optional reference labels (attribution overlay is
 *    drawn by Compose, spec requires it visible bottom-left above the sheet),
 *  - layer toggles (labels / radar / clouds),
 *  - flight & camera symbol layers with smooth gliding,
 *  - radar frame cross-fade playback,
 *  - tapped-place pulse, camera fly-to animations.
 */
class MapController(private val context: Context) {

    private var mapView: MapView? = null
    private var map: MapLibreMap? = null
    private var style: Style? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    // --- callbacks into the Compose layer ---
    var onMapTap: ((LatLng) -> Unit)? = null
    var onFlightTap: ((Flight) -> Unit)? = null
    var onCameraTap: ((CameraFeed) -> Unit)? = null
    var onBearingChanged: ((Float) -> Unit)? = null
    var onCameraIdle: ((LatLng, Double) -> Unit)? = null

    val isReady get() = map != null && style != null
    val cameraPosition: LatLng? get() = map?.cameraPosition?.target
    val cameraZoom: Double get() = map?.cameraPosition?.zoom ?: 2.0
    val cameraBearing: Float get() = map?.cameraPosition?.bearing ?: 0f

    /** Visible lat/lon bounds of the current viewport, if the map is ready. */
    val visibleBounds: org.maplibre.android.geometry.LatLngBounds?
        get() = map?.projection?.visibleRegion?.latLngBounds

    private var labelsLayer: RasterLayer? = null
    private var cloudsLayer: RasterLayer? = null
    private var flightsSource = GeoJsonSource("src-flights")
    private var camerasSource = GeoJsonSource("src-cameras")
    private var tapSource = GeoJsonSource("src-tap")

    private val radarLayers = mutableListOf<RasterLayer>()
    private val radarSources = mutableListOf<RasterSource>()
    private var radarFadeAnimator: ValueAnimator? = null
    private var currentRadarIndex = -1

    private var flightGlideJob: Job? = null
    private var renderedFlights = mapOf<String, RenderedFlight>()

    private var pulseAnimator: ValueAnimator? = null

    fun attach(view: MapView, onReady: () -> Unit) {
        mapView = view
        view.getMapAsync { m ->
            map = m
            m.uiSettings.apply {
                isAttributionEnabled = false // replaced by our Compose overlay (spec §2)
                isLogoEnabled = false
                isCompassEnabled = false     // custom rail compass
                isTiltGesturesEnabled = true
            }
            m.addOnCameraMoveListener {
                onBearingChanged?.invoke(m.cameraPosition.bearing)
            }
            m.addOnCameraIdleListener {
                val pos = m.cameraPosition
                pos.target?.let { onCameraIdle?.invoke(it, pos.zoom) }
            }
            m.setOnMapClickListener { point ->
                handleMapClick(point)
                true
            }
            m.setStyle(buildBaseStyle()) { s ->
                style = s
                addSprites(s)
                addOverlaySources(s)
                onReady()
            }
        }
    }

    fun detach() {
        flightGlideJob?.cancel()
        radarFadeAnimator?.cancel()
        pulseAnimator?.cancel()
        mapView = null
        map = null
        style = null
    }

    // ------------------------------------------------------------------ base

    private fun buildBaseStyle(): Style.Builder {
        val imagery = RasterSource(
            "esri-imagery",
            TileSet(
                "2.1.0",
                arrayOf(
                    "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/{z}/{y}/{x}"
                )
            ).apply {
                minZoom = 0.0
                maxZoom = 19.0
                attribution = "Powered by Esri — Imagery © Esri, Maxar, Earthstar Geographics"
            },
            256
        )
        val labels = RasterSource(
            "esri-labels",
            TileSet(
                "2.1.0",
                arrayOf(
                    "https://server.arcgisonline.com/ArcGIS/rest/services/Reference/World_Boundaries_and_Places/MapServer/tile/{z}/{y}/{x}"
                )
            ).apply {
                minZoom = 0.0
                maxZoom = 19.0
            },
            256
        )
        return Style.Builder()
            .withSource(imagery)
            .withLayer(RasterLayer("layer-imagery", "esri-imagery"))
            .withSource(labels)
    }

    private fun addSprites(s: Style) {
        runCatching {
            s.addImage("plane", MarkerBitmaps.plane(context))
            s.addImage("camera", MarkerBitmaps.camera(context))
        }.onFailure { Log.w("MapController", "sprite add failed", it) }
    }

    private fun addOverlaySources(s: Style) {
        // Radar sits above imagery but below everything symbolic.
        // Clouds above radar. Flights/cameras/tap on top.

        // Flights
        s.addSource(flightsSource)
        s.addLayer(
            SymbolLayer("layer-flights", "src-flights").withProperties(
                PropertyFactory.iconImage("plane"),
                PropertyFactory.iconAllowOverlap(true),
                PropertyFactory.iconIgnorePlacement(true),
                PropertyFactory.iconSize(0.8f),
                PropertyFactory.iconRotate(Expression.get("heading")),
                PropertyFactory.iconRotationAlignment(Property.ICON_ROTATION_ALIGNMENT_MAP),
                PropertyFactory.symbolSortKey(Expression.get("alt")),
            )
        )

        // Cameras
        s.addSource(camerasSource)
        s.addLayer(
            SymbolLayer("layer-cameras", "src-cameras").withProperties(
                PropertyFactory.iconImage("camera"),
                PropertyFactory.iconAllowOverlap(true),
                PropertyFactory.iconIgnorePlacement(true),
                PropertyFactory.iconSize(0.8f),
            )
        )

        // Tapped-place pulse
        s.addSource(tapSource)
        s.addLayer(
            CircleLayer("layer-tap", "src-tap").withProperties(
                PropertyFactory.circleRadius(8f),
                PropertyFactory.circleColor("#2FD4C4"),
                PropertyFactory.circleOpacity(0.0f),
                PropertyFactory.circleStrokeColor("#2FD4C4"),
                PropertyFactory.circleStrokeWidth(1.5f),
                PropertyFactory.circleStrokeOpacity(0.0f),
            )
        )
    }

    // ---------------------------------------------------------------- camera

    /** Spec: fly-to ease-in-out 900–1400 ms. MapLibre default fly-to is exactly that. */
    fun flyTo(lat: Double, lon: Double, zoom: Double? = null, bearing: Double = 0.0) {
        val m = map ?: return
        val target = LatLng(lat, lon)
        val builder = org.maplibre.android.camera.CameraPosition.Builder(m.cameraPosition)
            .target(target)
            .bearing(bearing)
            .tilt(0.0)
        zoom?.let { builder.zoom(it) }
        m.animateCamera(CameraUpdateFactory.newCameraPosition(builder.build()), 1200)
    }

    fun zoomIn() = map?.animateCamera(CameraUpdateFactory.zoomIn())
    fun zoomOut() = map?.animateCamera(CameraUpdateFactory.zoomOut())
    fun resetBearing() = map?.animateCamera(CameraUpdateFactory.bearingTo(0.0))

    // ---------------------------------------------------------------- labels

    fun setLabelsVisible(visible: Boolean) {
        val s = style ?: return
        if (!visible) {
            labelsLayer?.let { s.removeLayer(it) }
            labelsLayer = null
            return
        }
        if (labelsLayer == null) {
            val layer = RasterLayer("layer-labels", "esri-labels")
            s.addLayer(layer)
            labelsLayer = layer
        }
    }

    // ---------------------------------------------------------------- radar

    fun showRadar(playback: RadarPlayback) {
        val s = style ?: return
        hideRadarLayers()
        radarLayers.clear()
        radarSources.clear()
        // Preload all frames as sources (past + nowcast); each gets its own layer.
        playback.frames.take(MAX_RADAR_FRAMES).forEachIndexed { i, frame ->
            val url = radarTileUrl(playback.host, frame.path)
            val src = RasterSource(
                "radar-src-$i",
                TileSet("2.1.0", arrayOf(url)).apply {
                    minZoom = 0.0
                    maxZoom = 12.0
                },
                256
            )
            val layer = RasterLayer("radar-layer-$i", "radar-src-$i").withProperties(
                PropertyFactory.rasterOpacity(if (i == 0) 0.85f else 0.0f),
                PropertyFactory.rasterFadeDuration(0),
            )
            runCatching {
                s.addSource(src)
                s.addLayerBelow(layer, "layer-flights")
                radarSources.add(src)
                radarLayers.add(layer)
            }.onFailure { Log.w("MapController", "radar frame $i failed", it) }
        }
        currentRadarIndex = if (radarLayers.isEmpty()) -1 else 0
    }

    fun hideRadar() {
        hideRadarLayers()
        radarLayers.clear()
        currentRadarIndex = -1
    }

    private fun hideRadarLayers() {
        val s = style ?: return
        radarFadeAnimator?.cancel()
        radarLayers.forEach { runCatching { s.removeLayer(it) } }
        radarSources.forEach { runCatching { s.removeSource(it) } }
        radarSources.clear()
    }

    val radarFrameCount get() = radarLayers.size
    val radarIndex get() = currentRadarIndex

    /**
     * Cross-fade between radar frames over ~180 ms. With [animate] = false the
     * frame switches instantly (scrubbing).
     */
    fun showRadarFrame(index: Int, animate: Boolean = true) {
        val layers = radarLayers
        if (index !in layers.indices || index == currentRadarIndex) return
        val from = currentRadarIndex
        radarFadeAnimator?.cancel()
        if (!animate || from !in layers.indices) {
            from.safeForEach { layers[it].setProperties(PropertyFactory.rasterOpacity(0.0f)) }
            layers[index].setProperties(PropertyFactory.rasterOpacity(0.85f))
            currentRadarIndex = index
            return
        }
        val start = System.currentTimeMillis()
        radarFadeAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 180
            addUpdateListener { anim ->
                val t = anim.animatedValue as Float
                runCatching {
                    layers[from].setProperties(PropertyFactory.rasterOpacity(0.85f * (1 - t)))
                    layers[index].setProperties(PropertyFactory.rasterOpacity(0.85f * t))
                }
                if (System.currentTimeMillis() - start >= duration) currentRadarIndex = index
            }
            start()
        }
        currentRadarIndex = index
    }

    private fun radarTileUrl(host: String, path: String, z: Int = 2, x: Int = 0, y: Int = 0): String =
        // MapLibre expands {z}/{x}/{y} in TileSet URLs.
        "$host$path/256/{z}/{x}/{y}/2/1_1.png"

    // --------------------------------------------------------------- clouds

    fun showClouds(cloud: CloudLayer) {
        val s = style ?: return
        hideClouds()
        val src = RasterSource(
            "gibs-src",
            TileSet("2.1.0", arrayOf(cloud.tileUrlTemplate)).apply {
                minZoom = 0.0
                maxZoom = 9.0
            },
            256
        )
        val layer = RasterLayer("gibs-layer", "gibs-src").withProperties(
            PropertyFactory.rasterOpacity(0.6f),
            PropertyFactory.rasterFadeDuration(400),
        )
        runCatching {
            s.addSource(src)
            s.addLayerBelow(layer, "layer-flights")
            cloudsLayer = layer
        }.onFailure { Log.w("MapController", "clouds layer failed", it) }
    }

    fun hideClouds() {
        val s = style ?: return
        cloudsLayer?.let {
            runCatching { s.removeLayer(it) }
            cloudsLayer = null
        }
        runCatching { s.removeSource("gibs-src") }
    }

    // -------------------------------------------------------------- flights

    /**
     * Replace the flight marker set. Markers glide from their previous position
     * to the new one along heading over [glideMs] — updates at 10 fps so motion
     * eases and never snaps (spec §Motion).
     */
    fun updateFlights(newFlights: List<Flight>, glideMs: Long = 2000) {
        flightGlideJob?.cancel()
        val from = renderedFlights
        val to = newFlights.associateBy { it.icao24 }

        if (from.isEmpty()) {
            renderedFlights = to.mapValues { RenderedFlight(it.value, it.value.lat, it.value.lon, it.value.heading ?: 0.0) }
            pushFlights(renderedFlights.values.toList())
            return
        }

        flightGlideJob = scope.launch {
            val start = System.currentTimeMillis()
            while (isActive) {
                val t = ((System.currentTimeMillis() - start).toFloat() / glideMs).coerceIn(0f, 1f)
                val eased = t * t * (3 - 2 * t) // smoothstep ease
                renderedFlights = to.mapValues { (_, f) ->
                    val prev = from[f.icao24]
                    if (prev == null || (f.lat == prev.flight.lat && f.lon == prev.flight.lon)) {
                        RenderedFlight(f, f.lat, f.lon, f.heading ?: 0.0)
                    } else {
                        RenderedFlight(
                            flight = f,
                            lat = prev.lat + (f.lat - prev.lat) * eased,
                            lon = prev.lon + (f.lon - prev.lon) * eased,
                            heading = lerpAngle(prev.heading, f.heading ?: prev.heading, eased),
                        )
                    }
                }
                pushFlights(renderedFlights.values.toList())
                if (t >= 1f) break
                delay(100) // 10 fps marker updates (spec)
            }
        }
    }

    fun hideFlights() {
        flightGlideJob?.cancel()
        renderedFlights = emptyMap()
        runCatching { flightsSource.setGeoJson(FeatureCollection.fromFeatures(emptyList())) }
    }

    private fun pushFlights(list: List<RenderedFlight>) {
        val features = list.map { r ->
            Feature.fromGeometry(Point.fromLngLat(r.lon, r.lat)).apply {
                addStringProperty("icao", r.flight.icao24)
                addStringProperty("cs", r.flight.callsign)
                addStringProperty("country", r.flight.originCountry)
                addNumberProperty("heading", r.heading)
                addNumberProperty("alt", r.flight.altitudeM ?: 0.0)
                addNumberProperty("spd", r.flight.velocityMs ?: 0.0)
            }
        }
        runCatching { flightsSource.setGeoJson(FeatureCollection.fromFeatures(features)) }
    }

    // -------------------------------------------------------------- cameras

    fun updateCameras(feeds: List<CameraFeed>) {
        val features = feeds.map { c ->
            Feature.fromGeometry(Point.fromLngLat(c.lon, c.lat)).apply {
                addStringProperty("id", c.id)
            }
        }
        runCatching { camerasSource.setGeoJson(FeatureCollection.fromFeatures(features)) }
    }

    fun hideCameras() {
        runCatching { camerasSource.setGeoJson(FeatureCollection.fromFeatures(emptyList())) }
    }

    // ------------------------------------------------------------ tap pulse

    fun showTapPulse(lat: Double, lon: Double) {
        val s = style ?: return
        pulseAnimator?.cancel()
        tapSource.setGeoJson(Feature.fromGeometry(Point.fromLngLat(lon, lat)))
        val layer = s.getLayer("layer-tap") as? CircleLayer ?: return
        pulseAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 1400
            repeatCount = 1
            addUpdateListener { anim ->
                val t = anim.animatedValue as Float
                val radius = 8f + t * 22f
                val alpha = 0.8f * (1 - t)
                runCatching {
                    layer.setProperties(
                        PropertyFactory.circleRadius(radius),
                        PropertyFactory.circleOpacity(alpha),
                        PropertyFactory.circleStrokeOpacity(alpha),
                    )
                }
            }
            start()
        }
    }

    // -------------------------------------------------------------- clicks

    private fun handleMapClick(point: android.graphics.PointF) {
        val m = map ?: return
        runCatching {
            val features = m.queryRenderedFeatures(point, "layer-flights", "layer-cameras")
            val top = features.firstOrNull()
            if (top != null) {
                when (top.layerId()) {
                    "layer-flights" -> {
                        val icao = top.prop("icao")
                        val f = renderedFlights[icao]?.flight
                        if (f != null) { onFlightTap?.invoke(f); return }
                    }
                    "layer-cameras" -> {
                        onCameraTapById?.invoke(top.prop("id"))
                        return
                    }
                }
            }
        }
        m.cameraPosition.target?.let { onMapTap?.invoke(it) }
    }

    /** Set by the Compose layer because it owns the camera list state. */
    var onCameraTapById: ((String?) -> Unit)? = null

    /** String property read that works on both Gson- and kotlinx-backed geojson. */
    private fun Feature.prop(key: String): String? =
        getProperty(key)?.toString()?.removeSurrounding("\"")?.takeIf { it != "null" && it.isNotBlank() }

    private data class RenderedFlight(
        val flight: Flight,
        val lat: Double,
        val lon: Double,
        val heading: Double,
    )

    private fun Int.safeForEach(block: (Int) -> Unit) {
        if (this >= 0) block(this)
    }

    private fun lerpAngle(a: Double, b: Double, t: Float): Double {
        var d = (b - a) % 360.0
        if (d > 180) d -= 360
        if (d < -180) d += 360
        return (a + d * t + 360) % 360
    }

    companion object {
        private const val MAX_RADAR_FRAMES = 14
    }
}

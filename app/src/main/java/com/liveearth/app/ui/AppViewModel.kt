package com.liveearth.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.liveearth.app.LiveEarthApp
import com.liveearth.app.data.CameraFeed
import com.liveearth.app.data.CloudLayer
import com.liveearth.app.data.Flight
import com.liveearth.app.data.GeoResult
import com.liveearth.app.data.RadarPlayback
import com.liveearth.app.data.WeatherBundle
import com.liveearth.app.location.LocationProvider
import com.liveearth.app.map.MapController
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class AppScreen { Map, Settings, Credits }
enum class Layer { LABELS, RADAR, CLOUDS, FLIGHTS, CAMERAS }

data class AppUiState(
    val screen: AppScreen = AppScreen.Map,
    // search
    val searchQuery: String = "",
    val searchActive: Boolean = false,
    val searchResults: List<GeoResult> = emptyList(),
    val searchLoading: Boolean = false,
    // selected place + weather
    val selectedLat: Double = KARACHI_LAT,
    val selectedLon: Double = KARACHI_LON,
    val placeName: String = "Karachi",
    val weather: WeatherBundle? = null,
    val weatherLoading: Boolean = false,
    val weatherError: String? = null,
    // layers
    val labelsOn: Boolean = true,
    val radarOn: Boolean = false,
    val cloudsOn: Boolean = false,
    val flightsOn: Boolean = false,
    val camerasOn: Boolean = false,
    // radar playback
    val radar: RadarPlayback? = null,
    val radarPlaying: Boolean = false,
    val radarIndex: Int = 0,
    // clouds
    val cloudInfo: CloudLayer? = null,
    // flights
    val flights: List<Flight> = emptyList(),
    val flightsNote: String? = null,          // "Zoom in…" / offline label
    // cameras
    val cameras: List<CameraFeed> = emptyList(),
    val camerasNote: String? = null,
    // detail cards
    val selectedFlight: Flight? = null,
    val selectedCamera: CameraFeed? = null,
    // map
    val bearing: Float = 0f,
    val mapReady: Boolean = false,
    // settings explain hook
    val showCameraKeyHint: Boolean = false,
) {
    companion object {
        const val KARACHI_LAT = 24.8607
        const val KARACHI_LON = 67.0011
    }
}

class AppViewModel(app: Application) : AndroidViewModel(app) {

    private val container = (app as LiveEarthApp).container
    private val locationProvider = LocationProvider(app)
    private val clock = SimpleDateFormat("HH:mm", Locale.getDefault())

    var mapController: MapController? = null
        private set

    private val _state = MutableStateFlow(AppUiState())
    val state: StateFlow<AppUiState> = _state.asStateFlow()

    private var radarJob: Job? = null
    private var flightsJob: Job? = null
    private var camerasJob: Job? = null
    private var lastGoodFlightsAt: Long = 0
    private var searchJob: Job? = null

    // ------------------------------------------------------------ lifecycle

    /** Called once the Compose layer has created the MapController. */
    fun bindMap(controller: MapController) {
        if (mapController === controller) return
        mapController = controller
        controller.onMapTap = { latLng -> onMapTapped(latLng.latitude, latLng.longitude) }
        controller.onFlightTap = { f -> _state.update { it.copy(selectedFlight = f) } }
        controller.onCameraTapById = { id ->
            if (id != null) {
                _state.value.cameras.firstOrNull { it.id == id }
                    ?.let { c -> _state.update { it.copy(selectedCamera = c) } }
            }
        }
        controller.onBearingChanged = { b -> _state.update { it.copy(bearing = b) } }
        controller.onCameraIdle = { _, _ -> if (_state.value.flightsOn) refreshFlightsNow() }
    }

    fun onMapReady() {
        _state.update { it.copy(mapReady = true) }
        restoreLayers()
        locateInitialPosition()
    }

    fun unbindMap() {
        mapController = null
    }

    private fun restoreLayers() {
        val c = mapController ?: return
        val s = _state.value
        c.setLabelsVisible(s.labelsOn)
        if (s.radarOn) startRadar() else c.hideRadar()
        if (!s.cloudsOn) c.hideClouds()
        if (!s.flightsOn) c.hideFlights() else startFlights()
        if (!s.camerasOn) c.hideCameras()
    }

    private var initialLocated = false

    /** Spec §4/Acceptance 1: user location if permitted, else Karachi fallback. */
    fun locateInitialPosition(force: Boolean = false) {
        if (initialLocated && !force) return
        initialLocated = true
        viewModelScope.launch {
            val loc = locationProvider.lastKnownLocation()
            val lat = loc?.latitude ?: AppUiState.KARACHI_LAT
            val lon = loc?.longitude ?: AppUiState.KARACHI_LON
            _state.update { it.copy(selectedLat = lat, selectedLon = lon) }
            mapController?.flyTo(lat, lon, zoom = 10.0)
            refreshWeather(lat, lon, loc?.let { "My location" } ?: "Karachi")
        }
    }

    // -------------------------------------------------------------- search

    fun onSearchQueryChange(q: String) {
        _state.update { it.copy(searchQuery = q) }
        searchJob?.cancel()
        if (q.length < 2) {
            _state.update { it.copy(searchResults = emptyList(), searchLoading = false) }
            return
        }
        searchJob = viewModelScope.launch {
            delay(350) // debounce
            _state.update { it.copy(searchLoading = true) }
            val result = container.geocode.search(q)
            _state.update {
                it.copy(
                    searchLoading = false,
                    searchResults = result.getOrDefault(emptyList()),
                )
            }
        }
    }

    fun setSearchActive(active: Boolean) {
        _state.update { it.copy(searchActive = active) }
    }

    fun onSearchResultChosen(r: GeoResult) {
        _state.update {
            it.copy(
                searchActive = false,
                searchResults = emptyList(),
                searchQuery = r.name,
                selectedLat = r.lat,
                selectedLon = r.lon,
                placeName = r.name,
                weather = null,
            )
        }
        mapController?.flyTo(r.lat, r.lon, zoom = 10.0)
        refreshWeather(r.lat, r.lon, r.name)
    }

    // -------------------------------------------------------------- weather

    fun onMapTapped(lat: Double, lon: Double) {
        _state.update { it.copy(selectedFlight = null, selectedCamera = null) }
        mapController?.showTapPulse(lat, lon)
        refreshWeather(lat, lon, null) // name resolved by reverse geocode
    }

    fun refreshWeather(lat: Double, lon: Double, knownName: String?) {
        viewModelScope.launch {
            _state.update { it.copy(weatherLoading = true, weatherError = null) }
            val name = knownName ?: container.geocode.reverse(lat, lon).getOrNull()
                ?: "%.3f, %.3f".format(lat, lon)
            val result = container.weather.fetch(lat, lon, name)
            result.onSuccess { bundle ->
                _state.update {
                    it.copy(
                        weather = bundle,
                        placeName = name,
                        selectedLat = lat,
                        selectedLon = lon,
                        weatherLoading = false,
                    )
                }
            }.onFailure { e ->
                _state.update {
                    it.copy(weatherLoading = false, weatherError = e.message ?: "Weather unavailable")
                }
            }
        }
    }

    fun retryWeather() = refreshWeather(_state.value.selectedLat, _state.value.selectedLon, _state.value.placeName)

    // --------------------------------------------------------------- layers

    fun toggleLayer(layer: Layer) {
        when (layer) {
            Layer.LABELS -> {
                val on = !_state.value.labelsOn
                _state.update { it.copy(labelsOn = on) }
                mapController?.setLabelsVisible(on)
            }
            Layer.RADAR -> {
                val on = !_state.value.radarOn
                _state.update { it.copy(radarOn = on) }
                if (on) startRadar() else {
                    stopRadarPlayback()
                    mapController?.hideRadar()
                }
            }
            Layer.CLOUDS -> {
                val on = !_state.value.cloudsOn
                _state.update { it.copy(cloudsOn = on) }
                if (on) startClouds() else {
                    _state.update { it.copy(cloudInfo = null) }
                    mapController?.hideClouds()
                }
            }
            Layer.FLIGHTS -> {
                val on = !_state.value.flightsOn
                _state.update { it.copy(flightsOn = on, flightsNote = null) }
                if (on) startFlights() else {
                    stopFlights()
                    mapController?.hideFlights()
                }
            }
            Layer.CAMERAS -> {
                val on = !_state.value.camerasOn
                if (on && !container.cameras.hasAnySource) {
                    // Spec §4: no key → open Settings with one explanatory line, never fakes.
                    _state.update { it.copy(showCameraKeyHint = true, screen = AppScreen.Settings) }
                    return
                }
                _state.update { it.copy(camerasOn = on, camerasNote = null, showCameraKeyHint = false) }
                if (on) startCameras() else {
                    stopCameras()
                    mapController?.hideCameras()
                }
            }
        }
    }

    fun consumeCameraKeyHint() = _state.update { it.copy(showCameraKeyHint = false) }

    // --------------------------------------------------------------- radar

    private fun startRadar() {
        viewModelScope.launch {
            val result = container.radar.fetchPlayback()
            result.onSuccess { playback ->
                _state.update { it.copy(radar = playback, radarIndex = 0, radarPlaying = true) }
                mapController?.showRadar(playback)
                startRadarPlaybackLoop()
            }.onFailure {
                _state.update { it.copy(radarOn = false, radar = null) }
            }
        }
    }

    private fun startRadarPlaybackLoop() {
        radarJob?.cancel()
        radarJob = viewModelScope.launch {
            while (true) {
                val s = _state.value
                val playback = s.radar ?: break
                if (s.radarPlaying && playback.frames.size > 1) {
                    val next = (s.radarIndex + 1) % playback.frames.size
                    _state.update { it.copy(radarIndex = next) }
                    mapController?.showRadarFrame(next, animate = true)
                }
                val baseDelay = 700L
                val speed = container.settings.radarSpeed.coerceIn(0.25f, 4f)
                delay((baseDelay / speed).toLong().coerceAtLeast(120))
            }
        }
    }

    private fun stopRadarPlaybackLoop() {
        radarJob?.cancel()
        radarJob = null
    }

    fun pauseRadar() {
        _state.update { it.copy(radarPlaying = false) }
        stopRadarPlaybackLoop()
    }

    fun playRadar() {
        _state.update { it.copy(radarPlaying = true) }
        startRadarPlaybackLoop()
    }

    fun stopRadarPlayback() {
        stopRadarPlaybackLoop()
        _state.update { it.copy(radarPlaying = false, radar = null, radarIndex = 0) }
    }

    /** Scrub: pause on the chosen frame and show it instantly (spec §2 radar bar). */
    fun scrubRadar(index: Int) {
        val count = _state.value.radar?.frames?.size ?: return
        if (index !in 0 until count) return
        _state.update { it.copy(radarIndex = index, radarPlaying = false) }
        stopRadarPlaybackLoop()
        mapController?.showRadarFrame(index, animate = false)
    }

    // -------------------------------------------------------------- clouds

    private fun startClouds() {
        val c = mapController ?: return
        val center = c.cameraPosition
        val layer = container.clouds.layerFor(
            center?.latitude ?: _state.value.selectedLat,
            center?.longitude ?: _state.value.selectedLon,
        )
        _state.update { it.copy(cloudInfo = layer) }
        c.showClouds(layer)
    }

    // ------------------------------------------------------------- flights

    private fun startFlights() {
        flightsJob?.cancel()
        flightsJob = viewModelScope.launch {
            while (true) {
                refreshFlightsNow()
                delay(container.flights.pollIntervalSeconds * 1000L)
            }
        }
    }

    private fun stopFlights() {
        flightsJob?.cancel()
        flightsJob = null
        _state.update { it.copy(flights = emptyList(), flightsNote = null) }
    }

    fun refreshFlightsNow() {
        val c = mapController ?: return
        if (!_state.value.flightsOn) return
        val zoom = c.cameraZoom
        if (zoom < MIN_FLIGHT_ZOOM) {
            _state.update { it.copy(flightsNote = "Zoom in to see all flights") }
            return
        }
        val bounds = c.visibleBounds ?: return
        viewModelScope.launch {
            val result = container.flights.fetchBBox(
                lamin = bounds.latitudeSouth,
                lomin = bounds.longitudeWest,
                lamax = bounds.latitudeNorth,
                lomax = bounds.longitudeEast,
            )
            result.onSuccess { list ->
                lastGoodFlightsAt = System.currentTimeMillis()
                _state.update { it.copy(flights = list, flightsNote = null) }
                mapController?.updateFlights(list, glideMs = container.flights.pollIntervalSeconds * 1000L)
            }.onFailure {
                // Keep last good data, label it (spec §4) — never invent numbers.
                val label = if (lastGoodFlightsAt > 0) {
                    "Offline — showing last data (${clock.format(Date(lastGoodFlightsAt))})"
                } else "Flights unavailable right now"
                _state.update { it.copy(flightsNote = label) }
            }
        }
    }

    fun dismissFlight() = _state.update { it.copy(selectedFlight = null) }

    // ------------------------------------------------------------- cameras

    private fun startCameras() {
        camerasJob?.cancel()
        camerasJob = viewModelScope.launch {
            refreshCamerasNow()
        }
    }

    private fun stopCameras() {
        camerasJob?.cancel()
        camerasJob = null
        _state.update { it.copy(cameras = emptyList(), camerasNote = null, selectedCamera = null) }
    }

    fun refreshCamerasNow() {
        val c = mapController ?: return
        if (!_state.value.camerasOn) return
        val center = c.cameraPosition ?: return
        viewModelScope.launch {
            val result = container.cameras.fetchNearby(center.latitude, center.longitude)
            result.onSuccess { feeds ->
                _state.update { it.copy(cameras = feeds, camerasNote = null) }
                mapController?.updateCameras(feeds)
            }.onFailure {
                _state.update { it.copy(camerasNote = "Cameras unavailable right now") }
            }
        }
    }

    fun dismissCamera() = _state.update { it.copy(selectedCamera = null) }

    fun cameraUpdatedLabel(feed: CameraFeed): String = container.cameras.updatedLabel(feed)

    // ------------------------------------------------------------- screens

    fun openSettings() = _state.update { it.copy(screen = AppScreen.Settings) }
    fun openCredits() = _state.update { it.copy(screen = AppScreen.Credits) }
    fun backToMap() = _state.update { it.copy(screen = AppScreen.Map, showCameraKeyHint = false) }

    fun myLocationClicked() = locateInitialPosition(force = true)

    fun zoomIn() = mapController?.zoomIn()
    fun zoomOut() = mapController?.zoomOut()
    fun resetCompass() = mapController?.resetBearing()

    override fun onCleared() {
        stopRadarPlaybackLoop()
        stopFlights()
        stopCameras()
        super.onCleared()
    }

    companion object {
        /** Below this zoom the world bbox would torch the OpenSky credit budget. */
        const val MIN_FLIGHT_ZOOM = 5.0
    }
}

# Live Earth

A cinematic live satellite map app for Android: real satellite imagery, live rain
radar, near-real-time clouds, live flights and public traffic cameras — with
flagship motion design. All data comes from free public APIs. No demo data, no
fake numbers.

![Stack](https://img.shields.io/badge/Kotlin-2.0.21-7F52FF) ![Min SDK](https://img.shields.io/badge/minSdk-26-3DDC84) ![Target SDK](https://img.shields.io/badge/targetSdk-35-3DDC84)

## Features

- **Satellite map** — Esri World Imagery over MapLibre Native (smooth pan / pinch-zoom / rotate / tilt, 200 MB disk tile cache).
- **Search** — Open-Meteo geocoding; picking a result flies the camera there (900–1400 ms ease-in-out) and loads real weather.
- **Weather** — Open-Meteo: current conditions, 24-hour strip, 7-day outlook, sunrise/sunset, feels-like, pressure. Cached per point; on failure the last good data is shown labelled *"Offline — showing last data"*.
- **Rain radar** — RainViewer frames + nowcast with play/pause, scrub slider, cross-fading frames and per-frame time label.
- **Clouds** — NASA GIBS, layer chosen by solar position at the map centre (corrected reflectance by day, Day/Night Band at night); frame time and honest latency note always shown.
- **Flights** — OpenSky Network live state vectors in the visible bounding box only; markers glide along heading between polls; tap a plane for its card. Anonymous tier respected (12 s polling, marker cap, "Zoom in to see all flights" when zoomed out). Optional free OAuth2 client in Settings raises the quota 10×.
- **Cameras** — public webcams via Windy Webcams and TfL JamCams **only** (optional free keys). No key → Settings opens with an explanation; a failed feed shows *"Camera unavailable right now"*, never a black box.
- **Honesty** — satellite imagery is real photography, never labelled "live"; every panel shows its update time; Esri attribution stays visible on the map.

## Tech stack

Kotlin + Jetpack Compose (single Activity, Material 3 tokens overridden by the
design system), MapLibre Native Android 11.8.0, OkHttp + kotlinx.serialization,
Coil. No API key is required for any core feature.

| Item | Version |
|---|---|
| Kotlin | 2.0.21 |
| AGP | 8.7.3 |
| Gradle | 8.9 |
| Compose BOM | 2025.12.01 |
| MapLibre Native | 11.8.0 |
| minSdk / targetSdk | 26 / 35 |

If a device shows rendering issues with the default (Vulkan) MapLibre backend,
swap the dependency in `app/build.gradle.kts` to
`org.maplibre.gl:android-sdk-opengl:11.8.0` (OpenGL ES backend).

## Build

1. Install [Android Studio](https://developer.android.com/studio) (Ladybug or newer) with **SDK Platform 35** and **Build-Tools 35**.
2. Open this folder as a project. Android Studio generates the Gradle wrapper JAR on first sync (or run `gradle wrapper` if you have Gradle 8.9 installed).
3. Debug APK: `./gradlew assembleDebug` → `app/build/outputs/apk/debug/`.

### Signed release APK

No keystore ships with the repo (never commit keys). Create one once:

```bash
keytool -genkeypair -v -keystore live-earth.keystore -alias liveearth \
  -keyalg RSA -keysize 2048 -validity 10000
```

Then create `app/keystore.properties`:

```properties
storeFile=../live-earth.keystore
storePassword=YOUR_STORE_PASSWORD
keyAlias=liveearth
keyPassword=YOUR_KEY_PASSWORD
```

```bash
./gradlew assembleRelease
# → app/build/outputs/apk/release/app-release.apk  (minified, R8, signed)
```

The release build is `arm64-v8a` + `x86_64` (emulators); edit `ndk.abiFilters`
in `app/build.gradle.kts` to ship arm64 only.

## Optional free API keys (Settings, stored on-device only)

| Key | Where to get | Unlocks |
|---|---|---|
| OpenSky OAuth2 client ID/secret | opensky-network.org (free registration) | Flight quota 400 → 4000 credits/day |
| Windy Webcams key | windy.com (free personal tier) | Public webcams worldwide |
| TfL app_key | api.tfl.gov.uk (free) | London JamCams |

## Acceptance tests (from the build spec)

1. Cold start opens on the satellite map at the user's location (or Karachi) within ~3 s on mobile data.
2. Search "Lahore" → camera flies there; sheet shows real current weather.
3. Radar layer animates; pause/scrub works; frame time label updates.
4. Flights layer shows real planes near a major airport; tapping one opens its card (callsign / altitude / speed).
5. Sheet drags Peek → Half → Full with spring motion; hourly and 7-day data are real.
6. Header never touches the status bar; Back works on Settings and Credits.
7. No demo/fake data anywhere; failures show honest empty states; offline keeps last good data with its timestamp.
8. Esri attribution visible on the map; Credits lists Esri, Open-Meteo, RainViewer, NASA GIBS, OpenSky, Windy, TfL, BigDataCloud.

## Project layout

```
app/src/main/java/com/liveearth/app/
├── MainActivity.kt          # single activity, animated screen transitions
├── LiveEarthApp.kt          # Application, MapLibre init, 200 MB cache cap
├── core/                    # OkHttp client, settings, unit formatters
├── data/                    # Open-Meteo, RainViewer, GIBS, BigDataCloud, OpenSky, Windy, TfL
├── location/                # framework LocationManager (no GMS dependency)
├── map/                     # MapController (layers, markers, radar crossfade, glide)
└── ui/                      # theme, MapScreen, WeatherSheet, detail cards, Settings, Credits
```

## Legal notes

- Imagery © Esri, Maxar, Earthstar Geographics — attribution must stay visible.
- Webcam feeds are shown only from the owner-published sources above; do not
  point this app at private or unsecured cameras.
- OpenSky data is crowdsourced; respect their credit budget and fair-use terms.

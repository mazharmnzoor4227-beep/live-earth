package com.liveearth.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.liveearth.app.ui.components.SectionLabel
import com.liveearth.app.ui.components.glassPanel
import com.liveearth.app.ui.theme.Accent
import com.liveearth.app.ui.theme.TextPrimary
import com.liveearth.app.ui.theme.TextSecondary

/**
 * Credits — every data source the app touches (spec §2/§1).
 * Esri attribution is required on the map; this screen lists all sources.
 */
@Composable
fun CreditsScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .verticalScroll(rememberScrollState()),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Outlined.ArrowBack,
                contentDescription = "Back",
                tint = TextPrimary,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onBack)
                    .padding(8.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text("Credits", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
        }

        Spacer(Modifier.height(20.dp))
        SectionLabel("Map")
        CreditRow("Esri", "World Imagery basemap & reference labels — Attribution required and shown on the map. Imagery © Esri, Maxar, Earthstar Geographics.")
        CreditRow("MapLibre", "Open-source map rendering (MapLibre Native, BSD licence).")

        Spacer(Modifier.height(16.dp))
        SectionLabel("Weather")
        CreditRow("Open-Meteo", "Current weather, hourly and 7-day forecasts, city search geocoding. Free for non-commercial use, no API key.")

        Spacer(Modifier.height(16.dp))
        SectionLabel("Rain radar")
        CreditRow("RainViewer", "Global precipitation radar frames and nowcasts, refreshed every ~10 minutes.")

        Spacer(Modifier.height(16.dp))
        SectionLabel("Clouds")
        CreditRow("NASA GIBS", "Global Imagery Browse Services — MODIS/VIIRS corrected reflectance and Day/Night Band. Near-real-time with ~40–120 min latency; frame time is always shown.")

        Spacer(Modifier.height(16.dp))
        SectionLabel("Flights")
        CreditRow("OpenSky Network", "Live flight state vectors from crowdsourced receivers. Anonymous tier: 400 credits/day; free registered OAuth2 client: 4000/day.")

        Spacer(Modifier.height(16.dp))
        SectionLabel("Cameras")
        CreditRow("Windy Webcams", "Public webcams worldwide via the free Windy API tier. Only owner-published public feeds are shown.")
        CreditRow("TfL JamCams", "Transport for London public traffic cameras. Only officially published feeds are shown.")

        Spacer(Modifier.height(16.dp))
        SectionLabel("Places")
        CreditRow("BigDataCloud", "Free client-side reverse geocoding used for map taps.")

        Spacer(Modifier.height(16.dp))
        SectionLabel("Honesty note")
        Text(
            "Satellite base imagery is real photography, not a per-second live video. " +
                "Live data: rain radar, near-real-time clouds (with shown latency), flights and webcam stills. " +
                "If a feed fails, the app shows an honest empty state or the last good data with its timestamp — never invented numbers.",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
        )
        Spacer(Modifier.height(32.dp))
    }
}

@Composable
private fun CreditRow(title: String, detail: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .glassPanel()
            .padding(12.dp),
    ) {
        Text(title, color = Accent, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(2.dp))
        Text(detail, color = TextSecondary, style = MaterialTheme.typography.bodySmall)
    }
}

package com.liveearth.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.liveearth.app.core.Settings
import com.liveearth.app.core.Units
import com.liveearth.app.data.CameraFeed
import com.liveearth.app.data.Flight
import com.liveearth.app.ui.components.SectionLabel
import com.liveearth.app.ui.components.StatCell
import com.liveearth.app.ui.components.glassPanel
import com.liveearth.app.ui.theme.Accent
import com.liveearth.app.ui.theme.TextPrimary
import com.liveearth.app.ui.theme.TextSecondary

/**
 * Flight detail card — callsign big, origin country, altitude / speed /
 * heading in a 2×2 grid, close button. Slides up over the sheet (spec §2).
 */
@Composable
fun FlightCard(
    flight: Flight,
    settings: Settings,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .glassPanel(RoundedCornerShape(20.dp))
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    flight.callsign,
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    flight.originCountry,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
            }
            Icon(
                Icons.Outlined.Close,
                contentDescription = "Close",
                tint = TextSecondary,
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onClose)
                    .padding(8.dp),
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth()) {
            StatCell("Altitude", Units.altitude(flight.altitudeM), Modifier.weight(1f))
            StatCell("Speed", flight.velocityMs?.let { Units.speed(it * 3.6, settings.useMph) } ?: "—", Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth()) {
            StatCell("Heading", Units.heading(flight.heading), Modifier.weight(1f))
            StatCell("Status", if (flight.onGround) "On ground" else "Airborne", Modifier.weight(1f))
        }
        Text(
            "Live track · OpenSky Network",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

/**
 * Camera sheet — 16:9 live image area, name + city, source credit, updated
 * timestamp. Feed failures show an honest empty state, never a black box.
 */
@Composable
fun CameraSheet(
    feed: CameraFeed,
    updatedLabel: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var failed by remember { mutableStateOf(false) }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .glassPanel(RoundedCornerShape(20.dp))
            .padding(16.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(12.dp)),
        ) {
            if (failed) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
                    modifier = Modifier.fillMaxWidth().height(160.dp),
                ) {
                    Icon(
                        Icons.Outlined.Refresh,
                        contentDescription = null,
                        tint = TextSecondary,
                        modifier = Modifier.size(28.dp),
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Camera unavailable right now",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                    )
                }
            } else {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(feed.imageUrl)
                        .crossfade(200)
                        .build(),
                    contentDescription = feed.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth(),
                    onError = { failed = true },
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(feed.title, style = MaterialTheme.typography.titleLarge, color = TextPrimary, maxLines = 1)
                if (feed.city.isNotBlank()) {
                    Text(feed.city, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                }
                Text(
                    "Source: ${feed.source.credit}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Accent,
                )
                Text(
                    updatedLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
            }
            Icon(
                Icons.Outlined.Close,
                contentDescription = "Close",
                tint = TextSecondary,
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onClose)
                    .padding(8.dp),
            )
        }
    }
}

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
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.liveearth.app.LiveEarthApp
import com.liveearth.app.core.Settings
import com.liveearth.app.ui.components.SectionLabel
import com.liveearth.app.ui.components.glassPanel
import com.liveearth.app.ui.theme.Accent
import com.liveearth.app.ui.theme.TextPrimary
import com.liveearth.app.ui.theme.TextSecondary

/**
 * Settings — units, radar speed, optional free API keys, credits entry.
 * Back button top-left, header below the status bar with a gap (spec §2).
 */
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenCredits: () -> Unit,
    showCameraKeyHint: Boolean = false,
    onConsumeCameraKeyHint: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    if (showCameraKeyHint) {
        // One-line explanation requested by the Cameras chip (spec §4) — never fake feeds.
        androidx.compose.runtime.LaunchedEffect(Unit) { onConsumeCameraKeyHint() }
    }
    val settings = (LocalContext.current.applicationContext as LiveEarthApp).container.settings

    var useF by remember { mutableStateOf(settings.useFahrenheit) }
    var useMph by remember { mutableStateOf(settings.useMph) }
    var radarSpeed by remember { mutableStateOf(settings.radarSpeed) }
    var oskId by remember { mutableStateOf(settings.openskyClientId) }
    var oskSecret by remember { mutableStateOf(settings.openskyClientSecret) }
    var windyKey by remember { mutableStateOf(settings.windyKey) }
    var tflKey by remember { mutableStateOf(settings.tflAppKey) }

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
            Text("Settings", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
        }

        Spacer(Modifier.height(20.dp))
        SectionLabel("Units")
        Spacer(Modifier.height(8.dp))
        SettingsToggle(
            title = "Fahrenheit",
            subtitle = "Show temperatures in °F (default °C, metric)",
            checked = useF,
            onChecked = {
                useF = it
                settings.useFahrenheit = it
            },
        )
        SettingsToggle(
            title = "Miles per hour",
            subtitle = "Show wind and speed in mph (default km/h)",
            checked = useMph,
            onChecked = {
                useMph = it
                settings.useMph = it
            },
        )

        Spacer(Modifier.height(20.dp))
        SectionLabel("Radar playback")
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().glassPanel().padding(12.dp)) {
            Column(Modifier.weight(1f)) {
                Text("Playback speed", color = TextPrimary, style = MaterialTheme.typography.bodyMedium)
                Text("${radarSpeed}x", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
            }
            Row {
                listOf(0.5f, 1f, 2f, 4f).forEach { s ->
                    val selected = radarSpeed == s
                    Text(
                        text = "${s}x",
                        color = if (selected) Accent else TextSecondary,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                radarSpeed = s
                                settings.radarSpeed = s
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }
        }

        if (showCameraKeyHint) {
            Spacer(Modifier.height(12.dp))
            Text(
                "Cameras shows only publicly published feeds. Add a free Windy or TfL key below to enable it — no key, no fake feeds.",
                style = MaterialTheme.typography.bodyMedium,
                color = Accent,
                modifier = Modifier
                    .glassPanel(RoundedCornerShape(12.dp))
                    .padding(12.dp),
            )
        }

        Spacer(Modifier.height(20.dp))
        SectionLabel("Optional free API keys")
        Spacer(Modifier.height(4.dp))
        Text(
            "No keys are required for the core app. Add free keys to unlock more layers. " +
                "Keys are stored on-device only and sent only to their provider.",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
        )
        Spacer(Modifier.height(8.dp))
        KeyField(
            label = "OpenSky OAuth2 client ID",
            value = oskId,
            onChange = {
                oskId = it
                settings.openskyClientId = it
            },
        )
        Spacer(Modifier.height(8.dp))
        KeyField(
            label = "OpenSky OAuth2 client secret",
            value = oskSecret,
            password = true,
            onChange = {
                oskSecret = it
                settings.openskyClientSecret = it
            },
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "Free at opensky-network.org — raises the flight layer quota from 400 to 4000 credits/day.",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
        )
        Spacer(Modifier.height(8.dp))
        KeyField(
            label = "Windy Webcams key",
            value = windyKey,
            password = true,
            onChange = {
                windyKey = it
                settings.windyKey = it
            },
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "Free personal key at windy.com — unlocks public webcams worldwide for the Cameras layer.",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
        )
        Spacer(Modifier.height(8.dp))
        KeyField(
            label = "TfL app_key",
            value = tflKey,
            password = true,
            onChange = {
                tflKey = it
                settings.tflAppKey = it
            },
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "Free at api.tfl.gov.uk — unlocks London JamCams traffic cameras.",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
        )

        Spacer(Modifier.height(20.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .glassPanel()
                .clickable(onClick = onOpenCredits)
                .padding(12.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text("Credits", color = TextPrimary, style = MaterialTheme.typography.bodyMedium)
                Text("Data sources and licences", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
            }
            Text("›", color = TextSecondary, style = MaterialTheme.typography.titleLarge)
        }
        Spacer(Modifier.height(32.dp))
    }
}

@Composable
private fun SettingsToggle(
    title: String,
    subtitle: String,
    checked: Boolean,
    onChecked: (Boolean) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .glassPanel()
            .padding(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = TextPrimary, style = MaterialTheme.typography.bodyMedium)
            Text(subtitle, color = TextSecondary, style = MaterialTheme.typography.bodySmall)
        }
        Switch(
            checked = checked,
            onCheckedChange = onChecked,
            colors = SwitchDefaults.colors(
                checkedTrackColor = Accent,
                uncheckedTrackColor = TextSecondary.copy(alpha = 0.3f),
            ),
        )
    }
}

@Composable
private fun KeyField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    password: Boolean = false,
) {
    androidx.compose.material3.OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
        colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Accent,
            unfocusedBorderColor = TextSecondary.copy(alpha = 0.3f),
            focusedLabelColor = Accent,
            unfocusedLabelColor = TextSecondary,
            focusedTextColor = TextPrimary,
            unfocusedTextColor = TextPrimary,
        ),
        modifier = Modifier.fillMaxWidth(),
    )
}

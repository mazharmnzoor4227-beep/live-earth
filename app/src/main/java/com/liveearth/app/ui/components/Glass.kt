package com.liveearth.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.liveearth.app.ui.theme.Accent
import com.liveearth.app.ui.theme.AccentSoft
import com.liveearth.app.ui.theme.GlassBackground
import com.liveearth.app.ui.theme.GlassBorder
import com.liveearth.app.ui.theme.TextPrimary
import com.liveearth.app.ui.theme.TextSecondary

/**
 * Glass panel per spec §3: dark glass, 1dp hairline border, 20dp sheet radius /
 * 26dp search-pill radius / 999dp chips. Backdrop blur is approximated with a
 * translucent fill (Compose has no cheap realtime blur that survives 60 fps on
 * a 4 GB phone; the fill matches rgba(16,20,24,0.82)).
 */
@Composable
fun Modifier.glassPanel(shape: Shape = RoundedCornerShape(20.dp)): Modifier =
    this
        .clip(shape)
        .background(GlassBackground)
        .border(1.dp, GlassBorder, shape)

/** Shimmer placeholder used while loading (spec: shimmer skeletons, never spinners on the map). */
@Composable
fun ShimmerBox(
    width: Dp,
    height: Dp,
    modifier: Modifier = Modifier,
    corner: Dp = 6.dp,
) {
    val transition = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        while (true) {
            transition.animateTo(1f, tween(900))
            transition.animateTo(0f, tween(900))
        }
    }
    val base = Color(0xFF1A222C)
    val highlight = Color(0xFF2A3542)
    val brush = Brush.linearGradient(
        listOf(base, highlight.copy(alpha = 0.4f + 0.6f * transition.value), base)
    )
    Box(
        modifier
            .size(width, height)
            .clip(RoundedCornerShape(corner))
            .background(brush)
    )
}

/** Numbers roll/count to the new value over 400 ms instead of snapping (spec §Motion). */
@Composable
fun CountUpText(
    value: Float,
    format: (Float) -> String,
    modifier: Modifier = Modifier,
    style: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.displayLarge,
) {
    val animated by animateFloatAsState(
        targetValue = value,
        animationSpec = tween(400),
        label = "countUp",
    )
    Text(text = format(animated), style = style, modifier = modifier)
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        modifier = modifier,
    )
}

/**
 * Layer chip: 36dp pill, filled accent when active, dark glass outline when not.
 * Fill + icon scale animate over 120–180 ms.
 */
@Composable
fun LayerChip(
    label: String,
    icon: ImageVector,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scale by animateFloatAsState(if (active) 1.2f else 1.0f, tween(120), label = "chipIcon")
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(if (pressed) 0.96f else 1f, tween(90), label = "press")

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .scale(pressScale)
            .clip(CircleShape)
            .background(if (active) Accent else GlassBackground)
            .border(1.dp, if (active) Accent else GlassBorder, CircleShape)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) Color(0xFF062B28) else TextPrimary,
            modifier = Modifier.scale(scale).size(16.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            color = if (active) Color(0xFF062B28) else TextPrimary,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

/** Small stat cell for the flight card's 2×2 grid. */
@Composable
fun StatCell(label: String, value: String, modifier: Modifier = Modifier) {
    androidx.compose.foundation.layout.Column(modifier.padding(vertical = 6.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        Text(value, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
    }
}

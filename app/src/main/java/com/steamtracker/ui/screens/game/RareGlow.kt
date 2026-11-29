package com.steamtracker.ui.screens.game

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.steamtracker.ui.components.SteamImage
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Steam's rare-achievement gold. */
val RareGold = Color(0xFFE8B04A)

/** Achievements unlocked by fewer than this share of players get the rare glow (Steam: under 10%). */
const val RARE_PERCENT = 10.0

fun isRare(globalPercent: Double) = globalPercent >= 0 && globalPercent < RARE_PERCENT

// Ray layout measured from the Steam app: ~16 rays of uneven length turning anticlockwise
// at ~18°/s (one turn in 20 s), no pulsing.
private val RayLengths = floatArrayOf(1f, 0.55f, 0.8f, 0.45f, 0.95f, 0.6f, 0.75f, 0.4f, 1f, 0.5f, 0.85f, 0.55f, 0.9f, 0.45f, 0.7f, 0.6f)
private val RayJitter = floatArrayOf(0f, 4f, -3f, 6f, -2f, 3f, -5f, 2f, 1f, -4f, 3f, -2f, 5f, -3f, 2f, -1f)

/**
 * An achievement icon with Steam's rare treatment: gold rim, soft gold halo and slowly turning light
 * rays behind it. The glow draws outside [size] (about a quarter of it), so leave some room around.
 */
@Composable
fun RareGlowIcon(url: String?, size: Dp, modifier: Modifier = Modifier, cornerRadius: Dp = 6.dp) {
    val spin = rememberInfiniteTransition(label = "rare")
    val angle by spin.animateFloat(0f, -360f, infiniteRepeatable(tween(20_000, easing = LinearEasing)), label = "rays")
    Box(
        modifier
            .size(size)
            .drawBehind { drawRareGlow(angle, cornerRadius.toPx()) },
    ) {
        SteamImage(
            url, null,
            Modifier.size(size).border(1.5.dp, RareGold, RoundedCornerShape(cornerRadius)),
            shape = RoundedCornerShape(cornerRadius),
        )
    }
}

private fun DrawScope.drawRareGlow(angle: Float, corner: Float) {
    val w = size.width
    val c = Offset(w / 2, size.height / 2)
    val reach = w * 0.30f // how far the longest ray goes past the edge
    val maxR = w / 2 + reach

    // Rays: thin wedges from the centre (the icon hides the inner part), gold fading outwards.
    val rayBrush = Brush.radialGradient(
        0f to RareGold.copy(alpha = 0.75f),
        (w / 2 / maxR) to RareGold.copy(alpha = 0.55f),
        1f to Color.Transparent,
        center = c,
        radius = maxR,
    )
    rotate(angle, c) {
        for (i in RayLengths.indices) {
            val a = ((i * 360f / RayLengths.size) + RayJitter[i]) * PI.toFloat() / 180f
            val r = w / 2 + reach * RayLengths[i]
            val half = 0.055f // wedge half-angle in radians
            val p = Path().apply {
                moveTo(c.x, c.y)
                lineTo(c.x + r * cos(a - half), c.y + r * sin(a - half))
                lineTo(c.x + r * cos(a + half), c.y + r * sin(a + half))
                close()
            }
            drawPath(p, rayBrush)
        }
    }

    // Soft halo hugging the square: a few widening, fading outlines.
    for (k in 1..5) {
        val grow = k * 1.6f * density
        drawRoundRect(
            RareGold.copy(alpha = 0.16f - k * 0.025f),
            topLeft = Offset(-grow, -grow),
            size = Size(w + 2 * grow, size.height + 2 * grow),
            cornerRadius = CornerRadius(corner + grow),
            style = Stroke(1.6f * density),
        )
    }
}

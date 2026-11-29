package com.steamtracker.ui.screens.game

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.steamtracker.ui.components.SteamImage
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Steam's rare-achievement gold (text and glow). */
val RareGold = Color(0xFFE8B04A)

/** Achievements unlocked by fewer than this share of players get the rare glow (Steam: under 10%). */
const val RARE_PERCENT = 10.0

fun isRare(globalPercent: Double) = globalPercent >= 0 && globalPercent < RARE_PERCENT

// Colours sampled frame by frame from a recording of the Steam app.
private val HaloGold = Color(0xFFECAA48)
private val RayGold = Color(0xFFF0B450)
private val EdgeGold = Color(0xFFFAC45A)

/** One fixed pattern of thin wisps around the centre; the whole pattern turns (like Steam's texture). */
private class Ray(val angle: Float, val reach: Float, val halfWidth: Float, val alpha: Float)

private val Rays: List<Ray> = Random(11).let { r ->
    List(30) { i ->
        Ray(
            angle = (i * 12f + r.nextFloat() * 6f) * PI.toFloat() / 180f,
            reach = 0.53f + 0.12f * r.nextFloat(), // × icon size, from the centre
            halfWidth = (1.2f + r.nextFloat() * 1.4f) * PI.toFloat() / 180f,
            alpha = 0.5f + 0.5f * r.nextFloat(),
        )
    }
}

/**
 * An achievement icon with Steam's rare treatment, measured from the Steam app:
 * no hard border — a bright gold edge that fades fast, a wide soft halo, and thin blurred rays that
 * turn anticlockwise at ~18°/s (one turn in 20 s) with no pulsing. Glow reaches ~15% past the icon.
 */
@Composable
fun RareGlowIcon(url: String?, size: Dp, modifier: Modifier = Modifier, cornerRadius: Dp = 6.dp) {
    val spin = rememberInfiniteTransition(label = "rare")
    val angle by spin.animateFloat(0f, -360f, infiniteRepeatable(tween(20_000, easing = LinearEasing)), label = "rays")
    val iconDp = size // inside Canvas, `size` is the canvas size
    val canvas = size * 1.7f
    val unbounded = BlurredEdgeTreatment.Unbounded
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        // Wide soft halo.
        Canvas(Modifier.requiredSize(canvas).alpha(0.45f).blur(maxOf(size * 0.045f, 1.5.dp), unbounded)) {
            drawIconRect(iconDp.toPx(), grow = iconDp.toPx() * 0.03f, corner = cornerRadius.toPx(), color = HaloGold)
        }
        // Thin rays, the whole pattern turning.
        Canvas(
            Modifier
                .requiredSize(canvas)
                .graphicsLayer { rotationZ = angle; alpha = 0.6f }
                .blur(maxOf(size * 0.02f, 1.dp), unbounded),
        ) { drawRays(iconDp.toPx()) }
        // Tight bright edge.
        Canvas(Modifier.requiredSize(canvas).blur(maxOf(size * 0.01f, 0.8.dp), unbounded)) {
            drawIconRect(iconDp.toPx(), grow = iconDp.toPx() * 0.006f, corner = cornerRadius.toPx(), color = EdgeGold)
        }
        SteamImage(url, null, Modifier.size(size), shape = RoundedCornerShape(cornerRadius))
    }
}

private fun DrawScope.drawIconRect(icon: Float, grow: Float, corner: Float, color: Color) {
    val side = icon + 2 * grow
    drawRoundRect(
        color,
        topLeft = Offset((size.width - side) / 2, (size.height - side) / 2),
        size = Size(side, side),
        cornerRadius = CornerRadius(corner + grow),
    )
}

private fun DrawScope.drawRays(icon: Float) {
    val c = Offset(size.width / 2, size.height / 2)
    Rays.forEach { ray ->
        val r = icon * ray.reach
        val p = Path().apply {
            moveTo(c.x, c.y)
            lineTo(c.x + r * cos(ray.angle - ray.halfWidth), c.y + r * sin(ray.angle - ray.halfWidth))
            lineTo(c.x + r * cos(ray.angle + ray.halfWidth), c.y + r * sin(ray.angle + ray.halfWidth))
            close()
        }
        drawPath(p, RayGold.copy(alpha = ray.alpha))
    }
}

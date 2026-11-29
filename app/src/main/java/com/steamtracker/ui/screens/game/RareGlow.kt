package com.steamtracker.ui.screens.game

import android.graphics.Bitmap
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
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.steamtracker.ui.components.SteamImage
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.random.Random

/** Steam's rare-achievement gold (text and glow). */
val RareGold = Color(0xFFE8B04A)

/** Achievements unlocked by fewer than this share of players get the rare glow (Steam: under 10%). */
const val RARE_PERCENT = 10.0

fun isRare(globalPercent: Double) = globalPercent >= 0 && globalPercent < RARE_PERCENT

/*
 * Rebuilt from the CSS of steamcommunity.com's achievements page (Nov 2026):
 *
 *   holder  : 20% bigger than the icon on every side, masked by a soft square
 *   rays    : same box, masked by a spiky ray texture, turns backwards once per 18 s
 *   gold    : inside the rays, repeating-conic-gradient of gold, turns forwards once per 6 s
 *   icon    : box-shadow 0 0 2px 1px rgba(255,184,78,.6), 0 0 16px 1px rgba(255,184,78,.4)
 *
 * Steam's two mask PNGs are not copied; equivalent masks are generated below.
 */

private val ShadowGold = Color(255, 184, 78)

// Steam's conic gradient stops, unchanged.
private val GoldSweep = Brush.sweepGradient(
    0.00f to Color(255, 217, 0, 45),
    0.06f to Color(255, 184, 78, 0),
    0.10f to Color(255, 217, 0, 45),
    0.26f to Color(255, 184, 78, 255),
    0.35f to Color(255, 217, 0, 45),
    0.40f to Color(255, 184, 78, 255),
    0.60f to Color(255, 217, 0, 45),
    0.82f to Color(255, 184, 78, 255),
    1.00f to Color(255, 217, 0, 45),
)

/** The glow box is 1.4× the icon (Steam: -20% on each side). */
private const val GLOW_SCALE = 1.4f

/** The ray texture is drawn 1.5× the glow box so it still covers the box corners while turning. */
private const val STAR_SCALE = 1.5f

@Composable
fun RareGlowIcon(url: String?, size: Dp, modifier: Modifier = Modifier, cornerRadius: Dp = 6.dp) {
    val spin = rememberInfiniteTransition(label = "rare")
    val starTurn by spin.animateFloat(0f, -360f, infiniteRepeatable(tween(18_000, easing = LinearEasing)), label = "rays")
    val goldTurn by spin.animateFloat(0f, 360f, infiniteRepeatable(tween(6_000, easing = LinearEasing)), label = "gold")

    val iconDp = size // inside Canvas, `size` is the canvas size
    val k = size / 64.dp // Steam's CSS values are for a 64 px icon
    val unbounded = BlurredEdgeTreatment.Unbounded
    val shadowCanvas = size + (48 * k).dp

    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        // Rays: gold sweep → ray texture → soft square, composited off-screen so the masks only cut the glow.
        Canvas(
            Modifier
                .requiredSize(size * GLOW_SCALE)
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen; clip = true },
        ) {
            val box = this.size.minDimension
            // The gold lives inside the turning ray layer, so on screen it turns by both angles.
            rotate(starTurn + goldTurn) { drawCircle(GoldSweep, radius = box) }
            val star = (box * STAR_SCALE).roundToInt()
            rotate(starTurn) {
                drawImage(
                    StarMask,
                    dstOffset = IntOffset(((box - star) / 2).roundToInt(), ((box - star) / 2).roundToInt()),
                    dstSize = IntSize(star, star),
                    blendMode = BlendMode.DstIn,
                )
            }
            drawImage(SquareMask, dstSize = IntSize(box.roundToInt(), box.roundToInt()), blendMode = BlendMode.DstIn)
        }
        // Icon box-shadow: wide soft glow, then the tight bright edge.
        Canvas(Modifier.requiredSize(shadowCanvas).blur((8 * k).dp, unbounded)) {
            drawIconRect(iconDp.toPx(), (1 * k).dp.toPx(), cornerRadius.toPx(), ShadowGold.copy(alpha = 0.4f))
        }
        Canvas(Modifier.requiredSize(shadowCanvas).blur((1 * k).dp, unbounded)) {
            drawIconRect(iconDp.toPx(), (1 * k).dp.toPx(), cornerRadius.toPx(), ShadowGold.copy(alpha = 0.6f))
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

// ---- Generated masks (built once per process, white with alpha) ----

/** Builds both masks ahead of time (call off the main thread at start-up) so the first rare icon doesn't stutter. */
fun prewarmRareGlow() {
    SquareMask
    StarMask
}

private fun maskBitmap(px: Int, alphaAt: (x: Float, y: Float) -> Float): ImageBitmap {
    val pixels = IntArray(px * px)
    for (j in 0 until px) for (i in 0 until px) {
        val x = (i + 0.5f) / px * 2f - 1f
        val y = (j + 0.5f) / px * 2f - 1f
        val a = (alphaAt(x, y).coerceIn(0f, 1f) * 255).roundToInt()
        pixels[j * px + i] = (a shl 24) or 0xFFFFFF
    }
    return Bitmap.createBitmap(pixels, px, px, Bitmap.Config.ARGB_8888).asImageBitmap()
}

private fun smoothstep(e0: Float, e1: Float, x: Float): Float {
    val t = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f)
    return t * t * (3 - 2 * t)
}

/** Soft square filling most of the glow box, fading out at its edges (Steam's first mask). Coordinates: box = -1..1. */
private val SquareMask: ImageBitmap by lazy {
    val half = 0.80f
    val r = 0.20f
    maskBitmap(96) { x, y ->
        val qx = abs(x) - (half - r)
        val qy = abs(y) - (half - r)
        val d = hypot(max(qx, 0f), max(qy, 0f)) + min(max(qx, qy), 0f) - r
        1f - smoothstep(-0.05f, 0.18f, d)
    }
}

private class Spike(val angle: Float, val width: Float, val length: Float, val alpha: Float)

/**
 * Spiky ray texture (Steam's second mask): thin wisps of different lengths around the centre.
 * Distances are in icon half-widths, so the icon edge is at 1.0 and the glow box edge at 1.4.
 */
private val StarMask: ImageBitmap by lazy {
    val rnd = Random(7)
    val spikes = List(40) { i ->
        Spike(
            angle = ((i * 9f + rnd.nextFloat() * 7f) * PI / 180f).toFloat(),
            width = ((1.2f + rnd.nextFloat() * 2.8f) * PI / 180f).toFloat(),
            length = 1.05f + rnd.nextFloat() * 0.55f,
            alpha = 0.45f + 0.55f * rnd.nextFloat(),
        )
    }
    val imageHalf = STAR_SCALE * GLOW_SCALE // image half-size in icon half-widths
    val twoPi = (2 * PI).toFloat()
    maskBitmap(256) { x, y ->
        val r = hypot(x, y) * imageHalf
        val theta = atan2(y, x)
        var a = 0.30f * (1f - smoothstep(1.0f, 1.2f, r)) // faint base glow hugging the icon
        for (s in spikes) {
            if (r >= s.length) continue
            var d = abs(theta - s.angle) % twoPi
            if (d > PI) d = twoPi - d
            val across = d / s.width
            if (across > 3f) continue
            val along = (1f - r / s.length).pow(0.7f)
            a = max(a, s.alpha * exp(-across * across) * along)
        }
        a
    }
}

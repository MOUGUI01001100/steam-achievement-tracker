package com.steamtracker.ui.screens.library

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.steamtracker.ui.components.SteamImage

/*
 * Home list concept P5 "Medallion": a 100% game's picture gets a Steam-blue frame whose glow
 * breathes (3 s), a light sheen sweeps across it every 4.5 s, and the badge has a twinkling
 * sparkle (2.4 s). Rows start out of step (by app id) so the list doesn't pulse in unison.
 */

private val FrameBlue = Color(0xFF1A9FFF)
private val FrameBlueLight = Color(0xFF4DB4FF)

private fun stagger(seed: Int, stepMs: Int) = StartOffset(((seed and 0x7fffffff) % 7) * stepMs)

/** Game art with the breathing blue frame and the passing sheen. */
@Composable
fun PerfectThumb(
    url: String?,
    seed: Int,
    width: Dp = 76.dp,
    height: Dp = 36.dp,
    corner: Dp = 8.dp,
    frame: Dp = 2.dp,
    glowStrength: Float = 0.6f,
    breatheSeconds: Float = 3f,
    sheenEvery: Float = 4.5f,
    sheenStrength: Float = 0.35f,
    animate: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val t = rememberInfiniteTransition(label = "medallion")
    // Animated values are kept as State and read only while drawing: the row redraws each frame
    // but is not recomposed (it was recomposed 60 times a second per perfect game).
    val breatheAnim = t.animateFloat(
        0f, 1f,
        infiniteRepeatable(tween((breatheSeconds * 500).toInt().coerceAtLeast(100), easing = FastOutSlowInEasing), RepeatMode.Reverse, stagger(seed, 400)),
        label = "breathe",
    )
    val sheenMs = (sheenEvery * 1000).toInt().coerceAtLeast(1000)
    // Sheen: waits ~70% of the cycle, then crosses the picture.
    val sheenAnim = t.animateFloat(
        -0.6f, -0.6f,
        infiniteRepeatable(
            keyframes {
                durationMillis = sheenMs
                -0.6f at 0
                -0.6f at (sheenMs - 1350) using FastOutSlowInEasing
                1.6f at sheenMs
            },
            initialStartOffset = stagger(seed, 700),
        ),
        label = "sheen",
    )
    val shape = RoundedCornerShape(corner)
    Box(
        Modifier
            .size(width, height)
            .drawBehind {
                val breathe = if (animate) breatheAnim.value else 0.5f
                // Soft glow around the frame, growing and brightening with the breath.
                val glow = (0.35f + 0.25f * breathe) * glowStrength / 0.6f
                for (k in 1..4) {
                    val grow = k * (1.6f + 1.2f * breathe) * density
                    drawRoundRect(
                        FrameBlue.copy(alpha = glow * (0.5f - k * 0.1f)),
                        topLeft = Offset(-grow, -grow),
                        size = Size(size.width + 2 * grow, size.height + 2 * grow),
                        cornerRadius = CornerRadius(corner.toPx() + grow),
                        style = Stroke(1.8f * density),
                    )
                }
            }
            .clip(shape)
            .drawWithContent {
                drawContent()
                // The breathing frame, drawn over the art (as a border would be).
                if (frame > 0.dp) {
                    val breathe = if (animate) breatheAnim.value else 0.5f
                    val f = frame.toPx()
                    drawRoundRect(
                        lerpColor(FrameBlue, FrameBlueLight, breathe),
                        topLeft = Offset(f / 2, f / 2),
                        size = Size(size.width - f, size.height - f),
                        cornerRadius = CornerRadius((corner.toPx() - f / 2).coerceAtLeast(0f)),
                        style = Stroke(f),
                    )
                }
            },
    ) {
        SteamImage(url, null, modifier.size(width, height), shape = shape)
        Box(
            Modifier
                .size(width, height)
                .drawWithContent {
                    val sheen = if (animate) sheenAnim.value else -1f
                    val band = size.width * 0.4f
                    val x = sheen * size.width
                    drawRect(
                        Brush.horizontalGradient(
                            listOf(Color.Transparent, Color.White.copy(alpha = sheenStrength), Color.Transparent),
                            startX = x, endX = x + band,
                        ),
                    )
                },
        )
    }
}

private fun lerpColor(a: Color, b: Color, f: Float) = Color(
    red = a.red + (b.red - a.red) * f,
    green = a.green + (b.green - a.green) * f,
    blue = a.blue + (b.blue - a.blue) * f,
    alpha = 1f,
)

/** The blue badge with a small white sparkle twinkling at its top right. */
@Composable
fun TwinkleBadge(size: Dp, seed: Int, seconds: Float = 2.4f, animate: Boolean = true, color: Color = BadgeBlue) {
    val t = rememberInfiniteTransition(label = "twinkle")
    val pAnim = t.animateFloat(
        0f, 1f,
        infiniteRepeatable(tween((seconds * 500).toInt().coerceAtLeast(100), easing = LinearEasing), RepeatMode.Reverse, stagger(seed, 500)),
        label = "spark",
    )
    Box(contentAlignment = Alignment.Center) {
        PerfectBadge(size, color = color)
        Canvas(
            Modifier
                .align(Alignment.TopEnd)
                .offset(x = 7.dp, y = (-4).dp)
                .size(12.dp)
                .graphicsLayer { alpha = 0.2f + 0.8f * (if (animate) pAnim.value else 1f) },
        ) {
            val p = if (animate) pAnim.value else 1f
            val s = 0.4f + 0.6f * p
            val c = Offset(this.size.width / 2, this.size.height / 2)
            rotate(90f * p, c) {
                scale(s, s, c) {
                    val r = this.size.minDimension / 2
                    val w = r * 0.24f
                    val path = Path().apply {
                        moveTo(c.x, c.y - r); lineTo(c.x + w, c.y - w); lineTo(c.x + r, c.y); lineTo(c.x + w, c.y + w)
                        lineTo(c.x, c.y + r); lineTo(c.x - w, c.y + w); lineTo(c.x - r, c.y); lineTo(c.x - w, c.y - w); close()
                    }
                    drawPath(path, Color.White)
                }
            }
        }
    }
}

package com.steamtracker.ui.screens.game

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.steamtracker.ui.components.SteamImage
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.steamtracker.data.local.Game
import com.steamtracker.data.local.isPerfect
import com.steamtracker.data.local.progress
import com.steamtracker.ui.screens.library.BadgeProgress
import com.steamtracker.ui.screens.library.PerfectBadge
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

private val SteamBlue = Color(0xFF1A9FFF)
// Measured from the Steam app: steel blue on the left, a purple cast on the right, darker towards the bottom.
private val PanelPerfect = listOf(Color(0xFF24476F), Color(0xFF2A3C66), Color(0xFF3F3A72))
private val PanelNormal = listOf(Color(0xFF1F2D42), Color(0xFF233249))
private val BottomShade = listOf(Color.Transparent, Color(0x40000000))
private val StarBlue = Color(0xFF2F86E8)
private val PercentGrey = Color(0xFF8B9BB0)

/**
 * Steam's game-page achievement banner: "40/51 achievements unlocked (78%)" over a blue bar.
 * At 100% it turns blue-to-purple with stars drifting behind and a sparkle twinkling on the badge,
 * like the official Steam app.
 */
@Composable
fun AchievementBanner(game: Game, icons: List<String> = emptyList(), modifier: Modifier = Modifier) {
    val perfect = game.isPerfect
    val pct = (game.progress * 100).roundToInt()
    val total = game.totalAchievements.coerceAtLeast(0)
    val shape = RoundedCornerShape(12.dp)
    val time = rememberInfiniteTransition(label = "banner")
    // One slow clock drives the drifting stars; a second, faster one the badge sparkle.
    val drift by time.animateFloat(0f, 1f, infiniteRepeatable(tween(48_000, easing = LinearEasing)), label = "drift")
    val spark by time.animateFloat(0f, 1f, infiniteRepeatable(tween(7_200, easing = LinearEasing), RepeatMode.Restart), label = "spark")
    val stars = remember(game.appId) { makeStars(game.appId) }

    Box(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.horizontalGradient(if (perfect) PanelPerfect else PanelNormal))
            .clearAndSetSemantics {
                contentDescription = "${game.unlockedAchievements} of $total achievements unlocked, $pct percent" +
                    if (perfect) ", perfect game" else ""
            },
    ) {
        // Steam's 100% banner has the game's achievement art faintly tiled behind the stars.
        if (perfect && icons.isNotEmpty()) IconPattern(icons, Modifier.matchParentSize())
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(BottomShade)))
        if (perfect) {
            Canvas(Modifier.matchParentSize()) { drawStars(stars, drift) }
        }
        Row(
            Modifier.padding(start = 12.dp, end = 12.dp, top = 13.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (perfect) PerfectBadge(31.dp, description = null) else BadgeProgress(game.progress, 31.dp)
                if (perfect) Canvas(Modifier.size(width = 31.dp, height = 34.1.dp)) { drawBadgeSparkle(spark) }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    buildAnnotatedString {
                        append("${game.unlockedAchievements}/$total achievements unlocked ")
                        withStyle(SpanStyle(color = PercentGrey)) { append("($pct%)") }
                    },
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Normal,
                    maxLines = 1,
                )
                Box(Modifier.fillMaxWidth().height(9.dp).clip(RoundedCornerShape(50)).background(Color(0x33000000))) {
                    Box(Modifier.fillMaxWidth(game.progress.coerceIn(0f, 1f)).height(9.dp).clip(RoundedCornerShape(50)).background(SteamBlue))
                }
            }
        }
    }
}

/** Faint, tilted achievement icons spread across the banner (two staggered rows, partly cut off). */
@Composable
private fun IconPattern(icons: List<String>, modifier: Modifier) {
    BoxWithConstraints(modifier.clipToBounds()) {
        val step = 54.dp
        val count = (maxWidth / step).toInt() + 2
        repeat(count) { i ->
            val url = icons[i % icons.size]
            SteamImage(
                url, null,
                Modifier
                    .offset(x = step * i - 18.dp, y = if (i % 2 == 0) (-14).dp else 30.dp)
                    .size(46.dp)
                    .graphicsLayer { rotationZ = -14f; alpha = 0.17f },
                shape = RoundedCornerShape(8.dp),
                grayscale = true,
            )
        }
    }
}

private class Star(val x: Float, val y: Float, val size: Float, val speed: Float, val phase: Float)

/** Like Steam: most stars hug the top edge (some cut off by it), a few faint ones lower down. */
private fun makeStars(seed: Int): List<Star> {
    val r = Random(seed)
    val top = List(8) { Star(r.nextFloat(), -0.08f + r.nextFloat() * 0.38f, 3.5f + r.nextFloat() * 4.5f, (1 + r.nextInt(2)).toFloat(), r.nextFloat()) }
    val low = List(3) { Star(r.nextFloat(), 0.35f + r.nextFloat() * 0.55f, 2.5f + r.nextFloat() * 2.5f, 1f, r.nextFloat()) }
    return top + low
}

/** Four-point sparkle centred on [c] with arm length [r]. */
private fun sparklePath(c: Offset, r: Float): Path = Path().apply {
    val w = r * 0.26f
    moveTo(c.x, c.y - r); lineTo(c.x + w, c.y - w); lineTo(c.x + r, c.y); lineTo(c.x + w, c.y + w)
    lineTo(c.x, c.y + r); lineTo(c.x - w, c.y + w); lineTo(c.x - r, c.y); lineTo(c.x - w, c.y - w); close()
}

private fun DrawScope.drawStars(stars: List<Star>, t: Float) {
    val d = density
    stars.forEach { s ->
        // Slow drift to the left with wrap-around. Whole-number speeds and twinkle counts per loop,
        // so nothing jumps when the 48 s clock restarts.
        val x = ((s.x - t * s.speed) % 1f + 1f) % 1f * size.width
        val y = s.y * size.height
        val tw = 0.5f + 0.5f * sin((t * 20f + s.phase) * 2 * PI).toFloat()
        val faint = s.y > 0.32f
        val alpha = if (faint) 0.05f + 0.08f * tw else 0.18f + 0.34f * tw
        drawPath(sparklePath(Offset(x, y), s.size * d * (0.85f + 0.15f * tw)), StarBlue.copy(alpha = alpha))
    }
}

/**
 * A white glint that pops on a point of the badge (star tips, corners, ribbons, base), then pauses.
 * Points are in the badge's 64×88 design box, mapped the same way PerfectBadge fits it.
 */
private val GlintSpots = listOf(
    Offset(32f, 3f), Offset(59f, 30f), Offset(12f, 10f), Offset(45f, 64f),
    Offset(52f, 50f), Offset(5f, 30f), Offset(32f, 85f), Offset(20f, 62f),
)

private fun DrawScope.drawBadgeSparkle(t: Float) {
    val slot = (t * GlintSpots.size).toInt().coerceIn(0, GlintSpots.lastIndex)
    val local = t * GlintSpots.size - slot
    // Visible for the first 45% of each slot (pop in and out), then a pause.
    if (local > 0.45f) return
    val grow = sin(local / 0.45f * PI).toFloat().coerceAtLeast(0f)
    val s = minOf(size.width / 64f, size.height / 88f)
    val ox = (size.width - 64f * s) / 2
    val oy = (size.height - 88f * s) / 2
    val p = GlintSpots[slot]
    val c = Offset(ox + p.x * s, oy + p.y * s)
    drawPath(sparklePath(c, 4f * density * grow), Color.White.copy(alpha = grow))
    drawCircle(Color.White.copy(alpha = 0.3f * grow), 1.6f * density * grow, c)
}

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
import androidx.compose.foundation.layout.matchParentSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
private val PanelPerfect = listOf(Color(0xFF1F4A86), Color(0xFF2B3E7A), Color(0xFF453A7E))
private val PanelNormal = listOf(Color(0xFF1E2C3F), Color(0xFF243247))
private val StarBlue = Color(0xFF3C8DFF)

/**
 * Steam's game-page achievement banner: "40/51 achievements unlocked (78%)" over a blue bar.
 * At 100% it turns blue-to-purple with stars drifting behind and a sparkle twinkling on the badge,
 * like the official Steam app.
 */
@Composable
fun AchievementBanner(game: Game, modifier: Modifier = Modifier) {
    val perfect = game.isPerfect
    val pct = (game.progress * 100).roundToInt()
    val total = game.totalAchievements.coerceAtLeast(0)
    val shape = RoundedCornerShape(12.dp)
    val time = rememberInfiniteTransition(label = "banner")
    // One slow clock drives the drifting stars; a second, faster one the badge sparkle.
    val drift by time.animateFloat(0f, 1f, infiniteRepeatable(tween(14_000, easing = LinearEasing)), label = "drift")
    val spark by time.animateFloat(0f, 1f, infiniteRepeatable(tween(4_800, easing = LinearEasing), RepeatMode.Restart), label = "spark")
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
        if (perfect) {
            Canvas(Modifier.matchParentSize()) { drawStars(stars, drift) }
        }
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (perfect) PerfectBadge(30.dp, description = null) else BadgeProgress(game.progress, 30.dp)
                if (perfect) Canvas(Modifier.size(width = 30.dp, height = 33.dp)) { drawBadgeSparkle(spark) }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    buildAnnotatedString {
                        append("${game.unlockedAchievements}/$total achievements unlocked ")
                        withStyle(SpanStyle(color = Color.White.copy(alpha = 0.55f))) { append("($pct%)") }
                    },
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                )
                Box(Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)).background(Color.White.copy(alpha = 0.12f))) {
                    Box(Modifier.fillMaxWidth(game.progress.coerceIn(0f, 1f)).height(7.dp).clip(RoundedCornerShape(4.dp)).background(SteamBlue))
                }
            }
        }
    }
}

private class Star(val x: Float, val y: Float, val size: Float, val speed: Float, val phase: Float)

private fun makeStars(seed: Int): List<Star> {
    val r = Random(seed)
    return List(16) { Star(r.nextFloat(), r.nextFloat(), 3f + r.nextFloat() * 6f, 0.4f + r.nextFloat() * 0.8f, r.nextFloat()) }
}

/** Four-point sparkle centred on [c] with arm length [r]. */
private fun sparklePath(c: Offset, r: Float): Path = Path().apply {
    val w = r * 0.28f
    moveTo(c.x, c.y - r); lineTo(c.x + w, c.y - w); lineTo(c.x + r, c.y); lineTo(c.x + w, c.y + w)
    lineTo(c.x, c.y + r); lineTo(c.x - w, c.y + w); lineTo(c.x - r, c.y); lineTo(c.x - w, c.y - w); close()
}

private fun DrawScope.drawStars(stars: List<Star>, t: Float) {
    val d = density
    stars.forEach { s ->
        // Drift left and wrap; twinkle with a soft sine.
        val x = ((s.x - t * s.speed) % 1f + 1f) % 1f * size.width
        val y = s.y * size.height
        val tw = 0.35f + 0.65f * abs(sin((t * 6f + s.phase) * PI)).toFloat()
        drawPath(sparklePath(Offset(x, y), s.size * d * (0.7f + 0.3f * tw)), StarBlue.copy(alpha = 0.18f + 0.35f * tw))
    }
}

/** A white sparkle that pops in and out at a few spots around the badge. */
private fun DrawScope.drawBadgeSparkle(t: Float) {
    val spots = listOf(Offset(0.32f, 0.22f), Offset(0.72f, 0.38f), Offset(0.45f, 0.72f), Offset(0.62f, 0.12f))
    val cycle = (t * spots.size).toInt().coerceIn(0, spots.lastIndex)
    val local = t * spots.size - cycle
    val grow = sin(local * PI).toFloat().coerceAtLeast(0f)
    if (grow <= 0.02f) return
    val p = spots[cycle]
    val c = Offset(p.x * size.width, p.y * size.height)
    drawPath(sparklePath(c, 7f * density * grow), Color.White.copy(alpha = 0.95f * grow))
}

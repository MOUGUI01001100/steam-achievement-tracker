package com.steamtracker.ui.screens.game

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.steamtracker.data.local.Game
import com.steamtracker.data.local.isPerfect
import com.steamtracker.data.local.progress
import com.steamtracker.ui.screens.library.BadgeProgress
import com.steamtracker.ui.screens.library.PerfectBadge
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

// Colours sampled from a recording of the Steam app's 100% banner.
private val SteamBlue = Color(0xFF1A9FFF)
private val PanelPerfect = listOf(Color(0xFF2D5578), Color(0xFF343D5C), Color(0xFF554580))
private val PanelNormal = listOf(Color(0xFF1F2D42), Color(0xFF233249))
private val BottomShade = listOf(Color.Transparent, Color(0x8C1C2A4E))
private val StarBlue = Color(0xFF2D80E2)
private val PercentGrey = Color(0xFF8B9BB0)

/** The animation clock loops every 60 s; every period below divides 60 so the loop is seamless. */
private const val LOOP_S = 60f

/**
 * Steam's game-page achievement banner: "40/51 achievements unlocked (78%)" over a blue bar.
 * At 100% it matches the Steam app: blue→purple panel, the game's achievement art faint in the
 * top right, stars dropping out of the top edge, and a glint hopping around the badge.
 */
@Composable
fun AchievementBanner(game: Game, icons: List<String> = emptyList(), rare: Int = 0, modifier: Modifier = Modifier) {
    val perfect = game.isPerfect
    val pct = (game.progress * 100).roundToInt()
    val total = game.totalAchievements.coerceAtLeast(0)
    val shape = RoundedCornerShape(com.steamtracker.ui.components.Ui.Radius.s)
    val time = rememberInfiniteTransition(label = "banner")
    val clock by time.animateFloat(0f, LOOP_S, infiniteRepeatable(tween((LOOP_S * 1000).toInt(), easing = LinearEasing)), label = "clock")
    val columns = remember(game.appId) { makeColumns(game.appId) }

    Box(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.horizontalGradient(if (perfect) PanelPerfect else PanelNormal))
            .clearAndSetSemantics {
                contentDescription = "${game.unlockedAchievements} of $total achievements unlocked, $pct percent" +
                    (if (rare > 0) ", $rare rare" else "") +
                    if (perfect) ", perfect game" else ""
            },
    ) {
        if (perfect && icons.isNotEmpty()) ArtPattern(icons, Modifier.matchParentSize())
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(BottomShade)))
        if (perfect) Canvas(Modifier.matchParentSize()) { drawFallingStars(columns, clock) }
        Row(
            Modifier.padding(start = 12.dp, end = 12.dp, top = 13.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (perfect) PerfectBadge(31.dp, description = null) else BadgeProgress(game.progress, 31.dp)
                if (perfect) Canvas(Modifier.size(width = 31.dp, height = 34.1.dp)) { drawBadgeGlint(clock) }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        buildAnnotatedString {
                            append("${game.unlockedAchievements}/$total achievements unlocked ")
                            withStyle(SpanStyle(color = PercentGrey)) { append("($pct%)") }
                        },
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    // Steam: rare achievements count in gold on the right.
                    if (rare > 0) Text("$rare rare", color = RareGold, fontSize = 15.sp, maxLines = 1, modifier = Modifier.padding(start = 8.dp))
                }
                Box(Modifier.fillMaxWidth().height(9.dp).clip(RoundedCornerShape(50)).background(Color(0x33000000))) {
                    Box(Modifier.fillMaxWidth(game.progress.coerceIn(0f, 1f)).height(9.dp).clip(RoundedCornerShape(50)).background(SteamBlue))
                }
            }
        }
    }
}

// ---------- Background art ----------

/** Desaturate, then push towards the panel's blue so the art reads as a pattern, not pictures. */
private val BlueTint = ColorFilter.colorMatrix(
    ColorMatrix(
        floatArrayOf(
            0.10f, 0.20f, 0.05f, 0f, 20f,
            0.13f, 0.26f, 0.06f, 0f, 40f,
            0.20f, 0.40f, 0.10f, 0f, 90f,
            0f, 0f, 0f, 1f, 0f,
        ),
    ),
)

/**
 * The game's achievement icons, static and tilted, blue-tinted and very faint. Masked like Steam's:
 * visible in the top right, fading out to the left and towards the bottom.
 */
@Composable
private fun ArtPattern(icons: List<String>, modifier: Modifier) {
    BoxWithConstraints(
        modifier
            .clipToBounds()
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen; alpha = 0.32f }
            .drawWithContent {
                drawContent()
                drawRect(Brush.horizontalGradient(0.15f to Color.Transparent, 0.75f to Color.Black), blendMode = BlendMode.DstIn)
                drawRect(Brush.verticalGradient(0f to Color.Black, 0.9f to Color.Transparent), blendMode = BlendMode.DstIn)
            },
    ) {
        val step = 50.dp
        val count = (maxWidth / step).toInt() + 2
        repeat(count) { i ->
            AsyncImage(
                model = icons[i % icons.size],
                contentDescription = null,
                contentScale = ContentScale.Crop,
                colorFilter = BlueTint,
                modifier = Modifier
                    .offset(x = step * i - 14.dp, y = if (i % 2 == 0) (-16).dp else 22.dp)
                    .size(48.dp)
                    .graphicsLayer { rotationZ = -18f }
                    .clip(RoundedCornerShape(6.dp)),
            )
        }
    }
}

// ---------- Falling stars ----------

/**
 * Measured from the recording: stars come out of the top edge at fixed spots ~38 dp apart, grow to
 * ~9 dp, slide down-left (about 8 dp left, 10 dp down) while shrinking and fading, and live ~0.7 s.
 * Each spot fires on its own rhythm; every 6 s most spots fire together in a short burst.
 */
private class StarColumn(val x: Float, val period: Float, val phase: Float, val burstDelay: Float, val inBurst: Boolean, val spin: Float)

private const val LIFE_S = 0.7f
private const val BURST_PERIOD_S = 6f
private val Periods = floatArrayOf(1.5f, 2f, 2.5f, 3f, 4f, 5f) // all divide 60

private fun makeColumns(seed: Int): List<StarColumn> {
    val r = Random(seed)
    return List(12) { i ->
        StarColumn(
            x = 41f + 38f * i, // dp from the left edge
            period = Periods[r.nextInt(Periods.size)],
            phase = r.nextFloat() * 6f,
            burstDelay = r.nextFloat() * 0.25f,
            inBurst = r.nextFloat() < 0.75f,
            spin = if (r.nextBoolean()) 1f else -1f,
        )
    }
}

/** Four-point sparkle centred on [c] with arm length [r]. */
private fun sparklePath(c: Offset, r: Float): Path = Path().apply {
    val w = r * 0.26f
    moveTo(c.x, c.y - r); lineTo(c.x + w, c.y - w); lineTo(c.x + r, c.y); lineTo(c.x + w, c.y + w)
    lineTo(c.x, c.y + r); lineTo(c.x - w, c.y + w); lineTo(c.x - r, c.y); lineTo(c.x - w, c.y - w); close()
}

private fun DrawScope.drawStar(col: StarColumn, u: Float) {
    val d = density
    val x = (col.x - 8f * u) * d
    if (x > size.width + 6 * d) return
    val y = (-2f + 12f * u) * d
    // Grow quickly, then shrink while fading out.
    val scale = if (u < 0.35f) u / 0.35f else 1f - (u - 0.35f) / 0.65f
    val fade = ((u - 0.2f) / 0.8f).coerceAtLeast(0f)
    val alpha = if (u < 0.2f) u / 0.2f else 1f - fade * fade
    val c = Offset(x, y)
    rotate(col.spin * 25f * u, c) {
        drawPath(sparklePath(c, 4.5f * d * scale.coerceAtLeast(0f)), StarBlue.copy(alpha = 0.9f * alpha.coerceIn(0f, 1f)))
    }
}

private fun DrawScope.drawFallingStars(columns: List<StarColumn>, seconds: Float) {
    columns.forEach { col ->
        val own = (seconds + col.phase) % col.period
        val ownAlive = own < LIFE_S
        if (ownAlive) drawStar(col, own / LIFE_S)
        if (col.inBurst && !ownAlive) {
            val b = (seconds - col.burstDelay + LOOP_S) % BURST_PERIOD_S
            if (b < LIFE_S) drawStar(col, b / LIFE_S)
        }
    }
}

// ---------- Badge glint ----------

/** Points of the badge (in its 64×88 design box) where the white glint pops, in turn. */
private val GlintSpots = listOf(
    Offset(32f, 3f), Offset(59f, 30f), Offset(12f, 10f), Offset(45f, 64f),
    Offset(52f, 50f), Offset(5f, 30f), Offset(32f, 85f), Offset(20f, 62f),
)
private const val GLINT_SLOT_S = 0.75f // 60 s / 0.75 s = 80 slots = 10 rounds of 8 spots: seamless

private fun DrawScope.drawBadgeGlint(seconds: Float) {
    val slotIndex = (seconds / GLINT_SLOT_S).toInt()
    val local = (seconds % GLINT_SLOT_S) / GLINT_SLOT_S
    if (local > 0.5f) return // visible ~0.4 s, then a pause
    val grow = sin(local / 0.5f * PI).toFloat().coerceAtLeast(0f)
    val s = minOf(size.width / 64f, size.height / 88f)
    val ox = (size.width - 64f * s) / 2
    val oy = (size.height - 88f * s) / 2
    val p = GlintSpots[slotIndex % GlintSpots.size]
    val c = Offset(ox + p.x * s, oy + p.y * s)
    drawPath(sparklePath(c, 4f * density * grow), Color.White.copy(alpha = grow))
    drawCircle(Color.White.copy(alpha = 0.3f * grow), 1.6f * density * grow, c)
}

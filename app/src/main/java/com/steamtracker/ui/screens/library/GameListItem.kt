@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.steamtracker.ui.screens.library

import androidx.compose.material3.Icon
import androidx.compose.foundation.combinedClickable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.steamtracker.data.local.Game
import com.steamtracker.data.local.headerUrl
import com.steamtracker.data.local.isPerfect
import com.steamtracker.data.local.progress
import com.steamtracker.data.settings.ListTune
import com.steamtracker.ui.components.ProgressRing
import com.steamtracker.ui.components.SteamImage
import com.steamtracker.ui.feel.sharedArt
import com.steamtracker.ui.components.squishy
import com.steamtracker.ui.formatPlaytime
import com.steamtracker.ui.formatUnixDate
import com.steamtracker.ui.theme.AppTheme
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

private val SteamBlue = Color(0xFF1A9FFF)
private val Green = Color(0xFF30D158)
private val RareGoldText = Color(0xFFE8B04A)
private val BannerColors = listOf(Color(0xFF2D5578), Color(0xFF343D5C), Color(0xFF554580))
private val BannerStar = Color(0xFF2D80E2)

/**
 * One game in the library list, drawn from Settings › Game list ([ListTune]): grouped rows or
 * cards, art edge or glass over art, four progress styles and four 100% styles, all animated.
 * [index]/[count] give the grouped-list corners; cards ignore them.
 */
@Composable
fun GameListItem(
    game: Game,
    rare: Int,
    tune: ListTune,
    index: Int,
    count: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    pinned: Boolean = false,
) {
    val c = AppTheme.colors
    val perfect = game.isPerfect
    val radius = tune["radius"].dp
    // 0 Grouped, 4 Glass group (iOS 26), 6 Card group (HarmonyOS 7) are one block; 5 Square (iOS 27) has no background.
    val grouped = tune.style == 0 || tune.style == 4 || tune.style == 6
    val bare = tune.style == 5
    val shape: Shape = if (grouped) {
        when {
            count == 1 -> RoundedCornerShape(radius)
            index == 0 -> RoundedCornerShape(topStart = radius, topEnd = radius)
            index == count - 1 -> RoundedCornerShape(bottomStart = radius, bottomEnd = radius)
            else -> RoundedCornerShape(0.dp)
        }
    } else RoundedCornerShape(radius)
    val banner = perfect && tune.perfect == 1
    val surface = c.surface.copy(alpha = c.surface.alpha * tune["surface"])
    val glass = tune.on("glass") && !grouped && tune.style != 5

    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier
            .fillMaxWidth()
            .then(if (tune.motion && tune.on("press")) Modifier.squishy(interaction, scaleTo = 0.97f) else Modifier)
            .padding(bottom = if (grouped) 0.dp else if (bare) 2.dp else tune["gap"].dp)
            .clip(shape)
            .then(
                when {
                    banner -> Modifier.background(Brush.horizontalGradient(BannerColors))
                    tune.style == 4 -> Modifier.background(c.text.copy(alpha = 0.07f))
                    tune.style == 6 -> Modifier.background(Brush.linearGradient(listOf(c.text.copy(alpha = 0.1f), c.text.copy(alpha = 0.04f))))
                    bare -> Modifier
                    glass -> Modifier.background(Color.White.copy(alpha = tune["glassTint"]))
                    else -> Modifier.background(surface)
                },
            )
            .then(if (glass) Modifier.border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = tune["glassRim"]), Color.White.copy(alpha = 0.02f))), shape) else Modifier)
            .combinedClickable(interaction, indication = null, onLongClickLabel = "Options", onLongClick = onLongClick, onClick = onClick),
    ) {
        // Backgrounds per style.
        when {
            tune.style == 3 && !banner -> Box(Modifier.matchParentSize()) {
                SteamImage(game.headerUrl, null, Modifier.matchParentSize().blur(tune["artBlur"].dp), shape = RoundedCornerShape(0.dp))
                Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = tune["artDark"])))
            }
            tune.style == 2 -> Box(Modifier.matchParentSize()) {
                Box(Modifier.fillMaxHeight().width(tune["edgeW"].dp)) {
                    SteamImage(game.headerUrl, null, Modifier.matchParentSize(), shape = RoundedCornerShape(0.dp))
                    val fadeStart = (1f - tune["edgeFade"]).coerceIn(0f, 0.95f)
                    Box(
                        Modifier.matchParentSize().background(
                            Brush.horizontalGradient(fadeStart to Color.Transparent, 1f to (if (banner) BannerColors.first() else surface.copy(alpha = 1f))),
                        ),
                    )
                }
            }
        }
        if (banner) {
            Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0x8C1C2A4E)))))
            if (tune.motion && tune["stars"] > 0) FallingStars(game.appId, tune["stars"].toInt(), tune["starSpeed"], Modifier.matchParentSize())
        }
        if (glass && tune["glassSheen"] > 0f) {
            Box(Modifier.matchParentSize().background(Brush.linearGradient(listOf(Color.White.copy(alpha = tune["glassSheen"]), Color.Transparent, Color.Transparent))))
        }

        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .padding(
                    start = if (tune.style == 2) (tune["edgeW"] * 0.62f).dp else if (bare) 4.dp else 14.dp,
                    end = if (bare) 4.dp else 14.dp,
                    top = tune["rowPad"].dp,
                    bottom = tune["rowPad"].dp,
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (tune.style != 2) Thumb(game, perfect, tune)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                if (pinned) Icon(com.steamtracker.ui.screens.game.PinIcon, "Pinned", tint = Color(0xFFE8B04A), modifier = Modifier.size(14.dp))
                Text(
                    game.name,
                    color = if (banner || tune.style == 3) Color.White else c.text,
                    fontSize = tune["titleSize"].sp,
                    fontWeight = when (tune.index("titleWeight")) {
                        1 -> FontWeight.Normal
                        2 -> FontWeight.SemiBold
                        3 -> FontWeight.Bold
                        else -> if (tune.style == 0 || tune.style == 4) FontWeight.Normal else FontWeight.SemiBold
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                }
                Subtitle(game, rare, tune, light = banner || tune.style == 3)
                if (!perfect && game.unlockedAchievements > 0) {
                    when (tune.progress) {
                        2 -> ProgressBar(game.progress, tune["barH"].dp, Green, Modifier.padding(top = 5.dp))
                        3 -> Segments(game.progress, tune["barH"].dp, Modifier.padding(top = 6.dp))
                    }
                }
            }
            Trailing(game, perfect, tune)
        }

        // Thin progress line along the bottom edge of cards.
        if (!grouped && tune.on("edgeLine") && (game.unlockedAchievements > 0 || perfect)) {
            Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(3.dp).background(Color.White.copy(alpha = 0.06f))) {
                Box(Modifier.fillMaxWidth(game.progress.coerceIn(0.02f, 1f)).height(3.dp).background(if (perfect) SteamBlue else Green))
            }
        }
        // Divider for the grouped list.
        if (grouped && tune.on("dividers") && index < count - 1) {
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(start = (14 + (if (tune.style == 6) 46f else tune["thumbW"]) + 12).dp)
                    .fillMaxWidth()
                    .height(0.5.dp)
                    .background(c.divider),
            )
        }
    }
}

@Composable
private fun Thumb(game: Game, perfect: Boolean, tune: ListTune) {
    // Square (iOS 27) and Card group (HarmonyOS 7) use square pictures.
    val square = when (tune.style) { 5 -> 54f; 6 -> 46f; else -> 0f }
    val w = if (square > 0) square.dp else tune["thumbW"].dp
    val h = if (square > 0) square.dp else tune["thumbH"].dp
    val r = when (tune.style) { 5 -> 14.dp; 6 -> 12.dp; else -> tune["thumbR"].dp }
    if (perfect && tune.perfect == 0) {
        PerfectThumb(
            game.headerUrl, seed = game.appId, modifier = Modifier.sharedArt(game.appId), width = w, height = h, corner = r,
            frame = tune["frameW"].dp, glowStrength = tune["frameGlow"],
            breatheSeconds = tune["breathe"], sheenEvery = tune["sheenEvery"], sheenStrength = tune["sheen"],
            animate = tune.motion,
        )
    } else {
        SteamImage(game.headerUrl, null, Modifier.sharedArt(game.appId).size(w, h), shape = RoundedCornerShape(r))
    }
}

@Composable
private fun Subtitle(game: Game, rare: Int, tune: ListTune, light: Boolean) {
    val c = AppTheme.colors
    val muted = if (light) Color.White.copy(alpha = 0.72f) else c.muted
    val text = buildAnnotatedString {
        val parts = mutableListOf<String>()
        if (game.isPerfect) {
            parts += if (game.playtimeMinutes > 0 && tune.on("showTime")) "Perfected in ${formatPlaytime(game.playtimeMinutes.toLong())}"
            else "Perfect" + if (game.lastUnlockTime > 0) " · ${formatUnixDate(game.lastUnlockTime)}" else ""
        } else {
            if (tune.on("showCount")) {
                parts += when {
                    game.totalAchievements <= 0 -> "No achievements"
                    game.unlockedAchievements == 0 -> "${game.totalAchievements} achievements · not started"
                    else -> "${game.unlockedAchievements} of ${game.totalAchievements}"
                }
            }
            if (tune.on("showTime") && game.playtimeMinutes > 0) parts += formatPlaytime(game.playtimeMinutes.toLong())
        }
        append(parts.joinToString(" · "))
        if (game.isPerfect && rare > 0 && tune.on("showRare")) {
            withStyle(SpanStyle(color = RareGoldText, fontWeight = FontWeight.SemiBold)) { append(" · $rare rare") }
        }
        if (game.shared && tune.on("showFamily")) append(" · Family")
    }
    if (text.isNotEmpty()) {
        Text(text, color = muted, fontSize = tune["subSize"].sp, lineHeight = (tune["subSize"] + 5).sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun Trailing(game: Game, perfect: Boolean, tune: ListTune) {
    val c = AppTheme.colors
    val badge = tune["badge"].dp
    if (perfect) {
        when (tune.perfect) {
            1 -> TwinkleBadge(badge, game.appId, tune["twinkle"], tune.motion, color = Color.White)
            2 -> Row(
                Modifier.clip(RoundedCornerShape(com.steamtracker.ui.components.Ui.Radius.s)).background(SteamBlue.copy(alpha = 0.16f)).padding(start = 6.dp, end = 9.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                PerfectBadge(14.dp, description = null)
                Text("PERFECT", color = Color(0xFF4DB4FF), fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.4.sp)
            }
            3 -> PerfectBadge(badge)
            else -> TwinkleBadge(badge, game.appId, tune["twinkle"], tune.motion)
        }
        return
    }
    val pct = (game.progress * 100).roundToInt()
    when {
        (tune.progress == 1 || tune.style == 6) && game.unlockedAchievements > 0 -> ProgressRing(
            game.progress, size = tune["ringSize"].dp, stroke = (tune["ringSize"] / 9f).dp, color = Green,
            track = (if (tune.style == 3) Color.White else c.text).copy(alpha = 0.14f),
        ) {
            Text("$pct", color = if (tune.style == 3) Color.White else c.text, fontSize = (tune["ringSize"] * 0.3f).sp, fontWeight = FontWeight.Bold)
        }
        tune.progress == 2 || tune.progress == 3 -> Text("$pct%", color = if (tune.style == 3) Color.White else c.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        else -> Text(
            "$pct%",
            color = when {
                tune.style == 3 -> Color.White
                game.unlockedAchievements == 0 -> c.muted
                else -> c.text
            },
            fontSize = tune["pctSize"].sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun ProgressBar(progress: Float, height: androidx.compose.ui.unit.Dp, color: Color, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(50)).background(AppTheme.colors.text.copy(alpha = 0.1f))) {
        Box(Modifier.fillMaxWidth(progress.coerceIn(0.02f, 1f)).height(height).clip(RoundedCornerShape(50)).background(color))
    }
}

@Composable
private fun Segments(progress: Float, height: androidx.compose.ui.unit.Dp, modifier: Modifier = Modifier) {
    val filled = (progress * 10).roundToInt()
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        repeat(10) { i ->
            Spacer(Modifier.weight(1f).height(height).clip(RoundedCornerShape(50)).background(if (i < filled) Green else AppTheme.colors.text.copy(alpha = 0.1f)))
        }
    }
}

// ---------- Steam banner stars (same motion as the game page banner) ----------

private class RowStar(val x: Float, val period: Float, val phase: Float, val size: Float, val spin: Float)

@Composable
private fun FallingStars(seed: Int, count: Int, speed: Float, modifier: Modifier) {
    val stars = remember(seed, count) {
        val r = Random(seed)
        List(count) { RowStar(r.nextFloat(), listOf(2f, 2.5f, 3f, 4f, 5f)[r.nextInt(5)], r.nextFloat() * 5f, 3f + r.nextFloat() * 2f, if (r.nextBoolean()) 1f else -1f) }
    }
    val t = rememberInfiniteTransition(label = "rowStars")
    val clock by t.animateFloat(0f, 60f, infiniteRepeatable(tween((60_000 / speed.coerceAtLeast(0.1f)).toInt(), easing = LinearEasing)), label = "clock")
    Canvas(modifier) { stars.forEach { s -> drawRowStar(s, clock) } }
}

private fun DrawScope.drawRowStar(s: RowStar, seconds: Float) {
    val life = 0.7f
    val local = (seconds + s.phase) % s.period
    if (local >= life) return
    val u = local / life
    val d = density
    val c = Offset(s.x * size.width - 8f * u * d, (-2f + 12f * u) * d)
    val scale = if (u < 0.35f) u / 0.35f else 1f - (u - 0.35f) / 0.65f
    val fade = ((u - 0.2f) / 0.8f).coerceAtLeast(0f)
    val alpha = (if (u < 0.2f) u / 0.2f else 1f - fade * fade).coerceIn(0f, 1f)
    val r = s.size * d * scale.coerceAtLeast(0f)
    val w = r * 0.26f
    rotate(s.spin * 25f * u, c) {
        drawPath(
            Path().apply {
                moveTo(c.x, c.y - r); lineTo(c.x + w, c.y - w); lineTo(c.x + r, c.y); lineTo(c.x + w, c.y + w)
                lineTo(c.x, c.y + r); lineTo(c.x - w, c.y + w); lineTo(c.x - r, c.y); lineTo(c.x - w, c.y - w); close()
            },
            BannerStar.copy(alpha = 0.9f * alpha),
        )
    }
}

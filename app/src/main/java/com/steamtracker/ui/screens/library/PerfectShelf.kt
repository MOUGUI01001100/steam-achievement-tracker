package com.steamtracker.ui.screens.library

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.steamtracker.data.local.Game
import com.steamtracker.data.local.headerUrl
import com.steamtracker.data.local.progress
import com.steamtracker.ui.components.SteamImage
import com.steamtracker.ui.formatPlaytime
import com.steamtracker.ui.theme.AppTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

// ---------- The Steam-style "perfect game" badge ----------

private val BadgeBlueA = Color(0xFF0457D8)
private val BadgeBlueB = Color(0xFF1EA4FF)
private val CoinLight = Color(0xFFFFD54A)
private val CoinDark = Color(0xFFFFB52B)
private val CoinRim = Color(0xFFFFA62B)

/** Badge geometry lives in a 64×84 box (x 18..82, y 10..94 of the design). */
private const val BOX_W = 64f
private const val BOX_H = 84f

private fun rosette(cx: Float, cy: Float, r: Float): Path {
    val inner = r * cos(PI / 4).toFloat() / cos(PI / 8).toFloat()
    return Path().apply {
        for (k in 0 until 16) {
            val a = (k * 22.5 - 90) * PI / 180
            val rr = if (k % 2 == 0) r else inner
            val x = cx + rr * cos(a).toFloat()
            val y = cy + rr * sin(a).toFloat()
            if (k == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }
}

private fun poly(vararg p: Float) = Path().apply {
    moveTo(p[0], p[1])
    var i = 2
    while (i < p.size) { lineTo(p[i], p[i + 1]); i += 2 }
    close()
}

// Design coordinates, shifted so the box starts at 0,0.
private val Rosette = rosette(32f, 32f, 30f)
private val RibbonL = poly(10f, 54f, 23f, 54f, 30f, 62f, 19f, 82f, 14f, 73f, 3f, 73f)
private val RibbonR = poly(54f, 54f, 41f, 54f, 34f, 62f, 45f, 82f, 50f, 73f, 61f, 73f)

private fun DrawScope.inBox(block: DrawScope.() -> Unit) {
    val s = minOf(size.width / BOX_W, size.height / BOX_H)
    translate((size.width - BOX_W * s) / 2, (size.height - BOX_H * s) / 2) { scale(s, s, Offset.Zero) { block() } }
}

/** Full-colour badge shown for games at 100%. Height is 1.1 × [size]. */
@Composable
fun PerfectBadge(size: Dp, modifier: Modifier = Modifier, description: String? = "Perfect game") {
    val sem = if (description != null) Modifier.semantics { contentDescription = description } else Modifier
    Canvas(modifier.then(sem).size(width = size, height = size * 1.1f)) {
        inBox {
            val blue = Brush.linearGradient(listOf(BadgeBlueA, BadgeBlueB), Offset(0f, 0f), Offset(BOX_W, BOX_H))
            drawPath(RibbonL, blue)
            drawPath(RibbonR, blue)
            drawPath(Rosette, blue)
            drawCircle(Brush.radialGradient(listOf(CoinLight, CoinDark), center = Offset(29f, 28f), radius = 12f), 14f, Offset(32f, 32f))
            drawCircle(CoinRim, 14f, Offset(32f, 32f), style = Stroke(2.6f))
        }
    }
}

/** Grey badge whose coin fills with a green ring as [progress] (0..1) grows. */
@Composable
fun BadgeProgress(progress: Float, size: Dp, modifier: Modifier = Modifier) {
    val c = AppTheme.colors
    val grey = if (c.isDark) Color(0xFF4A4A52) else Color(0xFFC7C7CC)
    val coin = if (c.isDark) Color(0xFF141416) else Color.White
    Canvas(modifier.size(width = size, height = size * 1.1f)) {
        inBox {
            drawPath(RibbonL, grey)
            drawPath(RibbonR, grey)
            drawPath(Rosette, grey)
            drawCircle(coin, 15f, Offset(32f, 32f))
            drawCircle(c.text.copy(alpha = 0.12f), 11f, Offset(32f, 32f), style = Stroke(5f))
            drawArc(
                c.success, -90f, 360f * progress.coerceIn(0f, 1f), false,
                topLeft = Offset(21f, 21f), size = androidx.compose.ui.geometry.Size(22f, 22f),
                style = Stroke(5f, cap = StrokeCap.Round),
            )
        }
    }
}

// ---------- Folded "perfect games" shelf ----------

private fun shortDate(seconds: Long): String =
    if (seconds <= 0) "" else SimpleDateFormat("d MMM", Locale.getDefault()).format(Date(seconds * 1000))

private const val PREFS = "library_ui"
private const val KEY_OPEN = "perfect_shelf_open"

/**
 * One folded row ("5 perfect games · Latest 12 Nov", three art thumbs, chevron). Tapping it drops
 * down a short list of the [PREVIEW] most recently perfected games and a "Show all N" link
 * ([onShowAll] switches the library list to the Perfect filter). Open/closed is remembered.
 * [games] must be the perfect games, newest first.
 */
@Composable
fun PerfectShelf(games: List<Game>, onGameClick: (Int) -> Unit, onShowAll: () -> Unit, modifier: Modifier = Modifier) {
    val c = AppTheme.colors
    val prefs = LocalContext.current.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    var open by remember { mutableStateOf(prefs.getBoolean(KEY_OPEN, false)) }
    val turn by animateFloatAsState(if (open) 180f else 0f, label = "chevron")
    val latest = games.firstOrNull()?.lastUnlockTime ?: 0
    val shape = RoundedCornerShape(20.dp)

    Column(modifier.fillMaxWidth().clip(shape).background(c.surface).border(1.dp, c.text.copy(alpha = 0.10f), shape)) {
        Row(
            Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        if (c.isDark) listOf(Color(0x470457D8), Color(0x1AFFB52B))
                        else listOf(Color(0x260457D8), Color(0x1FFFB52B)),
                    ),
                )
                .clickable(role = Role.Button, onClickLabel = if (open) "Hide perfect games" else "Show perfect games") {
                    open = !open
                    prefs.edit().putBoolean(KEY_OPEN, open).apply()
                }
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PerfectBadge(26.dp, description = null)
            Column(Modifier.weight(1f)) {
                Text(
                    if (games.size == 1) "1 perfect game" else "${games.size} perfect games",
                    style = AppTheme.type.body.copy(fontWeight = FontWeight.Bold),
                    color = c.text,
                    maxLines = 1,
                )
                if (latest > 0) Text("Latest · ${shortDate(latest)}", style = AppTheme.type.caption, color = c.muted, maxLines = 1)
            }
            Row {
                games.take(3).forEachIndexed { i, g ->
                    SteamImage(
                        g.headerUrl, null,
                        Modifier
                            .offset(x = (-10 * i).dp)
                            .size(34.dp)
                            .border(2.dp, c.surface, RoundedCornerShape(10.dp)),
                        shape = RoundedCornerShape(10.dp),
                    )
                }
            }
            Icon(Icons.Rounded.KeyboardArrowDown, null, tint = c.muted, modifier = Modifier.size(22.dp).rotate(turn))
        }
        AnimatedVisibility(open, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            Column {
                games.take(PREVIEW).forEach { g -> PerfectRow(g) { onGameClick(g.appId) } }
                if (games.size > PREVIEW) {
                    Text(
                        "Show all ${games.size}",
                        style = AppTheme.type.subheadline.copy(fontWeight = FontWeight.SemiBold),
                        color = c.primary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onShowAll).padding(vertical = 12.dp),
                    )
                }
            }
        }
    }
}

private const val PREVIEW = 3

@Composable
private fun PerfectRow(game: Game, onClick: () -> Unit) {
    val c = AppTheme.colors
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Box(Modifier.fillMaxWidth().padding(start = 50.dp).height(1.dp).background(c.divider))
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PerfectBadge(22.dp, description = null)
            Column(Modifier.weight(1f)) {
                Text(game.name, style = AppTheme.type.subheadline.copy(fontWeight = FontWeight.SemiBold), color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${game.totalAchievements} achievements · ${formatPlaytime(game.playtimeMinutes.toLong())}",
                    style = AppTheme.type.caption, color = c.muted, maxLines = 1,
                )
            }
            Text(shortDate(game.lastUnlockTime), style = AppTheme.type.caption, color = c.muted, maxLines = 1)
        }
    }
}

/** Shown instead of the shelf before the first 100%: points at the Next up game. */
@Composable
fun FirstBadgeCard(game: Game, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = AppTheme.colors
    val left = (game.totalAchievements - game.unlockedAchievements).coerceAtLeast(0)
    val shape = RoundedCornerShape(20.dp)
    Row(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(c.surface)
            .border(1.dp, c.text.copy(alpha = 0.16f), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        BadgeProgress(game.progress, 28.dp)
        Column(Modifier.weight(1f)) {
            Text("Your first badge: $left to go", style = AppTheme.type.body.copy(fontWeight = FontWeight.Bold), color = c.text, maxLines = 1)
            Text(
                "Finish ${game.name} to earn it", style = AppTheme.type.caption, color = c.muted,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        Text("${(game.progress * 100).roundToInt()}%", style = AppTheme.type.subheadline.copy(fontWeight = FontWeight.SemiBold), color = c.primary)
    }
}

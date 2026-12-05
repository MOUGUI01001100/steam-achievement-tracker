package com.steamtracker.ui.screens.library

import com.steamtracker.ui.components.pressable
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.PathFillType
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

/** Steam's blue, used for the badge in lists. */
val BadgeBlue = Color(0xFF1A9FFF)

/** Badge geometry lives in a 64×88 box: 8-point star with a round hole, two ribbon pieces, a base. */
private const val BOX_W = 64f
private const val BOX_H = 88f
private const val CX = 32f
private const val CY = 30f
private const val HOLE = 12.1f

private fun starWithHole(): Path {
    val r = 28f
    val inner = r * cos(PI / 4).toFloat() / cos(PI / 8).toFloat()
    return Path().apply {
        fillType = PathFillType.EvenOdd
        for (k in 0 until 16) {
            val a = (k * 22.5 - 90) * PI / 180
            val rr = if (k % 2 == 0) r else inner
            val x = CX + rr * cos(a).toFloat()
            val y = CY + rr * sin(a).toFloat()
            if (k == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
        addOval(Rect(CX - HOLE, CY - HOLE, CX + HOLE, CY + HOLE))
    }
}

private fun poly(vararg p: Float) = Path().apply {
    moveTo(p[0], p[1])
    var i = 2
    while (i < p.size) { lineTo(p[i], p[i + 1]); i += 2 }
    close()
}

private val Star = starWithHole()
private val RibbonL = poly(13.6f, 59.9f, 27.2f, 59.9f, 27.2f, 77.7f, 21.0f, 77.7f)
private val RibbonR = poly(37.3f, 59.9f, 51.0f, 59.9f, 43.5f, 77.7f, 37.3f, 77.7f)
private val Base = poly(15.0f, 82.4f, 49.5f, 82.4f, 49.5f, 84.7f, 52.7f, 84.7f, 52.7f, 87.8f, 11.9f, 87.8f, 11.9f, 84.7f, 15.0f, 84.7f)

private fun DrawScope.inBox(block: DrawScope.() -> Unit) {
    val s = minOf(size.width / BOX_W, size.height / BOX_H)
    translate((size.width - BOX_W * s) / 2, (size.height - BOX_H * s) / 2) { scale(s, s, Offset.Zero) { block() } }
}

private fun DrawScope.drawGlyph(color: Color) {
    drawPath(Star, color)
    drawPath(RibbonL, color)
    drawPath(RibbonR, color)
    drawPath(Base, color)
}

/** Steam's achievement badge, flat in one [color] (Steam blue by default). Height is 1.1 × [size]. */
@Composable
fun PerfectBadge(size: Dp, modifier: Modifier = Modifier, description: String? = "Perfect game", color: Color = BadgeBlue) {
    val sem = if (description != null) Modifier.semantics { contentDescription = description } else Modifier
    Canvas(modifier.then(sem).size(width = size, height = size * 1.1f)) { inBox { drawGlyph(color) } }
}

/** Grey badge with a green progress ring filling its round hole as [progress] (0..1) grows. */
@Composable
fun BadgeProgress(progress: Float, size: Dp, modifier: Modifier = Modifier) {
    val c = AppTheme.colors
    val grey = if (c.isDark) Color(0xFF5A5A62) else Color(0xFFBDBDC4)
    Canvas(modifier.size(width = size, height = size * 1.1f)) {
        inBox {
            drawGlyph(grey)
            val r = 8f
            drawCircle(c.text.copy(alpha = 0.14f), r, Offset(CX, CY), style = Stroke(4f))
            drawArc(
                c.success, -90f, 360f * progress.coerceIn(0f, 1f), false,
                topLeft = Offset(CX - r, CY - r), size = androidx.compose.ui.geometry.Size(2 * r, 2 * r),
                style = Stroke(4f, cap = StrokeCap.Round),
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
    val shape = RoundedCornerShape(com.steamtracker.ui.components.Ui.Radius.l)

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
                            .border(2.dp, c.surface, RoundedCornerShape(com.steamtracker.ui.components.Ui.Radius.s)),
                        shape = RoundedCornerShape(com.steamtracker.ui.components.Ui.Radius.s),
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
    Column(Modifier.fillMaxWidth().pressable(onClick = onClick)) {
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
    val shape = RoundedCornerShape(com.steamtracker.ui.components.Ui.Radius.l)
    Row(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(c.surface)
            .border(1.dp, c.text.copy(alpha = 0.16f), shape)
            .pressable(onClick = onClick)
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

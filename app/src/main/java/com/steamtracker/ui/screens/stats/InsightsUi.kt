package com.steamtracker.ui.screens.stats

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import com.steamtracker.ui.components.pressable
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.steamtracker.ui.components.GroupTitle
import com.steamtracker.ui.formatUnixDate
import com.steamtracker.ui.i18n.tr
import com.steamtracker.ui.theme.AppTheme

private val RingToday = Color(0xFFFF375F)
private val RingWeek = Color(0xFF30D158)
private val RingRare = Color(0xFFE8B04A)

/** Three rings like Apple Fitness: today's unlocks, this week's, and rare ones this month. */
@Composable
fun ActivityRings(r: Rings, modifier: Modifier = Modifier) {
    val c = AppTheme.colors
    val grow = remember { Animatable(0f) }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(r) {
        grow.snapTo(0f); grow.animateTo(1f, tween(1100))
        // A completed ring gets the big-moment haptic (once per app run).
        val done = (r.todayGoal > 0 && r.today >= r.todayGoal) || (r.weekGoal > 0 && r.week >= r.weekGoal) || (r.rareGoal > 0 && r.rare >= r.rareGoal)
        if (done && RingsFelt.add(r)) com.steamtracker.ui.feel.BigHaptics.celebrate(ctx, big = false)
    }
    Column(modifier) {
        GroupTitle("Activity")
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(com.steamtracker.ui.components.Ui.Radius.l)).background(c.surface).padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Canvas(Modifier.size(128.dp)) {
                val stroke = 15.dp.toPx()
                listOf(
                    Triple(RingToday, r.today.toFloat() / r.todayGoal, 0),
                    Triple(RingWeek, r.week.toFloat() / r.weekGoal, 1),
                    Triple(RingRare, r.rare.toFloat() / r.rareGoal, 2),
                ).forEach { (col, p, i) ->
                    val inset = stroke / 2 + i * (stroke + 3.dp.toPx())
                    val sz = Size(size.width - inset * 2, size.height - inset * 2)
                    drawArc(col.copy(alpha = 0.18f), 0f, 360f, false, Offset(inset, inset), sz, style = Stroke(stroke))
                    val sweep = 360f * (p * grow.value).coerceIn(0f, 1f)
                    if (sweep > 0f) drawArc(col, -90f, sweep.coerceAtLeast(2f), false, Offset(inset, inset), sz, style = Stroke(stroke, cap = StrokeCap.Round))
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                RingLine("Today", "${r.today}/${r.todayGoal}", RingToday)
                RingLine("This week", "${r.week}/${r.weekGoal}", RingWeek)
                RingLine("Rare this month", "${r.rare}/${r.rareGoal}", RingRare)
            }
        }
    }
}

@Composable
private fun RingLine(label: String, value: String, color: Color) {
    Column {
        Text(tr(label), style = AppTheme.type.footnote, color = AppTheme.colors.muted)
        Text(value, style = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold), color = color)
    }
}

/** Unlocks per month this year; the best month is gold. */
@Composable
fun YearChart(months: List<MonthBar>, year: Int, modifier: Modifier = Modifier) {
    val c = AppTheme.colors
    val max = (months.maxOfOrNull { it.unlocks } ?: 0).coerceAtLeast(1)
    val best = months.indexOfFirst { it.unlocks == max && max > 0 }
    val now = java.util.Calendar.getInstance().get(java.util.Calendar.MONTH)
    Column(modifier) {
        GroupTitle("$year")
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(com.steamtracker.ui.components.Ui.Radius.l)).background(c.surface).padding(16.dp)) {
            Row(Modifier.fillMaxWidth().height(120.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
                months.forEachIndexed { i, m ->
                    Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.Bottom, horizontalAlignment = Alignment.CenterHorizontally) {
                        if (i == best) Text("${m.unlocks}", style = AppTheme.type.caption.copy(fontWeight = FontWeight.Bold), color = Color(0xFFE8B04A))
                        Box(
                            Modifier.padding(top = 2.dp).fillMaxWidth().fillMaxHeight((m.unlocks.toFloat() / max).coerceAtLeast(0.03f))
                                .clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp))
                                .background(
                                    when {
                                        i == best -> Brush.verticalGradient(listOf(Color(0xFFFFD27A), Color(0xFFB9852C)))
                                        i > now -> Brush.verticalGradient(listOf(c.text.copy(alpha = 0.06f), c.text.copy(alpha = 0.06f)))
                                        else -> Brush.verticalGradient(listOf(c.primary, c.primary.copy(alpha = 0.55f)))
                                    },
                                ),
                        )
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                months.forEach { Text(it.label, style = AppTheme.type.caption, color = c.muted, textAlign = TextAlign.Center, modifier = Modifier.weight(1f)) }
            }
        }
    }
}

/** Milestones with their dates; ones not reached yet are faded. */
@Composable
fun MilestoneList(items: List<Milestone>, modifier: Modifier = Modifier) {
    val c = AppTheme.colors
    Column(modifier) {
        GroupTitle("Milestones")
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(com.steamtracker.ui.components.Ui.Radius.l)).background(c.surface).padding(vertical = 6.dp)) {
            items.forEachIndexed { i, m ->
                val done = m.time > 0
                val tint = when (m.kind) { Milestone.Kind.Perfect -> Color(0xFF1A9FFF); Milestone.Kind.Rare -> Color(0xFFE8B04A); Milestone.Kind.First -> RingToday; else -> RingWeek }
                if (i > 0) Box(Modifier.fillMaxWidth().padding(start = 64.dp).height(0.5.dp).background(c.divider))
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Box(Modifier.size(34.dp).clip(CircleShape).background(if (done) tint.copy(alpha = 0.2f) else c.surfaceAlt), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Star, null, tint = if (done) tint else c.faint, modifier = Modifier.size(18.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Text(tr(m.title), style = AppTheme.type.body, color = if (done) c.text else c.muted)
                        Text(m.detail, style = AppTheme.type.footnote, color = c.muted, maxLines = 1)
                    }
                    if (done) Text(formatUnixDate(m.time), style = AppTheme.type.footnote, color = c.muted)
                }
            }
        }
    }
}

/** The "Your year" card that opens the year in review. */
@Composable
fun YearReviewCard(review: YearReview, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier.fillMaxWidth().height(120.dp).clip(RoundedCornerShape(com.steamtracker.ui.components.Ui.Radius.l))
            .background(Brush.linearGradient(listOf(Color(0xFF5E2BFF), Color(0xFFFF375F), Color(0xFFFF9F0A))))
            .pressable(onClick = onOpen).padding(20.dp),
    ) {
        Column(Modifier.align(Alignment.BottomStart)) {
            Text(tr("Your year in review"), style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold), color = Color.White.copy(alpha = 0.85f))
            Text("${review.year}", style = TextStyle(fontSize = 38.sp, fontWeight = FontWeight.Black), color = Color.White)
        }
        Text("${review.unlocks}", style = TextStyle(fontSize = 30.sp, fontWeight = FontWeight.Black), color = Color.White, modifier = Modifier.align(Alignment.TopEnd))
    }
}

private object RingsFelt {
    private val seen = mutableSetOf<Rings>()
    fun add(r: Rings) = seen.add(r)
}

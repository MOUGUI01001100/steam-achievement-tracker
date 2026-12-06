package com.steamtracker.ui.screens.stats

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.steamtracker.data.local.AchievementWithGame
import com.steamtracker.data.local.Game
import com.steamtracker.data.local.LibraryTotals
import com.steamtracker.data.local.capsuleUrl
import com.steamtracker.data.local.headerUrl
import com.steamtracker.data.local.isPerfect
import com.steamtracker.ui.appViewModel
import com.steamtracker.ui.components.EmptyState
import com.steamtracker.ui.components.LargeTitle
import com.steamtracker.ui.components.LoadingState
import com.steamtracker.ui.components.RarityPill
import com.steamtracker.ui.components.ReportTopBlur
import com.steamtracker.ui.components.Ui
import com.steamtracker.ui.components.pressable
import com.steamtracker.ui.feel.cascade
import com.steamtracker.ui.formatUnixDate
import com.steamtracker.ui.i18n.tr
import com.steamtracker.ui.theme.AppTheme
import java.util.Locale

private val Gold = Color(0xFFFFD60A)

/**
 * Stats (owner's pick, concept 7): a tilted wall of this year's covers behind the title and the
 * "Your year in review" card, three totals, then the trophy room: perfect shelf, rarest unlocks,
 * milestones.
 */
@Composable
fun StatsScreen(onGameClick: (Int) -> Unit, viewModel: StatsViewModel = appViewModel { StatsViewModel(it.repository) }) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val insights by viewModel.insights.collectAsStateWithLifecycle()
    val games by viewModel.games.collectAsStateWithLifecycle()
    var reviewOpen by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    insights?.takeIf { reviewOpen }?.let { YearReviewDialog(it.review, onClose = { reviewOpen = false }) }
    if (!state.loaded) {
        LoadingState("Crunching numbers…")
        return
    }
    val t = state.totals
    val list = rememberLazyListState()
    ReportTopBlur(list)
    com.steamtracker.ui.components.FloatingButtons(title = "Stats")
    val since = androidx.compose.runtime.remember { System.currentTimeMillis() }
    val pad = Modifier.padding(horizontal = Ui.ScreenPadding)
    LazyColumn(state = list, contentPadding = PaddingValues(bottom = Ui.TabBarSpace), modifier = Modifier.fillMaxSize()) {
        val review = insights?.review
        item(key = "top") { TopSection(review, games, t, onPlay = { reviewOpen = true }) }
        if (t == null || t.total == 0) {
            item { EmptyState(Icons.Rounded.Star, "No stats yet", "Sync your library to see your stats.") }
            return@LazyColumn
        }
        item(key = "totals") {
            Row(pad.padding(top = 12.dp).cascade(0, since), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Total("Total", "%,d".format(Locale.getDefault(), t.unlocked), Modifier.weight(1f))
                Total("Perfect", "${t.perfectGames}", Modifier.weight(1f))
                Total("Hours", "%,d".format(Locale.getDefault(), t.playtimeMinutes / 60), Modifier.weight(1f))
            }
        }
        val perfect = games.filter { it.isPerfect }.sortedByDescending { it.lastUnlockTime }
        if (perfect.isNotEmpty()) {
            item(key = "perfectTitle") { SectionTitle("Trophy shelf", "${perfect.size} ${tr("perfect")}", pad.padding(top = 28.dp).cascade(1, since), Gold) }
            item(key = "perfectShelf") { TrophyShelf(perfect, onGameClick, pad.cascade(2, since)) }
        }
        if (state.rarest.isNotEmpty()) {
            item(key = "rareTitle") { SectionTitle("Rarest podium", null, pad.padding(top = 28.dp).cascade(3, since), Gold) }
            item(key = "rare") { Podium(state.rarest.take(3), onGameClick, pad.cascade(4, since)) }
        }
        insights?.milestones?.takeIf { it.isNotEmpty() }?.let { ms ->
            item(key = "msTitle") { SectionTitle("Milestones", null, pad.padding(top = 28.dp).cascade(5, since)) }
            item(key = "ms") { Timeline(ms, pad.cascade(6, since)) }
        }
    }
}

/** Lets a child use the full screen width inside the padded list. */
private fun Modifier.fullBleed(extra: androidx.compose.ui.unit.Dp) = layout { m, c ->
    val e = extra.roundToPx() * 2
    val p = m.measure(c.copy(minWidth = c.minWidth + e, maxWidth = c.maxWidth + e))
    layout(p.width - e, p.height) { p.place(-e / 2, 0) }
}

@Composable
private fun TopSection(review: YearReview?, games: List<Game>, t: LibraryTotals?, onPlay: () -> Unit) {
    val c = AppTheme.colors
    // This year's most-played games first, then the rest by last played.
    val ids = buildList {
        review?.topGames?.forEach { add(it.first) }
        games.sortedByDescending { it.lastPlayed }.forEach { if (it.appId !in this) add(it.appId) }
    }.take(12)
    Box(Modifier.fillMaxWidth().clipToBounds()) {
        if (ids.isNotEmpty()) {
            CoverWall(ids, Modifier.matchParentSize())
            Box(Modifier.matchParentSize().background(Brush.verticalGradient(0f to c.bg.copy(alpha = 0.35f), 0.55f to c.bg.copy(alpha = 0.7f), 1f to c.bg)))
        }
        Column(Modifier.statusBarsPadding().padding(horizontal = Ui.ScreenPadding).padding(top = 8.dp, bottom = 4.dp)) {
            LargeTitle("Stats")
            Spacer(Modifier.height(if (ids.isNotEmpty()) 64.dp else 16.dp))
            if (review != null && review.unlocks > 0) ReviewCard(review, onPlay)
        }
    }
}

@Composable
private fun CoverWall(ids: List<Int>, modifier: Modifier) {
    Row(
        modifier.graphicsLayer { rotationZ = -8f; scaleX = 1.3f; scaleY = 1.3f; alpha = 0.6f },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        repeat(4) { col ->
            Column(
                Modifier.weight(1f).graphicsLayer { translationY = if (col % 2 == 1) -60.dp.toPx() else -10.dp.toPx() },
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                repeat(4) { row ->
                    val id = ids[(col * 4 + row) % ids.size]
                    Cover(id, Modifier.fillMaxWidth().aspectRatio(2f / 3f).clip(RoundedCornerShape(10.dp)))
                }
            }
        }
    }
}

/** Tall library cover with the store header underneath (not every game has a tall cover). */
@Composable
private fun Cover(appId: Int, modifier: Modifier) {
    Box(modifier.background(Color(0xFF1C1C1E))) {
        AsyncImage("https://shared.cloudflare.steamstatic.com/store_item_assets/steam/apps/$appId/header.jpg", null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
        AsyncImage("https://shared.cloudflare.steamstatic.com/store_item_assets/steam/apps/$appId/library_600x900.jpg", null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
    }
}

@Composable
private fun ReviewCard(r: YearReview, onPlay: () -> Unit) {
    val shape = RoundedCornerShape(30.dp)
    Column(
        Modifier.fillMaxWidth().shadow(24.dp, shape).clip(shape)
            .background(Brush.linearGradient(listOf(Color(0xE65E2BFF), Color(0xD9FF2D87))))
            .border(1.dp, Color.White.copy(alpha = 0.22f), shape)
            .pressable(onClickLabel = tr("Your year in review"), onClick = onPlay)
            .padding(20.dp),
    ) {
        Text(tr("Your year in review").uppercase() + " · ${r.year}", style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp), color = Color.White.copy(alpha = 0.85f))
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.Bottom) {
            Text("%,d".format(Locale.getDefault(), r.unlocks), style = TextStyle(fontSize = 58.sp, fontWeight = FontWeight.Black, letterSpacing = (-2).sp, lineHeight = 60.sp), color = Color.White, modifier = Modifier.weight(1f))
            Row(
                Modifier.padding(bottom = 8.dp).clip(CircleShape).background(Color.White).padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Rounded.PlayArrow, null, tint = Color.Black, modifier = Modifier.size(18.dp))
                Text(tr("Play"), style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.ExtraBold), color = Color.Black)
            }
        }
        Text(
            "${tr("achievements")} · ${r.gamesPlayed} ${tr("games")} · ${r.perfectGames.size} ${tr("perfect")}",
            style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium), color = Color.White.copy(alpha = 0.85f),
        )
    }
}

@Composable
private fun Total(label: String, value: String, modifier: Modifier) {
    val c = AppTheme.colors
    Column(modifier.clip(RoundedCornerShape(Ui.Radius.l)).background(c.surface).padding(14.dp)) {
        Text(tr(label), style = AppTheme.type.footnote, color = c.muted)
        Text(value, style = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.ExtraBold), color = c.text, maxLines = 1, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun SectionTitle(title: String, trailing: String?, modifier: Modifier, color: Color? = null) {
    val c = AppTheme.colors
    Row(modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, bottom = 10.dp), verticalAlignment = Alignment.Bottom) {
        Text(tr(title), style = AppTheme.type.title2.copy(fontWeight = FontWeight.ExtraBold), color = color ?: c.text, modifier = Modifier.weight(1f))
        if (trailing != null) Text(trailing, style = AppTheme.type.subheadline.copy(fontWeight = FontWeight.SemiBold), color = c.muted)
    }
}

@Composable
private fun ShelfCover(g: Game, onClick: () -> Unit) {
    val c = AppTheme.colors
    val shape = RoundedCornerShape(14.dp)
    Column(Modifier.width(96.dp).pressable(onClickLabel = g.name, onClick = onClick)) {
        Box(Modifier.fillMaxWidth().aspectRatio(2f / 3f).shadow(12.dp, shape).clip(shape).border(0.5.dp, Color.White.copy(alpha = 0.12f), shape)) {
            Cover(g.appId, Modifier.matchParentSize())
            Box(Modifier.align(Alignment.TopEnd).padding(6.dp).size(24.dp).clip(CircleShape).background(Gold), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Star, null, tint = Color.White, modifier = Modifier.size(15.dp))
            }
        }
        Text(g.name, style = AppTheme.type.footnote.copy(fontWeight = FontWeight.SemiBold), color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
        if (g.lastUnlockTime > 0) Text(formatUnixDate(g.lastUnlockTime), style = AppTheme.type.caption, color = c.muted, maxLines = 1)
    }
}

@Composable
private fun RareCard(list: List<AchievementWithGame>, onGameClick: (Int) -> Unit, modifier: Modifier) {
    val c = AppTheme.colors
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(c.surface).padding(horizontal = 14.dp, vertical = 4.dp)) {
        list.forEachIndexed { i, a ->
            if (i > 0) Box(Modifier.fillMaxWidth().padding(start = 54.dp).height(0.5.dp).background(c.divider))
            Row(
                Modifier.fillMaxWidth().pressable(onClickLabel = a.displayName) { onGameClick(a.appId) }.padding(vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val glow = if (a.globalPercent in 0.0..5.0) Gold else Color(0xFFFF9F0A)
                AsyncImage(
                    a.iconUrl, null,
                    Modifier.size(42.dp).shadow(10.dp, RoundedCornerShape(11.dp), spotColor = glow, ambientColor = glow).clip(RoundedCornerShape(11.dp)).border(1.dp, glow.copy(alpha = 0.6f), RoundedCornerShape(11.dp)),
                )
                Column(Modifier.weight(1f)) {
                    Text(a.displayName, style = AppTheme.type.body.copy(fontWeight = FontWeight.SemiBold), color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(a.gameName, style = AppTheme.type.footnote, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                RarityPill(a.globalPercent)
            }
        }
    }
}

/** Milestones as a timeline: reached ones glow in their colour, the next goal is grey. */
@Composable
private fun Timeline(items: List<Milestone>, modifier: Modifier) {
    val c = AppTheme.colors
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(c.surface).padding(16.dp)) {
        items.forEachIndexed { i, m ->
            val done = m.time > 0
            val tint = when (m.kind) { Milestone.Kind.Perfect -> Color(0xFF1A9FFF); Milestone.Kind.Rare -> Color(0xFFFF375F); Milestone.Kind.First -> Color(0xFF30D158); else -> Gold }
            Row(Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Column(Modifier.width(12.dp).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier.padding(top = 4.dp).size(12.dp)
                            .then(if (done) Modifier.shadow(8.dp, CircleShape, spotColor = tint, ambientColor = tint) else Modifier)
                            .clip(CircleShape).background(if (done) tint else c.faint),
                    )
                    if (i < items.size - 1) Box(Modifier.padding(top = 4.dp).width(2.dp).weight(1f).clip(CircleShape).background(c.divider))
                }
                Column(Modifier.weight(1f).padding(bottom = if (i < items.size - 1) 16.dp else 0.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(tr(m.title), style = AppTheme.type.body.copy(fontWeight = FontWeight.SemiBold), color = if (done) c.text else c.muted, modifier = Modifier.weight(1f))
                        if (done) Text(formatUnixDate(m.time), style = AppTheme.type.footnote, color = c.muted)
                    }
                    Text(m.detail, style = AppTheme.type.footnote, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}



/** A lit display case: covers stand on a gold shelf under a warm spotlight (scrolls sideways). */
@Composable
private fun TrophyShelf(games: List<Game>, onGameClick: (Int) -> Unit, modifier: Modifier) {
    val shape = RoundedCornerShape(26.dp)
    Box(
        modifier.fillMaxWidth().clip(shape)
            .background(Brush.verticalGradient(listOf(Color(0xFF1A1508), Color(0xFF0B0904))))
            .drawBehind {
                drawRect(Brush.radialGradient(listOf(Gold.copy(alpha = 0.22f), Color.Transparent), center = androidx.compose.ui.geometry.Offset(size.width / 2, 0f), radius = size.width * 0.6f))
            }
            .border(0.5.dp, Gold.copy(alpha = 0.18f), shape),
    ) {
        // The plank, just under the covers.
        Box(
            Modifier.padding(top = 22.dp + 114.dp + 4.dp).padding(horizontal = 12.dp).fillMaxWidth().height(10.dp)
                .shadow(10.dp, RoundedCornerShape(3.dp)).clip(RoundedCornerShape(3.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF8A6A26), Color(0xFF2A2008)))),
        )
        LazyRow(
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 22.dp, bottom = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(games, key = { it.appId }) { g ->
                Column(Modifier.width(80.dp).pressable(onClickLabel = g.name) { onGameClick(g.appId) }, horizontalAlignment = Alignment.CenterHorizontally) {
                    Cover(
                        g.appId,
                        Modifier.width(80.dp).height(114.dp)
                            .shadow(14.dp, RoundedCornerShape(10.dp), ambientColor = Gold, spotColor = Color.Black)
                            .clip(RoundedCornerShape(10.dp)),
                    )
                    Spacer(Modifier.height(20.dp))
                    Text(
                        if (g.lastUnlockTime > 0) formatUnixDate(g.lastUnlockTime) else g.name,
                        style = AppTheme.type.caption2, color = Color(0xFFFFF0C8).copy(alpha = 0.85f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** The three rarest unlocks on a 2 · 1 · 3 podium in silver, gold and bronze. */
@Composable
private fun Podium(rarest: List<AchievementWithGame>, onGameClick: (Int) -> Unit, modifier: Modifier) {
    val c = AppTheme.colors
    val order = listOfNotNull(rarest.getOrNull(1)?.let { Triple(it, 2, Color(0xFFD8D8E0)) }, rarest.getOrNull(0)?.let { Triple(it, 1, Gold) }, rarest.getOrNull(2)?.let { Triple(it, 3, Color(0xFFD0905A)) })
    Row(modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Bottom) {
        order.forEach { (a, place, tone) ->
            val icon = if (place == 1) 54.dp else 44.dp
            val block = when (place) { 1 -> 100.dp; 2 -> 72.dp; else -> 56.dp }
            Column(Modifier.weight(1f).pressable(onClickLabel = a.displayName) { onGameClick(a.appId) }, horizontalAlignment = Alignment.CenterHorizontally) {
                AsyncImage(
                    a.iconUrl, null,
                    Modifier.size(icon).shadow(16.dp, RoundedCornerShape(14.dp), spotColor = tone, ambientColor = tone)
                        .clip(RoundedCornerShape(14.dp)).border(1.5.dp, tone, RoundedCornerShape(14.dp)),
                )
                Text(
                    a.displayName, style = AppTheme.type.caption.copy(fontWeight = FontWeight.Bold), color = c.text,
                    maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.padding(top = 8.dp).height(34.dp),
                )
                Column(
                    Modifier.padding(top = 6.dp).fillMaxWidth().height(block)
                        .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp, bottomStart = 4.dp, bottomEnd = 4.dp))
                        .background(Brush.verticalGradient(listOf(tone.copy(alpha = 0.33f), tone.copy(alpha = 0.07f)))),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text("$place", style = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Black), color = tone)
                    if (a.globalPercent >= 0) Text(String.format(Locale.US, "%.1f%%", a.globalPercent), style = AppTheme.type.caption.copy(fontWeight = FontWeight.Bold), color = c.text)
                }
            }
        }
    }
}

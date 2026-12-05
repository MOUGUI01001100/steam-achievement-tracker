package com.steamtracker.ui.screens.stats

import androidx.compose.runtime.setValue
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import com.steamtracker.ui.components.ReportTopBlur
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.steamtracker.data.local.AchievementWithGame
import com.steamtracker.data.local.LibraryTotals
import com.steamtracker.ui.appViewModel
import com.steamtracker.ui.components.EmptyState
import com.steamtracker.ui.components.GroupCell
import com.steamtracker.ui.components.GroupTitle
import com.steamtracker.ui.components.HeroCard
import com.steamtracker.ui.components.HeroStat
import com.steamtracker.ui.components.LargeTitle
import com.steamtracker.ui.components.ListRow
import com.steamtracker.ui.components.LoadingState
import com.steamtracker.ui.components.RarityPill
import com.steamtracker.ui.components.SteamImage
import com.steamtracker.ui.components.Ui
import com.steamtracker.ui.formatPlaytime
import com.steamtracker.ui.formatUnixDate
import com.steamtracker.ui.screens.library.HeroBlue
import com.steamtracker.ui.screens.library.HeroGold
import com.steamtracker.ui.screens.library.HeroGreen
import com.steamtracker.ui.theme.AppTheme
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun StatsScreen(onGameClick: (Int) -> Unit, viewModel: StatsViewModel = appViewModel { StatsViewModel(it.repository) }) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val feed by viewModel.feed.collectAsStateWithLifecycle()
    val insights by viewModel.insights.collectAsStateWithLifecycle()
    var reviewOpen by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    insights?.takeIf { reviewOpen }?.let { YearReviewDialog(it.review, onClose = { reviewOpen = false }) }
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    if (!state.loaded) {
        LoadingState("Crunching numbers…")
        return
    }
    val t = state.totals
    val list = rememberLazyListState()
    ReportTopBlur(list)
    com.steamtracker.ui.components.FloatingButtons(title = "Stats")
    LazyColumn(
        state = list,
        contentPadding = PaddingValues(start = Ui.ScreenPadding, end = Ui.ScreenPadding, top = top + 8.dp, bottom = Ui.TabBarSpace),
        modifier = Modifier.fillMaxSize(),
    ) {
        item { LargeTitle("Stats", Modifier.padding(bottom = 16.dp)) }
        if (t == null || t.total == 0) {
            item { EmptyState(Icons.Rounded.Star, "No stats yet", "Sync your library to see your stats.") }
            return@LazyColumn
        }
        item { StatsHero(t, Modifier.padding(bottom = 22.dp)) }
        insights?.let { ins ->
            item(key = "rings") { ActivityRings(ins.rings, Modifier.padding(bottom = 22.dp)) }
            if (ins.review.unlocks > 0) item(key = "review") { YearReviewCard(ins.review, onOpen = { reviewOpen = true }, modifier = Modifier.padding(bottom = 22.dp)) }
            item(key = "year") { YearChart(ins.months, ins.review.year, Modifier.padding(bottom = 22.dp)) }
        }
        if (state.rarity.any { it.second > 0 }) item(key = "rarity") { RarityChart(state.rarity, Modifier.padding(bottom = 22.dp)) }
        friendFeed(feed, onRetry = viewModel::loadFeed)
        achievementGroup("Next best · easiest to get", state.nextBest, showDate = false, onGameClick)
        achievementGroup("Rarest unlocks", state.rarest, showDate = false, onGameClick)
        insights?.let { ins -> item(key = "milestones") { MilestoneList(ins.milestones, Modifier.padding(bottom = 22.dp)) } }
        achievementGroup("Recent unlocks", state.recent, showDate = true, onGameClick)
    }
}

@Composable
private fun StatsHero(t: LibraryTotals, modifier: Modifier = Modifier) {
    HeroCard(modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Total unlocked", style = AppTheme.type.subheadline.copy(fontWeight = FontWeight.Medium), color = Color.White.copy(alpha = 0.7f))
            Text(
                "%,d".format(Locale.getDefault(), t.unlocked) + " / " + "%,d".format(Locale.getDefault(), t.total),
                style = AppTheme.type.title1,
                color = Color.White,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            HeroStat(Icons.Rounded.Star, HeroGold, "Perfect games", "${t.perfectGames}", Modifier.weight(1f))
            HeroStat(Icons.Rounded.ThumbUp, HeroGreen, "Avg. completion", t.averageCompletion?.let { "${it.roundToInt()}%" } ?: "-", Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            HeroStat(Icons.Rounded.CheckCircle, HeroBlue, "Games started", "${t.startedGames} of ${t.games}", Modifier.weight(1f))
            HeroStat(Icons.Rounded.PlayArrow, HeroBlue, "Playtime", formatPlaytime(t.playtimeMinutes), Modifier.weight(1f))
        }
    }
}

private fun LazyListScope.achievementGroup(
    title: String,
    list: List<AchievementWithGame>,
    showDate: Boolean,
    onGameClick: (Int) -> Unit,
) {
    if (list.isEmpty()) return
    item(key = "t-$title") { GroupTitle(title) }
    itemsIndexed(list, key = { _, a -> "$title-${a.appId}-${a.apiName}" }) { index, a ->
        GroupCell(index, list.size, if (index == list.size - 1) Modifier.padding(bottom = 22.dp) else Modifier, dividerStart = 73.dp) {
            ListRow(
                title = a.displayName,
                titleMaxLines = 1,
                subtitle = if (showDate && a.unlockTime > 0) "${a.gameName} · ${formatUnixDate(a.unlockTime)}" else a.gameName,
                leading = { SteamImage(a.iconUrl, null, Modifier.size(44.dp), shape = RoundedCornerShape(com.steamtracker.ui.components.Ui.Radius.s)) },
                trailing = { RarityPill(a.globalPercent) },
                onClick = { onGameClick(a.appId) },
            )
        }
    }
}

/**
 * How rare your unlocks are: for each rarity band, the share of those achievements (in your games)
 * that you have. Taller gold bars on the left mean rare achievements are your thing.
 */
@Composable
private fun RarityChart(buckets: List<Pair<Int, Int>>, modifier: Modifier = Modifier) {
    val c = AppTheme.colors
    Column(modifier) {
        GroupTitle("How rare your unlocks are")
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(com.steamtracker.ui.components.Ui.Radius.l)).background(c.surface).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(Modifier.fillMaxWidth().height(130.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Bottom) {
                buckets.forEachIndexed { i, (have, all) ->
                    val share = if (all > 0) have.toFloat() / all else 0f
                    val gold = i <= 1
                    Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                        Text("${(share * 100).roundToInt()}%", style = AppTheme.type.caption, color = if (gold) Color(0xFFE8B04A) else c.muted)
                        Box(
                            Modifier.padding(top = 4.dp).fillMaxWidth().fillMaxHeight(share.coerceIn(0.03f, 1f))
                                .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                .background(if (gold) Brush.verticalGradient(listOf(Color(0xFFFFD27A), Color(0xFFB9852C))) else Brush.verticalGradient(listOf(c.primary, c.primary.copy(alpha = 0.6f)))),
                        )
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                RarityLabels.forEach { Text(it, style = AppTheme.type.caption, color = c.muted, textAlign = TextAlign.Center, modifier = Modifier.weight(1f)) }
            }
            Text(
                "Share of the achievements in your games that you've unlocked, by how many players have them.",
                style = AppTheme.type.footnote, color = c.muted,
            )
        }
    }
}

/** "Friends' activity": what friends unlocked in the last two weeks. */
private fun LazyListScope.friendFeed(feed: FriendFeed, onRetry: () -> Unit) {
    item(key = "feed-title") { GroupTitle("Friends' activity") }
    val items = feed.items
    when {
        items == null -> item(key = "feed-loading") {
            GroupCell(0, 1, Modifier.padding(bottom = 22.dp)) { ListRow(title = "Checking your friends…", subtitle = "Their recent games and unlocks") }
        }
        items.isEmpty() -> item(key = "feed-empty") {
            GroupCell(0, 1, Modifier.padding(bottom = 22.dp)) {
                ListRow(
                    title = if (feed.error != null) "Couldn't load friends" else "Nothing new from friends",
                    subtitle = feed.error ?: "No unlocks in the last two weeks.",
                    onClick = onRetry,
                    chevron = false,
                )
            }
        }
        else -> {
            val shown = items.take(15)
            itemsIndexed(shown, key = { i, u -> "feed-$i-${u.appId}-${u.achievement}" }) { index, u ->
                GroupCell(index, shown.size, if (index == shown.size - 1) Modifier.padding(bottom = 22.dp) else Modifier, dividerStart = 73.dp) {
                    ListRow(
                        title = "${u.friend} · ${u.achievement}",
                        titleMaxLines = 1,
                        subtitle = "${u.gameName} · " + android.text.format.DateUtils.getRelativeTimeSpanString(u.time * 1000, System.currentTimeMillis(), android.text.format.DateUtils.MINUTE_IN_MILLIS),
                        leading = {
                            Box {
                                SteamImage(u.iconUrl, null, Modifier.size(44.dp), shape = RoundedCornerShape(com.steamtracker.ui.components.Ui.Radius.s))
                                SteamImage(u.avatarUrl, u.friend, Modifier.align(Alignment.BottomEnd).offset(6.dp, 6.dp).size(22.dp), shape = CircleShape)
                            }
                        },
                        trailing = if (u.percent >= 0) ({ RarityPill(u.percent) }) else null,
                    )
                }
            }
        }
    }
}

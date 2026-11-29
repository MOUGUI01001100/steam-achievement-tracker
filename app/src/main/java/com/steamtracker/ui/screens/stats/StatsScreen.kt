package com.steamtracker.ui.screens.stats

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
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    if (!state.loaded) {
        LoadingState("Crunching numbers…")
        return
    }
    val t = state.totals
    val list = rememberLazyListState()
    ReportTopBlur(list)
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
        achievementGroup("Rarest unlocks", state.rarest, showDate = false, onGameClick)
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
                leading = { SteamImage(a.iconUrl, null, Modifier.size(44.dp), shape = RoundedCornerShape(10.dp)) },
                trailing = { RarityPill(a.globalPercent) },
                onClick = { onGameClick(a.appId) },
            )
        }
    }
}

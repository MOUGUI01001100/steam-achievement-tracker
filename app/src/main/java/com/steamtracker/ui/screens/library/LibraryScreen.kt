package com.steamtracker.ui.screens.library

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.steamtracker.data.SyncState
import com.steamtracker.data.local.Game
import com.steamtracker.data.local.LibraryTotals
import com.steamtracker.data.local.headerUrl
import com.steamtracker.data.local.isPerfect
import com.steamtracker.data.local.progress
import com.steamtracker.ui.appViewModel
import com.steamtracker.ui.components.AppButton
import com.steamtracker.ui.components.ButtonVariant
import com.steamtracker.ui.components.Card
import com.steamtracker.ui.components.Chip
import com.steamtracker.ui.components.EmptyState
import com.steamtracker.ui.components.GroupCell
import com.steamtracker.ui.components.HeroCard
import com.steamtracker.ui.components.HeroStat
import com.steamtracker.ui.components.LargeTitle
import com.steamtracker.ui.components.ListRow
import com.steamtracker.ui.components.LoadingState
import com.steamtracker.ui.components.ProgressBar
import com.steamtracker.ui.components.ProgressRing
import com.steamtracker.ui.components.SearchField
import com.steamtracker.ui.components.SegmentedControl
import com.steamtracker.ui.components.SteamImage
import com.steamtracker.ui.components.Ui
import com.steamtracker.ui.formatPlaytime
import com.steamtracker.ui.theme.AppTheme
import java.util.Locale
import kotlin.math.roundToInt

/** Colors used on the deep blue hero card (as in Agricompte). */
internal val HeroGreen = Color(0xFF7EE2A8)
internal val HeroBlue = Color(0xFF64D2FF)
internal val HeroGold = Color(0xFFFFD60A)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    onGameClick: (Int) -> Unit,
    viewModel: LibraryViewModel = appViewModel { LibraryViewModel(it.repository) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val syncing = state.sync is SyncState.Running
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    if (!state.loaded) {
        LoadingState("Loading library…")
        return
    }
    val unfiltered = state.query.isBlank() && state.filter == LibraryFilter.All

    PullToRefreshBox(isRefreshing = syncing, onRefresh = viewModel::refresh, modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(start = Ui.ScreenPadding, end = Ui.ScreenPadding, top = top + 8.dp, bottom = Ui.TabBarSpace),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "header") {
                LargeTitle(
                    "Library",
                    subtitle = state.account?.personaName?.takeIf { it.isNotBlank() },
                    trailing = {
                        if (!state.account?.avatarUrl.isNullOrBlank()) {
                            SteamImage(state.account?.avatarUrl, "Avatar", Modifier.size(40.dp), shape = CircleShape)
                        }
                    },
                    modifier = Modifier.padding(bottom = 16.dp),
                )
            }
            state.totals?.takeIf { it.total > 0 }?.let { t -> item(key = "hero") { LibraryHero(t, Modifier.padding(bottom = 16.dp)) } }
            item(key = "sync") { SyncStatus(state.sync, onRetry = viewModel::refresh) }
            item(key = "search") { SearchField(state.query, viewModel::onQueryChange, "Search games", Modifier.padding(bottom = 12.dp)) }
            item(key = "filters") {
                Column(Modifier.padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SegmentedControl(LibraryFilter.entries.map { it.label }, state.filter.ordinal, { viewModel.onFilterChange(LibraryFilter.entries[it]) })
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LibrarySort.entries.forEach { sort -> Chip(sort.label, sort == state.sort, { viewModel.onSortChange(sort) }) }
                    }
                }
            }
            if (state.games.isEmpty() && !syncing) {
                item(key = "empty") {
                    EmptyState(
                        icon = Icons.Rounded.Star,
                        title = if (unfiltered) "No achievements yet" else "No results",
                        message = if (unfiltered) "Games with achievements appear here after a sync." else "Try another search or filter.",
                        action = { if (unfiltered) AppButton("Sync now", viewModel::refresh, icon = Icons.Rounded.Refresh, large = false) },
                    )
                }
            }
            itemsIndexed(state.games, key = { _, g -> g.appId }) { index, game ->
                GroupCell(index, state.games.size, Modifier.animateItem(), dividerStart = 93.dp) {
                    GameRow(game, onClick = { onGameClick(game.appId) })
                }
            }
        }
    }
}

@Composable
private fun LibraryHero(t: LibraryTotals, modifier: Modifier = Modifier) {
    val progress = t.unlocked.toFloat() / t.total
    HeroCard(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Achievements unlocked", style = AppTheme.type.subheadline.copy(fontWeight = FontWeight.Medium), color = Color.White.copy(alpha = 0.7f))
                Text("%,d".format(Locale.getDefault(), t.unlocked), style = AppTheme.type.largeTitle, color = Color.White)
                Text("of %,d".format(Locale.getDefault(), t.total), style = AppTheme.type.subheadline, color = Color.White.copy(alpha = 0.7f))
            }
            ProgressRing(progress, size = 76.dp, stroke = 8.dp, color = HeroGreen, track = Color.White.copy(alpha = 0.15f)) {
                Text("${(progress * 100).roundToInt()}%", style = AppTheme.type.headline, color = Color.White)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            HeroStat(Icons.Rounded.Star, HeroGold, "Perfect", "${t.perfectGames}", Modifier.weight(1f))
            HeroStat(Icons.Rounded.PlayArrow, HeroBlue, "Started", "${t.startedGames}/${t.games}", Modifier.weight(1f))
            HeroStat(
                Icons.Rounded.ThumbUp, HeroGreen, "Average",
                t.averageCompletion?.let { "${it.roundToInt()}%" } ?: "-",
                Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun SyncStatus(sync: SyncState, onRetry: () -> Unit) {
    val c = AppTheme.colors
    when (sync) {
        SyncState.Idle -> Unit
        is SyncState.Running -> Card(Modifier.padding(bottom = 12.dp), padding = 14.dp) {
            Text(
                if (sync.total == 0) "Fetching your library…" else "Syncing achievements · ${sync.done} of ${sync.total}",
                style = AppTheme.type.subheadline,
                color = c.muted,
            )
            ProgressBar(if (sync.total == 0) 0f else sync.done.toFloat() / sync.total, height = 4.dp)
        }
        is SyncState.Failed -> Card(Modifier.padding(bottom = 12.dp), padding = 14.dp) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Rounded.Warning, null, tint = c.warningFill, modifier = Modifier.size(22.dp))
                Text(sync.message, style = AppTheme.type.subheadline, color = c.text, modifier = Modifier.weight(1f))
                AppButton("Retry", onRetry, variant = ButtonVariant.Tinted, large = false)
            }
        }
    }
}

@Composable
private fun GameRow(game: Game, onClick: () -> Unit) {
    val c = AppTheme.colors
    ListRow(
        title = game.name,
        titleMaxLines = 1,
        subtitle = "${game.unlockedAchievements} of ${game.totalAchievements} · ${formatPlaytime(game.playtimeMinutes.toLong())}",
        leading = { SteamImage(game.headerUrl, null, Modifier.size(width = 64.dp, height = 30.dp), shape = RoundedCornerShape(6.dp)) },
        below = { ProgressBar(game.progress, Modifier.padding(top = 6.dp), height = 4.dp) },
        value = "${(game.progress * 100).roundToInt()}%",
        valueColor = if (game.isPerfect) c.success else null,
        onClick = onClick,
    )
}

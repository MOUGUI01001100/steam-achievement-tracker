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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.steamtracker.data.SyncState
import com.steamtracker.data.local.Game
import com.steamtracker.data.local.LibraryTotals
import com.steamtracker.data.local.headerUrl
import com.steamtracker.data.local.isPerfect
import com.steamtracker.data.local.progress
import com.steamtracker.ui.appViewModel
import com.steamtracker.ui.components.EmptyState
import com.steamtracker.ui.components.GlassButton
import com.steamtracker.ui.components.GlassButtonStyle
import com.steamtracker.ui.components.GlassCard
import com.steamtracker.ui.components.GlassChip
import com.steamtracker.ui.components.GlassDefaults
import com.steamtracker.ui.components.GlassProgressBar
import com.steamtracker.ui.components.GlassSegmentedControl
import com.steamtracker.ui.components.GlassTextField
import com.steamtracker.ui.components.LargeTitle
import com.steamtracker.ui.components.LoadingState
import com.steamtracker.ui.components.ProgressRing
import com.steamtracker.ui.components.SteamImage
import com.steamtracker.ui.formatPlaytime
import com.steamtracker.ui.theme.GlassTheme
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    onGameClick: (Int) -> Unit,
    viewModel: LibraryViewModel = appViewModel { LibraryViewModel(it) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val syncing = state.sync is SyncState.Running
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    if (!state.loaded) {
        LoadingState("Loading library…")
        return
    }

    PullToRefreshBox(isRefreshing = syncing, onRefresh = viewModel::refresh, modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(
                start = GlassDefaults.ScreenPadding,
                end = GlassDefaults.ScreenPadding,
                top = top + 12.dp,
                bottom = GlassDefaults.TabBarClearance,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "header") { Header(state) }
            state.totals?.takeIf { it.total > 0 }?.let { totals -> item(key = "summary") { SummaryCard(totals) } }
            item(key = "sync") { SyncBanner(state.sync, onRetry = viewModel::refresh) }
            item(key = "search") {
                GlassTextField(
                    value = state.query,
                    onValueChange = viewModel::onQueryChange,
                    placeholder = "Search games",
                    leadingIcon = Icons.Rounded.Search,
                )
            }
            item(key = "controls") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassSegmentedControl(
                        options = LibraryFilter.entries.map { it.label },
                        selectedIndex = state.filter.ordinal,
                        onSelect = { viewModel.onFilterChange(LibraryFilter.entries[it]) },
                    )
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LibrarySort.entries.forEach { sort ->
                            GlassChip(sort.label, selected = sort == state.sort, onClick = { viewModel.onSortChange(sort) })
                        }
                    }
                }
            }
            if (state.games.isEmpty() && !syncing) {
                item(key = "empty") {
                    EmptyState(
                        icon = Icons.Rounded.Star,
                        title = if (state.query.isBlank() && state.filter == LibraryFilter.All) "No achievements yet" else "No matches",
                        message = if (state.query.isBlank() && state.filter == LibraryFilter.All) {
                            "Games with achievements appear here after a sync."
                        } else "Try another search or filter.",
                        action = {
                            if (state.query.isBlank() && state.filter == LibraryFilter.All) {
                                GlassButton("Sync now", onClick = viewModel::refresh, icon = Icons.Rounded.Refresh)
                            }
                        },
                    )
                }
            }
            items(state.games, key = { it.appId }) { game ->
                GameRow(game, onClick = { onGameClick(game.appId) }, modifier = Modifier.animateItem())
            }
        }
    }
}

@Composable
private fun Header(state: LibraryUiState) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        LargeTitle(
            title = "Library",
            subtitle = state.account?.personaName?.takeIf { it.isNotBlank() },
            modifier = Modifier.weight(1f),
        )
        if (!state.account?.avatarUrl.isNullOrBlank()) {
            SteamImage(state.account?.avatarUrl, "Avatar", Modifier.size(44.dp), shape = CircleShape)
        }
    }
}

@Composable
private fun SummaryCard(totals: LibraryTotals) {
    val c = GlassTheme.colors
    val progress = totals.unlocked.toFloat() / totals.total
    GlassCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            ProgressRing(progress, size = 76.dp, stroke = 8.dp) {
                Text("${(progress * 100).roundToInt()}%", style = GlassTheme.typography.headline, color = c.textPrimary)
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("${totals.unlocked} / ${totals.total}", style = GlassTheme.typography.title2, color = c.textPrimary)
                Text("achievements unlocked", style = GlassTheme.typography.footnote, color = c.textSecondary)
                Text(
                    "${totals.perfectGames} perfect · ${totals.startedGames} started · ${totals.games} games",
                    style = GlassTheme.typography.footnote,
                    color = c.textTertiary,
                )
            }
        }
    }
}

@Composable
private fun SyncBanner(sync: SyncState, onRetry: () -> Unit) {
    val c = GlassTheme.colors
    when (sync) {
        SyncState.Idle -> Unit
        is SyncState.Running -> GlassCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (sync.total == 0) "Fetching your library…" else "Syncing achievements · ${sync.done} of ${sync.total}",
                    style = GlassTheme.typography.footnote,
                    color = c.textSecondary,
                )
                GlassProgressBar(if (sync.total == 0) 0f else sync.done.toFloat() / sync.total, height = 4.dp)
            }
        }
        is SyncState.Failed -> GlassCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Rounded.Warning, null, tint = c.danger, modifier = Modifier.size(20.dp))
                Text(sync.message, style = GlassTheme.typography.footnote, color = c.textPrimary, modifier = Modifier.weight(1f))
                GlassButton("Retry", onClick = onRetry, style = GlassButtonStyle.Secondary)
            }
        }
    }
}

@Composable
fun GameRow(game: Game, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = GlassTheme.colors
    GlassCard(modifier.fillMaxWidth(), shape = GlassDefaults.RowShape, contentPadding = PaddingValues(10.dp), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SteamImage(game.headerUrl, null, Modifier.size(width = 112.dp, height = 52.dp), shape = RoundedCornerShape(14.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(game.name, style = GlassTheme.typography.headline, color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${game.unlockedAchievements} of ${game.totalAchievements} · ${formatPlaytime(game.playtimeMinutes.toLong())}",
                    style = GlassTheme.typography.footnote,
                    color = c.textSecondary,
                    maxLines = 1,
                )
                GlassProgressBar(game.progress)
            }
            Column(horizontalAlignment = Alignment.End) {
                if (game.isPerfect) Icon(Icons.Rounded.Star, "Perfect", tint = c.gold, modifier = Modifier.size(18.dp))
                Text(
                    "${(game.progress * 100).roundToInt()}%",
                    style = GlassTheme.typography.subheadline,
                    color = if (game.isPerfect) c.gold else c.textPrimary,
                    modifier = Modifier.padding(start = 4.dp),
                )
            }
        }
    }
}

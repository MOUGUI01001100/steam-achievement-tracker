package com.steamtracker.ui.screens.stats

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.steamtracker.data.local.AchievementWithGame
import com.steamtracker.ui.appViewModel
import com.steamtracker.ui.components.EmptyState
import com.steamtracker.ui.components.GlassCard
import com.steamtracker.ui.components.GlassDefaults
import com.steamtracker.ui.components.LargeTitle
import com.steamtracker.ui.components.LoadingState
import com.steamtracker.ui.components.RarityBadge
import com.steamtracker.ui.components.SectionHeader
import com.steamtracker.ui.components.StatTile
import com.steamtracker.ui.components.SteamImage
import com.steamtracker.ui.formatPlaytime
import com.steamtracker.ui.formatUnixDate
import com.steamtracker.ui.theme.GlassTheme
import java.util.Locale

@Composable
fun StatsScreen(
    onGameClick: (Int) -> Unit,
    viewModel: StatsViewModel = appViewModel { StatsViewModel(it) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val c = GlassTheme.colors
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    if (!state.loaded) {
        LoadingState("Crunching numbers…")
        return
    }
    val t = state.totals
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
        item { LargeTitle("Stats", subtitle = "Your achievement hunting at a glance") }
        if (t == null || t.total == 0) {
            item { EmptyState(Icons.Rounded.Star, "No stats yet", "Sync your library to see your stats.") }
            return@LazyColumn
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatTile("${t.unlocked}", "of ${t.total} unlocked", Modifier.weight(1f), Icons.Rounded.CheckCircle, c.success)
                    StatTile("${t.perfectGames}", "perfect games", Modifier.weight(1f), Icons.Rounded.Star, c.gold)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatTile(
                        t.averageCompletion?.let { String.format(Locale.US, "%.0f%%", it) } ?: "-",
                        "avg. completion",
                        Modifier.weight(1f),
                        Icons.Rounded.ThumbUp,
                    )
                    StatTile("${t.startedGames}", "of ${t.games} started", Modifier.weight(1f), Icons.Rounded.Favorite, c.accentSecondary)
                }
                StatTile(formatPlaytime(t.playtimeMinutes), "total playtime", Modifier.fillMaxWidth(), Icons.Rounded.PlayArrow)
            }
        }
        if (state.rarest.isNotEmpty()) {
            item { SectionHeader("Rarest unlocks") }
            items(state.rarest, key = { "r-${it.appId}-${it.apiName}" }) { a ->
                CompactAchievementRow(a, showDate = false, onClick = { onGameClick(a.appId) })
            }
        }
        if (state.recent.isNotEmpty()) {
            item { SectionHeader("Recent unlocks", trailing = { androidx.compose.material3.Icon(Icons.Rounded.DateRange, null, tint = c.textSecondary) }) }
            items(state.recent, key = { "u-${it.appId}-${it.apiName}" }) { a ->
                CompactAchievementRow(a, showDate = true, onClick = { onGameClick(a.appId) })
            }
        }
    }
}

@Composable
private fun CompactAchievementRow(a: AchievementWithGame, showDate: Boolean, onClick: () -> Unit) {
    val c = GlassTheme.colors
    GlassCard(Modifier.fillMaxWidth(), shape = GlassDefaults.RowShape, contentPadding = PaddingValues(10.dp), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SteamImage(a.iconUrl, null, Modifier.size(44.dp), shape = RoundedCornerShape(12.dp))
            Column(Modifier.weight(1f)) {
                Text(a.displayName, style = GlassTheme.typography.headline, color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    if (showDate && a.unlockTime > 0) "${a.gameName} · ${formatUnixDate(a.unlockTime)}" else a.gameName,
                    style = GlassTheme.typography.footnote,
                    color = c.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            RarityBadge(a.globalPercent)
        }
    }
}

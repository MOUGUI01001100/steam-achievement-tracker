package com.steamtracker.ui.screens.game

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.steamtracker.data.local.Achievement
import com.steamtracker.data.local.Game
import com.steamtracker.data.local.headerUrl
import com.steamtracker.data.local.isPerfect
import com.steamtracker.data.local.progress
import com.steamtracker.ui.appViewModel
import com.steamtracker.ui.components.EmptyState
import com.steamtracker.ui.components.GlassCard
import com.steamtracker.ui.components.GlassChip
import com.steamtracker.ui.components.GlassDefaults
import com.steamtracker.ui.components.GlassIconButton
import com.steamtracker.ui.components.GlassSegmentedControl
import com.steamtracker.ui.components.LoadingState
import com.steamtracker.ui.components.ProgressRing
import com.steamtracker.ui.components.RarityBadge
import com.steamtracker.ui.components.SteamImage
import com.steamtracker.ui.formatPlaytime
import com.steamtracker.ui.formatUnixDate
import com.steamtracker.ui.theme.GlassTheme
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GameDetailScreen(
    appId: Int,
    onBack: () -> Unit,
    viewModel: GameDetailViewModel = appViewModel(key = "game-$appId") { GameDetailViewModel(appId, it) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val c = GlassTheme.colors
    val game = state.game

    Box(Modifier.fillMaxSize()) {
        if (game == null) {
            LoadingState("Loading…")
        } else {
            PullToRefreshBox(isRefreshing = state.refreshing, onRefresh = viewModel::refresh, modifier = Modifier.fillMaxSize()) {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize().navigationBarsPadding(),
                ) {
                    item(key = "hero") { Hero(game) }
                    item(key = "summary") { Summary(game, Modifier.padding(horizontal = GlassDefaults.ScreenPadding)) }
                    item(key = "controls") {
                        Column(
                            Modifier.padding(horizontal = GlassDefaults.ScreenPadding),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            GlassSegmentedControl(
                                options = AchievementFilter.entries.map { it.label },
                                selectedIndex = state.filter.ordinal,
                                onSelect = { viewModel.onFilterChange(AchievementFilter.entries[it]) },
                            )
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                AchievementSort.entries.forEach { sort ->
                                    GlassChip(sort.label, selected = sort == state.sort, onClick = { viewModel.onSortChange(sort) })
                                }
                            }
                            if (state.error != null) {
                                Text(state.error!!, style = GlassTheme.typography.footnote, color = c.danger)
                            }
                        }
                    }
                    if (state.achievements.isEmpty() && !state.refreshing) {
                        item(key = "empty") {
                            EmptyState(Icons.Rounded.Star, "Nothing here", "No achievements match this filter.")
                        }
                    }
                    items(state.achievements, key = { "a-${it.apiName}" }) { a ->
                        AchievementRow(
                            achievement = a,
                            revealed = a.apiName in state.revealed,
                            onToggleReveal = { viewModel.toggleReveal(a.apiName) },
                            modifier = Modifier.padding(horizontal = GlassDefaults.ScreenPadding).animateItem(),
                        )
                    }
                }
            }
        }
        GlassIconButton(
            icon = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = "Back",
            onClick = onBack,
            modifier = Modifier.statusBarsPadding().padding(start = 16.dp, top = 8.dp),
        )
    }
}

@Composable
private fun Hero(game: Game) {
    val c = GlassTheme.colors
    Box(Modifier.fillMaxWidth().aspectRatio(460f / 215f)) {
        SteamImage(game.headerUrl, game.name, Modifier.fillMaxSize(), shape = RoundedCornerShape(0.dp))
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent, c.backgroundTop))),
        )
        Text(
            game.name,
            style = GlassTheme.typography.title1,
            color = c.textPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.BottomStart).padding(horizontal = GlassDefaults.ScreenPadding),
        )
    }
}

@Composable
private fun Summary(game: Game, modifier: Modifier = Modifier) {
    val c = GlassTheme.colors
    GlassCard(modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            ProgressRing(game.progress, size = 84.dp, stroke = 9.dp) {
                if (game.isPerfect) Icon(Icons.Rounded.Star, "Perfect", tint = c.gold, modifier = Modifier.size(32.dp))
                else Text("${(game.progress * 100).roundToInt()}%", style = GlassTheme.typography.headline, color = c.textPrimary)
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    if (game.totalAchievements < 0) "Loading achievements…" else "${game.unlockedAchievements} of ${game.totalAchievements} unlocked",
                    style = GlassTheme.typography.headline,
                    color = c.textPrimary,
                )
                Text(formatPlaytime(game.playtimeMinutes.toLong()) + " played", style = GlassTheme.typography.footnote, color = c.textSecondary)
                if (game.lastPlayed > 0) {
                    Text("Last played ${formatUnixDate(game.lastPlayed)}", style = GlassTheme.typography.footnote, color = c.textTertiary)
                }
            }
        }
    }
}

@Composable
fun AchievementRow(
    achievement: Achievement,
    revealed: Boolean,
    onToggleReveal: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = GlassTheme.colors
    val a = achievement
    val secret = a.hidden && !a.achieved && !revealed
    val canReveal = a.hidden && !a.achieved && a.description.isNotBlank()
    GlassCard(
        modifier.fillMaxWidth(),
        shape = GlassDefaults.RowShape,
        contentPadding = PaddingValues(12.dp),
        onClick = if (canReveal) onToggleReveal else null,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SteamImage(
                url = if (a.achieved) a.iconUrl else a.iconGrayUrl.ifBlank { a.iconUrl },
                contentDescription = null,
                modifier = Modifier.size(52.dp),
                shape = RoundedCornerShape(14.dp),
                grayscale = !a.achieved,
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    if (secret) "Hidden achievement" else a.displayName,
                    style = GlassTheme.typography.headline,
                    color = if (a.achieved) c.textPrimary else c.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val description = when {
                    secret && canReveal -> "Tap to reveal"
                    secret -> "Details are hidden until unlocked"
                    else -> a.description
                }
                if (description.isNotBlank()) {
                    Text(description, style = GlassTheme.typography.footnote, color = c.textSecondary, maxLines = 3, overflow = TextOverflow.Ellipsis)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RarityBadge(a.globalPercent)
                    if (a.achieved) {
                        Icon(Icons.Rounded.CheckCircle, null, tint = c.success, modifier = Modifier.size(14.dp))
                        if (a.unlockTime > 0) {
                            Text(formatUnixDate(a.unlockTime), style = GlassTheme.typography.caption, color = c.textTertiary)
                        }
                    } else {
                        Icon(Icons.Rounded.Lock, null, tint = c.textTertiary, modifier = Modifier.size(14.dp))
                        Text("Locked", style = GlassTheme.typography.caption, color = c.textTertiary)
                    }
                }
            }
        }
    }
}

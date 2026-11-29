package com.steamtracker.ui.screens.game

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.steamtracker.ui.components.AlertAction
import com.steamtracker.ui.components.IOSAlert
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.steamtracker.data.local.Achievement
import com.steamtracker.data.local.Game
import com.steamtracker.data.local.headerUrl
import com.steamtracker.data.local.isPerfect
import com.steamtracker.data.local.progress
import com.steamtracker.ui.appViewModel
import com.steamtracker.ui.components.Chip
import com.steamtracker.ui.components.EmptyState
import com.steamtracker.ui.components.GlassIconButton
import com.steamtracker.ui.components.FloatingButtons
import com.steamtracker.ui.components.ReportTopBlur
import androidx.compose.foundation.lazy.rememberLazyListState
import com.steamtracker.ui.components.GroupCell
import com.steamtracker.ui.components.HeroCard
import com.steamtracker.ui.components.ListRow
import com.steamtracker.ui.components.LoadingState
import com.steamtracker.ui.components.ProgressRing
import com.steamtracker.ui.components.RarityPill
import com.steamtracker.ui.components.SegmentedControl
import com.steamtracker.ui.components.SteamImage
import com.steamtracker.ui.components.Ui
import com.steamtracker.ui.formatPlaytime
import com.steamtracker.ui.formatUnixDate
import com.steamtracker.ui.screens.library.HeroGold
import com.steamtracker.ui.screens.library.HeroGreen
import com.steamtracker.ui.theme.AppTheme
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GameDetailScreen(
    appId: Int,
    onBack: () -> Unit,
    viewModel: GameDetailViewModel = appViewModel(key = "game-$appId") { GameDetailViewModel(appId, it.repository) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val c = AppTheme.colors
    val game = state.game
    val pad = Modifier.padding(horizontal = Ui.ScreenPadding)
    val list = rememberLazyListState()
    // Top blur once the art scrolls under the status bar (the back button floats above it).
    ReportTopBlur(list)

    Box(Modifier.fillMaxSize()) {
        if (game == null) {
            LoadingState("Loading…")
        } else {
            PullToRefreshBox(isRefreshing = state.refreshing, onRefresh = viewModel::refresh, modifier = Modifier.fillMaxSize()) {
                LazyColumn(
                    state = list,
                    contentPadding = PaddingValues(bottom = 32.dp),
                    modifier = Modifier.fillMaxSize().navigationBarsPadding(),
                ) {
                    item(key = "hero") { Banner(game) }
                    item(key = "summary") { Summary(game, pad.padding(top = 4.dp, bottom = 16.dp)) }
                    item(key = "controls") {
                        Column(pad.padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            SegmentedControl(AchievementFilter.entries.map { it.label }, state.filter.ordinal, { viewModel.onFilterChange(AchievementFilter.entries[it]) })
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                AchievementSort.entries.forEach { sort -> Chip(sort.label, sort == state.sort, { viewModel.onSortChange(sort) }) }
                            }
                            state.error?.let { Text(it, style = AppTheme.type.subheadline, color = c.danger) }
                        }
                    }
                    if (state.achievements.isEmpty() && !state.refreshing) {
                        item(key = "empty") { EmptyState(Icons.Rounded.Star, "Nothing here", "No achievements match this filter.") }
                    }
                    itemsIndexed(state.achievements, key = { _, a -> "a-${a.apiName}" }) { index, a ->
                        GroupCell(index, state.achievements.size, pad.animateItem(), dividerStart = 73.dp) {
                            AchievementRow(a, revealed = a.apiName in state.revealed, onToggleReveal = { viewModel.toggleReveal(a.apiName) })
                        }
                    }
                }
            }
        }
    }
    // Floating liquid glass back button (iOS 26); shared games can be removed from the list.
    var confirmRemove by remember { mutableStateOf(false) }
    val removeButton: (@Composable RowScope.() -> Unit)? =
        if (game?.shared == true) { { GlassIconButton(Icons.Rounded.Delete, "Remove from list", { confirmRemove = true }) } } else null
    FloatingButtons(left = { GlassIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onBack) }, right = removeButton)
    if (confirmRemove && game != null) {
        IOSAlert(
            title = "Remove ${game.name}?",
            message = "This family game and its saved achievements leave your list. You can add it again any time.",
            actions = listOf(
                AlertAction("Cancel", onClick = { confirmRemove = false }),
                AlertAction("Remove", destructive = true, onClick = { confirmRemove = false; viewModel.remove(onBack) }),
            ),
            onDismiss = { confirmRemove = false },
        )
    }
}

@Composable
private fun Banner(game: Game) {
    val c = AppTheme.colors
    Column {
        Box(Modifier.fillMaxWidth().aspectRatio(460f / 215f)) {
            SteamImage(game.headerUrl, game.name, Modifier.fillMaxSize(), shape = RoundedCornerShape(0.dp))
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.55f to Color.Transparent, 1f to c.bg)))
        }
        Text(
            game.name,
            style = AppTheme.type.title1,
            color = c.text,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = Ui.ScreenPadding + 4.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun Summary(game: Game, modifier: Modifier = Modifier) {
    HeroCard(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            ProgressRing(game.progress, size = 84.dp, stroke = 9.dp, color = if (game.isPerfect) HeroGold else HeroGreen, track = Color.White.copy(alpha = 0.15f)) {
                if (game.isPerfect) Icon(Icons.Rounded.Star, "Perfect", tint = HeroGold, modifier = Modifier.size(32.dp))
                else Text("${(game.progress * 100).roundToInt()}%", style = AppTheme.type.headline, color = Color.White)
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    if (game.totalAchievements < 0) "Loading…" else "${game.unlockedAchievements} of ${game.totalAchievements}",
                    style = AppTheme.type.title2,
                    color = Color.White,
                )
                Text("achievements unlocked", style = AppTheme.type.subheadline, color = Color.White.copy(alpha = 0.7f))
                Text(
                    buildString {
                        if (game.shared) append("Family library")
                        if (game.playtimeMinutes > 0) {
                            if (isNotEmpty()) append(" · ")
                            append(formatPlaytime(game.playtimeMinutes.toLong()))
                        }
                        if (game.lastPlayed > 0) {
                            if (isNotEmpty()) append(" · ")
                            append("last played ").append(formatUnixDate(game.lastPlayed))
                        }
                    },
                    style = AppTheme.type.footnote,
                    color = Color.White.copy(alpha = 0.6f),
                )
            }
        }
    }
}

@Composable
private fun AchievementRow(achievement: Achievement, revealed: Boolean, onToggleReveal: () -> Unit) {
    val c = AppTheme.colors
    val a = achievement
    val secret = a.hidden && !a.achieved && !revealed
    val canReveal = a.hidden && !a.achieved && a.description.isNotBlank()
    ListRow(
        title = if (secret) "Hidden achievement" else a.displayName,
        subtitle = when {
            secret && canReveal -> "Tap to reveal"
            secret -> "Details are hidden until unlocked"
            else -> a.description
        },
        leading = {
            SteamImage(
                if (a.achieved) a.iconUrl else a.iconGrayUrl.ifBlank { a.iconUrl },
                null,
                Modifier.size(44.dp),
                shape = RoundedCornerShape(10.dp),
                grayscale = !a.achieved,
            )
        },
        below = {
            Row(Modifier.padding(top = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RarityPill(a.globalPercent)
                if (a.achieved) {
                    Icon(Icons.Rounded.CheckCircle, null, tint = c.successFill, modifier = Modifier.size(15.dp))
                    if (a.unlockTime > 0) Text(formatUnixDate(a.unlockTime), style = AppTheme.type.footnote, color = c.muted)
                } else {
                    Icon(Icons.Rounded.Lock, null, tint = c.faint, modifier = Modifier.size(15.dp))
                    Text("Locked", style = AppTheme.type.footnote.copy(fontWeight = FontWeight.Medium), color = c.muted)
                }
            }
        },
        onClick = if (canReveal) onToggleReveal else null,
        chevron = false,
    )
}

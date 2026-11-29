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
import androidx.compose.ui.draw.clip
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
import com.steamtracker.ui.components.ListRow
import com.steamtracker.ui.components.LoadingState
import com.steamtracker.ui.components.RarityPill
import com.steamtracker.ui.components.SegmentedControl
import com.steamtracker.ui.components.SteamImage
import com.steamtracker.ui.components.Ui
import com.steamtracker.ui.formatPlaytime
import com.steamtracker.ui.formatUnixDate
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
                    item(key = "summary") { Summary(game, state.bannerIcons, state.rareCount, pad.padding(top = 4.dp, bottom = 16.dp)) }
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
                        GroupCell(index, state.achievements.size, pad.animateItem(), dividerStart = 81.dp) {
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
private fun Summary(game: Game, icons: List<String>, rare: Int, modifier: Modifier = Modifier) {
    val c = AppTheme.colors
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (game.totalAchievements < 0) {
            Text("Loading achievements…", style = AppTheme.type.subheadline, color = c.muted)
        } else {
            // Steam app style: "40/51 achievements unlocked (78%)", animated stars at 100%.
            AchievementBanner(game, icons, rare)
        }
        val info = buildString {
            if (game.shared) append("Family library")
            if (game.playtimeMinutes > 0) {
                if (isNotEmpty()) append(" · ")
                append(formatPlaytime(game.playtimeMinutes.toLong()))
            }
            if (game.lastPlayed > 0) {
                if (isNotEmpty()) append(" · ")
                append("last played ").append(formatUnixDate(game.lastPlayed))
            }
        }
        if (info.isNotEmpty()) Text(info, style = AppTheme.type.footnote, color = c.muted, modifier = Modifier.padding(horizontal = 4.dp))
    }
}

@Composable
private fun AchievementRow(achievement: Achievement, revealed: Boolean, onToggleReveal: () -> Unit) {
    val c = AppTheme.colors
    val a = achievement
    // Steam: a locked hidden achievement is a "Hidden achievement" row; tapping it shows the details.
    val hiddenLocked = a.hidden && !a.achieved
    val secret = hiddenLocked && !revealed
    ListRow(
        title = if (secret) "Hidden achievement" else a.displayName,
        subtitle = when {
            secret -> "Tap to reveal"
            a.description.isNotBlank() -> a.description
            hiddenLocked -> "Steam gives no description for this one."
            else -> null
        },
        leading = {
            when {
                secret -> Box(
                    Modifier.size(52.dp).clip(RoundedCornerShape(10.dp)).background(c.surfaceAlt),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.Lock, null, tint = c.muted, modifier = Modifier.size(20.dp)) }
                a.achieved && isRare(a.globalPercent) -> RareGlowIcon(a.iconUrl, 52.dp, cornerRadius = 10.dp)
                a.achieved -> SteamImage(a.iconUrl, null, Modifier.size(52.dp), shape = RoundedCornerShape(10.dp))
                // Locked: Steam's own grey icon at full strength, like the Steam app.
                a.iconGrayUrl.isNotBlank() -> SteamImage(a.iconGrayUrl, null, Modifier.size(52.dp), shape = RoundedCornerShape(10.dp))
                else -> SteamImage(a.iconUrl, null, Modifier.size(52.dp), shape = RoundedCornerShape(10.dp), grayscale = true)
            }
        },
        below = {
            Row(Modifier.padding(top = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RarityPill(a.globalPercent)
                if (a.achieved) {
                    Icon(Icons.Rounded.CheckCircle, null, tint = c.successFill, modifier = Modifier.size(15.dp))
                    if (a.unlockTime > 0) Text(formatUnixDate(a.unlockTime), style = AppTheme.type.footnote, color = c.muted)
                } else {
                    Icon(Icons.Rounded.Lock, null, tint = c.faint, modifier = Modifier.size(15.dp))
                    Text(if (secret) "Hidden" else "Locked", style = AppTheme.type.footnote.copy(fontWeight = FontWeight.Medium), color = c.muted)
                }
            }
        },
        onClick = if (hiddenLocked) onToggleReveal else null,
        chevron = false,
    )
}

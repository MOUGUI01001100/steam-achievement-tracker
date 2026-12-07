@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.steamtracker.ui.screens.game

import com.steamtracker.ui.feel.cascade
import com.steamtracker.ui.feel.pullDownToClose
import androidx.compose.ui.unit.sp
import com.steamtracker.data.settings.AchievementTag
import com.steamtracker.ui.components.SearchField
import kotlinx.coroutines.launch
import com.steamtracker.ui.share.ShareCard
import androidx.compose.material.icons.rounded.Share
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
import com.steamtracker.ui.feel.sharedArt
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
    /** Shown beside the list on a tablet: no floating back/share buttons. */
    embedded: Boolean = false,
    /** Opened for one achievement (from a notification or search): show and open just that one. */
    focus: String? = null,
    viewModel: GameDetailViewModel = appViewModel(key = "game-$appId") { GameDetailViewModel(appId, it.repository, it.pins, it.tags) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    androidx.compose.runtime.LaunchedEffect(focus) { if (focus != null) viewModel.focus(focus) }
    val c = AppTheme.colors
    val game = state.game
    val pad = Modifier.padding(horizontal = Ui.ScreenPadding)
    val list = rememberLazyListState()
    // Top blur once the art scrolls under the status bar (the back button floats above it).
    ReportTopBlur(list)

    var viewer by remember { mutableStateOf<com.steamtracker.data.local.Achievement?>(null) }
    val undoState = com.steamtracker.ui.appContainer().undo
    viewer?.let { a -> AchievementViewer(a, revealed = a.apiName in state.revealed, onClose = { viewer = null }) }
    Box(Modifier.fillMaxSize()) {
        if (game == null && !state.loaded) {
            LoadingState("Loading…")
        } else if (game == null) {
            // Opened from an old notification or widget, or the game left the list: say so instead of spinning.
            Box(Modifier.fillMaxSize().padding(horizontal = Ui.ScreenPadding), contentAlignment = Alignment.Center) {
                EmptyState(
                    Icons.Rounded.Star, "Game not in your list",
                    "It may belong to another profile, or it was removed. Sync to bring owned games back.",
                    action = { com.steamtracker.ui.components.AppButton("Back", onBack, large = false) },
                )
            }
        } else {
            com.steamtracker.ui.components.AppleRefreshBox(refreshing = state.refreshing, onRefresh = viewModel::refresh, modifier = Modifier.fillMaxSize()) {
                val cascadeSince = remember(state.sections.isEmpty()) { System.currentTimeMillis() }
                LazyColumn(
                    state = list,
                    contentPadding = PaddingValues(bottom = 32.dp),
                    // Drag down from the top to close the page (the art flies back into the list).
                    modifier = Modifier.fillMaxSize().pullDownToClose(!embedded, onBack).navigationBarsPadding(),
                ) {
                    item(key = "hero") { Banner(game) }
                    item(key = "summary") { Summary(game, state.bannerIcons, state.rareCount, pad.padding(top = 4.dp, bottom = 16.dp), state.estimateMinutes) }
                    item(key = "controls") {
                        Column(pad.padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            SearchField(state.query, viewModel::onQueryChange, "Search achievements")
                            SegmentedControl(AchievementFilter.entries.map { it.label }, state.filter.ordinal, { viewModel.onFilterChange(AchievementFilter.entries[it]) })
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                AchievementSort.entries.forEach { sort -> Chip(sort.label, sort == state.sort, { viewModel.onSortChange(sort) }) }
                                if (state.tags.values.any { it == AchievementTag.Skip } || state.hideSkipped) {
                                    Chip("Hide skipped", state.hideSkipped, viewModel::toggleHideSkipped)
                                }
                            }
                            state.error?.let { Text(it, style = AppTheme.type.subheadline, color = c.danger) }
                        }
                    }
                    if (state.achievements.isEmpty() && !state.refreshing) {
                        item(key = "empty") { EmptyState(Icons.Rounded.Star, "Nothing here", "No achievements match this filter.") }
                    }
                    // Pinned, Unlocked, Locked, Hidden: each with a header that sticks while you scroll it.
                    state.sections.forEach { section ->
                        stickyHeader(key = "h-${section.title}", contentType = "header") {
                            SectionBar(section.title, section.items.size)
                        }
                        itemsIndexed(section.items, key = { _, a -> "a-${a.apiName}" }, contentType = { _, _ -> "achievement" }) { index, a ->
                            GroupCell(index, section.items.size, pad.cascade(index, cascadeSince).animateItem().then(if (index == section.items.size - 1) Modifier.padding(bottom = 14.dp) else Modifier), dividerStart = 81.dp) {
                                AchievementCell(
                                    a = a,
                                    gameName = game.name,
                                    revealed = a.apiName in state.revealed,
                                    expanded = state.expanded == a.apiName,
                                    pinned = a.apiName in state.pinned,
                                    friends = state.friends,
                                    onToggle = { viewModel.toggleExpand(a.apiName) },
                                    onPin = {
                                        val was = a.apiName in state.pinned
                                        viewModel.togglePin(a.apiName)
                                        if (was) undoState.show("Unpinned ${a.displayName}") { viewModel.togglePin(a.apiName) }
                                    },
                                    tag = state.tags[a.apiName],
                                    onTag = { t ->
                                        val before = state.tags[a.apiName]
                                        viewModel.toggleTag(a.apiName, t)
                                        if (before == t) undoState.show("Mark removed") { viewModel.toggleTag(a.apiName, t) }
                                    },
                                    onIcon = { viewer = a },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    // Floating liquid glass back button (iOS 26); shared games can be removed from the list.
    var confirmRemove by remember { mutableStateOf(false) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val shareScope = androidx.compose.runtime.rememberCoroutineScope()
    val rightButtons: @Composable RowScope.() -> Unit = {
        // Share card: the game's art with your progress (or "Perfect game").
        if (game != null && game.totalAchievements > 0) {
            GlassIconButton(Icons.Rounded.Share, "Share", { shareScope.launch { runCatching { ShareCard.shareGame(context, game, state.rareCount) } } })
        }
        if (game?.shared == true) GlassIconButton(Icons.Rounded.Delete, "Remove from list", { confirmRemove = true })
    }
    if (!embedded) FloatingButtons(left = { GlassIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onBack) }, right = rightButtons, title = game?.name)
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
            // The same art as the list row, so it flies from the list into this page.
            SteamImage(game.headerUrl, game.name, Modifier.fillMaxSize().sharedArt(game.appId), shape = RoundedCornerShape(0.dp))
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
private fun Summary(game: Game, icons: List<String>, rare: Int, modifier: Modifier = Modifier, estimate: Int? = null) {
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
        estimate?.let { m ->
            val h = (m + 30) / 60
            Text(
                when {
                    h < 1 -> "Under an hour to 100% at your pace"
                    h > 300 -> "300+ hours to 100% at your pace"
                    else -> "About $h h to 100% at your pace"
                },
                style = AppTheme.type.footnote.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold),
                color = c.primary,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }
}

/** "Unlocked · 41": the header of a part of the list; stays at the top while that part scrolls. */
@Composable
private fun SectionBar(title: String, count: Int) {
    val c = AppTheme.colors
    Row(
        Modifier.fillMaxWidth().background(c.bg.copy(alpha = 0.94f)).padding(horizontal = Ui.ScreenPadding + 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(com.steamtracker.ui.i18n.tr(title).uppercase(), style = AppTheme.type.footnote.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.6.sp), color = c.muted, modifier = Modifier.weight(1f))
        Text("$count", style = AppTheme.type.footnote.copy(fontWeight = FontWeight.SemiBold), color = c.faint)
    }
}

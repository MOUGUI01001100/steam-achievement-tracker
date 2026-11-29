package com.steamtracker.ui.screens.library

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import com.steamtracker.ui.components.ReportTopBlur
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.steamtracker.ui.formatUnixDate
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.steamtracker.data.SyncState
import com.steamtracker.data.local.Game
import com.steamtracker.data.local.LibraryTotals
import com.steamtracker.data.local.headerUrl
import com.steamtracker.data.local.heroUrl
import com.steamtracker.data.local.isPerfect
import com.steamtracker.data.local.progress
import com.steamtracker.ui.appViewModel
import com.steamtracker.ui.components.AppButton
import com.steamtracker.ui.components.AppDropdownMenu
import com.steamtracker.ui.components.ButtonVariant
import com.steamtracker.ui.components.Card
import com.steamtracker.ui.components.EmptyState
import com.steamtracker.ui.components.FloatingButtons
import com.steamtracker.ui.components.GlassIconButton
import com.steamtracker.ui.components.GroupCell
import com.steamtracker.ui.components.ListRow
import com.steamtracker.ui.components.LoadingState
import com.steamtracker.ui.components.ProgressBar
import com.steamtracker.ui.components.ProgressRing
import com.steamtracker.ui.components.SearchField
import com.steamtracker.ui.components.SteamImage
import com.steamtracker.ui.components.Ui
import com.steamtracker.ui.components.squishy
import com.steamtracker.ui.formatPlaytime
import com.steamtracker.ui.theme.AppTheme
import com.steamtracker.ui.theme.Radius
import java.util.Locale
import kotlin.math.roundToInt

/** Colors used on the deep blue hero card (as in Agricompte). */
internal val HeroGreen = Color(0xFF7EE2A8)
internal val HeroBlue = Color(0xFF64D2FF)
internal val HeroGold = Color(0xFFFFD60A)

/**
 * Library home ("M1" design): large title with a one-line summary, a "Next up" banner with the
 * game's key art for the started game closest to 100%, then the full game list with filter and
 * sort menus. Search opens from the magnifier next to the avatar.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    onGameClick: (Int) -> Unit,
    onAddGame: () -> Unit,
    viewModel: LibraryViewModel = appViewModel { LibraryViewModel(it.repository) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val syncing = state.sync is SyncState.Running
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    val list = rememberLazyListState()
    if (!state.loaded) {
        LoadingState("Loading library…")
        return
    }
    val unfiltered = state.query.isBlank() && state.filter == LibraryFilter.All
    val showSearch = searchOpen || state.query.isNotBlank()
    // Concept B1: every game stays in the list (perfect ones with the badge); the perfect row above is a shortcut.
    val rows = state.games

    ReportTopBlur(list)
    // iOS 26: search and the avatar float at the top (liquid glass over the page), the large title scrolls.
    val totals = state.totals
    val progress = totals?.takeIf { it.total > 0 }?.let { it.unlocked.toFloat() / it.total } ?: 0f
    val avatarUrl = state.account?.avatarUrl
    FloatingButtons(right = {
        GlassIconButton(Icons.Rounded.Add, "Add a shared game", onAddGame)
        GlassIconButton(
            if (showSearch) Icons.Rounded.Close else Icons.Rounded.Search,
            if (showSearch) "Close search" else "Search games",
            { if (showSearch) { viewModel.onQueryChange(""); searchOpen = false } else searchOpen = true },
        )
        ProgressRing(progress, size = 48.dp, stroke = 3.dp, color = AppTheme.colors.success, track = AppTheme.colors.surfaceAlt) {
            if (!avatarUrl.isNullOrBlank()) SteamImage(avatarUrl, "Avatar, ${(progress * 100).roundToInt()}% complete", Modifier.size(38.dp), shape = CircleShape)
            else Text("${(progress * 100).roundToInt()}%", style = AppTheme.type.caption, color = AppTheme.colors.text)
        }
    })
    PullToRefreshBox(isRefreshing = syncing, onRefresh = viewModel::refresh, modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = list,
            // Room for the floating buttons above the large title.
            contentPadding = PaddingValues(start = Ui.ScreenPadding, end = Ui.ScreenPadding, top = top + 62.dp, bottom = Ui.TabBarSpace),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "header") {
                Header(totals = state.totals, modifier = Modifier.padding(bottom = 14.dp))
            }
            if (showSearch) {
                item(key = "search") { SearchField(state.query, viewModel::onQueryChange, "Search games", Modifier.padding(bottom = 14.dp)) }
            }
            item(key = "sync") { SyncStatus(state.sync, onRetry = viewModel::refresh) }
            state.nextUp?.takeIf { !showSearch }?.let { game ->
                item(key = "nextUp") { NextUpCard(game, onClick = { onGameClick(game.appId) }, Modifier.padding(bottom = 14.dp)) }
            }
            // Before the first 100% game only: a hint pointing at the first badge.
            if (unfiltered && !showSearch && state.perfect.isEmpty()) {
                state.nextUp?.let { game ->
                    item(key = "firstBadge") { FirstBadgeCard(game, onClick = { onGameClick(game.appId) }, Modifier.padding(bottom = 16.dp)) }
                }
            }
            item(key = "section") {
                SectionHeader(
                    filter = state.filter,
                    title = null,
                    count = if (unfiltered) state.libraryCount else state.games.size,
                    onFilter = viewModel::onFilterChange,
                    sort = state.sort,
                    onSort = viewModel::onSortChange,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }
            if (rows.isEmpty() && !syncing) {
                item(key = "empty") {
                    EmptyState(
                        icon = Icons.Rounded.Star,
                        title = if (unfiltered) "No achievements yet" else "No results",
                        message = if (unfiltered) "Games with achievements appear here after a sync." else "Try another search or filter.",
                        action = { if (unfiltered) AppButton("Sync now", viewModel::refresh, icon = Icons.Rounded.Refresh, large = false) },
                    )
                }
            }
            itemsIndexed(rows, key = { _, g -> g.appId }) { index, game ->
                GroupCell(index, rows.size, Modifier.animateItem(), dividerStart = 105.dp) {
                    GameRow(game, state.rareByApp[game.appId] ?: 0, onClick = { onGameClick(game.appId) })
                }
            }
        }
    }
}

@Composable
private fun Header(totals: LibraryTotals?, modifier: Modifier = Modifier) {
    val c = AppTheme.colors
    Row(modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Library", style = AppTheme.type.largeTitle, color = c.text)
            if (totals != null && totals.total > 0) {
                Text(
                    "%,d of %,d achievements · %d perfect".format(Locale.getDefault(), totals.unlocked, totals.total, totals.perfectGames),
                    style = AppTheme.type.subheadline,
                    color = c.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** "All games 51" (taps open the filter menu) and the sort menu on the right. */
@Composable
private fun SectionHeader(
    filter: LibraryFilter,
    title: String?,
    count: Int,
    onFilter: (LibraryFilter) -> Unit,
    sort: LibrarySort,
    onSort: (LibrarySort) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = AppTheme.colors
    var filterMenu by remember { mutableStateOf(false) }
    var sortMenu by remember { mutableStateOf(false) }
    Row(modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) {
            Row(
                Modifier.heightIn(min = 44.dp).clickable { filterMenu = true },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(title ?: if (filter == LibraryFilter.All) "All games" else filter.label, style = AppTheme.type.title3, color = c.text)
                Text("$count", style = AppTheme.type.title3, color = c.muted)
                Icon(Icons.Rounded.KeyboardArrowDown, "Filter games", tint = c.muted, modifier = Modifier.size(20.dp))
            }
            AppDropdownMenu(expanded = filterMenu, onDismissRequest = { filterMenu = false }) {
                LibraryFilter.entries.forEach { f ->
                    DropdownMenuItem(
                        text = { Text(if (f == LibraryFilter.All) "All games" else f.label, fontWeight = if (f == filter) FontWeight.Bold else null) },
                        onClick = { onFilter(f); filterMenu = false },
                    )
                }
            }
        }
        Box {
            Row(
                Modifier.heightIn(min = 44.dp).clickable { sortMenu = true },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(sort.label, style = AppTheme.type.subheadline.copy(fontWeight = FontWeight.SemiBold), color = c.primary)
                Icon(Icons.Rounded.KeyboardArrowDown, "Sort games", tint = c.primary, modifier = Modifier.size(18.dp))
            }
            AppDropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                LibrarySort.entries.forEach { s ->
                    DropdownMenuItem(
                        text = { Text(s.label, fontWeight = if (s == sort) FontWeight.Bold else null) },
                        onClick = { onSort(s); sortMenu = false },
                    )
                }
            }
        }
    }
}

@Composable
private fun SyncStatus(sync: SyncState, onRetry: () -> Unit) {
    val c = AppTheme.colors
    when (sync) {
        SyncState.Idle -> Unit
        is SyncState.Running -> Card(Modifier.padding(bottom = 14.dp), padding = 14.dp) {
            Text(
                if (sync.total == 0) "Fetching your library…" else "Syncing your library · ${sync.done} of ${sync.total}",
                style = AppTheme.type.subheadline,
                color = c.muted,
            )
            ProgressBar(if (sync.total == 0) 0f else sync.done.toFloat() / sync.total, height = 4.dp)
        }
        is SyncState.Failed -> Card(Modifier.padding(bottom = 14.dp), padding = 14.dp) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Rounded.Warning, null, tint = c.warningFill, modifier = Modifier.size(22.dp))
                Text(sync.message, style = AppTheme.type.subheadline, color = c.text, modifier = Modifier.weight(1f))
                AppButton("Retry", onRetry, variant = ButtonVariant.Tinted, large = false)
            }
        }
    }
}

@Composable
private fun GameRow(game: Game, rare: Int, onClick: () -> Unit) {
    val c = AppTheme.colors
    val pct = (game.progress * 100).roundToInt()
    val family = if (game.shared) " · Family" else ""
    val perfectLine: (@Composable () -> Unit)? = if (game.isPerfect) {
        {
            Text(
                buildAnnotatedString {
                    // Concept P5: "Perfected in 81 h · 8 rare".
                    if (game.playtimeMinutes > 0) append("Perfected in ${formatPlaytime(game.playtimeMinutes.toLong())}")
                    else {
                        append("Perfect")
                        if (game.lastUnlockTime > 0) append(" · ${formatUnixDate(game.lastUnlockTime)}")
                    }
                    if (rare > 0) withStyle(SpanStyle(color = RareYellow, fontWeight = FontWeight.SemiBold)) { append(" · $rare rare") }
                    append(family)
                },
                style = AppTheme.type.footnote.copy(fontSize = 14.sp, lineHeight = 19.sp),
                color = c.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    } else {
        null
    }
    // Concept P5 "Medallion": a perfect game's art gets a breathing blue frame and a passing sheen,
    // and the badge (in place of the percentage) a twinkling sparkle.
    ListRow(
        title = game.name,
        titleMaxLines = 1,
        subtitle = when {
            game.isPerfect -> null
            game.totalAchievements <= 0 -> formatPlaytime(game.playtimeMinutes.toLong())
            game.unlockedAchievements == 0 -> "${game.totalAchievements} achievements · not started"
            else -> "${game.unlockedAchievements} of ${game.totalAchievements}" +
                (if (game.playtimeMinutes > 0) " · ${formatPlaytime(game.playtimeMinutes.toLong())}" else "")
        }?.let { it + family },
        below = perfectLine,
        leading = {
            if (game.isPerfect) PerfectThumb(game.headerUrl, seed = game.appId)
            else SteamImage(game.headerUrl, null, Modifier.size(width = 76.dp, height = 36.dp), shape = RoundedCornerShape(8.dp))
        },
        trailing = {
            if (game.isPerfect) {
                TwinkleBadge(26.dp, seed = game.appId)
            } else {
                Text(
                    "$pct%",
                    style = AppTheme.type.body.copy(fontWeight = FontWeight.SemiBold),
                    color = if (game.unlockedAchievements == 0) c.muted else c.text,
                )
            }
        },
        onClick = onClick,
        chevron = false,
    )
}

private val RareYellow = Color(0xFFE8B04A)

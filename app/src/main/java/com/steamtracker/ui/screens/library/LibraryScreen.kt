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
import com.steamtracker.ui.components.ButtonVariant
import com.steamtracker.ui.components.Card
import com.steamtracker.ui.components.EmptyState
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

    ReportTopBlur(list)
    PullToRefreshBox(isRefreshing = syncing, onRefresh = viewModel::refresh, modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = list,
            contentPadding = PaddingValues(start = Ui.ScreenPadding, end = Ui.ScreenPadding, top = top + 8.dp, bottom = Ui.TabBarSpace),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "header") {
                Header(
                    totals = state.totals,
                    avatarUrl = state.account?.avatarUrl,
                    searchOpen = showSearch,
                    onSearch = {
                        if (showSearch) { viewModel.onQueryChange(""); searchOpen = false } else searchOpen = true
                    },
                    modifier = Modifier.padding(bottom = 14.dp),
                )
            }
            if (showSearch) {
                item(key = "search") { SearchField(state.query, viewModel::onQueryChange, "Search games", Modifier.padding(bottom = 14.dp)) }
            }
            item(key = "sync") { SyncStatus(state.sync, onRetry = viewModel::refresh) }
            state.nextUp?.takeIf { !showSearch }?.let { game ->
                item(key = "nextUp") { NextUpBanner(game, onClick = { onGameClick(game.appId) }, Modifier.padding(bottom = 18.dp)) }
            }
            item(key = "section") {
                SectionHeader(
                    filter = state.filter,
                    count = if (unfiltered) state.libraryCount else state.games.size,
                    onFilter = viewModel::onFilterChange,
                    sort = state.sort,
                    onSort = viewModel::onSortChange,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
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
                GroupCell(index, state.games.size, Modifier.animateItem(), dividerStart = 105.dp) {
                    GameRow(game, onClick = { onGameClick(game.appId) })
                }
            }
        }
    }
}

@Composable
private fun Header(
    totals: LibraryTotals?,
    avatarUrl: String?,
    searchOpen: Boolean,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = AppTheme.colors
    val progress = totals?.takeIf { it.total > 0 }?.let { it.unlocked.toFloat() / it.total } ?: 0f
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
        GlassIconButton(
            if (searchOpen) Icons.Rounded.Close else Icons.Rounded.Search,
            if (searchOpen) "Close search" else "Search games",
            onSearch,
        )
        Box(Modifier.padding(start = 10.dp)) {
            // Overall completion as a ring around the avatar.
            ProgressRing(progress, size = 48.dp, stroke = 3.dp, color = c.success, track = c.surfaceAlt) {
                if (!avatarUrl.isNullOrBlank()) SteamImage(avatarUrl, "Avatar, ${(progress * 100).roundToInt()}% complete", Modifier.size(38.dp), shape = CircleShape)
                else Text("${(progress * 100).roundToInt()}%", style = AppTheme.type.caption, color = c.text)
            }
        }
    }
}

/** Key art of the game closest to 100%, with a glass panel: name, progress, achievements left and View. */
@Composable
private fun NextUpBanner(game: Game, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val left = game.totalAchievements - game.unlockedAchievements
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier
            .fillMaxWidth()
            .height(212.dp)
            .squishy(interaction, scaleTo = 0.98f)
            .clip(RoundedCornerShape(Radius.lg))
            .background(Color(0xFF1C1C1E))
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
    ) {
        // The header image is always available; the wider library hero covers it when the game has one.
        AsyncImage(game.headerUrl, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        AsyncImage(game.heroUrl, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(0.35f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.55f)),
            ),
        )
        Text(
            "NEXT UP",
            color = Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.6.sp,
            modifier = Modifier
                .padding(14.dp)
                .clip(Ui.Pill)
                .background(Color.Black.copy(alpha = 0.45f))
                .padding(horizontal = 10.dp, vertical = 5.dp),
        )
        Row(
            Modifier
                .align(Alignment.BottomCenter)
                .padding(12.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(Radius.md))
                .background(Color(0xFF121216).copy(alpha = 0.72f))
                .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(Radius.md))
                .padding(start = 16.dp, end = 10.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    game.name,
                    color = Color.White,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ProgressBar(
                        game.progress,
                        Modifier.weight(1f),
                        height = 4.dp,
                        color = Color(0xFF30D158),
                        track = Color.White.copy(alpha = 0.18f),
                    )
                    Text(
                        "${game.unlockedAchievements} of ${game.totalAchievements} · $left left",
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 12.sp,
                        maxLines = 1,
                    )
                }
            }
            Box(
                Modifier
                    .heightIn(min = 44.dp)
                    .clip(Ui.Pill)
                    .background(Color.White)
                    .clickable(onClick = onClick)
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text("View", color = Color.Black, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/** "All games 51" (taps open the filter menu) and the sort menu on the right. */
@Composable
private fun SectionHeader(
    filter: LibraryFilter,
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
                Text(if (filter == LibraryFilter.All) "All games" else filter.label, style = AppTheme.type.title3, color = c.text)
                Text("$count", style = AppTheme.type.title3, color = c.muted)
                Icon(Icons.Rounded.KeyboardArrowDown, "Filter games", tint = c.muted, modifier = Modifier.size(20.dp))
            }
            DropdownMenu(expanded = filterMenu, onDismissRequest = { filterMenu = false }) {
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
            DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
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
private fun GameRow(game: Game, onClick: () -> Unit) {
    val c = AppTheme.colors
    val pct = (game.progress * 100).roundToInt()
    ListRow(
        title = game.name,
        titleMaxLines = 1,
        subtitle = when {
            game.totalAchievements <= 0 -> formatPlaytime(game.playtimeMinutes.toLong())
            game.unlockedAchievements == 0 -> "${game.totalAchievements} achievements · not started"
            else -> "${game.unlockedAchievements} of ${game.totalAchievements} · ${formatPlaytime(game.playtimeMinutes.toLong())}"
        },
        leading = { SteamImage(game.headerUrl, null, Modifier.size(width = 76.dp, height = 36.dp), shape = RoundedCornerShape(8.dp)) },
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                if (game.isPerfect) Icon(Icons.Rounded.Star, "Perfect", tint = c.gold, modifier = Modifier.size(14.dp))
                Text(
                    "$pct%",
                    style = AppTheme.type.body.copy(fontWeight = FontWeight.SemiBold),
                    color = when {
                        game.isPerfect -> c.success
                        game.unlockedAchievements == 0 -> c.muted
                        else -> c.text
                    },
                )
            }
        },
        onClick = onClick,
        chevron = false,
    )
}

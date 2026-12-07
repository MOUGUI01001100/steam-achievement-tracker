package com.steamtracker.ui.screens.library

import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material.icons.automirrored.rounded.List
import com.steamtracker.ui.feel.cascade
import com.steamtracker.ui.components.pressable
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.aspectRatio
import com.steamtracker.ui.components.glassLook
import com.steamtracker.ui.components.liquidGlass
import com.steamtracker.ui.components.Chip
import androidx.compose.material.icons.rounded.Check
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import com.steamtracker.ui.feel.LocalScrollTop
import com.steamtracker.ui.feel.LocalTabReselect
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberInfiniteTransition
import com.steamtracker.ui.i18n.tr
import androidx.compose.foundation.lazy.items
import com.steamtracker.ui.feel.shimmer
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay
import androidx.compose.runtime.mutableLongStateOf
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
import com.steamtracker.ui.appContainer
import androidx.compose.runtime.collectAsState
import androidx.compose.animation.core.tween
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
import com.steamtracker.ui.components.rememberGlassBackdrop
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
    /** Opens search across games, achievements and friends. */
    onSearch: () -> Unit = {},
    viewModel: LibraryViewModel = appViewModel { LibraryViewModel(it.repository) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val syncing = state.sync is SyncState.Running
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    val list = rememberLazyListState()
    if (!state.loaded) {
        SkeletonLibrary(top)
        return
    }
    val unfiltered = state.query.isBlank() && state.filter == LibraryFilter.All
    val showSearch = searchOpen || state.query.isNotBlank()
    // Concept B1: every game stays in the list (perfect ones with the badge); the perfect row above is a shortcut.
    val listTune by appContainer().listTune.tune.collectAsState()
    val marks = appContainer().gameMarks
    val pinnedGames by marks.pinned.collectAsState()
    val hiddenGames by marks.hidden.collectAsState()
    // Hidden games leave the list (Settings › Hidden games brings them back); pinned games go first.
    val perfectLast = listTune.on("perfectLast")
    // Remembered: re-sorted only when the games, pins or hidden games change, not on every recomposition.
    val rows = remember(state.games, perfectLast, hiddenGames, pinnedGames) {
        (if (perfectLast) state.games.sortedBy { it.isPerfect } else state.games)
            .filter { it.appId !in hiddenGames }
            .sortedByDescending { it.appId in pinnedGames }
    }
    var menuGame by remember { mutableStateOf<Game?>(null) }
    val undoState = appContainer().undo
    val reselect = LocalTabReselect.current
    LaunchedEffect(reselect) { if (reselect > 0) list.animateScrollToItem(0) }
    // Back-to-top button beside the tab bar once you've scrolled down a bit.
    val scrollTop = LocalScrollTop.current
    val farDown by remember { derivedStateOf { list.firstVisibleItemIndex > 3 } }
    LaunchedEffect(farDown) { scrollTop?.visible = farDown }
    DisposableEffect(Unit) { onDispose { scrollTop?.visible = false } }

    ReportTopBlur(list)
    // Settings › Game list › Home style: what sits behind the page (drawn first, under everything).
    val home = listTune.index("home")
    val tint = if (home == HomeStyle.ART_TINT) rememberArtTint(state.nextUp, listTune["tint"]) else Color.Unspecified
    if (home == HomeStyle.ART_TINT) ArtTintBackground(tint, listTune["tintReach"])
    // Glass hero: the big art is recorded so the card's liquid glass bends it as it glides over.
    val heroArt = rememberGlassBackdrop()
    if (home == HomeStyle.GLASS_HERO && !showSearch) GlassHeroBackdrop(state.nextUp, list, listTune, heroArt)
    // iOS 26: search and the avatar float at the top (liquid glass over the page), the large title scrolls.
    val totals = state.totals
    val progress = totals?.takeIf { it.total > 0 }?.let { it.unlocked.toFloat() / it.total } ?: 0f
    val avatarUrl = state.account?.avatarUrl
    FloatingButtons(title = "Library", right = {
        GlassIconButton(Icons.Rounded.Add, "Add a shared game", onAddGame)
        GlassIconButton(
            if (showSearch) Icons.Rounded.Close else Icons.Rounded.Search,
            if (showSearch) "Close search" else "Search games",
            { if (showSearch) { viewModel.onQueryChange(""); searchOpen = false } else onSearch() },
        )
        ProgressRing(progress, size = 48.dp, stroke = 3.dp, color = AppTheme.colors.success, track = AppTheme.colors.surfaceAlt) {
            if (!avatarUrl.isNullOrBlank()) SteamImage(avatarUrl, "Avatar, ${(progress * 100).roundToInt()}% complete", Modifier.size(38.dp), shape = CircleShape)
            else Text("${(progress * 100).roundToInt()}%", style = AppTheme.type.caption, color = AppTheme.colors.text)
        }
    })
    menuGame?.let { g ->
        GameMenu(
            g, pinned = g.appId in pinnedGames,
            onDismiss = { menuGame = null },
            onPin = {
                val was = g.appId in pinnedGames
                marks.togglePin(g.appId); menuGame = null
                if (was) undoState.show("Unpinned ${g.name}") { marks.togglePin(g.appId) }
            },
            onHide = {
                marks.toggleHidden(g.appId); menuGame = null
                undoState.show("Hidden ${g.name}") { marks.toggleHidden(g.appId) }
            },
        )
    }
    com.steamtracker.ui.components.AppleRefreshBox(refreshing = syncing, onRefresh = viewModel::refresh, modifier = Modifier.fillMaxSize(), color = if (home == HomeStyle.GLASS_HERO) Color.White else AppTheme.colors.muted) {
        // Rows cascade in when the list first fills (after the skeleton), not while scrolling.
        val cascadeSince = remember(rows.isEmpty()) { System.currentTimeMillis() }
        LazyColumn(
            state = list,
            // Room for the floating buttons above the large title.
            contentPadding = PaddingValues(start = Ui.ScreenPadding, end = Ui.ScreenPadding, top = top + 62.dp, bottom = Ui.TabBarSpace),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "header", contentType = "header") {
                when (home) {
                    HomeStyle.ART_TINT -> ArtTintHeader(state.account?.personaName, Modifier.padding(bottom = 16.dp), greet = listTune.on("tintGreet"))
                    HomeStyle.GLASS_HERO -> if (showSearch) Header(totals = state.totals, modifier = Modifier.padding(bottom = 14.dp))
                        else GlassHeroHeader(state.totals, Modifier.padding(bottom = 14.dp))
                    HomeStyle.CARDS -> CardsHeader(onSearch = onSearch, gameCount = state.libraryCount, modifier = Modifier.padding(bottom = 14.dp))
                    else -> Header(totals = state.totals, modifier = Modifier.padding(bottom = 14.dp))
                }
            }
            if (!showSearch) item(key = "status", contentType = "status") {
                FreshnessLine(state.account?.lastSync ?: 0L, state.sync, Modifier.padding(start = 4.dp, bottom = 12.dp), onArt = home == HomeStyle.GLASS_HERO)
            }
            if (showSearch) {
                item(key = "search") { SearchField(state.query, viewModel::onQueryChange, "Search games", Modifier.padding(bottom = 14.dp)) }
            }
            item(key = "sync") { SyncStatus(state.sync, onRetry = viewModel::refresh) }
            state.nextUp?.takeIf { !showSearch }?.let { game ->
                item(key = "nextUp") {
                    val open = { onGameClick(game.appId) }
                    when (home) {
                        HomeStyle.GLASS_HERO -> GlassHeroCard(game, state.nowPlaying, listTune, open, Modifier.padding(bottom = 18.dp), pageArt = heroArt)
                        HomeStyle.ART_TINT -> ArtTintHero(game, state.nowPlaying, tint, listTune, open, Modifier.padding(bottom = 18.dp))
                        HomeStyle.CARDS -> Column(Modifier.padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            CardsContinue(game, state.nowPlaying, listTune, open)
                            if (listTune.on("cardsStats")) CardsStats(state.totals)
                        }
                        else -> NextUpCard(game, onClick = open, Modifier.padding(bottom = 14.dp), nowPlaying = state.nowPlaying)
                    }
                }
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
            // First sync: grey placeholder rows instead of an empty page.
            if (rows.isEmpty() && syncing && unfiltered) {
                items(6, key = { "skeleton$it" }, contentType = { "skeleton" }) { SkeletonRow() }
            }
            // Empty: always for a search/filter with no match (even mid-sync), else once the sync is done.
            if (rows.isEmpty() && (!syncing || !unfiltered)) {
                item(key = "empty") {
                    EmptyState(
                        icon = Icons.Rounded.Star,
                        title = if (unfiltered) "No achievements yet" else "No results",
                        message = if (unfiltered) "Games with achievements appear here after a sync." else "Try another search or filter.",
                        action = { if (unfiltered) AppButton("Sync now", viewModel::refresh, icon = Icons.Rounded.Refresh, large = false) },
                    )
                }
            }
            itemsIndexed(rows, key = { _, g -> g.appId }, contentType = { _, g -> if (g.isPerfect) "perfect" else "game" }) { index, game ->
                val cascadeOn = listTune.motion
                GameListItem(
                    game, state.rareByApp[game.appId] ?: 0, listTune, index, rows.size,
                    onClick = { onGameClick(game.appId) },
                    onLongClick = { menuGame = game },
                    pinned = game.appId in pinnedGames,
                    modifier = Modifier
                        .then(if (cascadeOn) Modifier.cascade(index, cascadeSince) else Modifier)
                        .animateItem(fadeInSpec = if (listTune.on("entrance") && listTune.motion) tween(350) else null),
                )
            }
        }
    }
}

@Composable
private fun Header(totals: LibraryTotals?, modifier: Modifier = Modifier) {
    val c = AppTheme.colors
    Row(modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(tr("Library"), style = AppTheme.type.largeTitle, color = c.text)
            if (totals != null && totals.total > 0) {
                // The numbers roll when they change.
                com.steamtracker.ui.feel.RollingText(
                    "%,d of %,d achievements · %d perfect".format(Locale.getDefault(), totals.unlocked, totals.total, totals.perfectGames),
                    style = AppTheme.type.subheadline,
                    color = c.muted,
                )
            }
        }
    }
}

/**
 * "All games 51" on the left and one pill on the right ("≡ Recently played ⌄"): the whole header is a
 * single button that opens one sheet with both filters and sort.
 */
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
    var sheet by remember { mutableStateOf(false) }
    val filtered = filter != LibraryFilter.All
    Row(
        modifier.fillMaxWidth().heightIn(min = 48.dp).pressable(onClickLabel = tr("Filter and sort")) { sheet = true }.padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(title ?: tr(if (filtered) filter.label else "All games"), style = AppTheme.type.title3, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
        com.steamtracker.ui.feel.RollingText("$count", style = AppTheme.type.title3, color = c.muted)
        Spacer(Modifier.weight(1f))
        Row(
            Modifier
                .clip(CircleShape)
                .background(if (filtered) c.primary.copy(alpha = 0.18f) else c.surface)
                .padding(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(Icons.AutoMirrored.Rounded.List, null, tint = c.primary, modifier = Modifier.size(18.dp))
            Text(tr(sort.label), style = AppTheme.type.subheadline.copy(fontWeight = FontWeight.SemiBold), color = c.primary, maxLines = 1)
            Icon(Icons.Rounded.KeyboardArrowDown, null, tint = c.primary, modifier = Modifier.size(18.dp))
        }
    }
    if (sheet) FilterSheet(filter, onFilter, sort, onSort, onDismiss = { sheet = false })
}

@Composable
private fun SyncStatus(sync: SyncState, onRetry: () -> Unit) {
    val c = AppTheme.colors
    when (sync) {
        SyncState.Idle -> Unit
        // Running: shown quietly in the "Updated" line under the title (like Mail and Photos).
        is SyncState.Running -> Unit
        is SyncState.Failed -> Card(Modifier.padding(bottom = 14.dp), padding = 16.dp) {
            // Friendly: what happened in plain words, that your saved games are still here, and one action.
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(Modifier.size(44.dp).clip(CircleShape).background(c.warningSoft), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Warning, null, tint = c.warningFill, modifier = Modifier.size(22.dp))
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(tr("Steam isn't answering"), style = AppTheme.type.headline, color = c.text)
                    Text(tr("Your saved games are still here.") + " " + sync.message, style = AppTheme.type.footnote, color = c.muted, maxLines = 3)
                }
            }
            AppButton("Try again", onRetry, variant = ButtonVariant.Tinted, large = false, modifier = Modifier.padding(top = 12.dp).fillMaxWidth())
        }
    }
}

/** "Updated 2 min ago", or "Offline · showing saved games" when Steam can't be reached. */
@Composable
private fun FreshnessLine(lastSync: Long, sync: SyncState, modifier: Modifier = Modifier, onArt: Boolean = false) {
    val c = AppTheme.colors
    val report by appContainer().syncHealth.report.collectAsState()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(30_000); now = System.currentTimeMillis() } }
    val offline = report?.offline == true
    val running = sync as? SyncState.Running
    val text = when {
        running != null -> if (running.total > 0) tr("Syncing") + " ${running.done} " + tr("of") + " ${running.total}…" else tr("Checking Steam…")
        offline -> "Offline · showing saved games"
        lastSync <= 0L -> return
        now - lastSync < 60_000 -> "Updated just now"
        else -> "Updated " + android.text.format.DateUtils.getRelativeTimeSpanString(lastSync, now, android.text.format.DateUtils.MINUTE_IN_MILLIS)
    }
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        // Syncing: a small spinner; otherwise a status dot. The swap cross-fades.
        androidx.compose.animation.Crossfade(running != null, label = "syncDot") { busy ->
            if (busy) com.steamtracker.ui.components.ActivitySpinner(size = 13.dp, color = if (onArt) Color.White else c.muted)
            else Box(Modifier.size(13.dp), contentAlignment = Alignment.Center) { Box(Modifier.size(7.dp).clip(CircleShape).background(if (offline) Color(0xFFFF9F0A) else c.successFill)) }
        }
        Text(
            tr(text),
            // Over the Glass hero art: white with a shadow, so it reads on any picture.
            style = if (onArt) AppTheme.type.footnote.copy(shadow = androidx.compose.ui.graphics.Shadow(Color.Black.copy(alpha = 0.85f), androidx.compose.ui.geometry.Offset(0f, 2f), 14f)) else AppTheme.type.footnote,
            color = if (onArt) Color.White.copy(alpha = 0.9f) else c.muted,
        )
    }
}

/** Placeholder while the library loads: the shape of the page, gently shining. */
@Composable
private fun SkeletonLibrary(top: androidx.compose.ui.unit.Dp) {
    Column(Modifier.fillMaxSize().padding(top = top + 64.dp).padding(horizontal = Ui.ScreenPadding), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(170.dp, 34.dp).clip(RoundedCornerShape(com.steamtracker.ui.components.Ui.Radius.s)).shimmer())
        Box(Modifier.size(240.dp, 14.dp).clip(RoundedCornerShape(7.dp)).shimmer())
        Box(Modifier.fillMaxWidth().height(200.dp).padding(top = 8.dp).clip(RoundedCornerShape(com.steamtracker.ui.components.Ui.Radius.xl)).shimmer())
        repeat(5) { SkeletonRow() }
    }
}

@Composable
private fun SkeletonRow() {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(96.dp, 46.dp).clip(RoundedCornerShape(com.steamtracker.ui.components.Ui.Radius.s)).shimmer())
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.fillMaxWidth(0.7f).height(14.dp).clip(RoundedCornerShape(7.dp)).shimmer())
            Box(Modifier.fillMaxWidth(0.4f).height(11.dp).clip(RoundedCornerShape(6.dp)).shimmer())
        }
    }
}

/**
 * Long-press on a game (iOS context menu): the page softly blurs and dims, the game lifts out as a
 * preview card (its art, name and progress), and a compact glass menu springs out under it:
 * label on the left, icon on the right, "Hide" in red.
 */
@Composable
private fun GameMenu(game: Game, pinned: Boolean, onDismiss: () -> Unit, onPin: () -> Unit, onHide: () -> Unit) {
    val c = AppTheme.colors
    val context = androidx.compose.ui.platform.LocalContext.current
    val uri = androidx.compose.ui.platform.LocalUriHandler.current
    val scope = rememberCoroutineScope()
    val haptic = com.steamtracker.ui.feel.haptics()
    val backdrop = com.steamtracker.ui.components.LocalGlassBackdrop.current
    val tune by appContainer().navTune.flow(c.isDark).collectAsState()
    LaunchedEffect(Unit) { haptic.strong() }
    androidx.activity.compose.BackHandler(onBack = onDismiss)
    com.steamtracker.ui.components.InAppOverlay {
        val fade = remember { androidx.compose.animation.core.Animatable(0f) }
        val card = remember { androidx.compose.animation.core.Animatable(0f) }
        val menu = remember { androidx.compose.animation.core.Animatable(0f) }
        LaunchedEffect(Unit) {
            launch { fade.animateTo(1f, androidx.compose.animation.core.tween(220)) }
            launch { card.animateTo(1f, com.steamtracker.ui.feel.Motion.bouncy()) }
            kotlinx.coroutines.delay(70)
            menu.animateTo(1f, com.steamtracker.ui.feel.Motion.bouncy())
        }
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = fade.value }
                // One soft blur (not blur on blur) and a light dim, so the page is still felt behind.
                .then(
                    if (backdrop != null) Modifier.liquidGlass(backdrop, 0.dp, tune.glassLook().copy(refraction = 0.dp, bezel = 1.dp, blur = 14.dp, zoom = 1f))
                    else Modifier,
                )
                .background(Color.Black.copy(alpha = if (c.isDark) 0.28f else 0.16f))
                .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
            contentAlignment = Alignment.Center,
        ) {
            Column(Modifier.padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // The lifted preview
                val shape = RoundedCornerShape(22.dp)
                Box(
                    Modifier.fillMaxWidth().aspectRatio(16f / 10f)
                        .graphicsLayer { scaleX = 0.92f + 0.08f * card.value; scaleY = scaleX }
                        .shadow(28.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
                        .clip(shape)
                        .background(Color(0xFF1C1C1E))
                        .clickable(remember { MutableInteractionSource() }, indication = null) {},
                ) {
                    SteamImage(game.headerUrl, null, Modifier.matchParentSize(), shape = RoundedCornerShape(0.dp))
                    coil.compose.AsyncImage(game.heroUrl, null, contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = Modifier.matchParentSize())
                    Box(Modifier.matchParentSize().background(Brush.verticalGradient(0.35f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.85f))))
                    Column(Modifier.align(Alignment.BottomStart).padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(game.name, style = AppTheme.type.title3.copy(fontWeight = FontWeight.Bold), color = Color.White, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        if (game.totalAchievements > 0) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Box(Modifier.weight(1f).height(5.dp).clip(RoundedCornerShape(3.dp)).background(Color.White.copy(alpha = 0.22f))) {
                                    Box(Modifier.fillMaxHeight().fillMaxWidth(game.progress.coerceIn(0.02f, 1f)).clip(RoundedCornerShape(3.dp)).background(if (game.isPerfect) Color(0xFF1A9FFF) else c.successFill))
                                }
                                Text("${game.unlockedAchievements} / ${game.totalAchievements}", style = AppTheme.type.footnote.copy(fontWeight = FontWeight.SemiBold), color = Color.White.copy(alpha = 0.85f))
                            }
                        }
                    }
                }
                // The menu springs out of the card's top-left corner.
                Box(
                    Modifier.width(250.dp).graphicsLayer {
                        val v = menu.value
                        alpha = v.coerceIn(0f, 1f)
                        scaleX = 0.6f + 0.4f * v; scaleY = scaleX
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0f)
                    },
                ) {
                    com.steamtracker.ui.components.GlassMenuPanel(backdrop, Modifier.fillMaxWidth(), animate = false) {
                        MenuRow(if (pinned) "Unpin" else "Pin to top", Icons.Rounded.Star) { haptic.confirm(); onPin() }
                        MenuDivider()
                        MenuRow("Open on Steam", Icons.AutoMirrored.Rounded.ExitToApp) { runCatching { uri.openUri("https://store.steampowered.com/app/${game.appId}") }; onDismiss() }
                        MenuDivider()
                        MenuRow("Share", Icons.Rounded.Share) { scope.launch { runCatching { com.steamtracker.ui.share.ShareCard.shareGame(context, game, 0) } }; onDismiss() }
                        Box(Modifier.fillMaxWidth().height(8.dp).background(Color.Black.copy(alpha = 0.18f)))
                        MenuRow("Hide from list", Icons.Rounded.Delete, destructive = true) { onHide() }
                    }
                }
            }
        }
    }
}

@Composable
private fun MenuRow(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, destructive: Boolean = false, onClick: () -> Unit) {
    val color = if (destructive) Color(0xFFFF453A) else AppTheme.colors.text
    Row(
        Modifier.fillMaxWidth().pressable(onClickLabel = tr(label), onClick = onClick).padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(tr(label), style = AppTheme.type.body, color = color, modifier = Modifier.weight(1f))
        Icon(icon, null, tint = color, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun MenuDivider() = Box(Modifier.fillMaxWidth().height(0.5.dp).background(AppTheme.colors.divider))

/**
 * Filter & sort as a sheet with two stops: half height (the usual filters and sort) and full height
 * (everything, with the smart filters). Drag between them.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FilterSheet(filter: LibraryFilter, onFilter: (LibraryFilter) -> Unit, sort: LibrarySort, onSort: (LibrarySort) -> Unit, onDismiss: () -> Unit) {
    val c = AppTheme.colors
    val haptic = com.steamtracker.ui.feel.haptics()
    val state = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = false)
    com.steamtracker.ui.feel.BlurPageBehind()
    androidx.compose.material3.ModalBottomSheet(onDismissRequest = onDismiss, sheetState = state, containerColor = c.surface) {
        Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(tr("Show"), style = AppTheme.type.title3, color = c.text)
            ChipFlow(LibraryFilter.entries.take(4), filter) { haptic.tick(); onFilter(it) }
            Text(tr("Smart filters"), style = AppTheme.type.headline, color = c.muted)
            ChipFlow(LibraryFilter.entries.drop(4), filter) { haptic.tick(); onFilter(it) }
            Text(tr("Sort by"), style = AppTheme.type.title3, color = c.text)
            Column(Modifier.clip(RoundedCornerShape(com.steamtracker.ui.components.Ui.Radius.m)).background(c.bg)) {
                LibrarySort.entries.forEachIndexed { i, s ->
                    if (i > 0) Box(Modifier.fillMaxWidth().padding(start = 16.dp).height(0.5.dp).background(c.divider))
                    Row(
                        Modifier.fillMaxWidth().pressable { haptic.tick(); onSort(s) }.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(tr(s.label), style = AppTheme.type.body, color = c.text, modifier = Modifier.weight(1f))
                        if (s == sort) Icon(Icons.Rounded.Check, null, tint = c.primary, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun ChipFlow(items: List<LibraryFilter>, selected: LibraryFilter, onPick: (LibraryFilter) -> Unit) {
    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { f -> Chip(tr(if (f == LibraryFilter.All) "All games" else f.label), f == selected, { onPick(f) }) }
    }
}

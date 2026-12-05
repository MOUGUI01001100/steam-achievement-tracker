package com.steamtracker.ui.navigation

import androidx.compose.ui.draw.blur
import com.steamtracker.data.local.cardGame
import kotlinx.coroutines.flow.first
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import com.steamtracker.ui.components.glassLook
import com.steamtracker.ui.components.popupGlass
import androidx.compose.animation.core.spring
import androidx.compose.animation.scaleIn
import com.steamtracker.ui.components.GlassIconButton
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import com.steamtracker.ui.feel.ScrollTopState
import com.steamtracker.ui.feel.LocalScrollTop
import androidx.compose.runtime.mutableIntStateOf
import com.steamtracker.ui.feel.LocalTabReselect
import com.steamtracker.ui.i18n.LocalLang
import com.steamtracker.ui.i18n.Lang
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Text
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import com.steamtracker.ui.screens.onboarding.OnboardingScreen
import com.steamtracker.ui.screens.onboarding.OnboardingPrefs
import com.steamtracker.ui.feel.CelebrationOverlay
import com.steamtracker.ui.feel.LocalSharedScope
import com.steamtracker.ui.feel.LocalNavScope
import androidx.compose.animation.scaleOut
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import com.steamtracker.ui.screens.health.CrashReportsScreen
import com.steamtracker.ui.screens.health.SyncHealthScreen
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.steamtracker.ui.appContainer
import com.steamtracker.ui.components.GlassTabBar
import com.steamtracker.ui.components.LocalGlassBackdrop
import com.steamtracker.ui.components.LocalTopBlur
import com.steamtracker.ui.components.FloatingBarLayer
import com.steamtracker.ui.components.FloatingBarState
import com.steamtracker.ui.components.LocalFloatingBar
import com.steamtracker.ui.components.LocalOverlayHost
import com.steamtracker.ui.components.OverlayHost
import com.steamtracker.ui.components.OverlayLayer
import com.steamtracker.ui.components.TopBlurState
import com.steamtracker.ui.components.TopEdgeBlur
import com.steamtracker.ui.components.glassBackdropSource
import com.steamtracker.ui.components.rememberGlassBackdrop
import com.steamtracker.ui.components.TabItem
import com.steamtracker.ui.screens.game.GameDetailScreen
import com.steamtracker.ui.screens.library.AddGameScreen
import com.steamtracker.ui.screens.library.LibraryScreen
import com.steamtracker.ui.screens.settings.GameListSettingsScreen
import com.steamtracker.ui.screens.settings.NavBarSettingsScreen
import com.steamtracker.ui.screens.settings.SettingsScreen
import com.steamtracker.ui.screens.setup.SetupScreen
import com.steamtracker.ui.screens.stats.StatsScreen
import com.steamtracker.ui.theme.AppTheme
import com.steamtracker.ui.theme.LocalHazeState
import com.steamtracker.ui.update.UpdatePrompt
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource

private object Routes {
    const val LIBRARY = "library"
    const val SYNC_HEALTH = "settings/sync"
    const val CRASHES = "settings/crashes"
    const val HIDDEN = "settings/hidden"
    const val SETTINGS_PAGE = "settings/page/{kind}"
    const val STATS = "stats"
    const val SETTINGS = "settings"
    const val GAME = "game/{appId}?a={a}"
    const val SEARCH = "search"
    const val NAVBAR = "settings/navbar"
    const val LIST_SETTINGS = "settings/list"
    const val ADD_GAME = "library/add"
    fun game(appId: Int, achievement: String? = null) = "game/$appId" + if (achievement != null) "?a=" + android.net.Uri.encode(achievement) else ""
}

private val tabs = listOf(
    Routes.LIBRARY to TabItem("Library", Icons.Rounded.Home),
    Routes.STATS to TabItem("Stats", Icons.Rounded.Star),
    Routes.SETTINGS to TabItem("Settings", Icons.Rounded.Settings),
)

/** Root: setup when signed out, tabbed app when signed in; update prompts over both. */
@Composable
fun SteamTrackerRoot() {
    val account by appContainer().repository.account.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current
    var onboarded by remember { mutableStateOf(OnboardingPrefs.done(context)) }
    // Keep home-screen widgets up to date with the library.
    val repoForWidgets = appContainer().repository
    val totalsForWidgets by remember { repoForWidgets.observeTotals() }.collectAsStateWithLifecycle(initialValue = null)
    androidx.compose.runtime.LaunchedEffect(totalsForWidgets) { com.steamtracker.widget.Widgets.update(context) }
    // Start the achievement watcher right after sign-in (not only on the next launch).
    androidx.compose.runtime.LaunchedEffect(account != null) {
        if (account != null) com.steamtracker.notify.AchievementWatchService.startIfEnabled(context)
    }
    // Language: French, or Arabic laid out right to left.
    val lang by appContainer().lang.lang.collectAsStateWithLifecycle()
    val shown = lang.resolved()
    CompositionLocalProvider(
        LocalLang provides shown,
        androidx.compose.ui.platform.LocalLayoutDirection provides if (shown == Lang.Arabic) androidx.compose.ui.unit.LayoutDirection.Rtl else androidx.compose.ui.unit.LayoutDirection.Ltr,
    ) {
    Box(Modifier.fillMaxSize().background(AppTheme.colors.bg)) {
        if (account == null && !onboarded) {
            // First launch: three short screens before sign-in.
            OnboardingScreen(onDone = { onboarded = true })
        } else if (account == null) {
            SetupScreen()
            UpdatePrompt()
        } else {
            // The update prompt lives inside, where alerts can be liquid glass.
            MainScaffold()
        }
    }
    }
}

@Composable
private fun MainScaffold() {
    val navController = rememberNavController()
    val hazeState = remember { HazeState() }
    // Android 13+: the tab bar bends the page (liquid glass). Older: frosted blur via Haze.
    val backdrop = rememberGlassBackdrop()
    val topBlur = remember { TopBlurState() }
    val floating = remember { FloatingBarState() }
    val overlays = remember { OverlayHost() }
    val backStack by navController.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    // The navigation bar settings keep the tab bar on screen as a live preview.
    val tabIndex = tabs.indexOfFirst { it.first == (if (route == Routes.NAVBAR || route == Routes.LIST_SETTINGS || route == Routes.SYNC_HEALTH || route == Routes.CRASHES || route == Routes.HIDDEN || route == Routes.SETTINGS_PAGE) Routes.SETTINGS else route) }
    // Tapping the current tab again scrolls its page to the top.
    var reselect by remember { mutableIntStateOf(0) }
    val scrollTop = remember { ScrollTopState() }

    CompositionLocalProvider(LocalHazeState provides (if (backdrop == null) hazeState else null), LocalGlassBackdrop provides backdrop, LocalTopBlur provides topBlur, LocalFloatingBar provides floating, LocalOverlayHost provides overlays) {
        Box(Modifier.fillMaxSize()) {
            Box(
                Modifier
                    .fillMaxSize()
                    // The glass source must include the background, so it goes first; Haze keeps its original order.
                    .then(
                        if (backdrop != null) Modifier.glassBackdropSource(backdrop).background(AppTheme.colors.bg)
                        else Modifier.background(AppTheme.colors.bg).hazeSource(hazeState),
                    ),
            ) {
                // Blur choreography: menus, sheets and alerts blur the page in with the same spring.
                val pageBlur by androidx.compose.animation.core.animateDpAsState(
                    if (com.steamtracker.ui.feel.PageBlur.count.intValue > 0) 12.dp else 0.dp, com.steamtracker.ui.feel.Motion.normal(), label = "pageBlur",
                )
                Box(Modifier.fillMaxSize().then(if (pageBlur > 0.5.dp) Modifier.blur(pageBlur) else Modifier)) {
                    CompositionLocalProvider(LocalTabReselect provides reselect, LocalScrollTop provides scrollTop) { AppNavHost(navController) }
                }
            }
            // iOS 26 scroll edge: blurred, fading band under the status bar once the page has scrolled.
            TopEdgeBlur(backdrop, visible = topBlur.scrolled, modifier = Modifier.align(Alignment.TopCenter))
            // Floating top buttons (and pinned previews): above the page, so their glass can bend it.
            FloatingBarLayer(floating, Modifier.align(Alignment.TopCenter), collapsed = topBlur.scrolled)
            if (tabIndex >= 0) {
                GlassTabBar(
                    items = tabs.map { it.second },
                    selectedIndex = tabIndex,
                    onSelect = { if (it == tabIndex) reselect++ else navController.navigateToTab(tabs[it].first) },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
            // Back to top: a liquid glass circle that pops out beside the tab bar once the list is scrolled.
            if (tabIndex >= 0) BackToTopButton(scrollTop.visible, onClick = { reselect++ }, modifier = Modifier.align(Alignment.BottomEnd))
            // "Hidden · Undo" bar above the tab bar.
            UndoBar(Modifier.align(Alignment.BottomCenter))
            // Liquid glass menus and alerts, above everything.
            UpdatePrompt()
            OverlayLayer(overlays)
            // A game just reached 100%: full-screen celebration.
            CelebrationOverlay()
            // Launch: the badge zooms through to reveal the app.
            com.steamtracker.ui.feel.LaunchReveal()
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun AppNavHost(navController: NavHostController) {
    val container = appContainer()
    // Notifications open the exact game and achievement.
    val link by com.steamtracker.ui.feel.DeepLinks.pending.collectAsStateWithLifecycle()
    androidx.compose.runtime.LaunchedEffect(link) {
        val l = link ?: return@LaunchedEffect
        when {
            l.appId > 0 -> navController.navigate(Routes.game(l.appId, l.apiName))
            l.open == "search" -> navController.navigate(Routes.SEARCH)
            l.open == "stats" -> navController.navigate(Routes.STATS) { launchSingleTop = true }
            l.open == "now" -> {
                val repo = container.repository
                val game = repo.observeLibrary().first().cardGame(repo.nowPlaying.value)
                if (game != null) navController.navigate(Routes.game(game.appId))
            }
        }
        com.steamtracker.ui.feel.DeepLinks.pending.value = null
    }
    // Shared transitions: a game's art flies from the list into its page (and back).
    SharedTransitionLayout {
    CompositionLocalProvider(LocalSharedScope provides this) {
    NavHost(
        navController = navController,
        startDestination = Routes.LIBRARY,
        // Springs (they can be interrupted mid-way, like iOS) instead of fixed-time fades.
        enterTransition = { fadeIn(com.steamtracker.ui.feel.Motion.normal()) + scaleIn(com.steamtracker.ui.feel.Motion.normal(), initialScale = 0.96f) },
        exitTransition = { fadeOut(com.steamtracker.ui.feel.Motion.quick()) },
        // Back (and Android's predictive back gesture): the page shrinks a little as it leaves.
        popEnterTransition = { fadeIn(com.steamtracker.ui.feel.Motion.normal()) },
        popExitTransition = { scaleOut(com.steamtracker.ui.feel.Motion.normal(), targetScale = 0.9f) + fadeOut(com.steamtracker.ui.feel.Motion.normal()) },
    ) {
        composable(Routes.LIBRARY) {
            CompositionLocalProvider(LocalNavScope provides this) {
                // Tablets and unfolded phones: the list on the left, the chosen game on the right.
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    val screenWidth = maxWidth
                    if (screenWidth >= 840.dp) {
                        var selected by rememberSaveable { mutableStateOf<Int?>(null) }
                        Row(Modifier.fillMaxSize()) {
                            Box(Modifier.width((screenWidth * 0.42f).coerceIn(360.dp, 520.dp)).fillMaxHeight()) {
                                LibraryScreen(onGameClick = { selected = it }, onAddGame = { navController.navigate(Routes.ADD_GAME) }, onSearch = { navController.navigate(Routes.SEARCH) })
                            }
                            Box(Modifier.weight(1f).fillMaxHeight()) {
                                val id = selected
                                if (id == null) {
                                    Text(
                                        "Choose a game",
                                        style = AppTheme.type.title3,
                                        color = AppTheme.colors.muted,
                                        modifier = Modifier.align(Alignment.Center),
                                    )
                                } else {
                                    androidx.compose.runtime.key(id) { GameDetailScreen(appId = id, onBack = { selected = null }, embedded = true) }
                                }
                            }
                        }
                    } else {
                        LibraryScreen(onGameClick = { navController.navigate(Routes.game(it)) }, onAddGame = { navController.navigate(Routes.ADD_GAME) }, onSearch = { navController.navigate(Routes.SEARCH) })
                    }
                }
            }
        }
        composable(Routes.ADD_GAME) {
            AddGameScreen(
                onBack = { navController.popBackStack() },
                onAdded = { id -> navController.navigate(Routes.game(id)) { popUpTo(Routes.LIBRARY) } },
            )
        }
        composable(Routes.STATS) { StatsScreen(onGameClick = { navController.navigate(Routes.game(it)) }) }
        composable(Routes.SETTINGS) {
            SettingsScreen(
                onNavBar = { navController.navigate(Routes.NAVBAR) },
                onGameList = { navController.navigate(Routes.LIST_SETTINGS) },
                onSyncHealth = { navController.navigate(Routes.SYNC_HEALTH) },
                onCrashes = { navController.navigate(Routes.CRASHES) },
                onHidden = { navController.navigate(Routes.HIDDEN) },
                onOpen = { navController.navigate("settings/page/$it") },
            )
        }
        composable(Routes.LIST_SETTINGS) { GameListSettingsScreen(onBack = { navController.popBackStack() }) }
        composable(Routes.SYNC_HEALTH) { SyncHealthScreen(onBack = { navController.popBackStack() }) }
        composable(Routes.CRASHES) { CrashReportsScreen(onBack = { navController.popBackStack() }) }
        composable(Routes.SETTINGS_PAGE, arguments = listOf(navArgument("kind") { type = NavType.StringType })) { entry ->
            com.steamtracker.ui.screens.settings.SettingsPage(
                kind = entry.arguments?.getString("kind").orEmpty(),
                onBack = { navController.popBackStack() },
                onGameList = { navController.navigate(Routes.LIST_SETTINGS) },
            )
        }
        composable(Routes.HIDDEN) { com.steamtracker.ui.screens.health.HiddenGamesScreen(onBack = { navController.popBackStack() }) }
        composable(Routes.NAVBAR) { NavBarSettingsScreen(onBack = { navController.popBackStack() }) }
        composable(
            Routes.GAME,
            arguments = listOf(
                navArgument("appId") { type = NavType.IntType },
                navArgument("a") { type = NavType.StringType; nullable = true; defaultValue = null },
            ),
        ) { entry ->
            CompositionLocalProvider(LocalNavScope provides this) {
                GameDetailScreen(
                    appId = entry.arguments?.getInt("appId") ?: 0,
                    onBack = { navController.popBackStack() },
                    focus = entry.arguments?.getString("a"),
                )
            }
        }
        composable(Routes.SEARCH) {
            com.steamtracker.ui.screens.search.SearchScreen(
                onBack = { navController.popBackStack() },
                onGame = { id, a -> navController.navigate(Routes.game(id, a)) },
            )
        }
    }
    }
    }
}

private fun NavHostController.navigateToTab(route: String) = navigate(route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

/**
 * The back-to-top circle: real liquid glass (it sits beside the page, outside it), next to the tab
 * bar. It squeezes out of the bar's edge with a soft, wobbly spring and tucks back when not needed.
 */
@Composable
private fun BackToTopButton(visible: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val dark = AppTheme.colors.isDark
    val tune by appContainer().navTune.flow(dark).collectAsStateWithLifecycle()
    val haptic = com.steamtracker.ui.feel.haptics()
    val spring = com.steamtracker.ui.feel.Motion.bouncy<Float>()
    val shown by androidx.compose.animation.core.animateFloatAsState(if (visible) 1f else 0f, spring, label = "top")
    if (shown <= 0.01f && !visible) return
    val size = tune.height.dp.coerceAtMost(58.dp)
    Box(
        modifier
            .navigationBarsPadding()
            .padding(end = 10.dp, bottom = tune.bottom.dp + ((tune.height.dp - size) / 2)),
    ) {
        // The tab bar's own glass, as a circle: same lens, tint, sheen, rim and shadow.
        com.steamtracker.ui.components.GlassBarCircle(
            size = size,
            onClick = { haptic.light(); onClick() },
            contentDescription = "Back to top",
            modifier = Modifier.graphicsLayer {
                // Liquid pop: comes out of the bar's edge, stretches wide then settles round.
                val s = shown.coerceAtLeast(0f)
                translationX = (1f - s) * -60f
                scaleX = (0.4f + 0.6f * s) * (1f + (1f - s) * 0.5f)
                scaleY = 0.4f + 0.6f * s
                alpha = s.coerceIn(0f, 1f)
            },
        ) {
            androidx.compose.material3.Icon(Icons.Rounded.KeyboardArrowUp, null, tint = AppTheme.colors.text, modifier = Modifier.size(28.dp))
        }
    }
}

/** A glass capsule above the tab bar: "Hidden Control · Undo". Goes away by itself after 5 seconds. */
@Composable
private fun UndoBar(modifier: Modifier) {
    val c = AppTheme.colors
    val undo = appContainer().undo
    val event = undo.event
    val tune by appContainer().navTune.flow(c.isDark).collectAsStateWithLifecycle()
    val backdrop = com.steamtracker.ui.components.LocalGlassBackdrop.current
    androidx.compose.runtime.LaunchedEffect(event?.id) {
        val e = event ?: return@LaunchedEffect
        kotlinx.coroutines.delay(5000)
        undo.clear(e)
    }
    androidx.compose.animation.AnimatedVisibility(
        visible = event != null,
        enter = androidx.compose.animation.slideInVertically(com.steamtracker.ui.feel.Motion.normal()) { it } + androidx.compose.animation.fadeIn(),
        exit = androidx.compose.animation.slideOutVertically(com.steamtracker.ui.feel.Motion.normal()) { it } + androidx.compose.animation.fadeOut(),
        modifier = modifier.navigationBarsPadding().padding(bottom = tune.bottom.dp + tune.height.dp + 14.dp),
    ) {
        val e = event ?: return@AnimatedVisibility
        val shape = androidx.compose.foundation.shape.RoundedCornerShape(50)
        val look = tune.glassLook().copy(refraction = tune.menuRefraction.dp, bezel = minOf(tune.menuBezel.dp, 22.dp), blur = tune.menuBlur.dp, zoom = 1f)
        CompositionLocalProvider(com.steamtracker.ui.components.LocalInFloatingLayer provides true) {
            androidx.compose.foundation.layout.Row(
                Modifier
                    .shadow(12.dp, shape)
                    .clip(shape)
                    .popupGlassBar(backdrop, look, tune.menuTint)
                    .padding(start = 18.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(e.message, style = AppTheme.type.subheadline, color = c.text, maxLines = 1)
                Text(
                    com.steamtracker.ui.i18n.tr("Undo"),
                    style = AppTheme.type.subheadline.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold),
                    color = c.primary,
                    modifier = Modifier
                        .clip(shape)
                        .clickable { e.undo(); undo.clear(e) }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                )
            }
        }
    }
}

@Composable
private fun Modifier.popupGlassBar(backdrop: com.steamtracker.ui.components.GlassBackdrop?, look: com.steamtracker.ui.components.GlassLook, tint: Float): Modifier =
    with(this) { popupGlass(backdrop, 22.dp, look, tint, 1f, 1f) }

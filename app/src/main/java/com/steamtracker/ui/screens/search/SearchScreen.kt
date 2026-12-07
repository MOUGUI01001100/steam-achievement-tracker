package com.steamtracker.ui.screens.search

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import com.steamtracker.data.local.AchievementWithGame
import com.steamtracker.data.local.Game
import com.steamtracker.data.local.headerUrl
import com.steamtracker.data.remote.PlayerSummaryDto
import com.steamtracker.ui.appContainer
import com.steamtracker.ui.components.Chip
import com.steamtracker.ui.components.EmptyState
import com.steamtracker.ui.components.FloatingButtons
import com.steamtracker.ui.components.ForceTopBlur
import com.steamtracker.ui.components.GlassIconButton
import com.steamtracker.ui.components.Group
import com.steamtracker.ui.components.GroupDivider
import com.steamtracker.ui.components.ListRow
import com.steamtracker.ui.components.RarityPill
import com.steamtracker.ui.components.SearchField
import com.steamtracker.ui.components.SteamImage
import com.steamtracker.ui.components.Ui
import com.steamtracker.ui.i18n.tr
import kotlinx.coroutines.delay

/** Last searches (up to 8), kept on the phone. */
private object RecentSearches {
    fun get(c: Context) = c.getSharedPreferences("app", Context.MODE_PRIVATE).getString("recent_searches", "").orEmpty().split('\n').filter { it.isNotBlank() }
    fun add(c: Context, q: String) {
        val list = (listOf(q.trim()) + get(c).filter { !it.equals(q.trim(), true) }).take(8)
        c.getSharedPreferences("app", Context.MODE_PRIVATE).edit().putString("recent_searches", list.joinToString("\n")).apply()
    }
    fun clear(c: Context) = c.getSharedPreferences("app", Context.MODE_PRIVATE).edit().remove("recent_searches").apply()
}

/** One search for everything: games, achievements and friends, with recent searches. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(onBack: () -> Unit, onGame: (Int, String?) -> Unit) {
    val container = appContainer()
    val context = LocalContext.current
    val uri = LocalUriHandler.current
    var query by rememberSaveable { mutableStateOf("") }
    var recent by remember { mutableStateOf(RecentSearches.get(context)) }
    val games by remember { container.repository.observeLibrary() }.collectAsState(initial = emptyList())
    var achievements by remember { mutableStateOf<List<AchievementWithGame>>(emptyList()) }
    var friends by remember { mutableStateOf<List<PlayerSummaryDto>>(emptyList()) }
    LaunchedEffect(Unit) { friends = container.repository.friendList() }
    // The query the achievement results belong to: "No results" waits until they've arrived.
    var searched by remember { mutableStateOf("") }
    LaunchedEffect(query) {
        delay(180) // wait for typing to pause
        achievements = if (query.trim().length >= 2) container.repository.searchAchievements(query.trim()) else emptyList()
        searched = query.trim()
    }
    val q = query.trim()
    val gameHits = if (q.isEmpty()) emptyList() else games.filter { it.name.contains(q, true) }.take(8)
    val friendHits = if (q.isEmpty()) emptyList() else friends.filter { it.personaName.contains(q, true) }.take(6)
    fun saveRecent(q: String) { RecentSearches.add(context, q); recent = RecentSearches.get(context) }

    ForceTopBlur(on = true)
    FloatingButtons(left = { GlassIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onBack) }, title = "Search")
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(top = 64.dp)
            .padding(horizontal = Ui.ScreenPadding).navigationBarsPadding().padding(bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        SearchField(query, { query = it }, "Games, achievements, friends", autoFocus = true)
        if (q.isEmpty()) {
            if (recent.isNotEmpty()) {
                Group(title = "Recent", footer = null) {
                    FlowRow(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        recent.forEach { r -> Chip(r, false, { query = r }) }
                        Chip(tr("Clear"), false, { RecentSearches.clear(context); recent = emptyList() })
                    }
                }
            } else EmptyState(Icons.Rounded.Search, "Search everything", "Find a game, an achievement in any of your games, or a friend.")
            return@Column
        }
        if (gameHits.isEmpty() && achievements.isEmpty() && friendHits.isEmpty() && searched == q) {
            EmptyState(Icons.Rounded.Search, "No results", "Try another search or filter.")
            return@Column
        }
        if (gameHits.isNotEmpty()) Group(title = "Games") {
            gameHits.forEachIndexed { i, g: Game ->
                if (i > 0) GroupDivider(16.dp)
                ListRow(
                    title = g.name,
                    subtitle = "${g.unlockedAchievements} of ${g.totalAchievements}",
                    leading = { SteamImage(g.headerUrl, null, Modifier.size(64.dp, 30.dp), shape = RoundedCornerShape(6.dp)) },
                    onClick = { saveRecent(q); onGame(g.appId, null) },
                )
            }
        }
        if (achievements.isNotEmpty()) Group(title = "Achievements") {
            achievements.take(20).forEachIndexed { i, a ->
                if (i > 0) GroupDivider(16.dp)
                ListRow(
                    title = a.displayName,
                    subtitle = a.gameName,
                    leading = { SteamImage(a.iconUrl, null, Modifier.size(40.dp), shape = RoundedCornerShape(8.dp)) },
                    trailing = if (a.globalPercent >= 0) ({ RarityPill(a.globalPercent) }) else null,
                    onClick = { saveRecent(q); onGame(a.appId, a.apiName) },
                )
            }
        }
        if (friendHits.isNotEmpty()) Group(title = "Friends", footer = "Opens their Steam profile.") {
            friendHits.forEachIndexed { i, f ->
                if (i > 0) GroupDivider(16.dp)
                ListRow(
                    title = f.personaName,
                    leading = { SteamImage(f.avatarUrl, null, Modifier.size(36.dp), shape = CircleShape) },
                    onClick = { saveRecent(q); runCatching { uri.openUri(f.profileUrl.ifBlank { "https://steamcommunity.com/profiles/${f.steamId}" }) } },
                )
            }
        }
    }
}

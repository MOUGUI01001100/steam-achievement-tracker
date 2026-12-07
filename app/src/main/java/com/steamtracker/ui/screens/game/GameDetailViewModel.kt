package com.steamtracker.ui.screens.game

import kotlinx.coroutines.flow.flowOn

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.steamtracker.data.FriendProgress
import com.steamtracker.data.SteamRepository
import com.steamtracker.data.settings.PinStore
import com.steamtracker.data.local.Achievement
import com.steamtracker.data.local.Game
import com.steamtracker.data.userMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AchievementFilter(val label: String) { All("All"), Unlocked("Unlocked"), Locked("Locked") }
enum class AchievementSort(val label: String) { Recent("Recent"), Rarity("Rarest"), Common("Easiest"), Name("Name") }

data class GameDetailUiState(
    /** False until the saved data has been read once (then a null [game] means it isn't in the library). */
    val loaded: Boolean = false,
    val game: Game? = null,
    val achievements: List<Achievement> = emptyList(),
    /** Unlocked achievement icons (rarest first) for the 100% banner's background pattern. */
    val bannerIcons: List<String> = emptyList(),
    /** Unlocked achievements fewer than 10% of players have (Steam's "rare"). */
    val rareCount: Int = 0,
    val filter: AchievementFilter = AchievementFilter.All,
    val sort: AchievementSort = AchievementSort.Recent,
    val revealed: Set<String> = emptySet(),
    val refreshing: Boolean = false,
    val error: String? = null,
    /** The achievement opened with a tap (api name), if any. */
    val expanded: String? = null,
    val pinned: Set<String> = emptySet(),
    val friends: FriendsState = FriendsState.Idle,
    /** Rough time left to 100% at the player's own pace (null when there's too little to go on). */
    val estimateMinutes: Int? = null,
    val sections: List<AchievementSection> = emptyList(),
    val tags: Map<String, com.steamtracker.data.settings.AchievementTag> = emptyMap(),
    val query: String = "",
    val hideSkipped: Boolean = false,
)

/**
 * Time to 100% from the player's own pace (minutes per unlock so far), with each locked achievement
 * weighted by how much rarer it is than the ones already unlocked.
 */
fun estimateToPerfect(game: Game?, list: List<Achievement>): Int? {
    if (game == null || game.playtimeMinutes < 60) return null
    val got = list.filter { it.achieved }
    val left = list.filter { !it.achieved }
    if (got.size < 3 || left.isEmpty()) return null
    val pace = game.playtimeMinutes.toDouble() / got.size
    val typical = got.mapNotNull { it.globalPercent.takeIf { p -> p > 0 } }.sorted().let { if (it.isEmpty()) 50.0 else it[it.size / 2] }
    val weight = left.sumOf { a ->
        val p = a.globalPercent.takeIf { it > 0 } ?: typical
        kotlin.math.sqrt(typical / p.coerceAtLeast(0.5)).coerceIn(0.5, 4.0)
    }
    return (pace * weight).toInt()
}

/** Friends who own this game, loaded the first time a row is opened. */
sealed interface FriendsState {
    data object Idle : FriendsState
    data object Loading : FriendsState
    data class Loaded(val friends: List<FriendProgress>) : FriendsState
    data class Failed(val message: String) : FriendsState
}

private data class DetailControls(
    val filter: AchievementFilter = AchievementFilter.All,
    val sort: AchievementSort = AchievementSort.Recent,
    val revealed: Set<String> = emptySet(),
    val refreshing: Boolean = false,
    val error: String? = null,
    val expanded: String? = null,
    val query: String = "",
    val hideSkipped: Boolean = false,
)

/** A titled part of the achievement list (Pinned, Unlocked, Locked, Hidden). */
data class AchievementSection(val title: String, val items: List<Achievement>)

class GameDetailViewModel(
    private val appId: Int,
    private val repository: SteamRepository,
    private val pins: PinStore,
    private val tagStore: com.steamtracker.data.settings.AchievementTagStore? = null,
) : ViewModel() {
    private val controls = MutableStateFlow(DetailControls())
    private val friends = MutableStateFlow<FriendsState>(FriendsState.Idle)
    private val lists = combine(repository.observeGame(appId), repository.observeAchievements(appId), ::Pair)
    private val marks = combine(pins.pins, tagStore?.tags ?: kotlinx.coroutines.flow.flowOf(emptyMap()), ::Pair)

    val state: StateFlow<GameDetailUiState> = combine(lists, controls, marks, friends) { (game, list), ctl, (pinSet, tagMap), fr ->
        val pinned = list.map { it.apiName }.filter { PinStore.key(appId, it) in pinSet }.toSet()
        val tags = list.mapNotNull { a -> tagMap["$appId:${a.apiName}"]?.let { a.apiName to it } }.toMap()
        val q = ctl.query.trim().lowercase()
        val shown = list.filterBy(ctl.filter).sortBy(ctl.sort)
            .filter { q.isEmpty() || q in it.displayName.lowercase() || q in it.description.lowercase() }
            .filter { !ctl.hideSkipped || tags[it.apiName] != com.steamtracker.data.settings.AchievementTag.Skip }
        // Sections: Pinned, Unlocked, Locked, Hidden (each keeps the chosen order).
        val sections = listOf(
            "Pinned" to shown.filter { it.apiName in pinned },
            "Unlocked" to shown.filter { it.apiName !in pinned && it.achieved },
            "Locked" to shown.filter { it.apiName !in pinned && !it.achieved && !it.hidden },
            "Hidden" to shown.filter { it.apiName !in pinned && !it.achieved && it.hidden },
        ).filter { it.second.isNotEmpty() }.map { AchievementSection(it.first, it.second) }
        GameDetailUiState(
            loaded = true,
            game = game,
            achievements = sections.flatMap { it.items },
            sections = sections,
            tags = tags,
            query = ctl.query,
            hideSkipped = ctl.hideSkipped,
            expanded = ctl.expanded,
            pinned = pinned,
            friends = fr,
            estimateMinutes = estimateToPerfect(game, list),
            bannerIcons = list.filter { it.achieved && it.iconUrl.isNotBlank() }
                .sortedBy { if (it.globalPercent < 0) 101.0 else it.globalPercent }
                .take(10)
                .map { it.iconUrl },
            rareCount = list.count { it.achieved && isRare(it.globalPercent) },
            filter = ctl.filter,
            sort = ctl.sort,
            revealed = ctl.revealed,
            refreshing = ctl.refreshing,
            error = ctl.error,
        )
    }
        // Sorting, sections and search run off the main thread (smooth typing on 300+ achievement games).
        .flowOn(kotlinx.coroutines.Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GameDetailUiState())

    init {
        // Fetch on first open if this game was never synced.
        viewModelScope.launch {
            // Always re-read on open so unlocks show right away (saved data shows meanwhile).
            if (repository.observeGame(appId).first() != null) refresh()
        }
    }

    fun onFilterChange(value: AchievementFilter) = controls.update { it.copy(filter = value) }
    fun onSortChange(value: AchievementSort) = controls.update { it.copy(sort = value) }
    fun onQueryChange(value: String) = controls.update { it.copy(query = value) }

    /** Show one achievement (by api name): searched for by its name, and opened. */
    fun focus(apiName: String) {
        viewModelScope.launch {
            val a = repository.observeAchievements(appId).first().firstOrNull { it.apiName == apiName } ?: return@launch
            controls.update { it.copy(query = a.displayName, expanded = apiName, revealed = it.revealed + apiName) }
        }
    }
    fun toggleHideSkipped() = controls.update { it.copy(hideSkipped = !it.hideSkipped) }
    fun toggleTag(apiName: String, tag: com.steamtracker.data.settings.AchievementTag) = tagStore?.toggle(appId, apiName, tag)
    /** Opens or closes a row; opening a hidden one also reveals it, and loads friends the first time. */
    fun toggleExpand(apiName: String) {
        controls.update {
            if (it.expanded == apiName) it.copy(expanded = null)
            else it.copy(expanded = apiName, revealed = it.revealed + apiName)
        }
        if (controls.value.expanded != null && (friends.value is FriendsState.Idle || friends.value is FriendsState.Failed)) loadFriends()
    }

    fun togglePin(apiName: String) = pins.toggle(appId, apiName)

    private fun loadFriends() {
        friends.value = FriendsState.Loading
        viewModelScope.launch {
            friends.value = repository.friendsForGame(appId).fold(
                onSuccess = { FriendsState.Loaded(it) },
                onFailure = { FriendsState.Failed(it.userMessage()) },
            )
        }
    }

    /** Removes a shared game from the list, then calls [onDone]. */
    fun remove(onDone: () -> Unit) {
        viewModelScope.launch {
            repository.removeGame(appId)
            onDone()
        }
    }

    fun refresh() {
        if (controls.value.refreshing) return
        controls.update { it.copy(refreshing = true, error = null) }
        viewModelScope.launch {
            val result = repository.refreshGame(appId)
            controls.update { it.copy(refreshing = false, error = result.exceptionOrNull()?.userMessage()) }
        }
    }

    private fun List<Achievement>.filterBy(filter: AchievementFilter) = when (filter) {
        AchievementFilter.All -> this
        AchievementFilter.Unlocked -> filter { it.achieved }
        AchievementFilter.Locked -> filter { !it.achieved }
    }

    private fun List<Achievement>.sortBy(sort: AchievementSort): List<Achievement> = when (sort) {
        // Unlocked newest first, then locked from most to least common (easiest next targets).
        AchievementSort.Recent -> sortedWith(
            compareByDescending<Achievement> { it.achieved }
                .thenByDescending { if (it.achieved) it.unlockTime else 0L }
                .thenByDescending { it.globalPercent }
        )
        AchievementSort.Rarity -> sortedWith(compareBy<Achievement> { if (it.globalPercent < 0) Double.MAX_VALUE else it.globalPercent })
        AchievementSort.Common -> sortedByDescending { it.globalPercent }
        AchievementSort.Name -> sortedBy { it.displayName.lowercase() }
    }
}

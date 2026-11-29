package com.steamtracker.ui.screens.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.steamtracker.data.SteamRepository
import com.steamtracker.data.SyncState
import com.steamtracker.data.account.Account
import com.steamtracker.data.local.Game
import com.steamtracker.data.local.cardGame
import com.steamtracker.data.local.LibraryTotals
import com.steamtracker.data.local.isPerfect
import com.steamtracker.data.local.progress
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

enum class LibrarySort(val label: String) { Recent("Recently played"), Progress("Progress"), Unlocked("Recent unlocks"), Name("Name") }
enum class LibraryFilter(val label: String) { All("All"), InProgress("In progress"), Perfect("Perfect"), NotStarted("Not started") }

data class LibraryUiState(
    val loaded: Boolean = false,
    val account: Account? = null,
    val games: List<Game> = emptyList(),
    val totals: LibraryTotals? = null,
    /** The started, not-yet-perfect game closest to 100% (the "Next up" banner); null when there is none. */
    val nextUp: Game? = null,
    /** Every 100% game, most recently perfected first (the "perfect" shelf). */
    val perfect: List<Game> = emptyList(),
    /** Number of games in the whole library, before search and filter. */
    val libraryCount: Int = 0,
    val query: String = "",
    val sort: LibrarySort = LibrarySort.Recent,
    val filter: LibraryFilter = LibraryFilter.All,
    val sync: SyncState = SyncState.Idle,
    /** appId → unlocked achievements under 10% of players. */
    val rareByApp: Map<Int, Int> = emptyMap(),
    /** True when [nextUp] is the game being played right now. */
    val nowPlaying: Boolean = false,
)

private data class Controls(val query: String, val sort: LibrarySort, val filter: LibraryFilter)

class LibraryViewModel(private val repository: SteamRepository) : ViewModel() {
    private val query = MutableStateFlow("")
    private val sort = MutableStateFlow(LibrarySort.Recent)
    private val filter = MutableStateFlow(LibraryFilter.All)
    private val controls = combine(query, sort, filter, ::Controls)

    // Games together with their rare-achievement counts (combine takes five flows at most).
    private val gamesWithRare = combine(repository.observeLibrary(), repository.observeRareCounts(), repository.nowPlaying) { g, r, n ->
        Triple(g, r, n)
    }

    val state: StateFlow<LibraryUiState> = combine(
        gamesWithRare,
        controls,
        repository.syncState,
        repository.account,
        repository.observeTotals(),
    ) { (games, rare, playing), ctl, sync, account, totals ->
        LibraryUiState(
            rareByApp = rare,
            loaded = true,
            account = account,
            games = games.applyControls(ctl),
            totals = totals,
            nextUp = games.cardGame(playing),
            nowPlaying = playing != null && games.any { it.appId == playing && it.totalAchievements > 0 },
            perfect = games.filter { it.isPerfect }.sortedByDescending { it.lastUnlockTime },
            libraryCount = games.size,
            query = ctl.query,
            sort = ctl.sort,
            filter = ctl.filter,
            sync = sync,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LibraryUiState())

    init {
        val lastSync = repository.account.value?.lastSync ?: 0
        if (System.currentTimeMillis() - lastSync > STALE_AFTER_MS) repository.startSync()
    }

    fun onQueryChange(value: String) { query.value = value }
    fun onSortChange(value: LibrarySort) { sort.value = value }
    fun onFilterChange(value: LibraryFilter) { filter.value = value }
    fun refresh() = repository.startSync()

    private fun Game.recentKey(): Long =
        if (isPerfect && lastUnlockTime > 0) lastUnlockTime else maxOf(lastPlayed, lastUnlockTime)

    private fun List<Game>.applyControls(ctl: Controls): List<Game> {
        val q = ctl.query.trim()
        return asSequence()
            .filter { q.isEmpty() || it.name.contains(q, ignoreCase = true) }
            .filter {
                when (ctl.filter) {
                    LibraryFilter.All -> true
                    LibraryFilter.InProgress -> it.unlockedAchievements > 0 && !it.isPerfect
                    LibraryFilter.Perfect -> it.isPerfect
                    LibraryFilter.NotStarted -> it.unlockedAchievements == 0
                }
            }
            .sortedWith(
                when (ctl.sort) {
                    // Unfinished games: the later of "last played" and the newest unlock. 100% games: the day they
                    // were finished (their last unlock), since reopening a finished game updates Steam's last-played.
                    LibrarySort.Recent -> compareByDescending<Game> { it.recentKey() }.thenBy { it.name.lowercase() }
                    LibrarySort.Progress -> compareByDescending<Game> { it.progress }.thenByDescending { it.unlockedAchievements }
                    LibrarySort.Unlocked -> compareByDescending<Game> { it.lastUnlockTime }.thenBy { it.name.lowercase() }
                    LibrarySort.Name -> compareBy { it.name.lowercase() }
                }
            )
            .toList()
    }

    private companion object {
        const val STALE_AFTER_MS = 5 * 60 * 1000L
    }
}

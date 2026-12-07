package com.steamtracker.ui.screens.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.steamtracker.data.SteamRepository
import com.steamtracker.data.local.AchievementWithGame
import com.steamtracker.data.local.LibraryTotals
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import com.steamtracker.data.userMessage

data class StatsUiState(
    val loaded: Boolean = false,
    val totals: LibraryTotals? = null,
    val rarest: List<AchievementWithGame> = emptyList(),
    val recent: List<AchievementWithGame> = emptyList(),
    val nextBest: List<AchievementWithGame> = emptyList(),
    /** Unlocked and all achievements per rarity bucket (<1, 1–5, 5–10, 10–25, 25–50, 50+ %). */
    val rarity: List<Pair<Int, Int>> = emptyList(),
)

/** Bucket edges for the rarity chart, in percent of players. */
val RarityBuckets = listOf(1.0, 5.0, 10.0, 25.0, 50.0, 101.0)
val RarityLabels = listOf("<1%", "1–5", "5–10", "10–25", "25–50", "50%+")

/** Friends' recent unlocks: null while loading. */
data class FriendFeed(val items: List<com.steamtracker.data.FriendUnlock>? = null, val error: String? = null)

class StatsViewModel(private val repository: SteamRepository) : ViewModel() {
    /** Rings, year view, milestones and the year in review, from every unlock. */
    val insights: StateFlow<Insights?> = combine(repository.observeAllUnlocks(), repository.observeLibrary()) { u, g -> buildInsights(u, g) }
        .flowOn(kotlinx.coroutines.Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Every game with achievements (for the cover wall and the perfect shelf). */
    val games: StateFlow<List<com.steamtracker.data.local.Game>> = repository.observeLibrary()
        .flowOn(kotlinx.coroutines.Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _feed = kotlinx.coroutines.flow.MutableStateFlow(FriendFeed())
    val feed: StateFlow<FriendFeed> = _feed

    // The friends feed is no longer on the Stats page; load it only when asked.

    fun loadFeed(force: Boolean = true) {
        _feed.value = FriendFeed()
        viewModelScope.launch {
            _feed.value = repository.friendActivity(force).fold(
                onSuccess = { FriendFeed(it) },
                onFailure = { FriendFeed(emptyList(), it.userMessage()) },
            )
        }
    }

    val state: StateFlow<StatsUiState> = combine(
        repository.observeTotals(),
        repository.observeRarest(10),
        repository.observeRecent(10),
        repository.observeNextBest(10),
        repository.observeRarityPoints(),
    ) { totals, rarest, recent, next, points ->
        val buckets = RarityBuckets.mapIndexed { i, hi ->
            val lo = if (i == 0) -1.0 else RarityBuckets[i - 1]
            val inBucket = points.filter { it.percent >= lo && it.percent < hi && !(i == 0 && it.percent < 0) }
            inBucket.count { it.achieved } to inBucket.size
        }
        StatsUiState(true, totals, rarest, recent, next, buckets)
    }
        .flowOn(kotlinx.coroutines.Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StatsUiState())
}

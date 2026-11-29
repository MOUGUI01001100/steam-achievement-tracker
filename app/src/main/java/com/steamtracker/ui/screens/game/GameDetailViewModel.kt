package com.steamtracker.ui.screens.game

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.steamtracker.data.SteamRepository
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
)

private data class DetailControls(
    val filter: AchievementFilter = AchievementFilter.All,
    val sort: AchievementSort = AchievementSort.Recent,
    val revealed: Set<String> = emptySet(),
    val refreshing: Boolean = false,
    val error: String? = null,
)

class GameDetailViewModel(private val appId: Int, private val repository: SteamRepository) : ViewModel() {
    private val controls = MutableStateFlow(DetailControls())

    val state: StateFlow<GameDetailUiState> = combine(
        repository.observeGame(appId),
        repository.observeAchievements(appId),
        controls,
    ) { game, list, ctl ->
        GameDetailUiState(
            game = game,
            achievements = list.filterBy(ctl.filter).sortBy(ctl.sort),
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
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GameDetailUiState())

    init {
        // Fetch on first open if this game was never synced.
        viewModelScope.launch {
            val game = repository.observeGame(appId).first()
            if (game != null && game.totalAchievements < 0) {
                refresh()
            } else if (appId !in describedThisSession) {
                // Older syncs had no descriptions for hidden achievements; fetch them once per launch.
                describedThisSession += appId
                val list = repository.observeAchievements(appId).first()
                if (list.any { it.hidden && !it.achieved && it.description.isBlank() }) refresh()
            }
        }
    }

    private companion object {
        val describedThisSession = mutableSetOf<Int>()
    }

    fun onFilterChange(value: AchievementFilter) = controls.update { it.copy(filter = value) }
    fun onSortChange(value: AchievementSort) = controls.update { it.copy(sort = value) }
    fun toggleReveal(apiName: String) = controls.update {
        it.copy(revealed = if (apiName in it.revealed) it.revealed - apiName else it.revealed + apiName)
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

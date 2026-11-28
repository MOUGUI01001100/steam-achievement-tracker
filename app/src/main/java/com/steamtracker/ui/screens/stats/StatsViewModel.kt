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

data class StatsUiState(
    val loaded: Boolean = false,
    val totals: LibraryTotals? = null,
    val rarest: List<AchievementWithGame> = emptyList(),
    val recent: List<AchievementWithGame> = emptyList(),
)

class StatsViewModel(repository: SteamRepository) : ViewModel() {
    val state: StateFlow<StatsUiState> = combine(
        repository.observeTotals(),
        repository.observeRarest(10),
        repository.observeRecent(10),
    ) { totals, rarest, recent -> StatsUiState(true, totals, rarest, recent) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StatsUiState())
}

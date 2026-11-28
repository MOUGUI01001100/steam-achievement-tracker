package com.steamtracker.ui.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.steamtracker.data.SteamRepository
import com.steamtracker.data.SyncState
import com.steamtracker.data.account.Account
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(val account: Account? = null, val sync: SyncState = SyncState.Idle)

class SettingsViewModel(private val repository: SteamRepository) : ViewModel() {
    val state: StateFlow<SettingsUiState> = combine(repository.account, repository.syncState, ::SettingsUiState)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState(repository.account.value))

    fun sync(full: Boolean) = repository.startSync(full)
    fun signOut() {
        viewModelScope.launch { repository.signOut() }
    }
}

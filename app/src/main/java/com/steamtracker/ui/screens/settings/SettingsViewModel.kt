package com.steamtracker.ui.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.steamtracker.data.SteamRepository
import com.steamtracker.data.SyncState
import com.steamtracker.data.account.Account
import com.steamtracker.data.update.UpdateManager
import com.steamtracker.data.update.UpdateState
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val account: Account? = null,
    val sync: SyncState = SyncState.Idle,
    val update: UpdateState = UpdateState.Idle,
)

class SettingsViewModel(private val repository: SteamRepository, private val updates: UpdateManager) : ViewModel() {
    val state: StateFlow<SettingsUiState> = combine(repository.account, repository.syncState, updates.state, ::SettingsUiState)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState(repository.account.value))

    fun sync(full: Boolean) = repository.startSync(full)
    fun checkForUpdates() = updates.check(manual = true)
    fun signOut() {
        viewModelScope.launch { repository.signOut() }
    }
}

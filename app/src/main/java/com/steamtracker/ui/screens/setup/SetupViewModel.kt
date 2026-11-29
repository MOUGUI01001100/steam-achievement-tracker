package com.steamtracker.ui.screens.setup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.steamtracker.data.SteamRepository
import com.steamtracker.data.userMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SetupUiState(
    val profile: String = "",
    val apiKey: String = "",
    /** True when the app has a sign-in helper, so the API key is optional. */
    val keyOptional: Boolean = false,
    /** Whether the optional API key field is shown. */
    val showKey: Boolean = false,
    val loading: Boolean = false,
    val error: String? = null,
) {
    val keyFieldVisible: Boolean get() = !keyOptional || showKey
    val canSubmit: Boolean get() = profile.isNotBlank() && (keyOptional || apiKey.isNotBlank()) && !loading
}

class SetupViewModel(private val repository: SteamRepository) : ViewModel() {
    private val _state = MutableStateFlow(SetupUiState(keyOptional = repository.canSignInWithoutKey))
    val state: StateFlow<SetupUiState> = _state.asStateFlow()

    fun onProfileChange(value: String) = _state.update { it.copy(profile = value, error = null) }
    fun onApiKeyChange(value: String) = _state.update { it.copy(apiKey = value.trim(), error = null) }

    /** Shows or hides the optional key field; hiding it also clears the key. */
    fun toggleKeyField() = _state.update {
        if (it.showKey) it.copy(showKey = false, apiKey = "", error = null) else it.copy(showKey = true, error = null)
    }

    fun submit() {
        val s = _state.value
        if (!s.canSubmit) return
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            repository.signIn(s.profile, if (s.keyFieldVisible) s.apiKey else "")
                .onSuccess { repository.startSync() }
                .onFailure { e -> _state.update { it.copy(loading = false, error = e.userMessage()) } }
        }
    }
}

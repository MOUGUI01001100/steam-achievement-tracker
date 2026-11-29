package com.steamtracker.ui.screens.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.steamtracker.data.SteamRepository
import com.steamtracker.data.remote.StoreHit
import com.steamtracker.data.userMessage
import com.steamtracker.ui.appViewModel
import com.steamtracker.ui.components.AlertAction
import com.steamtracker.ui.components.AppButton
import com.steamtracker.ui.components.ButtonVariant
import com.steamtracker.ui.components.EmptyState
import com.steamtracker.ui.components.FloatingButtons
import com.steamtracker.ui.components.GlassIconButton
import com.steamtracker.ui.components.GroupCell
import com.steamtracker.ui.components.IOSAlert
import com.steamtracker.ui.components.ListRow
import com.steamtracker.ui.components.ReportTopBlur
import com.steamtracker.ui.components.SearchField
import com.steamtracker.ui.components.SteamImage
import com.steamtracker.ui.components.Ui
import com.steamtracker.ui.theme.AppTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AddGameUiState(
    val query: String = "",
    val results: List<StoreHit> = emptyList(),
    val searching: Boolean = false,
    /** App ids already in the list (owned, shared or added). */
    val inLibrary: Set<Int> = emptySet(),
    val adding: Int? = null,
    val error: String? = null,
)

class AddGameViewModel(private val repository: SteamRepository) : ViewModel() {
    private val _state = MutableStateFlow(AddGameUiState())
    val state: StateFlow<AddGameUiState> = _state.asStateFlow()
    private var searchJob: Job? = null

    init {
        viewModelScope.launch {
            repository.observeAllGameIds().collect { ids -> _state.update { it.copy(inLibrary = ids) } }
        }
    }

    fun onQueryChange(value: String) {
        _state.update { it.copy(query = value) }
        searchJob?.cancel()
        val term = value.trim()
        if (term.length < 2) {
            _state.update { it.copy(results = emptyList(), searching = false) }
            return
        }
        searchJob = viewModelScope.launch {
            delay(350) // wait for typing to pause
            _state.update { it.copy(searching = true) }
            repository.searchStore(term)
                .onSuccess { hits -> _state.update { it.copy(results = hits, searching = false) } }
                .onFailure { e -> _state.update { it.copy(searching = false, error = e.userMessage()) } }
        }
    }

    fun add(hit: StoreHit, onAdded: (Int) -> Unit) {
        if (_state.value.adding != null) return
        _state.update { it.copy(adding = hit.appId) }
        viewModelScope.launch {
            repository.addSharedGame(hit)
                .onSuccess { _state.update { it.copy(adding = null) }; onAdded(hit.appId) }
                .onFailure { e -> _state.update { it.copy(adding = null, error = e.userMessage()) } }
        }
    }

    fun dismissError() = _state.update { it.copy(error = null) }
}

/**
 * Search the Steam store and add a Steam Family game the user has played. Steam's API lists only
 * owned games, so shared ones come from here (and from "recently played" during sync).
 */
@Composable
fun AddGameScreen(
    onBack: () -> Unit,
    onAdded: (Int) -> Unit,
    viewModel: AddGameViewModel = appViewModel { AddGameViewModel(it.repository) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val c = AppTheme.colors
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val list = rememberLazyListState()
    ReportTopBlur(list)
    FloatingButtons(left = { GlassIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onBack) })

    LazyColumn(
        state = list,
        contentPadding = PaddingValues(start = Ui.ScreenPadding, end = Ui.ScreenPadding, top = top + 62.dp, bottom = 40.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(key = "title") {
            Column(Modifier.padding(horizontal = 4.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Add a shared game", style = AppTheme.type.largeTitle, color = c.text)
                Text(
                    "Steam only lists games you own. Search for a Steam Family game you've played to add its achievements. " +
                        "Family games you played in the last two weeks are added on their own when you sync.",
                    style = AppTheme.type.subheadline,
                    color = c.muted,
                )
            }
        }
        item(key = "search") {
            SearchField(state.query, viewModel::onQueryChange, "Search Steam", Modifier.padding(top = 14.dp, bottom = 14.dp))
        }
        if (state.searching && state.results.isEmpty()) {
            item(key = "loading") {
                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.size(28.dp), color = c.primary, strokeWidth = 3.dp)
                }
            }
        } else if (state.results.isEmpty() && state.query.trim().length >= 2) {
            item(key = "none") { EmptyState(Icons.Rounded.Search, "No games found", "Try the game's full name.") }
        }
        itemsIndexed(state.results, key = { _, h -> h.appId }) { index, hit ->
            GroupCell(index, state.results.size, dividerStart = 105.dp) {
                val added = hit.appId in state.inLibrary
                ListRow(
                    title = hit.name,
                    titleMaxLines = 2,
                    leading = { SteamImage(hit.imageUrl, null, Modifier.size(width = 76.dp, height = 29.dp), shape = RoundedCornerShape(6.dp)) },
                    trailing = {
                        when {
                            state.adding == hit.appId -> CircularProgressIndicator(Modifier.size(22.dp), color = c.primary, strokeWidth = 2.5.dp)
                            added -> Text("In list", style = AppTheme.type.subheadline.copy(fontWeight = FontWeight.SemiBold), color = c.muted)
                            else -> AppButton("Add", { viewModel.add(hit, onAdded) }, variant = ButtonVariant.Tinted, large = false, enabled = state.adding == null)
                        }
                    },
                    onClick = if (added) ({ onAdded(hit.appId) }) else null,
                    chevron = false,
                )
            }
        }
    }

    state.error?.let { message ->
        IOSAlert(
            title = "Couldn't add the game",
            message = message,
            actions = listOf(AlertAction("OK", primary = true, onClick = viewModel::dismissError)),
            onDismiss = viewModel::dismissError,
        )
    }
}

package com.steamtracker.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.steamtracker.SteamTrackerApp
import com.steamtracker.data.SteamRepository

/** Creates a ViewModel with the app's repository (manual DI, no framework). */
@Composable
inline fun <reified VM : ViewModel> appViewModel(key: String? = null, crossinline create: (SteamRepository) -> VM): VM {
    val repository = (LocalContext.current.applicationContext as SteamTrackerApp).container.repository
    return viewModel(key = key, factory = viewModelFactory { initializer { create(repository) } })
}

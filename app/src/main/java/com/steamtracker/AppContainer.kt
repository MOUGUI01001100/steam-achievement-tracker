package com.steamtracker

import android.content.Context
import com.steamtracker.data.SteamRepository
import com.steamtracker.data.account.AccountStore
import com.steamtracker.data.local.AppDatabase
import com.steamtracker.data.remote.SteamApi
import com.steamtracker.data.settings.NavTuneStore
import com.steamtracker.data.update.UpdateManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Manual dependency injection: one instance of each dependency for the whole app. */
class AppContainer(context: Context) {
    private val database = AppDatabase.create(context)
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val repository = SteamRepository(
        api = SteamApi(),
        helperApi = BuildConfig.STEAM_PROXY_URL.takeIf { it.isNotBlank() }?.let { SteamApi(it.trimEnd('/')) },
        dao = database.steamDao(),
        accounts = AccountStore(context),
        scope = appScope,
    )
    /** Tab bar look, editable in Settings › Navigation bar. */
    val navTune = NavTuneStore(context)
    val updates = UpdateManager(
        context = context,
        repository = BuildConfig.UPDATE_REPO,
        currentVersion = BuildConfig.VERSION_NAME,
        scope = appScope,
    )
}

package com.steamtracker

import android.content.Context
import com.steamtracker.data.SteamRepository
import com.steamtracker.data.account.AccountStore
import com.steamtracker.data.health.SyncHealthStore
import com.steamtracker.data.local.AppDatabase
import com.steamtracker.data.remote.SteamApi
import com.steamtracker.data.settings.CelebrationStore
import com.steamtracker.data.settings.ListTuneStore
import com.steamtracker.data.settings.NavTuneStore
import com.steamtracker.data.settings.NotifySettings
import com.steamtracker.data.settings.PinStore
import com.steamtracker.data.settings.RemoteConfig
import com.steamtracker.data.update.UpdateManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Manual dependency injection: one instance of each dependency for the whole app. */
class AppContainer(context: Context) {
    private val database = AppDatabase.create(context)
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    /** Settings › Sync health: what the last sync read and which games Steam refused. */
    val syncHealth = SyncHealthStore(context)
    /** Games that just hit 100%, waiting for their celebration. */
    val celebrations = CelebrationStore(context)
    /** App language (Settings › Language). */
    val lang = com.steamtracker.ui.i18n.LangStore(context)
    /** Settings › Accent colour. */
    val accent = com.steamtracker.ui.theme.AccentStore(context)
    /** Theme mode and "show all options". */
    val uiPrefs = com.steamtracker.data.settings.UiPrefs(context)
    /** The "Undo" bar shown after hiding, unpinning or marking. */
    val undo = com.steamtracker.ui.feel.UndoState()
    /** The signed-in account and every saved profile. */
    val accounts = AccountStore(context)
    val repository = SteamRepository(
        api = SteamApi(),
        helperApi = BuildConfig.STEAM_PROXY_URL.takeIf { it.isNotBlank() }?.let { SteamApi(it.trimEnd('/')) },
        dao = database.steamDao(),
        accounts = accounts,
        scope = appScope,
        health = syncHealth,
        onPerfected = celebrations::add,
        session = context.getSharedPreferences("session", android.content.Context.MODE_PRIVATE),
    )
    /** Tab bar look, editable in Settings › Navigation bar. */
    val navTune = NavTuneStore(context)
    /** Game list look, editable in Settings › Game list. */
    val listTune = ListTuneStore(context)
    /** Settings › Notifications. */
    val notify = NotifySettings(context)
    /** Pinned achievements. */
    val pins = PinStore(context)
    /** Missable / skip marks on achievements. */
    val tags = com.steamtracker.data.settings.AchievementTagStore(context)
    /** Pinned and hidden games. */
    val gameMarks = com.steamtracker.data.settings.GameMarks(context)
    /** Small settings downloaded on launch from config/remote.json in the repo: changes without a new APK. */
    val remoteConfig = RemoteConfig(
        context = context,
        navTune = navTune,
        listTune = listTune,
        scope = appScope,
        url = "https://raw.githubusercontent.com/${BuildConfig.UPDATE_REPO}/main/config/remote.json",
    )
    val updates = UpdateManager(
        context = context,
        repository = BuildConfig.UPDATE_REPO,
        currentVersion = BuildConfig.VERSION_NAME,
        scope = appScope,
    )
}

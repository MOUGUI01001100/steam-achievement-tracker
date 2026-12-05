package com.steamtracker.data.settings

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Settings › Notifications: whether to watch for new achievements in the background. */
class NotifySettings(context: Context) {
    private val prefs = context.getSharedPreferences("notify", Context.MODE_PRIVATE)
    private val _enabled = MutableStateFlow(prefs.getBoolean(KEY, false))
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()

    private val _weekly = MutableStateFlow(prefs.getBoolean("weekly", true))
    /** Sunday evening: "This week: 9 unlocks, 2 rare, 1 perfect". */
    val weekly: StateFlow<Boolean> = _weekly.asStateFlow()
    private val _nudge = MutableStateFlow(prefs.getBoolean("nudge", true))
    /** "2 left to 100% in Control" for games you played lately. */
    val nudge: StateFlow<Boolean> = _nudge.asStateFlow()

    fun setWeekly(on: Boolean) { prefs.edit().putBoolean("weekly", on).apply(); _weekly.value = on }
    fun setNudge(on: Boolean) { prefs.edit().putBoolean("nudge", on).apply(); _nudge.value = on }

    /** Games already nudged (each only once). */
    fun nudged(appId: Int) = prefs.getStringSet("nudged", emptySet()).orEmpty().contains("$appId")
    fun markNudged(appId: Int) = prefs.edit().putStringSet("nudged", prefs.getStringSet("nudged", emptySet()).orEmpty() + "$appId").apply()
    var lastWeekly: Long
        get() = prefs.getLong("last_weekly", 0)
        set(v) { prefs.edit().putLong("last_weekly", v).apply() }

    fun setEnabled(on: Boolean) {
        prefs.edit().putBoolean(KEY, on).apply()
        _enabled.value = on
    }

    private companion object {
        const val KEY = "unlock_alerts"
    }
}

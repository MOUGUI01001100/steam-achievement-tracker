package com.steamtracker.data.health

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/** One game Steam didn't fully answer for, and why. */
data class GameProblem(val appId: Int, val name: String, val reason: String)

/** What happened in the last sync (Settings › Sync health). */
data class SyncReport(
    val at: Long,
    val checked: Int,
    val read: Int,
    val problems: List<GameProblem>,
    /** The phone couldn't reach Steam at all: the app shows saved data. */
    val offline: Boolean,
    val error: String?,
)

/** Keeps the last sync report, also across restarts. */
class SyncHealthStore(context: Context) {
    private val prefs = context.getSharedPreferences("sync_health", Context.MODE_PRIVATE)
    private val _report = MutableStateFlow(load())
    val report: StateFlow<SyncReport?> = _report.asStateFlow()

    fun save(report: SyncReport) {
        _report.value = report
        prefs.edit().putString(KEY, encode(report)).apply()
    }

    /** Marks the app offline (or back online) without replacing the last full report. */
    fun setOffline(offline: Boolean, error: String? = null) {
        val r = _report.value ?: SyncReport(System.currentTimeMillis(), 0, 0, emptyList(), offline, error)
        if (r.offline == offline && r.error == error) return
        save(r.copy(offline = offline, error = error))
    }

    private fun load(): SyncReport? = runCatching {
        val o = JSONObject(prefs.getString(KEY, null) ?: return null)
        val arr = o.optJSONArray("problems") ?: JSONArray()
        SyncReport(
            at = o.optLong("at"),
            checked = o.optInt("checked"),
            read = o.optInt("read"),
            problems = (0 until arr.length()).map { i ->
                val p = arr.getJSONObject(i)
                GameProblem(p.optInt("appId"), p.optString("name"), p.optString("reason"))
            },
            offline = o.optBoolean("offline"),
            error = o.optString("error").takeIf { it.isNotBlank() },
        )
    }.getOrNull()

    private fun encode(r: SyncReport) = JSONObject()
        .put("at", r.at).put("checked", r.checked).put("read", r.read)
        .put("offline", r.offline).put("error", r.error ?: "")
        .put("problems", JSONArray(r.problems.map { JSONObject().put("appId", it.appId).put("name", it.name).put("reason", it.reason) }))
        .toString()

    private companion object {
        const val KEY = "last"
    }
}

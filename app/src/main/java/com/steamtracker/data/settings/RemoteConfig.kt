package com.steamtracker.data.settings

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Settings the app downloads when it opens, so small changes need no new APK.
 *
 * The file is `config/remote.json` in the public GitHub repo. Edit it on `main` and every installed
 * app applies it the next time it is opened (GitHub's CDN may take a few minutes). The last copy is
 * kept on the phone, so the values still apply offline.
 *
 * Format:
 * ```
 * {
 *   "navbar": {
 *     "revision": 1,                       // raise it to replace values people saved on their phone
 *     "dark":  { "refraction": 50, ... },  // any NavTune key; missing keys keep the built-in default
 *     "light": { ... }
 *   },
 *   "list": { "revision": 0, "values": { "style": 0, ... } }   // Settings › Game list (ListTune keys)
 * }
 * ```
 */
class RemoteConfig(
    context: Context,
    private val navTune: NavTuneStore,
    private val listTune: ListTuneStore,
    private val scope: CoroutineScope,
    private val url: String,
) {
    private val prefs = context.getSharedPreferences("remote_config", Context.MODE_PRIVATE)
    private var job: Job? = null
    private var lastFetch = 0L

    init {
        // Apply the copy from the last launch straight away.
        prefs.getString(K_JSON, null)?.let { runCatching { apply(JSONObject(it)) } }
    }

    /** Downloads the file (at most every few minutes) and applies it. Failures are silent. */
    fun refresh() {
        val now = System.currentTimeMillis()
        if (job?.isActive == true || now - lastFetch < THROTTLE_MS) return
        lastFetch = now
        job = scope.launch(Dispatchers.IO) {
            runCatching {
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 10_000
                    readTimeout = 10_000
                    useCaches = false
                }
                try {
                    if (conn.responseCode !in 200..299) return@runCatching
                    val text = conn.inputStream.bufferedReader().use { it.readText() }
                    val json = JSONObject(text)
                    prefs.edit().putString(K_JSON, text).apply()
                    apply(json)
                } finally {
                    conn.disconnect()
                }
            }
        }
    }

    private fun apply(json: JSONObject) {
        json.optJSONObject("list")?.let { list ->
            val revision = list.optInt("revision", 0)
            val replaceSaved = revision > prefs.getInt(K_LIST_REVISION, 0)
            listTune.setRemoteDefaults(list.optJSONObject("values")?.toFloatMap().orEmpty(), replaceSaved)
            if (replaceSaved) prefs.edit().putInt(K_LIST_REVISION, revision).apply()
        }
        val navbar = json.optJSONObject("navbar") ?: return
        val revision = navbar.optInt("revision", 0)
        // A newer revision replaces what was saved on the phone, so the new values are really seen.
        val replaceSaved = revision > prefs.getInt(K_NAVBAR_REVISION, 0)
        navTune.setRemoteDefaults(
            dark = navbar.optJSONObject("dark")?.toFloatMap().orEmpty(),
            light = navbar.optJSONObject("light")?.toFloatMap().orEmpty(),
            replaceSaved = replaceSaved,
        )
        if (replaceSaved) prefs.edit().putInt(K_NAVBAR_REVISION, revision).apply()
    }

    private fun JSONObject.toFloatMap(): Map<String, Float> =
        keys().asSequence().associateWith { optDouble(it, Double.NaN).toFloat() }.filterValues { it.isFinite() }

    private companion object {
        const val K_JSON = "json"
        const val K_NAVBAR_REVISION = "navbar_revision"
        const val K_LIST_REVISION = "list_revision"
        const val THROTTLE_MS = 5 * 60 * 1000L
    }
}

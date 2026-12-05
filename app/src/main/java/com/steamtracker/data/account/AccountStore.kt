package com.steamtracker.data.account

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class Account(
    val steamId: String,
    /** The user's own Steam Web API key, or blank when requests go through the sign-in helper. */
    val apiKey: String,
    val personaName: String,
    val avatarUrl: String,
    val profileUrl: String,
    val lastSync: Long = 0,
)

/**
 * Stores the signed-in account in app-private SharedPreferences (not backed up; see allowBackup=false).
 * A user's own API key never leaves the device except in requests to api.steampowered.com.
 */
class AccountStore(context: Context) {
    private val prefs = context.getSharedPreferences("account", Context.MODE_PRIVATE)
    private val _account = MutableStateFlow(read())
    val account: StateFlow<Account?> = _account.asStateFlow()

    private val _profiles = MutableStateFlow(readProfiles())
    /** Every Steam profile signed in on this phone (to switch between them). */
    val profiles: StateFlow<List<Account>> = _profiles.asStateFlow()

    fun save(account: Account) {
        // Remember this profile for switching later.
        val list = listOf(account.copy(lastSync = 0)) + _profiles.value.filter { it.steamId != account.steamId }
        prefs.edit().putString(K_PROFILES, encode(list)).apply()
        _profiles.value = list
        prefs.edit()
            .putString(K_ID, account.steamId)
            .putString(K_KEY, account.apiKey)
            .putString(K_NAME, account.personaName)
            .putString(K_AVATAR, account.avatarUrl)
            .putString(K_URL, account.profileUrl)
            .putLong(K_SYNC, account.lastSync)
            .apply()
        _account.value = account
    }

    /** Signs out (the profile stays in the list to switch back to). */
    fun clear() {
        val keep = prefs.getString(K_PROFILES, null)
        prefs.edit().clear().apply { if (keep != null) putString(K_PROFILES, keep) }.apply()
        _account.value = null
    }

    fun removeProfile(steamId: String) {
        val list = _profiles.value.filter { it.steamId != steamId }
        prefs.edit().putString(K_PROFILES, encode(list)).apply()
        _profiles.value = list
    }

    private fun encode(list: List<Account>) = org.json.JSONArray(list.map {
        org.json.JSONObject().put("id", it.steamId).put("key", it.apiKey).put("name", it.personaName).put("avatar", it.avatarUrl).put("url", it.profileUrl)
    }).toString()

    private fun readProfiles(): List<Account> = runCatching {
        val arr = org.json.JSONArray(prefs.getString(K_PROFILES, null) ?: return@runCatching emptyList<Account>())
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            Account(o.getString("id"), o.optString("key"), o.optString("name"), o.optString("avatar"), o.optString("url"))
        }
    }.getOrDefault(emptyList()).ifEmpty { read()?.let { listOf(it.copy(lastSync = 0)) } ?: emptyList() }

    private fun read(): Account? {
        val id = prefs.getString(K_ID, null) ?: return null
        // Blank key = the account uses the sign-in helper instead of its own key.
        val key = prefs.getString(K_KEY, "").orEmpty()
        return Account(
            steamId = id,
            apiKey = key,
            personaName = prefs.getString(K_NAME, "").orEmpty(),
            avatarUrl = prefs.getString(K_AVATAR, "").orEmpty(),
            profileUrl = prefs.getString(K_URL, "").orEmpty(),
            lastSync = prefs.getLong(K_SYNC, 0),
        )
    }

    private companion object {
        const val K_ID = "steam_id"
        const val K_PROFILES = "profiles"
        const val K_KEY = "api_key"
        const val K_NAME = "persona_name"
        const val K_AVATAR = "avatar_url"
        const val K_URL = "profile_url"
        const val K_SYNC = "last_sync"
    }
}

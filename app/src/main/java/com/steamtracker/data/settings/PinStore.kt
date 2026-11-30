package com.steamtracker.data.settings

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Pinned achievements ("appId:apiName"), shown at the top of their game's list. */
class PinStore(context: Context) {
    private val prefs = context.getSharedPreferences("pins", Context.MODE_PRIVATE)
    private val _pins = MutableStateFlow(prefs.getStringSet(KEY, emptySet()).orEmpty().toSet())
    val pins: StateFlow<Set<String>> = _pins.asStateFlow()

    fun isPinned(appId: Int, apiName: String) = key(appId, apiName) in _pins.value

    fun toggle(appId: Int, apiName: String) {
        val k = key(appId, apiName)
        val next = if (k in _pins.value) _pins.value - k else _pins.value + k
        prefs.edit().putStringSet(KEY, next).apply()
        _pins.value = next
    }

    companion object {
        private const val KEY = "pinned"
        fun key(appId: Int, apiName: String) = "$appId:$apiName"
    }
}

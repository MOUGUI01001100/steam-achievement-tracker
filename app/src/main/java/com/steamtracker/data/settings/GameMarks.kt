package com.steamtracker.data.settings

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Games the player pinned to the top of the list, or hid from it. */
class GameMarks(context: Context) {
    private val prefs = context.getSharedPreferences("game_marks", Context.MODE_PRIVATE)
    private val _pinned = MutableStateFlow(read("pinned"))
    private val _hidden = MutableStateFlow(read("hidden"))
    val pinned: StateFlow<Set<Int>> = _pinned.asStateFlow()
    val hidden: StateFlow<Set<Int>> = _hidden.asStateFlow()

    fun togglePin(appId: Int) = save("pinned", _pinned, appId)
    fun toggleHidden(appId: Int) = save("hidden", _hidden, appId)

    private fun save(key: String, flow: MutableStateFlow<Set<Int>>, appId: Int) {
        val next = if (appId in flow.value) flow.value - appId else flow.value + appId
        prefs.edit().putStringSet(key, next.map { it.toString() }.toSet()).apply()
        flow.value = next
    }

    private fun read(key: String) = prefs.getStringSet(key, emptySet()).orEmpty().mapNotNull { it.toIntOrNull() }.toSet()
}

package com.steamtracker.data.settings

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Games that just reached 100% and haven't been celebrated on screen yet (kept until seen). */
class CelebrationStore(context: Context) {
    private val prefs = context.getSharedPreferences("celebrate", Context.MODE_PRIVATE)
    private val _pending = MutableStateFlow(read())
    val pending: StateFlow<List<Int>> = _pending.asStateFlow()

    @Synchronized
    fun add(appId: Int) {
        if (appId in _pending.value) return
        save(_pending.value + appId)
    }

    @Synchronized
    fun done(appId: Int) = save(_pending.value - appId)

    private fun save(list: List<Int>) {
        prefs.edit().putString(KEY, list.joinToString(",")).apply()
        _pending.value = list
    }

    private fun read() = prefs.getString(KEY, "").orEmpty().split(',').mapNotNull { it.toIntOrNull() }

    private companion object {
        const val KEY = "pending"
    }
}

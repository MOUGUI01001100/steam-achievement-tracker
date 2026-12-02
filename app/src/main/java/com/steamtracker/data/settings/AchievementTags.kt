package com.steamtracker.data.settings

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The player's own marks on achievements: "missable" (easy to miss) or "skip" (won't do). */
enum class AchievementTag(val label: String) { Missable("Missable"), Skip("Skip") }

class AchievementTagStore(context: Context) {
    private val prefs = context.getSharedPreferences("achievement_tags", Context.MODE_PRIVATE)
    private val _tags = MutableStateFlow(read())
    /** "appId:apiName" to tag. */
    val tags: StateFlow<Map<String, AchievementTag>> = _tags.asStateFlow()

    fun toggle(appId: Int, apiName: String, tag: AchievementTag) {
        val k = "$appId:$apiName"
        val next = _tags.value.toMutableMap()
        if (next[k] == tag) next.remove(k) else next[k] = tag
        prefs.edit().clear().apply { next.forEach { (key, t) -> putString(key, t.name) } }.apply()
        _tags.value = next
    }

    private fun read(): Map<String, AchievementTag> =
        prefs.all.mapNotNull { (k, v) -> AchievementTag.entries.firstOrNull { it.name == v }?.let { k to it } }.toMap()
}

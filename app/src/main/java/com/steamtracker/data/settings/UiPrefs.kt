package com.steamtracker.data.settings

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Light, dark, follow the phone, or AMOLED (pure black, for OLED screens). */
enum class ThemeMode(val label: String) { System("Phone"), Light("Light"), Dark("Dark"), Amoled("AMOLED") }

/** Small app-wide choices: theme, and whether settings screens show every option. */
class UiPrefs(context: Context) {
    private val prefs = context.getSharedPreferences("app", Context.MODE_PRIVATE)
    private val _theme = MutableStateFlow(ThemeMode.entries.firstOrNull { it.name == prefs.getString("theme", null) } ?: ThemeMode.System)
    val theme: StateFlow<ThemeMode> = _theme.asStateFlow()
    private val _advanced = MutableStateFlow(prefs.getBoolean("advanced", false))
    /** Off: Game list and Glass & blur show only the main options. */
    val advanced: StateFlow<Boolean> = _advanced.asStateFlow()

    private val _sounds = MutableStateFlow(prefs.getBoolean("sounds", false))
    /** Soft chime for unlocks and 100% (off by default). */
    val sounds: StateFlow<Boolean> = _sounds.asStateFlow()
    fun setSounds(on: Boolean) { prefs.edit().putBoolean("sounds", on).apply(); _sounds.value = on }

    fun setTheme(m: ThemeMode) { prefs.edit().putString("theme", m.name).apply(); _theme.value = m }
    fun setAdvanced(on: Boolean) { prefs.edit().putBoolean("advanced", on).apply(); _advanced.value = on }

    private val _developer = MutableStateFlow(prefs.getBoolean("developer", false))
    /** Hidden developer options (tuning sliders, sync health, crash reports). Tap the version 7 times. */
    val developer: StateFlow<Boolean> = _developer.asStateFlow()
    fun setDeveloper(on: Boolean) {
        prefs.edit().putBoolean("developer", on).apply(); _developer.value = on
        if (!on) setAdvanced(false)
    }
}

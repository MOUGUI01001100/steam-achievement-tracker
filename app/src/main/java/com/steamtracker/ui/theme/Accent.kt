package com.steamtracker.ui.theme

import android.content.Context
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import com.steamtracker.data.local.cardGame
import com.steamtracker.data.local.headerUrl
import com.steamtracker.ui.appContainer
import com.steamtracker.ui.screens.library.dominantColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/** Settings › Accent colour: buttons, links, progress and switches. "Game" takes it from the game you play. */
enum class Accent(val label: String, val color: Color?) {
    Blue("Blue", null), Green("Green", Color(0xFF30D158)), Gold("Gold", Color(0xFFE8B04A)),
    Purple("Purple", Color(0xFFA77BFF)), Red("Red", Color(0xFFFF5A5F)), Pink("Pink", Color(0xFFFF6FB5)), Game("Game", null),
}

class AccentStore(context: Context) {
    private val prefs = context.getSharedPreferences("app", Context.MODE_PRIVATE)
    private val _accent = MutableStateFlow(Accent.entries.firstOrNull { it.name == prefs.getString("accent", null) } ?: Accent.Blue)
    val accent: StateFlow<Accent> = _accent.asStateFlow()

    fun set(a: Accent) {
        prefs.edit().putString("accent", a.name).apply()
        _accent.value = a
    }

    /** The last "Game" colour and the game it came from, so the app starts in it (not blue first). */
    var lastGameColor: Pair<Int, Color>?
        get() = if (prefs.contains("game_color")) prefs.getInt("game_color_app", 0) to Color(prefs.getInt("game_color", 0)) else null
        set(v) {
            if (v == null) prefs.edit().remove("game_color").remove("game_color_app").apply()
            else prefs.edit().putInt("game_color", v.second.toArgb()).putInt("game_color_app", v.first).apply()
        }
}

/** The accent colour to use now (null = the theme's own blue). */
@Composable
fun rememberAccent(): Color? {
    val container = appContainer()
    val accent by container.accent.accent.collectAsState()
    if (accent != Accent.Game) return accent.color
    val context = LocalContext.current
    val games by remember { container.repository.observeLibrary() }.collectAsState(initial = emptyList())
    val now by container.repository.nowPlaying.collectAsState()
    val game = games.cardGame(now)
    val store = container.accent
    // Start in the colour saved last time: no blue flash at launch while the library and the art load.
    val saved = remember { store.lastGameColor }
    var picked by remember { mutableStateOf(saved?.second) }
    LaunchedEffect(game?.appId) {
        // While the library is still loading there is no game yet: keep the current colour.
        val g = game ?: return@LaunchedEffect
        if (g.appId == saved?.first && picked != null) return@LaunchedEffect
        val color = withContext(Dispatchers.IO) { com.steamtracker.ui.screens.library.gameColor(context, g.appId) }?.let(::vivid)
            ?: return@LaunchedEffect // art not reachable (offline): keep the current colour
        picked = color
        store.lastGameColor = g.appId to color
    }
    val target = picked ?: return null
    return animateColorAsState(target, tween(600), label = "accent").value
}

/** Bright, saturated enough to read as a button colour on dark and light pages. */
private fun vivid(c: Color): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(c.toArgb(), hsv)
    // Keep the art's hue and as much of its character as possible; only lift it enough to read
    // as a button colour (dull or dark colours get brighter, bright ones stay as they are).
    hsv[1] = hsv[1].coerceIn(0.5f, 1f)
    hsv[2] = hsv[2].coerceIn(0.8f, 1f)
    return Color(android.graphics.Color.HSVToColor(hsv))
}

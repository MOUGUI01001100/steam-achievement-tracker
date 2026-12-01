package com.steamtracker.data.settings

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import java.util.Locale

/** Groups on the Settings › Game list screen. */
enum class ListSection(val title: String, val footer: String) {
    Home("Home style", "The top of the Library page. Glass hero (iOS 26): the game's art fills the top with a glass card on it. Art tint (iOS 27): the page takes its colour from the game you're playing. Cards (HarmonyOS 7): a big continue card and number cards."),
    Layout("Layout", "How the list is built: one grouped list like iOS Settings, or each game in its own card. Glass group (iOS 26), Square (iOS 27) and Card group (HarmonyOS 7) go with the home styles."),
    Art("Game art", "Size and shape of the game picture. Art width and fade are for Art-edge cards; blur and darkness for Glass over art."),
    Text("Text", "Sizes and what the second line of each game shows."),
    Progress("Progress", "How unfinished games show how far you are."),
    Perfect("100% games", "How finished games stand out. Rare = achievements fewer than 10% of players have."),
    Motion("Animation", "Turn everything off, or change each animation's speed and strength."),
    Glass("Glass style", "Cards, Art edge and Glass art only. A glass look for cards: see-through tint, a light rim and a sheen. Real liquid glass bends what is behind it, and the list itself is what the bar's glass bends, so cards use this glass style instead."),
}

/**
 * One option. [choices] makes it a segmented choice (the value is the index); [toggle] makes it a
 * switch (0 or 1); otherwise it is a slider from [min] to [max].
 */
data class ListSpec(
    val key: String,
    val label: String,
    val default: Float,
    val min: Float,
    val max: Float,
    val step: Float,
    val digits: Int,
    val section: ListSection,
    val choices: List<String>? = null,
    val toggle: Boolean = false,
    /** Shown in Settings only when this is true (options that do nothing for the current choices hide). */
    val visible: (ListTune) -> Boolean = { true },
) {
    fun format(v: Float): String = String.format(Locale.US, "%.${digits}f", v)
}

private fun choice(key: String, label: String, default: Int, section: ListSection, vararg names: String) =
    ListSpec(key, label, default.toFloat(), 0f, (names.size - 1).toFloat(), 1f, 0, section, names.toList())

private fun toggle(key: String, label: String, on: Boolean, section: ListSection) =
    ListSpec(key, label, if (on) 1f else 0f, 0f, 1f, 1f, 0, section, toggle = true)

private infix fun ListSpec.onlyIf(rule: (ListTune) -> Boolean) = copy(visible = rule)

// Which list styles use what (0 Grouped, 1 Cards, 2 Art edge, 3 Glass art, 4 Glass group, 5 Square, 6 Card group).
private val ListTune.separate get() = style in setOf(1, 2, 3, 5)
private val ListTune.ownThumb get() = style !in setOf(2, 5, 6)

val ListSpecs: List<ListSpec> = listOf(
    // Home
    choice("home", "Home style", 1, ListSection.Home, "Classic", "Glass hero", "Art tint", "Cards"),
    // Glass hero (iOS 26)
    ListSpec("heroH", "Art height (dp)", 430f, 280f, 560f, 10f, 0, ListSection.Home) onlyIf { it.home == 1 },
    ListSpec("heroTop", "Card position on the art", 0.38f, 0f, 0.8f, 0.02f, 2, ListSection.Home) onlyIf { it.home == 1 },
    choice("heroScroll", "When you scroll", 3, ListSection.Home, "Scrolls", "Stays", "Parallax", "Fades") onlyIf { it.home == 1 },
    ListSpec("heroFocus", "Art position (top to bottom)", 0.3f, 0f, 1f, 0.05f, 2, ListSection.Home) onlyIf { it.home == 1 },
    ListSpec("heroShade", "Dark shade behind the title", 0.55f, 0f, 0.9f, 0.05f, 2, ListSection.Home) onlyIf { it.home == 1 },
    ListSpec("heroFadeFrom", "Fade to the page starts at", 0.3f, 0f, 0.95f, 0.05f, 2, ListSection.Home) onlyIf { it.home == 1 },
    ListSpec("heroRadius", "Card corners (dp)", 30f, 12f, 40f, 1f, 0, ListSection.Home) onlyIf { it.home == 1 },
    ListSpec("heroRing", "Ring size (dp)", 62f, 44f, 80f, 1f, 0, ListSection.Home) onlyIf { it.home == 1 },
    // Art tint (iOS 27)
    ListSpec("tint", "Tint strength", 0.5f, 0f, 1f, 0.05f, 2, ListSection.Home) onlyIf { it.home == 2 },
    ListSpec("tintH", "Card height (dp)", 200f, 150f, 300f, 5f, 0, ListSection.Home) onlyIf { it.home == 2 },
    ListSpec("tintRadius", "Card corners (dp)", 36f, 12f, 44f, 1f, 0, ListSection.Home) onlyIf { it.home == 2 },
    ListSpec("tintFade", "Colour over the art", 0.6f, 0f, 1f, 0.05f, 2, ListSection.Home) onlyIf { it.home == 2 },
    ListSpec("tintReach", "How far the page colour reaches", 0.5f, 0.15f, 0.9f, 0.05f, 2, ListSection.Home) onlyIf { it.home == 2 },
    ListSpec("tintGlow", "Coloured glow under the card", 0.5f, 0f, 1f, 0.05f, 2, ListSection.Home) onlyIf { it.home == 2 },
    ListSpec("tintFocus", "Art position (top to bottom)", 0.5f, 0f, 1f, 0.05f, 2, ListSection.Home) onlyIf { it.home == 2 },
    toggle("tintGreet", "Greeting above the title", true, ListSection.Home) onlyIf { it.home == 2 },
    toggle("tintTag", "LIVE / Last played tag", true, ListSection.Home) onlyIf { it.home == 2 },
    choice("tintPanel", "Name and progress", 0, ListSection.Home, "Glass panel", "On the art") onlyIf { it.home == 2 },
    ListSpec("tintPanelW", "Panel width (dp)", 285f, 160f, 330f, 5f, 0, ListSection.Home) onlyIf { it.home == 2 && it.index("tintPanel") == 0 },
    ListSpec("tintTitle", "Name size (sp)", 20f, 14f, 28f, 0.5f, 1, ListSection.Home) onlyIf { it.home == 2 },
    choice("tintProgress", "Progress", 0, ListSection.Home, "Bar", "Ring", "Both", "None") onlyIf { it.home == 2 },
    // Cards (HarmonyOS 7)
    ListSpec("cardsH", "Card height (dp)", 176f, 130f, 260f, 5f, 0, ListSection.Home) onlyIf { it.home == 3 },
    ListSpec("cardsRadius", "Card corners (dp)", 24f, 8f, 40f, 1f, 0, ListSection.Home) onlyIf { it.home == 3 },
    ListSpec("cardsNumber", "Big % size (sp)", 44f, 28f, 64f, 1f, 0, ListSection.Home) onlyIf { it.home == 3 },
    toggle("cardsStats", "Unlocked and Perfect cards", true, ListSection.Home) onlyIf { it.home == 3 },
    // Liquid glass on the big card (all three)
    toggle("heroLiquid", "Liquid glass panel", true, ListSection.Home) onlyIf { it.home != 0 },
    ListSpec("heroTint", "Glass tint", 0.06f, 0f, 0.9f, 0.01f, 2, ListSection.Home) onlyIf { it.home != 0 },
    ListSpec("heroRefraction", "Glass refraction (dp)", 40.5f, 0f, 60f, 0.5f, 1, ListSection.Home) onlyIf { it.home != 0 && it.on("heroLiquid") },
    ListSpec("heroBezel", "Glass bezel (dp)", 40f, 4f, 50f, 0.5f, 1, ListSection.Home) onlyIf { it.home != 0 && it.on("heroLiquid") },
    ListSpec("heroBlur", "Glass blur (dp)", 1f, 0f, 30f, 0.5f, 1, ListSection.Home) onlyIf { it.home != 0 && it.on("heroLiquid") },
    // Layout
    choice("style", "List style", 4, ListSection.Layout, "Grouped", "Cards", "Art edge", "Glass art", "Glass group", "Square", "Card group"),
    ListSpec("rowPad", "Row height padding (dp)", 11f, 4f, 22f, 1f, 0, ListSection.Layout),
    ListSpec("gap", "Space between cards (dp)", 10f, 0f, 24f, 1f, 0, ListSection.Layout) onlyIf { it.separate },
    ListSpec("radius", "Card / group corners (dp)", 20f, 0f, 32f, 1f, 0, ListSection.Layout) onlyIf { it.style != 5 },
    ListSpec("surface", "Card background strength", 1f, 0f, 1f, 0.05f, 2, ListSection.Layout) onlyIf { it.style in 0..2 },
    toggle("dividers", "Lines between rows", false, ListSection.Layout) onlyIf { !it.separate },
    // Game art
    ListSpec("thumbW", "Picture width (dp)", 128f, 40f, 128f, 1f, 0, ListSection.Art) onlyIf { it.ownThumb },
    ListSpec("thumbH", "Picture height (dp)", 59f, 20f, 72f, 1f, 0, ListSection.Art) onlyIf { it.ownThumb },
    ListSpec("thumbR", "Picture corners (dp)", 10f, 0f, 20f, 1f, 0, ListSection.Art) onlyIf { it.ownThumb },
    ListSpec("edgeW", "Art-edge width (dp)", 120f, 70f, 220f, 2f, 0, ListSection.Art) onlyIf { it.style == 2 },
    ListSpec("edgeFade", "Art-edge fade", 0.6f, 0f, 1f, 0.05f, 2, ListSection.Art) onlyIf { it.style == 2 },
    ListSpec("artBlur", "Glass art blur (dp)", 18f, 0f, 40f, 1f, 0, ListSection.Art) onlyIf { it.style == 3 },
    ListSpec("artDark", "Glass art darkness", 0.55f, 0f, 0.9f, 0.05f, 2, ListSection.Art) onlyIf { it.style == 3 },
    // Text
    ListSpec("titleSize", "Name size (sp)", 15.5f, 12f, 22f, 0.5f, 1, ListSection.Text),
    ListSpec("subSize", "Second line size (sp)", 14f, 10f, 18f, 0.5f, 1, ListSection.Text),
    toggle("showCount", "Show achievements (40 of 51)", true, ListSection.Text),
    toggle("showTime", "Show playtime", true, ListSection.Text),
    toggle("showFamily", "Show “Family” on shared games", true, ListSection.Text),
    choice("titleWeight", "Name weight", 2, ListSection.Text, "Auto", "Regular", "Semibold", "Bold"),
    // Progress
    choice("progress", "Progress shown as", 2, ListSection.Progress, "Percent", "Ring", "Bar", "Segments"),
    ListSpec("pctSize", "Percent size (sp)", 17f, 12f, 24f, 0.5f, 1, ListSection.Progress) onlyIf { it.progress == 0 && it.style != 6 },
    ListSpec("ringSize", "Ring size (dp)", 34f, 22f, 52f, 1f, 0, ListSection.Progress) onlyIf { it.progress == 1 || it.style == 6 },
    ListSpec("barH", "Bar height (dp)", 6f, 2f, 10f, 0.5f, 1, ListSection.Progress) onlyIf { it.progress == 2 || it.progress == 3 },
    toggle("edgeLine", "Progress line along the card bottom", true, ListSection.Progress) onlyIf { it.separate },
    // 100% games
    choice("perfect", "100% style", 0, ListSection.Perfect, "Medallion", "Steam banner", "Pill", "Badge"),
    ListSpec("badge", "Badge size (dp)", 26f, 14f, 44f, 1f, 0, ListSection.Perfect) onlyIf { it.perfect != 2 },
    ListSpec("frameW", "Medallion frame (dp)", 2f, 0f, 4f, 0.5f, 1, ListSection.Perfect) onlyIf { it.perfect == 0 && it.style != 2 },
    ListSpec("frameGlow", "Medallion glow", 0f, 0f, 1.5f, 0.05f, 2, ListSection.Perfect) onlyIf { it.perfect == 0 && it.style != 2 },
    toggle("showRare", "Show rare count", true, ListSection.Perfect),
    toggle("perfectLast", "Put 100% games at the end", false, ListSection.Perfect),
    // Animation
    toggle("motion", "Animations", true, ListSection.Motion),
    ListSpec("breathe", "Frame breathing (s per breath)", 1f, 1f, 8f, 0.5f, 1, ListSection.Motion) onlyIf { it.motion && it.perfect == 0 },
    ListSpec("sheenEvery", "Sheen every (s)", 2f, 2f, 15f, 0.5f, 1, ListSection.Motion) onlyIf { it.motion && it.perfect == 0 },
    ListSpec("sheen", "Sheen strength", 0f, 0f, 0.8f, 0.05f, 2, ListSection.Motion) onlyIf { it.motion && it.perfect == 0 },
    ListSpec("twinkle", "Badge sparkle (s per twinkle)", 0.8f, 0.8f, 6f, 0.2f, 1, ListSection.Motion) onlyIf { it.motion && (it.perfect == 0 || it.perfect == 1) },
    ListSpec("stars", "Banner stars", 12f, 0f, 24f, 1f, 0, ListSection.Motion) onlyIf { it.motion && it.perfect == 1 },
    ListSpec("starSpeed", "Banner star speed", 1f, 0.4f, 2.5f, 0.1f, 1, ListSection.Motion) onlyIf { it.motion && it.perfect == 1 },
    toggle("entrance", "Rows slide in when the list loads", true, ListSection.Motion) onlyIf { it.motion },
    toggle("press", "Rows shrink a little when pressed", true, ListSection.Motion) onlyIf { it.motion },
    // Glass style
    toggle("glass", "Glass cards", false, ListSection.Glass) onlyIf { it.style in 1..3 },
    ListSpec("glassTint", "Glass tint", 0.12f, 0f, 0.5f, 0.01f, 2, ListSection.Glass) onlyIf { it.style in 1..3 && it.on("glass") },
    ListSpec("glassRim", "Light rim", 0.35f, 0f, 1f, 0.05f, 2, ListSection.Glass) onlyIf { it.style in 1..3 && it.on("glass") },
    ListSpec("glassSheen", "Glass sheen", 0.18f, 0f, 0.6f, 0.02f, 2, ListSection.Glass) onlyIf { it.style in 1..3 && it.on("glass") },
)

private val SpecByKey = ListSpecs.associateBy { it.key }

/** Current values of every list option; unknown or missing keys fall back to the default. */
class ListTune(private val values: Map<String, Float>) {
    operator fun get(key: String): Float = values[key] ?: SpecByKey[key]?.default ?: 0f
    fun on(key: String): Boolean = get(key) >= 0.5f
    fun index(key: String): Int = get(key).toInt()
    fun with(changes: Map<String, Float>): ListTune {
        val v = ListSpecs.associate { it.key to get(it.key) }.toMutableMap()
        changes.forEach { (k, x) -> val s = SpecByKey[k]; if (s != null && x.isFinite()) v[k] = x.coerceIn(s.min, s.max) }
        return ListTune(v)
    }

    val style get() = index("style")          // 0 grouped · 1 cards · 2 art edge · 3 glass art
    val progress get() = index("progress")    // 0 percent · 1 ring · 2 bar · 3 segments
    val perfect get() = index("perfect")      // 0 medallion · 1 steam banner · 2 pill · 3 badge
    val motion get() = on("motion")
    val home get() = index("home")            // 0 classic · 1 glass hero · 2 art tint · 3 cards

    /** One line with every value, for "Copy values". */
    fun summary(): String = "list: " + ListSpecs.joinToString(", ") { "${it.key}=${it.format(get(it.key))}" }

    companion object {
        val Default = ListTune(emptyMap())
        val Presets: Map<String, Map<String, Float>> = linkedMapOf(
            "Classic" to mapOf("style" to 0f, "perfect" to 0f, "progress" to 0f, "glass" to 0f),
            "Cards" to mapOf("style" to 1f, "gap" to 10f, "radius" to 20f, "perfect" to 0f),
            "Art edge" to mapOf("style" to 2f, "edgeW" to 120f, "edgeFade" to 0.6f, "edgeLine" to 1f, "perfect" to 0f),
            "Glass art" to mapOf("style" to 3f, "artBlur" to 18f, "artDark" to 0.55f, "perfect" to 2f),
            "Steam" to mapOf("style" to 0f, "perfect" to 1f, "stars" to 12f),
            "Calm" to mapOf("motion" to 0f),
        )
    }
}

/**
 * Saves the list options on the phone (JSON in SharedPreferences). Defaults are the built-in values
 * with any remote ones from config/remote.json ("list") on top; values saved on the phone win.
 */
class ListTuneStore(context: Context) {
    private val prefs = context.getSharedPreferences("list_tune", Context.MODE_PRIVATE)
    private var remote: Map<String, Float> = emptyMap()
    private val _tune = MutableStateFlow(read())
    val tune: StateFlow<ListTune> = _tune.asStateFlow()

    fun set(changes: Map<String, Float>) {
        _tune.value = _tune.value.with(changes)
        val json = JSONObject().apply { ListSpecs.forEach { put(it.key, _tune.value[it.key].toDouble()) } }
        prefs.edit().putString(KEY, json.toString()).apply()
    }

    fun reset() {
        prefs.edit().remove(KEY).apply()
        _tune.value = default()
    }

    @Synchronized
    fun setRemoteDefaults(values: Map<String, Float>, replaceSaved: Boolean) {
        remote = values
        if (replaceSaved) prefs.edit().remove(KEY).apply()
        _tune.value = read()
    }

    private fun default() = ListTune.Default.with(remote)

    private fun read(): ListTune {
        val raw = prefs.getString(KEY, null) ?: return default()
        return runCatching {
            val o = JSONObject(raw)
            default().with(o.keys().asSequence().associateWith { o.optDouble(it, Double.NaN).toFloat() })
        }.getOrDefault(default())
    }

    private companion object {
        const val KEY = "values"
    }
}

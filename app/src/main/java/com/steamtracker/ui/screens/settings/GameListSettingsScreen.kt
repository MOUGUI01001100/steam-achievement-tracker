package com.steamtracker.ui.screens.settings

import com.steamtracker.ui.components.pressable
import com.steamtracker.ui.components.ListRow
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.height
import com.steamtracker.data.local.heroUrl
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import com.steamtracker.ui.components.glassBackdropSource
import com.steamtracker.ui.components.rememberGlassBackdrop
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.steamtracker.data.local.Game
import com.steamtracker.data.local.isPerfect
import com.steamtracker.data.settings.ListSection
import com.steamtracker.data.settings.ListSpec
import com.steamtracker.data.settings.ListSpecs
import com.steamtracker.data.settings.ListTune
import com.steamtracker.ui.appContainer
import com.steamtracker.ui.components.AppButton
import com.steamtracker.ui.components.ButtonVariant
import com.steamtracker.ui.components.Chip
import com.steamtracker.ui.components.FloatingButtons
import com.steamtracker.ui.components.ForceTopBlur
import com.steamtracker.ui.components.GlassIconButton
import com.steamtracker.ui.components.Group
import com.steamtracker.ui.components.GroupDivider
import com.steamtracker.ui.components.LargeTitle
import com.steamtracker.ui.components.SegmentedControl
import com.steamtracker.ui.components.Ui
import com.steamtracker.data.local.isPerfect
import com.steamtracker.ui.screens.library.ArtTintHero
import com.steamtracker.ui.screens.library.CardsContinue
import com.steamtracker.ui.screens.library.GameListItem
import com.steamtracker.ui.screens.library.GlassHeroCard
import com.steamtracker.ui.screens.library.HomeStyle
import com.steamtracker.ui.screens.library.rememberArtTint
import com.steamtracker.ui.theme.AppTheme
import kotlin.math.roundToInt

/**
 * Settings › Game list: every option of the library list (layout, art, text, progress, 100% games,
 * animation, glass style) with a live preview of your own games that stays at the top.
 */
@Composable
fun GameListSettingsScreen(onBack: () -> Unit) {
    val c = AppTheme.colors
    val haptic = com.steamtracker.ui.feel.haptics()
    val container = appContainer()
    val store = container.listTune
    val tune by store.tune.collectAsState()
    val games by container.repository.observeLibrary().collectAsState(initial = emptyList())
    val rare by container.repository.observeRareCounts().collectAsState(initial = emptyMap())
    val clipboard = LocalClipboardManager.current
    ForceTopBlur(on = true)
    FloatingButtons(left = { GlassIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onBack) })

    // Two unfinished and two 100% games (most recently played), so every style shows.
    val sample = previewGames(games)

    Column(Modifier.fillMaxSize().statusBarsPadding().padding(top = 60.dp)) {
        // Live preview, fixed at the top.
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = Ui.ScreenPadding)
                .padding(bottom = 10.dp),
        ) {
            var cardPreview by remember { mutableStateOf(false) }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 6.dp)) {
                Text(com.steamtracker.ui.i18n.tr("PREVIEW"), style = AppTheme.type.footnote.copy(fontWeight = FontWeight.SemiBold), color = c.muted, modifier = Modifier.padding(start = 4.dp).weight(1f))
                // With a home style on, the preview can show its big card instead of the list.
                if (tune.home != 0) SegmentedControl(listOf("List", "Big card"), if (cardPreview) 1 else 0, onSelect = { cardPreview = it == 1 }, modifier = Modifier.width(170.dp))
            }
            val cardGame = sample.firstOrNull { !it.isPerfect } ?: sample.firstOrNull()
            if (tune.home != 0 && cardPreview && cardGame != null) {
                when (tune.home) {
                    HomeStyle.GLASS_HERO -> Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(com.steamtracker.ui.components.Ui.Radius.l))) {
                        // The art as it sits behind the Library page, with the glass card bending it.
                        val bd = rememberGlassBackdrop()
                        Box(Modifier.matchParentSize().glassBackdropSource(bd)) {
                            AsyncImage(cardGame.heroUrl, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        }
                        GlassHeroCard(cardGame, false, tune.with(mapOf("heroTop" to 0f)), onClick = {}, modifier = Modifier.padding(vertical = 34.dp, horizontal = 14.dp), pageArt = bd)
                    }
                    HomeStyle.ART_TINT -> ArtTintHero(cardGame, false, rememberArtTint(cardGame, tune["tint"]), tune, onClick = {})
                    else -> CardsContinue(cardGame, false, tune, onClick = {})
                }
            } else if (sample.isEmpty()) {
                Text("Your games appear here after a sync.", style = AppTheme.type.subheadline, color = c.muted)
            } else {
                Column {
                    sample.forEachIndexed { i, g ->
                        GameListItem(g, rare[g.appId] ?: 0, tune, i, sample.size, onClick = {})
                    }
                }
            }
        }
        Box(Modifier.fillMaxWidth().padding(horizontal = Ui.ScreenPadding).clip(RoundedCornerShape(1.dp)).background(c.divider).padding(top = 0.5.dp))

        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Ui.ScreenPadding)
                .padding(top = 14.dp, bottom = Ui.TabBarSpace + 40.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            LargeTitle("Game list", subtitle = "Every change shows live above and on your Library.")

            // Presets as cards: each shows a real row drawn with that preset.
            Group(title = "Presets", footer = "A starting point; then tweak anything below.") {
                Row(
                    Modifier.horizontalScroll(rememberScrollState()).padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    val sampleGame = sample.firstOrNull { !it.isPerfect } ?: sample.firstOrNull()
                    ListTune.Presets.forEach { (name, values) ->
                        val t = tune.with(values)
                        Column(
                            Modifier.width(250.dp).clip(RoundedCornerShape(com.steamtracker.ui.components.Ui.Radius.m)).background(c.bg)
                                .pressable { haptic.tick(); store.set(values) }
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(com.steamtracker.ui.i18n.tr(name), style = AppTheme.type.headline, color = c.text)
                            if (sampleGame != null) Box(Modifier.height(86.dp).fillMaxWidth()) {
                                GameListItem(sampleGame, 0, t.with(mapOf("entrance" to 0f)), index = 0, count = 1, onClick = {})
                            }
                        }
                    }
                }
            }

            // Main options only, unless "Show all options" is on.
            val uiPrefs = appContainer().uiPrefs
            // "Show all options" and the values to copy are developer tools (Settings › tap the version 7 times).
            val developer by uiPrefs.developer.collectAsState()
            val advanced = uiPrefs.advanced.collectAsState().value && developer
            if (developer) Group(footer = if (advanced) "Every option is shown." else "Only the main options are shown. Turn this on to fine-tune everything.") {
                ListRow(
                    title = "Show all options",
                    trailing = { com.steamtracker.ui.components.AppSwitch(checked = advanced, onCheckedChange = { uiPrefs.setAdvanced(it) }) },
                    chevron = false,
                )
            }

            ListSection.entries.forEach { section ->
                // Only options that do something with the current choices (e.g. art-edge width only for Art edge).
                val specs = ListSpecs.filter { it.section == section && it.visible(tune) && (advanced || it.key in ListBasicKeys) }
                if (specs.isNotEmpty()) Group(title = com.steamtracker.ui.i18n.tr(section.title), footer = com.steamtracker.ui.i18n.tr(section.footer)) {
                    specs.forEachIndexed { i, spec ->
                        when {
                            spec.choices != null -> ChoiceRow(spec, tune.index(spec.key)) { store.set(mapOf(spec.key to it.toFloat())) }
                            spec.toggle -> ToggleRow(spec, tune.on(spec.key)) { store.set(mapOf(spec.key to if (it) 1f else 0f)) }
                            else -> SliderRow(spec, tune[spec.key]) { store.set(mapOf(spec.key to it)) }
                        }
                        if (i < specs.lastIndex) GroupDivider(16.dp)
                    }
                }
            }

            if (developer) {
                Group(title = "Values", footer = "Copy and send them to make them the defaults for everyone.") {
                    Text(tune.summary(), style = AppTheme.type.footnote, color = c.muted, modifier = Modifier.padding(16.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AppButton("Copy values", { clipboard.setText(AnnotatedString(tune.summary())) }, icon = Icons.Rounded.Share, modifier = Modifier.weight(1f))
                    AppButton("Reset", store::reset, variant = ButtonVariant.Gray, icon = Icons.Rounded.Refresh, modifier = Modifier.weight(1f))
                }
            } else {
                AppButton("Reset to default", store::reset, variant = ButtonVariant.Gray, icon = Icons.Rounded.Refresh, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

private fun previewGames(games: List<Game>): List<Game> {
    val played = games.sortedByDescending { it.lastPlayed }
    val todo = played.filter { !it.isPerfect && it.unlockedAchievements > 0 }.take(2)
    val done = played.filter { it.isPerfect }.take(2)
    return (todo.take(1) + done.take(1) + todo.drop(1) + done.drop(1))
}

@Composable
private fun ChoiceRow(spec: ListSpec, selected: Int, onSelect: (Int) -> Unit) {
    val c = AppTheme.colors
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(com.steamtracker.ui.i18n.tr(spec.label), style = AppTheme.type.body, color = c.text)
        SegmentedControl(spec.choices.orEmpty(), selected.coerceIn(0, spec.choices.orEmpty().lastIndex), onSelect)
    }
}

@Composable
private fun ToggleRow(spec: ListSpec, on: Boolean, onChange: (Boolean) -> Unit) {
    val haptic = com.steamtracker.ui.feel.haptics()
    val c = AppTheme.colors
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(com.steamtracker.ui.i18n.tr(spec.label), style = AppTheme.type.body, color = c.text, modifier = Modifier.weight(1f))
        com.steamtracker.ui.components.AppSwitch(checked = on,
            onCheckedChange = { onChange(it) },
        )
    }
}

@Composable
private fun SliderRow(spec: ListSpec, value: Float, onChange: (Float) -> Unit) {
    val c = AppTheme.colors
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(com.steamtracker.ui.i18n.tr(spec.label), style = AppTheme.type.body, color = c.text, modifier = Modifier.weight(1f))
            Text(spec.format(value), style = AppTheme.type.body.copy(fontWeight = FontWeight.SemiBold), color = c.primary)
        }
        Slider(
            value = value.coerceIn(spec.min, spec.max),
            onValueChange = { raw ->
                val stepped = spec.min + ((raw - spec.min) / spec.step).roundToInt() * spec.step
                onChange(stepped.coerceIn(spec.min, spec.max))
            },
            valueRange = spec.min..spec.max,
            colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = c.primary, inactiveTrackColor = c.surfaceAlt),
        )
    }
}

/** The options shown when "Show all options" is off. */
internal val ListBasicKeys = setOf(
    "home", "heroLiquid", "heroTint", "heroShade", "heroScroll", "tint",
    "style", "radius", "titleSize", "showTime", "showFamily",
    "progress", "perfect", "showRare", "perfectLast", "motion", "glass",
)

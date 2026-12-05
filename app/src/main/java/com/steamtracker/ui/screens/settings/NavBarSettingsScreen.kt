package com.steamtracker.ui.screens.settings

import com.steamtracker.ui.components.pressable
import com.steamtracker.ui.components.ListRow
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxHeight
import com.steamtracker.ui.components.liquidGlass
import com.steamtracker.data.local.headerUrl
import com.steamtracker.ui.components.GlassMenuPanel
import androidx.compose.foundation.layout.width
import androidx.compose.ui.graphics.Brush
import com.steamtracker.data.local.heroUrl
import com.steamtracker.ui.components.glassLook
import com.steamtracker.ui.components.glassBackdropSource
import com.steamtracker.ui.components.rememberGlassBackdrop
import com.steamtracker.ui.components.popupGlass
import com.steamtracker.ui.components.AlertPreviewCard
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.mutableStateOf
import com.steamtracker.ui.components.AppDropdownMenu
import com.steamtracker.ui.components.AlertAction
import com.steamtracker.ui.components.IOSAlert
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.steamtracker.data.local.Game
import com.steamtracker.data.local.cardGame
import com.steamtracker.data.local.isPerfect
import com.steamtracker.data.local.progress
import com.steamtracker.data.settings.NavTune
import com.steamtracker.ui.screens.library.NextUpCard
import com.steamtracker.data.settings.TuneSection
import com.steamtracker.data.settings.TuneSpec
import com.steamtracker.data.settings.TuneSpecs
import com.steamtracker.data.settings.summary
import com.steamtracker.ui.appContainer
import com.steamtracker.ui.components.AppButton
import com.steamtracker.ui.components.ButtonVariant
import com.steamtracker.ui.components.GlassIconButton
import com.steamtracker.ui.components.Group
import com.steamtracker.ui.components.GroupDivider
import com.steamtracker.ui.components.GroupFooter
import com.steamtracker.ui.components.LargeTitle
import com.steamtracker.ui.components.LocalGlassBackdrop
import com.steamtracker.ui.components.ForceTopBlur
import com.steamtracker.ui.components.FloatingButtons
import com.steamtracker.ui.components.Ui
import com.steamtracker.ui.theme.AppTheme
import kotlin.math.roundToInt

/**
 * Settings › Navigation bar (as in Agricompte): sliders with a live preview (the tab bar stays on screen
 * over coloured tiles), glass presets, the values as text to copy and send, and a reset.
 * Dark and light mode keep separate values; this edits the mode the phone is in now.
 */
@Composable
fun NavBarSettingsScreen(onBack: () -> Unit) {
    val c = AppTheme.colors
    val store = appContainer().navTune
    val isDark = c.isDark
    val tune by store.flow(isDark).collectAsState()
    val haptic = com.steamtracker.ui.feel.haptics()
    val clipboard = LocalClipboardManager.current
    val summary = tune.summary(isDark)

    val scroll = rememberScrollState()

    // The Next up card preview pins to the top while its sliders are on screen, so every value can be seen live.
    val games by appContainer().repository.observeLibrary().collectAsState(initial = emptyList())
    val nextUp = games.cardGame(null)
    val density = LocalDensity.current
    // Pinned previews sit under the floating back button: status bar + 8 + 44 (button) + 8.
    val pinTop = with(density) { WindowInsets.statusBars.asPaddingValues().calculateTopPadding().toPx() + 60.dp.toPx() }
    val gap = with(density) { 24.dp.toPx() }
    val cardPx = with(density) { tune.cardHeight.dp.toPx() }
    val buttonsPx = with(density) { (tune.roundSize + tune.pillHeight + 12f).dp.toPx() }
    var cardTop by remember { mutableFloatStateOf(Float.MAX_VALUE) }
    var cardEnd by remember { mutableFloatStateOf(Float.MAX_VALUE) }
    var buttonsTop by remember { mutableFloatStateOf(Float.MAX_VALUE) }
    var buttonsEnd by remember { mutableFloatStateOf(Float.MAX_VALUE) }
    val pinCard = nextUp != null && cardTop < pinTop && cardEnd > pinTop + cardPx + gap
    val pinButtons = buttonsTop < pinTop && buttonsEnd > pinTop + buttonsPx + gap
    // Live preview: the top blur stays on here, whatever the scroll position (off while a preview is pinned over it).
    ForceTopBlur(on = !pinCard && !pinButtons)
    // Floating back button, and the pinned previews under it. They are drawn above the page, so the
    // round buttons there show the real liquid glass.
    FloatingButtons(
        left = { GlassIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onBack) },
        below = {
            Box(Modifier.padding(horizontal = Ui.ScreenPadding)) {
                AnimatedVisibility(pinCard, enter = fadeIn() + slideInVertically { -it / 3 }, exit = fadeOut() + slideOutVertically { -it / 3 }) {
                    Box(Modifier.shadow(18.dp, RoundedCornerShape(tune.cardRadius.dp))) { if (nextUp != null) NextUpCard(nextUp, onClick = {}) }
                }
                AnimatedVisibility(pinButtons, enter = fadeIn() + slideInVertically { -it / 3 }, exit = fadeOut() + slideOutVertically { -it / 3 }) {
                    ButtonsPreview()
                }
            }
        },
    )

    Box(Modifier.fillMaxSize()) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            .statusBarsPadding()
            .padding(horizontal = Ui.ScreenPadding)
            .padding(top = 60.dp, bottom = Ui.TabBarSpace + 40.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        LargeTitle("Glass & blur", subtitle = "Changes show live on the tab bar and the top blur.")

        GlassStatus()

        // Coloured tiles: scroll them under the bar or the top blur to see the glass bend and the blur.
        PreviewTiles()

        // Presets as picture cards: each draws a real glass capsule with that preset over colourful tiles.
        Group(title = "Presets", footer = "Presets change only the liquid glass, not sizes or colours.") {
            Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PresetNames.forEach { (key, label, note) ->
                    val values = NavTune.Presets[key] ?: return@forEach
                    PresetCard(label, note, tune.with(values), Modifier.weight(1f)) { haptic.tick(); store.set(isDark, values) }
                }
            }
        }

        val uiPrefs = appContainer().uiPrefs
        val advanced by uiPrefs.advanced.collectAsState()
        Group(footer = if (advanced) "Every option is shown." else "Only the main options are shown. Turn this on to fine-tune everything.") {
            ListRow(
                title = "Show all options",
                trailing = { com.steamtracker.ui.components.AppSwitch(checked = advanced, onCheckedChange = { uiPrefs.setAdvanced(it) }) },
                chevron = false,
            )
        }

        TuneSection.entries.forEach { section ->
            if (section == TuneSection.Top) PreviewTiles()
            if (section == TuneSection.Popups) PopupsPreview()
            if (section == TuneSection.Buttons) {
                Box(Modifier.onGloballyPositioned { buttonsTop = it.positionInRoot().y }) { ButtonsPreview() }
            }
            if (section == TuneSection.Card) {
                Box(Modifier.onGloballyPositioned { cardTop = it.positionInRoot().y }) { CardPreview(nextUp) }
            }
            Group(
                modifier = when (section) {
                    TuneSection.Card -> Modifier.onGloballyPositioned { cardEnd = it.positionInRoot().y + it.size.height }
                    TuneSection.Buttons -> Modifier.onGloballyPositioned { buttonsEnd = it.positionInRoot().y + it.size.height }
                    else -> Modifier
                },
                title = com.steamtracker.ui.i18n.tr(section.title),
                footer = when (section) {
                    TuneSection.Glass -> "Liquid glass needs Android 13 or newer."
                    TuneSection.Popups -> "The preview above changes live as you move the sliders; the buttons open a real menu and alert. Liquid glass needs Android 13 or newer; otherwise menus use the opacity, corners, border and shadow values."
                    TuneSection.Buttons -> "The preview pins at the top while you scroll these sliders; there the round buttons show the real liquid glass (Android 13+). Round buttons: search and back. Pill buttons: Sync now, Copy values, Reset… Menus: the All games and sort menus on Library."
                    TuneSection.Card -> "The card is a live preview of your Next up game. It stays pinned at the top while you scroll these sliders."
                    TuneSection.Top -> "On this screen the top blur is always on, so you can see changes. Elsewhere it appears after scrolling. The blur needs Android 13 or newer."
                    else -> null
                },
            ) {
                val specs = TuneSpecs.filter { it.section == section && (advanced || it.key in TuneBasicKeys) }
                specs.forEachIndexed { i, spec ->
                    TuneSlider(spec, tune.get(spec.key)) { store.set(isDark, mapOf(spec.key to it)) }
                    if (i < specs.lastIndex) GroupDivider(16.dp)
                }
            }
        }

        Group(title = "Values", footer = "Send me these values and I'll make them the defaults.") {
            SelectionContainer {
                Text(
                    summary,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = c.text,
                    modifier = Modifier.padding(16.dp),
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AppButton("Copy values", { clipboard.setText(AnnotatedString(summary)) }, icon = Icons.Rounded.Share, modifier = Modifier.weight(1f))
            AppButton("Reset", { store.reset(isDark) }, variant = ButtonVariant.Gray, icon = Icons.Rounded.Refresh, modifier = Modifier.weight(1f))
        }
        GroupFooter(
            (if (isDark) "Dark mode" else "Light mode") + " · dark and light mode keep separate settings.",
            Modifier.fillMaxWidth(),
        )
    }
    }
}

/** Live preview of the Library's Next up card, with the user's own Next up game. */
@Composable
private fun CardPreview(game: Game?) {
    if (game != null) NextUpCard(game, onClick = {})
    else GroupFooter("Sync your library to preview the card: it shows the started game closest to 100%.")
}

/** Opens a real menu and a real alert with the current Menus & alerts values. */
@Composable
private fun PopupsPreview() {
    val c = AppTheme.colors
    var menu by remember { mutableStateOf(false) }
    var alert by remember { mutableStateOf(false) }
    // Live preview: an alert and a menu over a game's art, redrawn as you move the sliders below.
    val container = appContainer()
    val tune = container.navTune.flow(c.isDark).collectAsState().value
    val games by remember { container.repository.observeLibrary() }.collectAsState(initial = emptyList())
    val backdrop = rememberGlassBackdrop()
    Box(Modifier.fillMaxWidth().height(400.dp).clip(RoundedCornerShape(com.steamtracker.ui.components.Ui.Radius.l))) {
        Box(Modifier.matchParentSize().glassBackdropSource(backdrop)) {
            // What menus usually open over: your game list.
            Column(Modifier.matchParentSize().background(c.bg).padding(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                games.take(5).forEach { g ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        com.steamtracker.ui.components.SteamImage(g.headerUrl, null, Modifier.width(120.dp).height(56.dp), shape = RoundedCornerShape(com.steamtracker.ui.components.Ui.Radius.s))
                        Column {
                            Text(g.name, style = AppTheme.type.headline, color = c.text, maxLines = 1)
                            Text("${g.unlockedAchievements} of ${g.totalAchievements}", style = AppTheme.type.footnote, color = c.muted)
                        }
                    }
                }
            }
        }
        // Menu sample (top left): the same panel and items as the real menu.
        GlassMenuPanel(backdrop, Modifier.padding(start = 20.dp, top = 30.dp), animate = false) {
            listOf("All games", "In progress", "Perfect", "Not started").forEach {
                DropdownMenuItem(text = { Text(com.steamtracker.ui.i18n.tr(it), color = c.text) }, onClick = {})
            }
        }
        // Alert sample (bottom)
        AlertPreviewCard(backdrop, Modifier.align(Alignment.BottomCenter).padding(horizontal = 30.dp, vertical = 16.dp))
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.weight(1f)) {
            AppButton("Open menu", { menu = true }, variant = ButtonVariant.Tinted, modifier = Modifier.fillMaxWidth())
            AppDropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                listOf("All games", "In progress", "Perfect", "Not started").forEach {
                    DropdownMenuItem(text = { Text(it, color = c.text) }, onClick = { menu = false })
                }
            }
        }
        AppButton("Show alert", { alert = true }, variant = ButtonVariant.Gray, modifier = Modifier.weight(1f))
    }
    if (alert) {
        IOSAlert(
            title = "Liquid glass alert",
            message = "This is how alerts look with your current values.",
            actions = listOf(AlertAction("Cancel") { alert = false }, AlertAction("OK", primary = true) { alert = false }),
            onDismiss = { alert = false },
        )
    }
}

/** Real buttons and a menu, drawn with the current Buttons values. */
@Composable
private fun ButtonsPreview() {
    val c = AppTheme.colors
    var menu by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GlassIconButton(Icons.Rounded.Search, "Search (preview)", {})
            GlassIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back (preview)", {})
            Box {
                AppButton("Recently played", { menu = true }, variant = ButtonVariant.Tinted, large = false)
                AppDropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    listOf("Recently played", "Progress", "Recent unlocks", "Name").forEach {
                        DropdownMenuItem(text = { Text(it, color = c.text) }, onClick = { menu = false })
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AppButton("Sync now", {}, icon = Icons.Rounded.Refresh, modifier = Modifier.weight(1f))
            AppButton("Reset", {}, variant = ButtonVariant.Gray, modifier = Modifier.weight(1f))
        }
    }
}

/** A strip of bright colours, easy to read through the glass and the blur. */
@Composable
private fun PreviewTiles() {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(0xFF0A84FF, 0xFF30D158, 0xFFFF9F0A, 0xFFFF453A, 0xFFBF5AF2, 0xFFFFD60A).forEach {
            Box(Modifier.weight(1f).height(44.dp).clip(CircleShape).background(Color(it)))
        }
    }
}

@Composable
private fun TuneSlider(spec: TuneSpec, value: Float, onChange: (Float) -> Unit) {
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

/** Whether liquid glass is on, with the Android version, so a problem can be reported. */
@Composable
private fun GlassStatus() {
    val c = AppTheme.colors
    val on = LocalGlassBackdrop.current != null
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(com.steamtracker.ui.components.Ui.Radius.m)).background(c.surface).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(if (on) c.success else c.warningFill))
        Text(
            (if (on) "Liquid glass is on" else "Liquid glass is off: frosted blur instead") + "\nAndroid API ${Build.VERSION.SDK_INT}",
            style = AppTheme.type.footnote,
            color = c.text,
            textAlign = TextAlign.Start,
        )
    }
}

/** Preset names people understand, with a one-line note. */
private val PresetNames = listOf(
    Triple("Subtle", "Frosted", "Soft, more blur"),
    Triple("Apple", "Clear", "Like iOS 26"),
    Triple("Strong", "Bold", "Big bend, rainbow edge"),
)

/** The options shown when "Show all options" is off. */
private val TuneBasicKeys = setOf(
    "refraction", "bezel", "glassBlur", "tint", "shadow", "width", "height", "bottom",
    "topBlur", "showAt", "panelTint", "roundGlass", "menuGlass", "menuTint", "menuBlur", "alertGlass", "alertTint", "alertDim",
)

@Composable
private fun PresetCard(label: String, note: String, look: NavTune, modifier: Modifier, onClick: () -> Unit) {
    val c = AppTheme.colors
    val backdrop = rememberGlassBackdrop()
    Column(
        modifier.clip(RoundedCornerShape(com.steamtracker.ui.components.Ui.Radius.m)).background(c.bg).pressable(onClick = onClick).padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.fillMaxWidth().height(70.dp).clip(RoundedCornerShape(com.steamtracker.ui.components.Ui.Radius.s))) {
            Box(Modifier.matchParentSize().glassBackdropSource(backdrop)) {
                Row(Modifier.matchParentSize()) {
                    listOf(Color(0xFFFF5A5F), Color(0xFFE8B04A), Color(0xFF30D158), Color(0xFF0A84FF), Color(0xFFA77BFF)).forEach {
                        Box(Modifier.weight(1f).fillMaxHeight().background(it))
                    }
                }
            }
            Box(
                Modifier.align(Alignment.Center).fillMaxWidth(0.82f).height(34.dp).clip(RoundedCornerShape(50))
                    .liquidGlass(backdrop, 17.dp, look.glassLook().let { it.copy(bezel = minOf(it.bezel, 17.dp)) })
                    .background((if (c.isDark) Color(0xFF1C1C20) else Color(0xFFF6F8FB)).copy(alpha = look.tint.coerceIn(0f, 1f))),
            )
        }
        Text(com.steamtracker.ui.i18n.tr(label), style = AppTheme.type.headline, color = c.text)
        Text(com.steamtracker.ui.i18n.tr(note), style = AppTheme.type.caption, color = c.muted, maxLines = 1)
    }
}

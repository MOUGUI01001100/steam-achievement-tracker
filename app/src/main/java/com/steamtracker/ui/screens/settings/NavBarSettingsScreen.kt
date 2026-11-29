package com.steamtracker.ui.screens.settings

import android.os.Build
import androidx.compose.foundation.background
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
    val clipboard = LocalClipboardManager.current
    val summary = tune.summary(isDark)

    val scroll = rememberScrollState()
    // Live preview: the top blur stays on here, whatever the scroll position.
    ForceTopBlur()
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            .statusBarsPadding()
            .padding(horizontal = Ui.ScreenPadding)
            .padding(top = 8.dp, bottom = Ui.TabBarSpace + 40.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        GlassIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onBack)
        LargeTitle("Glass & blur", subtitle = "Changes show live on the tab bar and the top blur.")

        GlassStatus()

        // Coloured tiles: scroll them under the bar or the top blur to see the glass bend and the blur.
        PreviewTiles()

        Group(title = "Presets", footer = "Presets change only the liquid glass, not sizes or colours.") {
            Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NavTune.Presets.forEach { (name, values) ->
                    AppButton(
                        name,
                        onClick = { store.set(isDark, values) },
                        variant = if (name == "Apple") ButtonVariant.Primary else ButtonVariant.Gray,
                        large = false,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        TuneSection.entries.forEach { section ->
            if (section == TuneSection.Top) PreviewTiles()
            if (section == TuneSection.Card) CardPreview()
            Group(
                title = section.title,
                footer = when (section) {
                    TuneSection.Glass -> "Liquid glass needs Android 13 or newer."
                    TuneSection.Card -> "The card above is a live preview of your Next up game."
                    TuneSection.Top -> "On this screen the top blur is always on, so you can see changes. Elsewhere it appears after scrolling. The blur needs Android 13 or newer."
                    else -> null
                },
            ) {
                val specs = TuneSpecs.filter { it.section == section }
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

/** Live preview of the Library's Next up card, with the user's own Next up game. */
@Composable
private fun CardPreview() {
    val games by appContainer().repository.observeLibrary().collectAsState(initial = emptyList())
    val game = games
        .filter { it.totalAchievements > 0 && it.unlockedAchievements > 0 && !it.isPerfect }
        .maxWithOrNull(compareBy<Game> { it.progress }.thenBy { it.lastPlayed })
    if (game != null) NextUpCard(game, onClick = {})
    else GroupFooter("Sync your library to preview the card: it shows the started game closest to 100%.")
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
            Text(spec.label, style = AppTheme.type.body, color = c.text, modifier = Modifier.weight(1f))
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
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface).padding(12.dp),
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

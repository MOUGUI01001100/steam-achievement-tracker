package com.steamtracker.ui.screens.library

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.steamtracker.data.local.Game
import com.steamtracker.data.local.headerUrl
import com.steamtracker.data.local.heroUrl
import com.steamtracker.data.local.isPerfect
import com.steamtracker.data.local.progress
import com.steamtracker.ui.appContainer
import com.steamtracker.ui.components.ProgressRing
import com.steamtracker.ui.components.Ui
import com.steamtracker.ui.components.glassBackdropSource
import com.steamtracker.ui.components.glassLook
import com.steamtracker.ui.components.liquidGlass
import com.steamtracker.ui.components.rememberGlassBackdrop
import com.steamtracker.ui.components.squishy
import com.steamtracker.ui.formatPlaytime
import com.steamtracker.ui.theme.AppTheme
import kotlin.math.roundToInt

private val Green = Color(0xFF30D158)
private val SoftGreen = Color(0xFF7CF29C)
private val Gold = Color(0xFFFFC83D)

/**
 * "Next up" card, design C1: the game's key art with a liquid glass panel (name, "40 of 51 · 11 left ·
 * 64 h") and a completion ring. The whole card opens the game. Sizes, corners and the panel's glass
 * come from Settings › Glass & blur (Next up card) and config/remote.json.
 *
 * The panel bends the card's own art: the art is recorded as a small backdrop of its own (the panel is
 * a sibling of it, so it never captures itself).
 */
@Composable
fun NextUpCard(game: Game, onClick: () -> Unit, modifier: Modifier = Modifier, nowPlaying: Boolean = false) {
    val c = AppTheme.colors
    val tune by appContainer().navTune.flow(c.isDark).collectAsState()
    val left = game.totalAchievements - game.unlockedAchievements
    val pct = (game.progress * 100).roundToInt()
    val interaction = remember { MutableInteractionSource() }
    val art = rememberGlassBackdrop()
    val cardShape = RoundedCornerShape(tune.cardRadius.dp)
    val panelShape = RoundedCornerShape(tune.panelRadius.dp)
    // The panel sits on the card's art (always darkened), so it uses the dark glass in light mode too.
    val darkTune by appContainer().navTune.flow(true).collectAsState()
    val panelLook = darkTune.glassLook().copy(
        refraction = tune.panelRefraction.dp,
        bezel = tune.panelBezel.dp,
        blur = tune.panelBlur.dp,
        zoom = 1f,
    )

    Box(
        modifier
            .fillMaxWidth()
            .height(tune.cardHeight.dp)
            .squishy(interaction, scaleTo = 0.98f)
            .clip(cardShape)
            .background(Color(0xFF1C1C1E))
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
    ) {
        // The art (recorded for the panel's glass). Header image underneath, wider library hero over it.
        Box(Modifier.fillMaxSize().glassBackdropSource(art)) {
            // artFocus 0 = show the top of the art, 1 = the bottom.
            val focus = BiasAlignment(0f, tune.artFocus.coerceIn(0f, 1f) * 2f - 1f)
            AsyncImage(game.headerUrl, null, contentScale = ContentScale.Crop, alignment = focus, modifier = Modifier.fillMaxSize())
            AsyncImage(game.heroUrl, null, contentScale = ContentScale.Crop, alignment = focus, modifier = Modifier.fillMaxSize())
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.45f to Color.Transparent, 1f to Color.Black.copy(alpha = tune.artDim.coerceIn(0f, 1f)))))
        }

        if (tune.showTag >= 0.5f) {
            Text(
                if (nowPlaying) com.steamtracker.ui.feel.liveLabel("● NOW PLAYING") else "LAST PLAYED",
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.7.sp,
                modifier = Modifier
                    .padding(14.dp)
                    .clip(Ui.Pill)
                    .then(if (tune.tagGlass >= 0.5f) Modifier.liquidGlass(art, 100.dp, panelLook) else Modifier)
                    .background(Color(0xFF16161A).copy(alpha = if (tune.tagGlass >= 0.5f && art != null) tune.panelTint.coerceIn(0f, 1f) else 0.55f))
                    .border(1.dp, Color.White.copy(alpha = 0.18f), Ui.Pill)
                    .padding(horizontal = 11.dp, vertical = 6.dp),
            )
        }

        Row(
            Modifier
                .align(Alignment.BottomCenter)
                .padding(tune.panelMargin.dp)
                .fillMaxWidth()
                .clip(panelShape)
                .liquidGlass(art, tune.panelRadius.dp, panelLook)
                .background(Color(0xFF16161A).copy(alpha = if (art != null) tune.panelTint.coerceIn(0f, 1f) else maxOf(tune.panelTint, 0.7f)))
                .border(
                    1.dp,
                    Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.26f), Color.White.copy(alpha = 0.08f))),
                    panelShape,
                )
                .padding(start = tune.panelPad.dp + 6.dp, end = tune.panelPad.dp, top = tune.panelPad.dp, bottom = tune.panelPad.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    game.name,
                    color = Color.White,
                    fontSize = tune.titleSize.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.3).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    buildAnnotatedString {
                        append("${game.unlockedAchievements} of ${game.totalAchievements} · ")
                        if (game.isPerfect) withStyle(SpanStyle(color = Gold, fontWeight = FontWeight.Bold)) { append("Perfect") }
                        else withStyle(SpanStyle(color = SoftGreen, fontWeight = FontWeight.Bold)) { append("$left left") }
                        if (game.playtimeMinutes > 0) append(" · ${formatPlaytime(game.playtimeMinutes.toLong())}")
                    },
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = tune.subtitleSize.sp,
                    maxLines = 1,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            ProgressRing(
                game.progress,
                size = tune.ringSize.dp,
                stroke = tune.ringStroke.dp,
                color = if (game.isPerfect) Gold else Green,
                track = Color.White.copy(alpha = tune.ringTrack.coerceIn(0f, 1f)),
            ) {
                Text("$pct%", color = Color.White, fontSize = tune.ringText.sp, fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}

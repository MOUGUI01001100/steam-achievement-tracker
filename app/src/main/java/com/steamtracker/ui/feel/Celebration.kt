package com.steamtracker.ui.feel

import com.steamtracker.ui.i18n.tr
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.steamtracker.data.local.headerUrl
import com.steamtracker.ui.appContainer
import com.steamtracker.ui.components.AppButton
import com.steamtracker.ui.components.ButtonVariant
import com.steamtracker.ui.formatPlaytime
import com.steamtracker.ui.screens.library.PerfectBadge
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

private val Confetti = listOf(Color(0xFF1A9FFF), Color(0xFF6FD3FF), Color(0xFFE8B04A), Color(0xFFFFFFFF), Color(0xFF7A5CFF), Color(0xFF30D158))

/** Full-screen "Perfect game" moment the first time a game reaches 100%. */
@Composable
fun CelebrationOverlay() {
    val container = appContainer()
    val pending by container.celebrations.pending.collectAsState()
    val appId = pending.firstOrNull()
    val game by remember(appId) { appId?.let { container.repository.observeGame(it) } ?: kotlinx.coroutines.flow.flowOf(null) }.collectAsState(initial = null)
    AnimatedVisibility(appId != null && game != null, enter = fadeIn(tween(300)), exit = fadeOut(tween(250))) {
        val g = game ?: return@AnimatedVisibility
        val haptic = haptics()
        val badge = remember(g.appId) { Animatable(0f) }
        val fall = remember(g.appId) { Animatable(0f) }
        val ctx = androidx.compose.ui.platform.LocalContext.current
        LaunchedEffect(g.appId) {
            BigHaptics.celebrate(ctx, big = true)
            Chime.play(ctx, big = true)
            launch { badge.animateTo(1f, com.steamtracker.ui.feel.Motion.gentle()) }
            fall.animateTo(1f, tween(3200, easing = LinearEasing))
        }
        val pieces = remember(g.appId) {
            List(90) { Triple(Random.nextFloat(), Random.nextFloat() * 0.6f + 0.4f, Random.nextInt(Confetti.size)) }
        }
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.82f))
                .clickable(remember { MutableInteractionSource() }, indication = null) {},
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val t = fall.value
                pieces.forEachIndexed { i, (x, speed, col) ->
                    val y = (t * speed * 1.4f - 0.15f - (i % 9) * 0.04f) * size.height
                    if (y < -20f || y > size.height + 20f) return@forEachIndexed
                    val px = x * size.width + sin((t * 6 + i) * PI.toFloat()) * 18f
                    rotate(t * 720f * (if (i % 2 == 0) 1 else -1), pivot = androidx.compose.ui.geometry.Offset(px, y)) {
                        drawRect(Confetti[col].copy(alpha = (1.2f - t).coerceIn(0f, 1f)), topLeft = androidx.compose.ui.geometry.Offset(px, y), size = androidx.compose.ui.geometry.Size(10f, 18f))
                    }
                }
            }
            Column(
                Modifier.padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Box(Modifier.graphicsLayer { scaleX = badge.value; scaleY = badge.value; rotationZ = (1f - badge.value) * -40f }) {
                    PerfectBadge(size = 120.dp)
                }
                Text(tr("Perfect game"), style = androidx.compose.ui.text.TextStyle(fontSize = 34.sp, fontWeight = FontWeight.Black), color = Color.White)
                AsyncImage(g.headerUrl, null, modifier = Modifier.fillMaxWidth().aspectRatio(460f / 215f).clip(RoundedCornerShape(com.steamtracker.ui.components.Ui.Radius.m)))
                Text(
                    "${g.name}\nAll ${g.totalAchievements} achievements" + if (g.playtimeMinutes > 0) " · ${formatPlaytime(g.playtimeMinutes.toLong())}" else "",
                    style = androidx.compose.ui.text.TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, lineHeight = 22.sp),
                    color = Color.White.copy(alpha = 0.85f),
                    textAlign = TextAlign.Center,
                )
                val context = androidx.compose.ui.platform.LocalContext.current
                val scope = androidx.compose.runtime.rememberCoroutineScope()
                AppButton("Share", onClick = { scope.launch { runCatching { com.steamtracker.ui.share.ShareCard.shareGame(context, g, 0) } } }, variant = ButtonVariant.Primary, modifier = Modifier.fillMaxWidth())
                AppButton("Done", onClick = { container.celebrations.done(g.appId) }, variant = ButtonVariant.Gray, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

/** Shown once per app start. */
private object LaunchOnce { var done = false }

/**
 * Launch animation: the app's badge sits on the dark screen, gives a small breath, then grows past
 * the edges while fading, revealing the app underneath.
 */
@Composable
fun LaunchReveal() {
    if (LaunchOnce.done) return
    val grow = remember { Animatable(0f) }
    var finished by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    LaunchedEffect(Unit) {
        grow.animateTo(1f, tween(720, easing = androidx.compose.animation.core.FastOutSlowInEasing))
        LaunchOnce.done = true
        finished = true
    }
    if (finished) return
    val bg = com.steamtracker.ui.theme.AppTheme.colors.bg
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = (1f - ((grow.value - 0.45f) / 0.55f)).coerceIn(0f, 1f) }
            .background(bg),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.graphicsLayer {
                val v = grow.value
                // A small breath (shrink), then a big zoom through.
                val k = if (v < 0.3f) 1f - v * 0.33f else 0.9f + (v - 0.3f) * 14f
                scaleX = k
                scaleY = k
                alpha = (1f - ((v - 0.5f) / 0.5f)).coerceIn(0f, 1f)
            },
        ) { PerfectBadge(size = 96.dp) }
    }
}

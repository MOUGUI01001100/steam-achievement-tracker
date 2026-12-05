package com.steamtracker.ui.screens.stats

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.steamtracker.ui.appContainer
import com.steamtracker.ui.components.pressable
import com.steamtracker.ui.i18n.tr
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

private const val SLIDE_MS = 5500

/** True while this slide is the one on screen: its pieces animate in each time it becomes current. */
private val LocalSlideActive = compositionLocalOf { false }

private fun hero(appId: Int) = "https://shared.cloudflare.steamstatic.com/store_item_assets/steam/apps/$appId/library_hero.jpg"
private fun header(appId: Int) = "https://shared.cloudflare.steamstatic.com/store_item_assets/steam/apps/$appId/header.jpg"
private fun capsule(appId: Int) = "https://shared.cloudflare.steamstatic.com/store_item_assets/steam/apps/$appId/library_600x900.jpg"

/**
 * "Your year on Steam" as stories: game art, count-ups and charts on moving colour. Each slide fills
 * its bar and moves on by itself; tap right/left to skip, hold to pause.
 */
@Composable
fun YearReviewDialog(review: YearReview, onClose: () -> Unit) {
    val context = LocalContext.current
    val haptic = com.steamtracker.ui.feel.haptics()
    val container = appContainer()
    val names = remember(review) { mutableStateOf(emptyMap<Int, String>()) }
    LaunchedEffect(review) {
        names.value = container.repository.observeLibrary().first().associate { it.appId to it.name }
    }
    val slides: List<@Composable () -> Unit> = buildList {
        add { IntroSlide(review) }
        if (review.topGames.isNotEmpty()) add { TopGameSlide(review, names.value) }
        if (review.months.any { it.unlocks > 0 }) add { MonthsSlide(review) }
        review.rarest?.let { r -> add { RarestSlide(r) } }
        add { PerfectSlide(review) }
        add { SummarySlide(review, names.value) }
    }
    val pager = rememberPagerState { slides.size }
    val scope = rememberCoroutineScope()
    val fill = remember { Animatable(0f) }
    var paused by remember { mutableStateOf(false) }
    // Keyed on the settled page: the page switch runs in its own coroutine, so it is never cut off
    // halfway (that left two slides on screen).
    LaunchedEffect(pager.settledPage) { fill.snapTo(0f) }
    LaunchedEffect(pager.settledPage, paused) {
        if (paused) return@LaunchedEffect
        fill.animateTo(1f, tween(((1f - fill.value) * SLIDE_MS).toInt().coerceAtLeast(1), easing = LinearEasing))
        val next = pager.settledPage + 1
        if (next < slides.size) scope.launch { pager.animateScrollToPage(next, animationSpec = tween(450, easing = FastOutSlowInEasing)) }
    }
    fun go(d: Int) {
        if (pager.isScrollInProgress) return
        val to = pager.settledPage + d
        when {
            to < 0 -> scope.launch { fill.snapTo(0f) }
            to >= slides.size -> onClose()
            else -> { haptic.tick(); scope.launch { pager.animateScrollToPage(to, animationSpec = tween(380, easing = FastOutSlowInEasing)) } }
        }
    }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(
            Modifier.fillMaxSize().background(Color.Black).pointerInput(slides.size) {
                detectTapGestures(
                    onPress = { paused = true; tryAwaitRelease(); paused = false },
                    onTap = { o -> go(if (o.x < size.width * 0.3f) -1 else 1) },
                )
            },
        ) {
            HorizontalPager(pager, Modifier.fillMaxSize(), beyondViewportPageCount = 1) { i ->
                // Cube-ish turn between slides, like stories.
                val off = (pager.currentPage - i) + pager.currentPageOffsetFraction
                Box(
                    Modifier.fillMaxSize().graphicsLayer {
                        cameraDistance = 14f * density
                        rotationY = (off * -28f).coerceIn(-28f, 28f)
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(if (off > 0) 1f else 0f, 0.5f)
                        alpha = 1f - (kotlin.math.abs(off) * 0.35f).coerceAtMost(0.6f)
                    },
                ) {
                    CompositionLocalProvider(LocalSlideActive provides (pager.settledPage == i)) { slides[i]() }
                }
            }
            // Story bars
            Row(
                Modifier.statusBarsPadding().padding(horizontal = 12.dp, vertical = 10.dp).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                slides.indices.forEach { i ->
                    val f = when { i < pager.settledPage -> 1f; i == pager.settledPage -> fill.value; else -> 0f }
                    Box(Modifier.weight(1f).height(3.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.28f))) {
                        Box(Modifier.fillMaxWidth(f).fillMaxHeight().background(Color.White))
                    }
                }
            }
            Row(
                Modifier.statusBarsPadding().padding(top = 22.dp, start = 16.dp, end = 8.dp).fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(tr("Your year in review") + " · ${review.year}", style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold), color = Color.White.copy(alpha = 0.85f), modifier = Modifier.weight(1f))
                StoryButton(Icons.Rounded.Share, "Share") {
                    val text = "My ${review.year} on Steam: ${review.unlocks} achievements, ${review.rare} rare, ${review.perfectGames.size} perfect games" +
                        (review.topGame?.let { ", most played: ${it.first}" } ?: "") + " · Steam Tracker"
                    val send = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, text)
                    context.startActivity(android.content.Intent.createChooser(send, "Share").addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                }
                StoryButton(Icons.Rounded.Close, "Close", onClose)
            }
        }
    }
}

@Composable
private fun StoryButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Box(Modifier.size(44.dp).clip(CircleShape).pressable(onClickLabel = label, onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, label, tint = Color.White, modifier = Modifier.size(24.dp))
    }
}

// ------------------------------------------------------------------ building blocks

/** Slowly drifting colour blobs (mesh-gradient look). */
@Composable
private fun MeshBackground(colors: List<Color>, modifier: Modifier = Modifier) {
    val t by rememberInfiniteTransition(label = "mesh").animateFloat(0f, (2 * Math.PI).toFloat(), infiniteRepeatable(tween(14000, easing = LinearEasing)), label = "t")
    Canvas(modifier.fillMaxSize().background(colors.last())) {
        val r = size.maxDimension * 0.75f
        colors.dropLast(1).forEachIndexed { i, c ->
            val a = t + i * 2.1f
            val center = Offset(size.width * (0.5f + 0.35f * cos(a)), size.height * (0.35f + 0.3f * sin(a * 0.8f + i)))
            drawCircle(Brush.radialGradient(listOf(c.copy(alpha = 0.85f), Color.Transparent), center, r), r, center)
        }
    }
}

/** Fades and lifts in [delayMs] after the slide becomes current. */
@Composable
private fun Enter(delayMs: Int, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val active = LocalSlideActive.current
    val v = remember { Animatable(0f) }
    val lift = with(LocalDensity.current) { 28.dp.toPx() }
    LaunchedEffect(active) {
        if (active) { v.snapTo(0f); delay(delayMs.toLong()); v.animateTo(1f, com.steamtracker.ui.feel.Motion.normal()) } else v.snapTo(0f)
    }
    Box(modifier.graphicsLayer { alpha = v.value.coerceIn(0f, 1f); translationY = (1f - v.value) * lift; scaleX = 0.94f + 0.06f * v.value; scaleY = scaleX }) { content() }
}

/** A number that counts up from 0 when the slide appears. */
@Composable
private fun CountUp(target: Int, style: TextStyle, delayMs: Int = 200, suffix: String = "") {
    val active = LocalSlideActive.current
    val v = remember { Animatable(0f) }
    LaunchedEffect(active, target) {
        if (active) { v.snapTo(0f); delay(delayMs.toLong()); v.animateTo(target.toFloat(), tween(1300, easing = FastOutSlowInEasing)) }
    }
    Text("%,d".format(v.value.toInt()) + suffix, style = style, color = Color.White, textAlign = TextAlign.Center)
}

@Composable
private fun Kicker(text: String) = Text(tr(text).uppercase(), style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp), color = Color.White.copy(alpha = 0.75f), textAlign = TextAlign.Center)

@Composable
private fun Headline(text: String, size: Int = 34) = Text(text, style = TextStyle(fontSize = size.sp, fontWeight = FontWeight.Black, lineHeight = (size * 1.08).sp, letterSpacing = (-0.5).sp), color = Color.White, textAlign = TextAlign.Center, maxLines = 3, overflow = TextOverflow.Ellipsis)

@Composable
private fun Sub(text: String) = Text(text, style = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.Medium), color = Color.White.copy(alpha = 0.8f), textAlign = TextAlign.Center)

@Composable
private fun SlideColumn(content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 28.dp).padding(top = 70.dp, bottom = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
    ) { content() }
}

/** Game art with the store header underneath (not every game has a hero picture). */
@Composable
private fun GameArt(appId: Int, modifier: Modifier, tall: Boolean = false) {
    Box(modifier) {
        AsyncImage(header(appId), null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
        AsyncImage(if (tall) capsule(appId) else hero(appId), null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
    }
}

// ------------------------------------------------------------------ slides

@Composable
private fun IntroSlide(r: YearReview) {
    Box(Modifier.fillMaxSize()) {
        MeshBackground(listOf(Color(0xFF7B2BFF), Color(0xFFFF2D87), Color(0xFF1A9FFF), Color(0xFF0B0620)))
        // Drifting wall of this year's games, faded into the colour.
        if (r.topGames.isNotEmpty()) {
            val drift by rememberInfiniteTransition(label = "wall").animateFloat(0f, 1f, infiniteRepeatable(tween(20000, easing = LinearEasing), RepeatMode.Reverse), label = "d")
            Row(
                Modifier.fillMaxSize().graphicsLayer { rotationZ = -12f; scaleX = 1.5f; scaleY = 1.5f; translationY = -200f + drift * 160f; alpha = 0.32f },
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                (0 until 4).forEach { col ->
                    Column(Modifier.weight(1f).graphicsLayer { translationY = if (col % 2 == 0) 0f else 120f }, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        (0 until 5).forEach { row ->
                            val id = r.topGames[(col * 5 + row) % r.topGames.size].first
                            GameArt(id, Modifier.fillMaxWidth().aspectRatio(2f / 3f).clip(RoundedCornerShape(10.dp)), tall = true)
                        }
                    }
                }
            }
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0x660B0620), Color(0xEE0B0620)))))
        }
        SlideColumn {
            Enter(0) { Kicker("Your year on Steam") }
            Enter(150) {
                Text(
                    "${r.year}",
                    style = TextStyle(
                        fontSize = 96.sp, fontWeight = FontWeight.Black, letterSpacing = (-3).sp,
                        brush = Brush.linearGradient(listOf(Color(0xFFFFD36E), Color(0xFFFF5FA2), Color(0xFF8C7CFF))),
                    ),
                )
            }
            Spacer(Modifier.height(10.dp))
            Enter(450) { CountUp(r.unlocks, TextStyle(fontSize = 64.sp, fontWeight = FontWeight.Black, letterSpacing = (-1).sp), 500) }
            Enter(550) { Sub(tr("achievements unlocked")) }
            Enter(800) { Sub("${tr("across")} ${r.gamesPlayed} ${tr("games")}") }
        }
    }
}

@Composable
private fun TopGameSlide(r: YearReview, names: Map<Int, String>) {
    val (appId, count) = r.topGames.first()
    val name = names[appId] ?: r.topGame?.first.orEmpty()
    val share = if (r.unlocks > 0) count * 100 / r.unlocks else 0
    val zoom by rememberInfiniteTransition(label = "kb").animateFloat(1.05f, 1.2f, infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Reverse), label = "z")
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        GameArt(appId, Modifier.fillMaxSize().graphicsLayer { scaleX = zoom; scaleY = zoom }.blur(2.dp))
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color(0x55000000), 0.45f to Color(0x99000000), 1f to Color(0xF2000000))))
        SlideColumn {
            Enter(0) { Kicker("Your game of the year") }
            Enter(200) {
                GameArt(
                    appId,
                    Modifier.width(190.dp).aspectRatio(2f / 3f)
                        .shadow(30.dp, RoundedCornerShape(18.dp), ambientColor = Color.Black, spotColor = Color.Black)
                        .clip(RoundedCornerShape(18.dp))
                        .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(18.dp)),
                    tall = true,
                )
            }
            Spacer(Modifier.height(6.dp))
            Enter(450) { Headline(name, 30) }
            Enter(650) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CountUp(count, TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold), 650)
                    Sub(tr("achievements"))
                }
            }
            Enter(850) { Pill("$share% ${tr("of your year")}") }
        }
    }
}

@Composable
private fun Pill(text: String) {
    Text(
        text,
        style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
        color = Color.White,
        modifier = Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.16f)).border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape).padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

@Composable
private fun MonthsSlide(r: YearReview) {
    val best = r.months.withIndex().maxByOrNull { it.value.unlocks }
    val max = (best?.value?.unlocks ?: 1).coerceAtLeast(1)
    val active = LocalSlideActive.current
    val grow = remember { Animatable(0f) }
    LaunchedEffect(active) { if (active) { grow.snapTo(0f); delay(350); grow.animateTo(1f, tween(1200, easing = FastOutSlowInEasing)) } }
    Box(Modifier.fillMaxSize()) {
        MeshBackground(listOf(Color(0xFFFF375F), Color(0xFFFF9F0A), Color(0xFF5E2BFF), Color(0xFF14040C)))
        SlideColumn {
            Enter(0) { Kicker("Your best month") }
            Enter(150) { Headline(tr(best?.value?.label ?: ""), 52) }
            Enter(300) { Sub("${best?.value?.unlocks ?: 0} ${tr("achievements")}") }
            Spacer(Modifier.height(18.dp))
            Row(
                Modifier.fillMaxWidth().height(220.dp).clip(RoundedCornerShape(24.dp)).background(Color.White.copy(alpha = 0.1f)).border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(24.dp)).padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                r.months.forEachIndexed { i, m ->
                    val isBest = i == best?.index
                    val local = ((grow.value * 12f) - i * 0.5f).coerceIn(0f, 1f)
                    Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                        if (isBest && local > 0.95f) Text("${m.unlocks}", style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold), color = Color.White)
                        Box(
                            Modifier.fillMaxWidth().fillMaxHeight((m.unlocks.toFloat() / max * 0.82f * local).coerceAtLeast(0.02f))
                                .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                .background(if (isBest) Brush.verticalGradient(listOf(Color(0xFFFFE27A), Color(0xFFFF9F0A))) else Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.65f), Color.White.copy(alpha = 0.3f)))),
                        )
                        Text(m.label.take(1), style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.SemiBold), color = Color.White.copy(alpha = if (isBest) 1f else 0.6f), modifier = Modifier.padding(top = 4.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun RarestSlide(a: com.steamtracker.data.local.AchievementWithGame) {
    val pulse by rememberInfiniteTransition(label = "glow").animateFloat(0.85f, 1.15f, infiniteRepeatable(tween(1600, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "p")
    val spin by rememberInfiniteTransition(label = "rays").animateFloat(0f, 360f, infiniteRepeatable(tween(24000, easing = LinearEasing)), label = "s")
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF3A2606), Color(0xFF120B02))))) {
        GameArt(a.appId, Modifier.fillMaxSize().blur(40.dp).graphicsLayer { alpha = 0.35f })
        SlideColumn {
            Enter(0) { Kicker("Your rarest unlock") }
            Enter(200) {
                Box(Modifier.size(220.dp), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize().graphicsLayer { rotationZ = spin; scaleX = pulse; scaleY = pulse }) {
                        val c = center
                        for (k in 0 until 16) {
                            val ang = Math.toRadians(k * 22.5).toFloat()
                            drawLine(Color(0x55FFD36E), c, Offset(c.x + cos(ang) * size.minDimension / 2, c.y + sin(ang) * size.minDimension / 2), strokeWidth = 10f)
                        }
                        drawCircle(Brush.radialGradient(listOf(Color(0xAAFFC94A), Color.Transparent)), size.minDimension / 2.2f)
                    }
                    AsyncImage(
                        a.iconUrl, a.displayName,
                        Modifier.size(116.dp).shadow(24.dp, RoundedCornerShape(26.dp), spotColor = Color(0xFFFFC94A)).clip(RoundedCornerShape(26.dp))
                            .border(2.dp, Brush.linearGradient(listOf(Color(0xFFFFF1B8), Color(0xFFE8A93A))), RoundedCornerShape(26.dp)),
                    )
                }
            }
            Enter(450) { Headline(a.displayName, 30) }
            Enter(600) { Sub(a.gameName) }
            Enter(800) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(tr("Only") + " ", style = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold), color = Color(0xFFFFE2A0))
                    Text("%.1f%%".format(a.globalPercent), style = TextStyle(fontSize = 40.sp, fontWeight = FontWeight.Black), color = Color(0xFFFFD36E))
                }
            }
            Enter(900) { Sub(tr("of players have it")) }
        }
    }
}

@Composable
private fun PerfectSlide(r: YearReview) {
    val games = r.perfectGames.sortedByDescending { it.lastUnlockTime }
    Box(Modifier.fillMaxSize()) {
        MeshBackground(listOf(Color(0xFF1A9FFF), Color(0xFF30D158), Color(0xFF5E5CE6), Color(0xFF031322)))
        SlideColumn {
            Enter(0) { Kicker("Perfect games") }
            Enter(150) { CountUp(games.size, TextStyle(fontSize = 96.sp, fontWeight = FontWeight.Black, letterSpacing = (-2).sp), 300) }
            Enter(300) { Sub(if (games.isEmpty()) tr("Your first one is waiting") else tr("games finished at 100%")) }
            if (games.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                // A fanned hand of covers.
                Box(Modifier.fillMaxWidth().height(230.dp), contentAlignment = Alignment.Center) {
                    val shown = games.take(5)
                    shown.forEachIndexed { i, g ->
                        val mid = (shown.size - 1) / 2f
                        Enter(450 + i * 110, Modifier.graphicsLayer { rotationZ = (i - mid) * 9f; translationX = (i - mid) * 62.dp.toPx(); translationY = kotlin.math.abs(i - mid) * 14.dp.toPx() }) {
                            Box {
                                GameArt(g.appId, Modifier.width(118.dp).aspectRatio(2f / 3f).shadow(18.dp, RoundedCornerShape(14.dp)).clip(RoundedCornerShape(14.dp)), tall = true)
                                Box(Modifier.align(Alignment.TopEnd).padding(6.dp).size(26.dp).clip(CircleShape).background(Color(0xFFFFC94A)), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.Star, null, tint = Color.White, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SummarySlide(r: YearReview, names: Map<Int, String>) {
    Box(Modifier.fillMaxSize()) {
        MeshBackground(listOf(Color(0xFF5E2BFF), Color(0xFF0A84FF), Color(0xFFFF2D87), Color(0xFF07051A)))
        SlideColumn {
            Enter(0) { Kicker("That was your") }
            Enter(120) { Headline("${r.year}", 64) }
            Spacer(Modifier.height(6.dp))
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Color.White.copy(alpha = 0.12f)).border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(28.dp)).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                r.topGames.firstOrNull()?.let { (id, n) ->
                    Enter(250) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            GameArt(id, Modifier.width(96.dp).aspectRatio(16f / 9f).clip(RoundedCornerShape(10.dp)))
                            Column(Modifier.weight(1f)) {
                                Text(tr("Game of the year"), style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold), color = Color.White.copy(alpha = 0.7f))
                                Text(names[id] ?: r.topGame?.first.orEmpty(), style = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.Bold), color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Enter(380, Modifier.weight(1f)) { Stat("${r.unlocks}", "Achievements") }
                    Enter(460, Modifier.weight(1f)) { Stat("${r.gamesPlayed}", "Games") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Enter(540, Modifier.weight(1f)) { Stat("${r.perfectGames.size}", "Perfect") }
                    Enter(620, Modifier.weight(1f)) { Stat("${r.rare}", "Rare") }
                }
            }
            Enter(800) { Sub(tr("Tap share to show your friends")) }
        }
    }
}

@Composable
private fun Stat(value: String, label: String) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color.White.copy(alpha = 0.1f)).padding(14.dp)) {
        Text(value, style = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.Black), color = Color.White)
        Text(tr(label), style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium), color = Color.White.copy(alpha = 0.7f))
    }
}

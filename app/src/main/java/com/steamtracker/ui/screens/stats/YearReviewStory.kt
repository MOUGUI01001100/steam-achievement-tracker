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
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.draw.drawWithContent
import com.steamtracker.ui.components.glassBackdropSource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.clipRect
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
import com.steamtracker.ui.components.liquidGlass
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
    val hours = remember(review) { mutableStateOf(emptyMap<Int, Int>()) }
    LaunchedEffect(review) {
        val lib = container.repository.observeLibrary().first()
        names.value = lib.associate { it.appId to it.name }
        hours.value = lib.associate { it.appId to (it.playtimeMinutes / 60).toInt() }
    }
    val slides: List<@Composable () -> Unit> = buildList {
        add { IntroSlide(review) }
        if (review.topGames.isNotEmpty()) add { TopGameSlide(review, names.value, hours.value) }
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


/** Liquid glass over [backdrop] with a dark tint so the text on it always reads (plain dark glass on Android 12). */
@Composable
private fun Modifier.storyGlass(backdrop: com.steamtracker.ui.components.GlassBackdrop?, radius: androidx.compose.ui.unit.Dp): Modifier {
    val shape = RoundedCornerShape(radius)
    val glass = backdrop != null && com.steamtracker.ui.components.liquidGlassSupported
    return this
        .shadow(30.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
        .then(if (glass) Modifier.liquidGlass(backdrop, radius, com.steamtracker.ui.components.GlassLook.Dark.copy(blur = 22.dp, refraction = 28.dp, bezel = 18.dp, zoom = 1f)) else Modifier)
        .clip(shape)
        .background(Color(0xFF101018).copy(alpha = if (glass) 0.42f else 0.82f))
        .background(Brush.verticalGradient(0f to Color.White.copy(alpha = 0.12f), 0.5f to Color.White.copy(alpha = 0.02f), 1f to Color.Transparent))
        .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.38f), Color.White.copy(alpha = 0.08f))), shape)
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
private fun TopGameSlide(r: YearReview, names: Map<Int, String>, hours: Map<Int, Int>) {
    val (appId, count) = r.topGames.first()
    val name = names[appId] ?: r.topGame?.first.orEmpty()
    val share = if (r.unlocks > 0) count * 100f / r.unlocks else 0f
    val anim = rememberInfiniteTransition(label = "goty")
    val zoom by anim.animateFloat(1.08f, 1.22f, infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Reverse), label = "z")
    val shine by anim.animateFloat(-1f, 2f, infiniteRepeatable(tween(3200, easing = FastOutSlowInEasing)), label = "shine")
    val backdrop = com.steamtracker.ui.components.rememberGlassBackdrop()
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        Box(Modifier.fillMaxSize().glassBackdropSource(backdrop)) {
            GameArt(appId, Modifier.fillMaxSize().graphicsLayer { scaleX = zoom; scaleY = zoom }.blur(18.dp))
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color(0x66000000), 0.5f to Color(0x80000000), 1f to Color(0xE6000000))))
        }
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 24.dp).padding(top = 84.dp, bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.weight(0.5f))
            Enter(0) { Kicker("Your game of the year") }
            Spacer(Modifier.height(18.dp))
            Enter(200) {
                Box(contentAlignment = Alignment.TopCenter) {
                    val shape = RoundedCornerShape(20.dp)
                    Box(
                        Modifier.width(176.dp).aspectRatio(2f / 3f)
                            .shadow(36.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
                            .clip(shape).border(1.dp, Color.White.copy(alpha = 0.28f), shape),
                    ) {
                        GameArt(appId, Modifier.matchParentSize(), tall = true)
                        // A light sweep across the cover, like a new card.
                        Box(
                            Modifier.matchParentSize().drawWithContent {
                                drawContent()
                                val x = size.width * shine
                                drawRect(Brush.linearGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.28f), Color.Transparent), start = Offset(x - size.width * 0.4f, 0f), end = Offset(x, size.height)))
                            },
                        )
                    }
                    // Gold badge on top of the cover.
                    Row(
                        Modifier.offset(y = (-14).dp).shadow(10.dp, CircleShape).clip(CircleShape)
                            .background(Brush.linearGradient(listOf(Color(0xFFFFE9A0), Color(0xFFE3A21A))))
                            .padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(Icons.Rounded.Star, null, tint = Color(0xFF4A3000), modifier = Modifier.size(13.dp))
                        Text("GOTY ${r.year}", style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Black, letterSpacing = 0.6.sp), color = Color(0xFF4A3000))
                    }
                }
            }
            Spacer(Modifier.height(22.dp))
            Enter(400) { Headline(name, 26) }
            Spacer(Modifier.height(20.dp))
            Enter(600) {
                Row(Modifier.fillMaxWidth().storyGlass(backdrop, 26.dp).padding(vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    GotyStat(Modifier.weight(1f), "achievements") { CountUp(count, TextStyle(fontSize = 26.sp, fontWeight = FontWeight.Black), 700) }
                    Box(Modifier.width(0.5.dp).height(40.dp).background(Color.White.copy(alpha = 0.2f)))
                    GotyStat(Modifier.weight(1f), "of your year") {
                        Box(contentAlignment = Alignment.Center) {
                            Canvas(Modifier.size(44.dp)) {
                                val st = androidx.compose.ui.graphics.drawscope.Stroke(5.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
                                drawArc(Color.White.copy(alpha = 0.18f), 0f, 360f, false, style = st)
                                drawArc(Color(0xFFFFD36E), -90f, 360f * share / 100f, false, style = st)
                            }
                            Text("${share.toInt()}%", style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Black), color = Color.White)
                        }
                    }
                    hours[appId]?.takeIf { it > 0 }?.let { h ->
                        Box(Modifier.width(0.5.dp).height(40.dp).background(Color.White.copy(alpha = 0.2f)))
                        GotyStat(Modifier.weight(1f), "hours") { CountUp(h, TextStyle(fontSize = 26.sp, fontWeight = FontWeight.Black), 800) }
                    }
                }
            }
            Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun GotyStat(modifier: Modifier, label: String, value: @Composable () -> Unit) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.height(44.dp), contentAlignment = Alignment.Center) { value() }
        Text(tr(label), style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold), color = Color.White.copy(alpha = 0.7f))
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

/** Best month as a peak (owner's pick "Peak F · Mono"): this year's line over last year's dashed one. */
@Composable
private fun MonthsSlide(r: YearReview) {
    val counts = r.months.map { it.unlocks }
    val last = r.lastYearMonths.takeIf { it.size == 12 && it.any { v -> v > 0 } }
    val bestIdx = counts.indices.maxByOrNull { counts[it] } ?: 0
    val best = counts.getOrElse(bestIdx) { 0 }
    val lastBest = last?.maxOrNull() ?: 0
    val top = maxOf(best, lastBest, 1).toFloat()
    val active = LocalSlideActive.current
    val draw = remember { Animatable(0f) }
    LaunchedEffect(active) { if (active) { draw.snapTo(0f); delay(350); draw.animateTo(1f, tween(1800, easing = FastOutSlowInEasing)) } }
    val sub = when {
        lastBest > 0 && best > lastBest -> "$best ${tr("achievements")}, " + (if (best >= lastBest * 2) "${best / lastBest}×" else String.format(java.util.Locale.US, "%.1f×", best.toFloat() / lastBest)) + " ${tr("your best of")} ${r.year - 1}"
        lastBest > 0 -> "$best ${tr("achievements")} · ${tr("your best of")} ${r.year - 1}: $lastBest"
        else -> "$best ${tr("achievements")}, ${tr("your highest month")}"
    }
    val density = LocalDensity.current
    Box(Modifier.fillMaxSize()) {
        MeshBackground(listOf(Color(0xFF3A3A3C), Color(0xFF1C1C1E), Color(0xFF2C2C2E), Color(0xFF050505)))
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 24.dp).padding(top = 90.dp, bottom = 40.dp)) {
            Enter(0) { Text(tr("Your peak").uppercase(), style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp), color = Color.White.copy(alpha = 0.6f)) }
            Enter(150) { Text(tr(r.months.getOrNull(bestIdx)?.label ?: ""), style = TextStyle(fontSize = 54.sp, fontWeight = FontWeight.Black, letterSpacing = (-1).sp), color = Color.White) }
            Enter(300) { Text(sub, style = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.Medium), color = Color.White.copy(alpha = 0.8f)) }
            Spacer(Modifier.weight(0.45f))
            Canvas(Modifier.fillMaxWidth().height(280.dp)) {
                val w = size.width
                // Room above for the peak label and below so the line at 0 is never cut.
                val top0 = 30.dp.toPx(); val base = size.height - 6.dp.toPx(); val span = base - top0
                fun pts(v: List<Int>) = v.mapIndexed { i, n -> Offset(i * w / 11f, base - n / top * span) }
                fun smooth(p: List<Offset>) = androidx.compose.ui.graphics.Path().apply {
                    moveTo(p[0].x, p[0].y)
                    // Control points stay between the floor and the top: the curve never dips below 0.
                    fun cy(y: Float) = y.coerceIn(top0, base)
                    for (i in 0 until p.size - 1) {
                        val p0 = p[maxOf(i - 1, 0)]; val p1 = p[i]; val p2 = p[i + 1]; val p3 = p[minOf(i + 2, p.size - 1)]
                        cubicTo(p1.x + (p2.x - p0.x) / 6f, cy(p1.y + (p2.y - p0.y) / 6f), p2.x - (p3.x - p1.x) / 6f, cy(p2.y - (p3.y - p1.y) / 6f), p2.x, p2.y)
                    }
                }
                val h = size.height
                last?.let {
                    drawPath(smooth(pts(it)), Color.White.copy(alpha = 0.35f), style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx(), pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 6.dp.toPx()))))
                }
                val p = pts(counts)
                val line = smooth(p)
                // The line draws itself from left to right.
                clipRect(right = w * draw.value + 4.dp.toPx()) {
                    val area = androidx.compose.ui.graphics.Path().apply { addPath(line); lineTo(w, base); lineTo(0f, base); close() }
                    drawPath(area, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.22f), Color.Transparent)))
                    drawPath(line, Color.White, style = androidx.compose.ui.graphics.drawscope.Stroke(3.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round))
                }
                if (draw.value > bestIdx / 11f) {
                    val peak = p[bestIdx]
                    drawCircle(Color.White, 6.dp.toPx(), peak)
                    drawContext.canvas.nativeCanvas.drawText(
                        "$best", peak.x + 12.dp.toPx(), peak.y + 5.dp.toPx(),
                        android.graphics.Paint().apply { color = android.graphics.Color.WHITE; textSize = with(density) { 14.sp.toPx() }; isFakeBoldText = true; isAntiAlias = true },
                    )
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                r.months.forEach { m -> Text(m.label.take(1), style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold), color = Color.White.copy(alpha = 0.45f), textAlign = TextAlign.Center, modifier = Modifier.weight(1f)) }
            }
            Row(Modifier.padding(top = 22.dp), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                Text("— ${r.year}", style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold), color = Color.White)
                if (last != null) Text("- - ${r.year - 1}", style = TextStyle(fontSize = 13.sp), color = Color.White.copy(alpha = 0.6f))
            }
            Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun RarestSlide(a: com.steamtracker.data.local.AchievementWithGame) {
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF3A2606), Color(0xFF120B02))))) {
        GameArt(a.appId, Modifier.fillMaxSize().blur(40.dp).graphicsLayer { alpha = 0.35f })
        SlideColumn {
            Enter(0) { Kicker("Your rarest unlock") }
            Enter(200) {
                // The same rare shine as the achievement icons in the app.
                Box(Modifier.size(220.dp), contentAlignment = Alignment.Center) {
                    com.steamtracker.ui.screens.game.RareGlowIcon(a.iconUrl, 150.dp, cornerRadius = 30.dp)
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
                    // Every perfect game of the year (up to 7); the fan gets tighter as it grows.
                    val shown = games.take(7)
                    val step = if (shown.size <= 5) 62f else 46f
                    val tilt = if (shown.size <= 5) 9f else 7f
                    val cardW = if (shown.size <= 5) 118.dp else 104.dp
                    shown.forEachIndexed { i, g ->
                        val mid = (shown.size - 1) / 2f
                        Enter(450 + i * 110, Modifier.graphicsLayer { rotationZ = (i - mid) * tilt; translationX = (i - mid) * step.dp.toPx(); translationY = kotlin.math.abs(i - mid) * 12.dp.toPx() }) {
                            Box {
                                GameArt(g.appId, Modifier.width(cardW).aspectRatio(2f / 3f).shadow(18.dp, RoundedCornerShape(14.dp)).clip(RoundedCornerShape(14.dp)), tall = true)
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

/** Summary (owner's pick "Summary 4"): a tilted mosaic of this year's covers behind a glass card. */
@Composable
private fun SummarySlide(r: YearReview, names: Map<Int, String>) {
    val ids = r.topGames.map { it.first }
    val backdrop = com.steamtracker.ui.components.rememberGlassBackdrop()
    Box(Modifier.fillMaxSize().background(Color(0xFF07051A))) {
        if (ids.isNotEmpty()) Box(Modifier.fillMaxSize().glassBackdropSource(backdrop)) {
            Row(
                Modifier.fillMaxSize().graphicsLayer { rotationZ = -6f; scaleX = 1.25f; scaleY = 1.25f },
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                repeat(3) { col ->
                    Column(Modifier.weight(1f).graphicsLayer { translationY = if (col == 1) -70.dp.toPx() else 0f }, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        repeat(5) { row -> GameArt(ids[(col * 5 + row) % ids.size], Modifier.fillMaxWidth().aspectRatio(2f / 3f).clip(RoundedCornerShape(12.dp)), tall = true) }
                    }
                }
            }
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0x59000000), Color(0xB3000000)))))
        }
        if (ids.isEmpty()) MeshBackground(listOf(Color(0xFF5E2BFF), Color(0xFF0A84FF), Color(0xFFFF2D87), Color(0xFF07051A)))
        SlideColumn {
            Enter(0) { Kicker("That was your") }
            Enter(120) { Headline("${r.year}", 84) }
            Spacer(Modifier.height(6.dp))
            Enter(250) {
                Column(
                    Modifier.fillMaxWidth().storyGlass(backdrop, 30.dp).padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    r.topGames.firstOrNull()?.let { (id, _) ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            GameArt(id, Modifier.width(92.dp).aspectRatio(16f / 9f).clip(RoundedCornerShape(10.dp)))
                            Column(Modifier.weight(1f)) {
                                Text(tr("Game of the year"), style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold), color = Color.White.copy(alpha = 0.75f))
                                Text(names[id] ?: r.topGame?.first.orEmpty(), style = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.Bold), color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(Modifier.weight(1f)) { Stat("${r.unlocks}", "Achievements") }
                        Box(Modifier.weight(1f)) { Stat("${r.gamesPlayed}", "Games") }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(Modifier.weight(1f)) { Stat("${r.perfectGames.size}", "Perfect") }
                        Box(Modifier.weight(1f)) { Stat("${r.rare}", "Rare") }
                    }
                }
            }
            Enter(800) { Sub(tr("Tap share to show your friends")) }
        }
    }
}

@Composable
private fun Stat(value: String, label: String) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color.White.copy(alpha = 0.08f)).border(0.5.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(18.dp)).padding(14.dp)) {
        Text(value, style = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.Black), color = Color.White)
        Text(tr(label), style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium), color = Color.White.copy(alpha = 0.7f))
    }
}

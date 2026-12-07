package com.steamtracker.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.steamtracker.data.settings.NavTune
import com.steamtracker.ui.appContainer
import com.steamtracker.ui.theme.AppTheme

/**
 * Whether a screen wants the top blur (it has scrolled far enough, or forces it). Each screen keeps its
 * own entry: during a screen change the old screen leaves after the new one arrived, and removing its
 * entry must not switch off the new screen's blur (that bug hid the blur on Glass & blur in 1.6.1).
 */
@Stable
class TopBlurState {
    private val requests = mutableStateMapOf<Any, Boolean>()
    val scrolled: Boolean get() = requests.values.any { it }
    internal fun set(owner: Any, on: Boolean) { requests[owner] = on }
    internal fun remove(owner: Any) { requests.remove(owner) }
}

val LocalTopBlur = staticCompositionLocalOf<TopBlurState?> { null }

/** Screens call this with their list state: the top blur shows once the content passes `showAt`. */
@Composable
fun ReportTopBlur(list: LazyListState) {
    val showAt = currentTune().showAt
    val px = with(LocalDensity.current) { showAt.dp.toPx() }
    // showAt = 0: always on.
    val scrolled by remember(px) { derivedStateOf { px <= 0f || list.firstVisibleItemIndex > 0 || list.firstVisibleItemScrollOffset > px } }
    Report(scrolled)
}

@Composable
fun ReportTopBlur(scroll: ScrollState) {
    val showAt = currentTune().showAt
    val px = with(LocalDensity.current) { showAt.dp.toPx() }
    val scrolled by remember(px) { derivedStateOf { px <= 0f || scroll.value > px } }
    Report(scrolled)
}

/** Keeps the top blur on while this screen is shown (the Glass & blur settings, for a live preview). */
@Composable
fun ForceTopBlur(on: Boolean = true) = Report(on)

@Composable
private fun Report(scrolled: Boolean) {
    val state = LocalTopBlur.current ?: return
    val owner = remember { Any() }
    LaunchedEffect(scrolled) { state.set(owner, scrolled) }
    DisposableEffect(state) { onDispose { state.remove(owner) } }
}

@Composable
private fun currentTune(): NavTune = appContainer().navTune.flow(AppTheme.colors.isDark).collectAsState().value

/**
 * iOS 26 scroll edge, ported from Agricompte (ProgressiveBlurView.kt + EdgeBlur): the page under the
 * status bar is blurred in several levels, each faded into the next with a gradient mask, so the blur
 * grows smoothly towards the top; then a veil of the background colour. It fades in once the page has
 * scrolled. Needs [backdrop] (Android 13+); without it only the veil is drawn.
 */
@Composable
fun TopEdgeBlur(backdrop: GlassBackdrop?, visible: Boolean, modifier: Modifier = Modifier) {
    val c = AppTheme.colors
    val tune = currentTune()
    val density = LocalDensity.current
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val zone = top + tune.topHeight.dp
    val alpha by animateFloatAsState(if (visible) 1f else 0f, tween(220), label = "topBlur")
    if (alpha <= 0f) return

    val n = tune.topLevels.toInt().coerceIn(1, 6)
    val levels = List(6) { rememberGraphicsLayer() }
    val masks = List(6) { rememberGraphicsLayer() }
    var origin by remember { mutableStateOf(Offset.Zero) }
    // Blur radius last given to each level: the effect is replaced only when it changes.
    val radii = remember { FloatArray(6) { -1f } }
    val bg = c.bg
    val veil = Brush.verticalGradient(
        0f to bg.copy(alpha = tune.tintTop.coerceIn(0f, 1f)),
        (tune.tintEnd * 0.6f).coerceIn(0.01f, 0.98f) to bg.copy(alpha = tune.tintMid.coerceIn(0f, 1f)),
        tune.tintEnd.coerceIn(0.02f, 0.99f) to bg.copy(alpha = (tune.tintMid / 2).coerceIn(0f, 1f)),
        1f to Color.Transparent,
    )

    Box(
        modifier
            .fillMaxWidth()
            .height(zone)
            .graphicsLayer { this.alpha = alpha }
            .onGloballyPositioned { origin = it.positionInRoot() }
            .drawWithContent {
                val h = size.height
                if (backdrop != null && tune.topBlur > 0.25f) {
                    val maxPx = with(density) { tune.topBlur.dp.toPx() }
                    val r = tune.topReach.coerceIn(0f, 0.99f)
                    val shift = backdrop.origin - origin
                    for (k in 1..n) {
                        val radius = maxPx * k / n
                        val level: GraphicsLayer = levels[k - 1]
                        if (radii[k - 1] != radius) {
                            level.renderEffect = BlurEffect(radius, radius, TileMode.Clamp)
                            radii[k - 1] = radius
                        }
                        level.record { translate(shift.x, shift.y) { drawLayer(backdrop.layer) } }
                        // This level is full where the wanted blur reaches its strength, and fades to the previous one.
                        val full = (1f - (k.toFloat() / n) * (1f - r)) * h
                        val none = maxOf((1f - ((k - 1).toFloat() / n) * (1f - r)) * h, full + 1f)
                        val mask = masks[k - 1]
                        mask.compositingStrategy = CompositingStrategy.Offscreen
                        mask.record {
                            drawLayer(level)
                            drawRect(
                                Brush.verticalGradient(0f to Color.Black, 1f to Color.Transparent, startY = full, endY = none),
                                blendMode = BlendMode.DstIn,
                            )
                        }
                        drawLayer(mask)
                    }
                }
                drawRect(veil)
                drawContent()
            },
    )
}

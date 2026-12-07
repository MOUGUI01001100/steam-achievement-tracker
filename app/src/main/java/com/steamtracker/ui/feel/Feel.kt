package com.steamtracker.ui.feel

import androidx.compose.ui.draw.drawBehind

import androidx.compose.animation.togetherWith
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import com.steamtracker.ui.theme.AppTheme

// ------------------------------------------------------------------ haptics

/**
 * The haptics map (same action, same feel everywhere):
 * tick: picking one of several (tabs, segments, chips, sort) · light: buttons and opening things ·
 * toggle: switches · confirm: saving a choice (pin, mark, icon) · strong: big moments (long-press lift,
 * ring completed, rare unlock, 100%).
 */
class Haptics(private val h: HapticFeedback) {
    fun tick() = h.performHapticFeedback(HapticFeedbackType.SegmentTick)
    fun light() = h.performHapticFeedback(HapticFeedbackType.ContextClick)
    fun confirm() = h.performHapticFeedback(HapticFeedbackType.Confirm)
    fun toggle(on: Boolean) = h.performHapticFeedback(if (on) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
    fun strong() = h.performHapticFeedback(HapticFeedbackType.LongPress)
}

@Composable
fun haptics() = Haptics(LocalHapticFeedback.current)

// ------------------------------------------------------------------ shared art transition

/** Set around the navigation so a game's art can fly from the list into the game page. */
@OptIn(ExperimentalSharedTransitionApi::class)
val LocalSharedScope = compositionLocalOf<SharedTransitionScope?> { null }
val LocalNavScope = compositionLocalOf<AnimatedVisibilityScope?> { null }

/** The game's art: the same element in the list and on the game page, so it flies between them. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.sharedArt(appId: Int): Modifier {
    val shared = LocalSharedScope.current ?: return this
    val nav = LocalNavScope.current ?: return this
    return with(shared) {
        this@sharedArt.sharedBounds(
            rememberSharedContentState("art-$appId"),
            animatedVisibilityScope = nav,
            resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds,
        )
    }
}

/** Whether the page is scrolled far enough to show the back-to-top button. */
class ScrollTopState {
    var visible by androidx.compose.runtime.mutableStateOf(false)
}

val LocalScrollTop = compositionLocalOf<ScrollTopState?> { null }

/** Goes up by one each time the current tab is tapped again (the page scrolls back to the top). */
val LocalTabReselect = compositionLocalOf { 0 }

// ------------------------------------------------------------------ skeletons

/** A soft moving shine for placeholders while things load. */
fun Modifier.shimmer(): Modifier = composed {
    val c = AppTheme.colors
    val t = rememberInfiniteTransition(label = "shimmer")
    // Read while drawing only: the shine moves without recomposing every loading image each frame.
    val x = t.animateFloat(-1f, 2f, infiniteRepeatable(tween(1300, easing = LinearEasing), RepeatMode.Restart), label = "x")
    val colors = listOf(c.text.copy(alpha = 0.07f), c.text.copy(alpha = 0.16f), c.text.copy(alpha = 0.07f))
    drawBehind {
        val p = x.value
        drawRect(Brush.linearGradient(colors, start = Offset(p * 900f - 300f, 0f), end = Offset(p * 900f + 300f, 200f)))
    }
}

// ------------------------------------------------------------------ pull down to close

/**
 * Drag down from the top of a page to close it (iOS style): the page follows your finger, shrinks a
 * little and rounds its corners; let go past the line (or flick) and it closes, else it springs back.
 */
@Composable
fun Modifier.pullDownToClose(enabled: Boolean, onClose: () -> Unit): Modifier {
    if (!enabled) return this
    val density = androidx.compose.ui.platform.LocalDensity.current
    val threshold = with(density) { 130.dp.toPx() }
    val haptic = haptics()
    val close by androidx.compose.runtime.rememberUpdatedState(onClose)
    var drag by androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    var passed by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    val connection = androidx.compose.runtime.remember {
        object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: androidx.compose.ui.input.nestedscroll.NestedScrollSource): Offset {
                if (available.y < 0 && drag > 0f) {
                    val used = maxOf(available.y, -drag)
                    drag += used
                    return Offset(0f, used)
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: androidx.compose.ui.input.nestedscroll.NestedScrollSource): Offset {
                if (available.y > 0 && source == androidx.compose.ui.input.nestedscroll.NestedScrollSource.UserInput) {
                    drag += available.y * 0.55f
                    val now = drag > threshold
                    if (now != passed) { passed = now; if (now) haptic.tick() }
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: androidx.compose.ui.unit.Velocity): androidx.compose.ui.unit.Velocity {
                if (drag <= 0f) return androidx.compose.ui.unit.Velocity.Zero
                if (drag > threshold || available.y > 2600f) {
                    close()
                } else {
                    androidx.compose.animation.core.animate(drag, 0f, animationSpec = com.steamtracker.ui.feel.Motion.normal()) { v, _ -> drag = v }
                }
                passed = false
                return available
            }
        }
    }
    return this
        .nestedScroll(connection)
        .graphicsLayer {
            val d = drag
            translationY = d
            val k = 1f - (d / 2600f).coerceIn(0f, 0.1f)
            scaleX = k
            scaleY = k
            if (d > 0f) {
                shape = androidx.compose.foundation.shape.RoundedCornerShape((d / 5f).coerceAtMost(110f))
                clip = true
            }
        }
}

// ------------------------------------------------------------------ rolling numbers

/** Text whose numbers roll up (or down) when they change, like Apple's counters. */
@Composable
fun RollingText(text: String, style: androidx.compose.ui.text.TextStyle, color: androidx.compose.ui.graphics.Color, modifier: Modifier = Modifier) {
    androidx.compose.animation.AnimatedContent(
        targetState = text,
        transitionSpec = {
            val up = (targetState.filter { it.isDigit() }.toLongOrNull() ?: 0L) >= (initialState.filter { it.isDigit() }.toLongOrNull() ?: 0L)
            (androidx.compose.animation.slideInVertically(com.steamtracker.ui.feel.Motion.normal()) { if (up) it else -it } + androidx.compose.animation.fadeIn()) togetherWith
                (androidx.compose.animation.slideOutVertically(com.steamtracker.ui.feel.Motion.normal()) { if (up) -it else it } + androidx.compose.animation.fadeOut())
        },
        label = "roll",
        modifier = modifier,
    ) { t -> androidx.compose.material3.Text(t, style = style, color = color) }
}

// ------------------------------------------------------------------ undo

/** One undoable change: what happened, and how to take it back. */
class UndoEvent(val message: String, val undo: () -> Unit, val id: Long = System.nanoTime())

/** Instead of "Are you sure?": do it, then offer "Undo" for a few seconds. */
class UndoState {
    var event by androidx.compose.runtime.mutableStateOf<UndoEvent?>(null)
        private set

    fun show(message: String, undo: () -> Unit) { event = UndoEvent(message, undo) }
    fun clear(e: UndoEvent) { if (event?.id == e.id) event = null }
}

// ------------------------------------------------------------------ deep links

/** Open a game (and one of its achievements) from a notification. */
data class DeepLink(val appId: Int, val apiName: String? = null, val open: String? = null)

object DeepLinks {
    val pending = kotlinx.coroutines.flow.MutableStateFlow<DeepLink?>(null)

    fun from(intent: android.content.Intent?) {
        val appId = intent?.getIntExtra("appId", 0) ?: 0
        val open = intent?.getStringExtra("open")
        if (appId > 0) pending.value = DeepLink(appId, intent?.getStringExtra("apiName"))
        else if (open != null) pending.value = DeepLink(0, open = open) // app shortcuts: search, now, stats
    }
}

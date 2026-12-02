package com.steamtracker.ui.feel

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

/** Small, consistent vibrations: a tick for choices, a confirm for pins, on/off for switches. */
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
    val x by t.animateFloat(-1f, 2f, infiniteRepeatable(tween(1300, easing = LinearEasing), RepeatMode.Restart), label = "x")
    val base = c.text.copy(alpha = 0.07f)
    val shine = c.text.copy(alpha = 0.16f)
    background(
        Brush.linearGradient(
            listOf(base, shine, base),
            start = Offset(x * 900f - 300f, 0f),
            end = Offset(x * 900f + 300f, 200f),
        ),
    )
}

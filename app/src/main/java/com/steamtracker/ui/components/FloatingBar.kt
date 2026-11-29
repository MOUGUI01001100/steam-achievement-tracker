package com.steamtracker.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * iOS 26 floating top buttons. Screens hand their top buttons (search, back…) to this layer, which the
 * app draws above the page, outside the content the glass reads. That is what lets these buttons be
 * real liquid glass like the tab bar: a glass element inside the page would have to bend itself.
 * The layer also shows pinned previews under the buttons (Settings › Glass & blur).
 */
@Stable
class FloatingBarState {
    internal val entries = mutableStateListOf<Entry>()

    internal class Entry(
        val left: State<(@Composable RowScope.() -> Unit)?>,
        val right: State<(@Composable RowScope.() -> Unit)?>,
        val below: State<(@Composable () -> Unit)?>,
    )
}

val LocalFloatingBar = staticCompositionLocalOf<FloatingBarState?> { null }

/** True inside the floating layer: glass buttons there may bend the page. */
val LocalInFloatingLayer = compositionLocalOf { false }

/** Shows [left] and [right] as floating top buttons (and [below] under them) while this screen is shown. */
@Composable
fun FloatingButtons(
    left: (@Composable RowScope.() -> Unit)? = null,
    right: (@Composable RowScope.() -> Unit)? = null,
    below: (@Composable () -> Unit)? = null,
) {
    val state = LocalFloatingBar.current ?: return
    val l = rememberUpdatedState(left)
    val r = rememberUpdatedState(right)
    val b = rememberUpdatedState(below)
    DisposableEffect(state) {
        val entry = FloatingBarState.Entry(l, r, b)
        state.entries.add(entry)
        onDispose { state.entries.remove(entry) }
    }
}

/** Draws the newest screen's floating buttons. Placed by the app above the page and the top blur. */
@Composable
fun FloatingBarLayer(state: FloatingBarState, modifier: Modifier = Modifier) {
    val entry = state.entries.lastOrNull() ?: return
    val left = entry.left.value
    val right = entry.right.value
    val below = entry.below.value
    CompositionLocalProvider(LocalInFloatingLayer provides true) {
        Column(modifier.fillMaxWidth().statusBarsPadding().padding(top = 8.dp)) {
            if (left != null || right != null) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    left?.invoke(this)
                    Spacer(Modifier.weight(1f))
                    right?.invoke(this)
                }
            }
            if (below != null) Box(Modifier.fillMaxWidth().padding(top = 8.dp)) { below() }
        }
    }
}

/**
 * Menus and alerts drawn inside the app window (not as Android pop-up windows, which cannot see the
 * page), above the page, so they can be liquid glass like iOS 26. Without a host (sign-in screen)
 * callers fall back to the system pop-ups.
 */
@Stable
class OverlayHost {
    internal val entries = mutableStateListOf<State<@Composable () -> Unit>>()
}

val LocalOverlayHost = staticCompositionLocalOf<OverlayHost?> { null }

/** Shows [content] in the overlay layer while this is composed. Returns false when there is no host. */
@Composable
fun InAppOverlay(content: @Composable () -> Unit): Boolean {
    val host = LocalOverlayHost.current ?: return false
    val c = rememberUpdatedState(content)
    DisposableEffect(host) {
        host.entries.add(c)
        onDispose { host.entries.remove(c) }
    }
    return true
}

@Composable
fun OverlayLayer(host: OverlayHost) {
    CompositionLocalProvider(LocalInFloatingLayer provides true) {
        host.entries.forEach { it.value() }
    }
}

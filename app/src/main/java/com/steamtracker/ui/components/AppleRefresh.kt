package com.steamtracker.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

/**
 * iOS activity indicator: 12 rounded spokes, the bright one turning. With [progress] < 1 only that
 * share of the spokes shows (the pull-down build-up, like iOS).
 */
@Composable
fun ActivitySpinner(modifier: Modifier = Modifier, size: Dp = 22.dp, color: Color = Color.White, progress: Float = 1f, spinning: Boolean = true) {
    val turn by rememberInfiniteTransition(label = "spin").animateFloat(0f, 12f, infiniteRepeatable(tween(1000, easing = LinearEasing)), label = "t")
    Canvas(modifier.size(size)) {
        val step = if (spinning) turn.toInt() else 0
        val shown = (progress.coerceIn(0f, 1f) * 12).toInt()
        val r = this.size.minDimension / 2
        for (i in 0 until 12) {
            if (!spinning && i >= shown) continue
            val a = Math.toRadians(i * 30.0 - 90).toFloat()
            val age = ((step - i) % 12 + 12) % 12
            val alpha = if (spinning) 1f - age / 12f * 0.75f else 0.55f
            drawLine(
                color.copy(alpha = alpha),
                Offset(center.x + cos(a) * r * 0.48f, center.y + sin(a) * r * 0.48f),
                Offset(center.x + cos(a) * r * 0.95f, center.y + sin(a) * r * 0.95f),
                strokeWidth = r * 0.17f,
                cap = StrokeCap.Round,
            )
        }
    }
}

/**
 * Pull to refresh like iOS: no floating disc, just the spinner building up under the top bar. It only
 * shows for a refresh you pulled; background syncs are shown quietly in the page instead.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppleRefreshBox(refreshing: Boolean, onRefresh: () -> Unit, modifier: Modifier = Modifier, color: Color = Color.White, content: @Composable BoxScope.() -> Unit) {
    val state = rememberPullToRefreshState()
    var pulled by remember { mutableStateOf(false) }
    LaunchedEffect(refreshing) { if (!refreshing) pulled = false }
    val showing = pulled && refreshing
    PullToRefreshBox(
        isRefreshing = showing,
        onRefresh = { pulled = true; onRefresh() },
        state = state,
        modifier = modifier,
        indicator = {
            val f = if (showing) 1f else state.distanceFraction
            if (f > 0.02f) {
                ActivitySpinner(
                    Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 74.dp)
                        .graphicsLayer { alpha = f.coerceIn(0f, 1f); scaleX = 0.7f + 0.3f * f.coerceAtMost(1f); scaleY = scaleX },
                    color = color,
                    progress = f,
                    spinning = showing || f >= 1f,
                )
            }
        },
        content = content,
    )
}

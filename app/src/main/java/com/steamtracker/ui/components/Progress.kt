package com.steamtracker.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.steamtracker.ui.theme.GlassTheme

/** Brush for a progress value: accent gradient, or gold once complete. */
@Composable
fun progressBrush(progress: Float): Brush {
    val c = GlassTheme.colors
    return if (progress >= 1f) Brush.horizontalGradient(listOf(c.gold, Color(0xFFFF9F0A)))
    else Brush.horizontalGradient(listOf(c.accent, c.accentSecondary))
}

@Composable
fun GlassProgressBar(progress: Float, modifier: Modifier = Modifier, height: Dp = 6.dp) {
    val animated by animateFloatAsState(progress.coerceIn(0f, 1f), tween(600), label = "bar")
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .clip(GlassDefaults.PillShape)
            .background(GlassTheme.colors.track),
    ) {
        if (animated > 0f) {
            Box(
                Modifier
                    .fillMaxWidth(animated)
                    .fillMaxHeight()
                    .clip(GlassDefaults.PillShape)
                    .background(progressBrush(progress)),
            )
        }
    }
}

@Composable
fun ProgressRing(
    progress: Float,
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
    stroke: Dp = 7.dp,
    content: @Composable BoxScope.() -> Unit = {},
) {
    val c = GlassTheme.colors
    val animated by animateFloatAsState(progress.coerceIn(0f, 1f), tween(800), label = "ring")
    val colors = if (progress >= 1f) listOf(c.gold, Color(0xFFFF9F0A), c.gold) else listOf(c.accent, c.accentSecondary, c.accent)
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val w = stroke.toPx()
            val arcSize = Size(this.size.width - w, this.size.height - w)
            val topLeft = Offset(w / 2, w / 2)
            drawArc(c.track, 0f, 360f, false, topLeft, arcSize, style = Stroke(w))
            rotate(-90f) {
                drawArc(Brush.sweepGradient(colors), 0f, 360f * animated, false, topLeft, arcSize, style = Stroke(w, cap = StrokeCap.Round))
            }
        }
        content()
    }
}

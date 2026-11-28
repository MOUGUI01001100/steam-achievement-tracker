package com.steamtracker.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import com.steamtracker.ui.theme.GlassTheme

/** Deep gradient with soft blurred color blobs that give glass surfaces something to refract. */
@Composable
fun LiquidBackground(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit = {}) {
    val c = GlassTheme.colors
    Box(modifier.fillMaxSize().background(Brush.verticalGradient(listOf(c.backgroundTop, c.backgroundBottom)))) {
        Canvas(Modifier.fillMaxSize().blur(90.dp, BlurredEdgeTreatment.Unbounded)) {
            val m = size.minDimension
            drawCircle(c.blobs[0], radius = m * 0.55f, center = Offset(size.width * 0.05f, size.height * 0.08f))
            drawCircle(c.blobs[1], radius = m * 0.5f, center = Offset(size.width * 0.95f, size.height * 0.42f))
            drawCircle(c.blobs[2], radius = m * 0.45f, center = Offset(size.width * 0.2f, size.height * 0.88f))
        }
        content()
    }
}

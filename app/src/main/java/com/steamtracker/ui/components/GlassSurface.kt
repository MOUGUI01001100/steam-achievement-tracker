package com.steamtracker.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.steamtracker.ui.theme.GlassTheme

object GlassDefaults {
    val CardRadius = 28.dp
    val RowRadius = 22.dp
    val ScreenPadding = 20.dp
    /** Bottom space so scrolling content can clear the floating tab bar. */
    val TabBarClearance = 112.dp
    val CardShape = RoundedCornerShape(CardRadius)
    val RowShape = RoundedCornerShape(RowRadius)
    val PillShape = RoundedCornerShape(percent = 50)
}

/** Glass border: bright top edge fading toward the bottom, like light hitting a lens. */
@Composable
fun Modifier.glassBorder(shape: Shape, width: Dp = 1.dp): Modifier {
    val c = GlassTheme.colors
    return border(width, Brush.verticalGradient(listOf(c.glassBorderTop, c.glassBorderBottom)), shape)
}

/** iOS-style press feedback: a soft spring scale-down while pressed. */
@Composable
fun Modifier.pressScale(interactionSource: MutableInteractionSource, pressedScale: Float = 0.96f): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) pressedScale else 1f, spring(dampingRatio = 0.6f, stiffness = 600f), label = "press")
    return graphicsLayer { scaleX = scale; scaleY = scale }
}

/**
 * Base Liquid Glass surface: translucent fill, top sheen and gradient rim.
 * Content placed over [LiquidBackground] reads as frosted glass.
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = GlassDefaults.CardShape,
    strong: Boolean = false,
    tint: Color = Color.Unspecified,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val c = GlassTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val clickModifier = if (onClick != null) {
        Modifier
            .pressScale(interaction)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
    } else Modifier
    Box(
        modifier = modifier
            .then(clickModifier)
            .clip(shape)
            .background(if (strong) c.glassFillStrong else c.glassFill)
            .then(if (tint != Color.Unspecified) Modifier.background(tint) else Modifier)
            .background(Brush.verticalGradient(listOf(c.sheen, Color.Transparent, Color.Transparent)))
            .glassBorder(shape),
        content = content,
    )
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = GlassDefaults.CardShape,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    GlassSurface(modifier = modifier, shape = shape, onClick = onClick) {
        Box(Modifier.padding(contentPadding), content = content)
    }
}

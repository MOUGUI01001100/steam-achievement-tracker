package com.steamtracker.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.steamtracker.ui.theme.AppTheme
import com.steamtracker.ui.theme.LocalHazeState
import dev.chrisbanes.haze.hazeEffect
import androidx.compose.ui.unit.Dp

data class TabItem(val label: String, val icon: ImageVector)

private val SlideEasing = CubicBezierEasing(0.2f, 0.9f, 0.22f, 1f)
private const val PAD_X = 10
private const val PAD_Y = 8
private const val GAP = 6

/**
 * Floating glass capsule tab bar (Agricompte GlassTabBar). On Android 13+ the bar and the sliding pill
 * are liquid glass lenses over the page (see LiquidGlass.kt); the pill magnifies while a tab is pressed.
 * On Android 12 the bar falls back to a frosted blur. Soft sheen, bright rim and drop shadow on both.
 */
@Composable
fun GlassTabBar(items: List<TabItem>, selectedIndex: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val c = AppTheme.colors
    val haze = LocalHazeState.current
    val backdrop = LocalGlassBackdrop.current
    val look = if (c.isDark) GlassLook.Dark else GlassLook.Light
    val shape = Ui.Pill
    val sheen = if (c.isDark) {
        Brush.verticalGradient(0f to Color.White.copy(alpha = 0.09f), 0.45f to Color.White.copy(alpha = 0.02f), 1f to Color.Transparent)
    } else {
        Brush.verticalGradient(0f to Color.White.copy(alpha = 0.34f), 0.5f to Color.White.copy(alpha = 0.06f), 1f to Color.White.copy(alpha = 0.12f))
    }
    val rim = Brush.verticalGradient(
        if (c.isDark) listOf(Color.White.copy(alpha = 0.18f), Color.White.copy(alpha = 0.05f))
        else listOf(Color.White.copy(alpha = 0.95f), Color.White.copy(alpha = 0.45f)),
    )
    val interactions = remember(items.size) { List(items.size) { MutableInteractionSource() } }
    val pressedIndex = interactions.map { it.collectIsPressedAsState().value }.indexOf(true)

    Box(modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 20.dp), contentAlignment = Alignment.Center) {
        BoxWithConstraints(
            Modifier
                .widthIn(max = 284.dp)
                .fillMaxWidth(0.94f)
                .height(70.dp)
                .shadow(if (c.isDark) 24.dp else 18.dp, shape, ambientColor = c.shadow, spotColor = c.shadow.copy(alpha = if (c.isDark) 0.6f else 0.18f))
                .clip(shape)
                .then(
                    when {
                        backdrop != null -> Modifier.liquidGlass(backdrop, 35.dp, look)
                        haze != null -> Modifier.hazeEffect(haze, AppTheme.barStyle)
                        else -> Modifier.background(c.floating)
                    },
                )
                .background(if (backdrop != null && c.isDark) Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.01f), Color.Transparent)) else sheen)
                .border(if (c.isDark) 0.5.dp else 1.dp, rim, shape),
        ) {
            val n = items.size
            val itemW = (maxWidth - (PAD_X * 2).dp - (GAP * (n - 1)).dp) / n
            val x by animateDpAsState(PAD_X.dp + (itemW + GAP.dp) * selectedIndex, tween(510, easing = SlideEasing), label = "pill")
            val lens by animateFloatAsState(if (pressedIndex >= 0) 1.12f else 1f, spring(dampingRatio = 0.5f, stiffness = 500f), label = "lens")
            val pillH: Dp = 70.dp - (PAD_Y * 2).dp
            // The pill is a smaller lens; it magnifies what is under it while a tab is pressed.
            val pillLook = look.copy(
                refraction = look.refraction * 0.8f,
                bezel = minOf(look.bezel, pillH / 2),
                specular = look.specular * 1.2f,
                blur = if (pressedIndex >= 0) 0.dp else look.blur,
                zoom = if (pressedIndex >= 0) (if (c.isDark) 2f else 1.35f) else look.zoom,
            )
            // Sliding pill under the active tab.
            Box(
                Modifier
                    .offset(x = x, y = PAD_Y.dp)
                    .width(itemW)
                    .height(70.dp - (PAD_Y * 2).dp)
                    .graphicsLayer { scaleX = lens; scaleY = lens }
                    .shadow(if (c.isDark) 6.dp else 5.dp, shape, ambientColor = c.shadow, spotColor = c.shadow.copy(alpha = if (c.isDark) 0.45f else 0.14f))
                    .clip(shape)
                    .then(if (backdrop != null) Modifier.liquidGlass(backdrop, pillH / 2, pillLook) else Modifier)
                    .background(
                        when {
                            backdrop != null && pressedIndex >= 0 -> Color.Transparent
                            backdrop != null -> if (c.isDark) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.5f)
                            c.isDark -> Color.White.copy(alpha = 0.12f)
                            else -> Color.White.copy(alpha = 0.78f)
                        },
                    )
                    .border(0.5.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = if (c.isDark) 0.22f else 0.95f), Color.Transparent)), shape),
            )
            Row(
                Modifier.fillMaxSize().padding(horizontal = PAD_X.dp, vertical = PAD_Y.dp),
                horizontalArrangement = Arrangement.spacedBy(GAP.dp),
            ) {
                items.forEachIndexed { index, item ->
                    val selected = index == selectedIndex
                    val tint by animateColorAsState(if (selected) c.primary else c.text, label = "tabTint")
                    Column(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable(interactionSource = interactions[index], indication = null) { onSelect(index) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(item.icon, contentDescription = item.label, tint = tint, modifier = Modifier.size(25.dp))
                        Text(item.label, fontSize = 12.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium, color = tint, maxLines = 1)
                    }
                }
            }
        }
    }
}

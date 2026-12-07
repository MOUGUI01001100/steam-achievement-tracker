package com.steamtracker.ui.components

import com.steamtracker.ui.i18n.tr
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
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
import androidx.compose.runtime.collectAsState
import com.steamtracker.data.settings.NavTune
import com.steamtracker.ui.appContainer
import androidx.compose.ui.unit.Dp

data class TabItem(val label: String, val icon: ImageVector)

private val SlideEasing = CubicBezierEasing(0.2f, 0.9f, 0.22f, 1f)
private const val PAD_X = 10
private const val PAD_Y = 8
private const val GAP = 6

/** The liquid glass part of a [NavTune]. */
fun NavTune.glassLook() = GlassLook(
    refraction = refraction.dp, bezel = bezel.dp, blur = glassBlur.dp, specular = specular, zoom = restZoom,
    ior = ior, chroma = chroma, saturation = saturation, brightness = brightness, sharpness = sharpness, lightAngle = lightAngle,
)

/** Alpha scaled by [k], kept within 0..1 (as Agricompte's `a()` helper). */
private fun Color.scaled(k: Float) = copy(alpha = (alpha * k).coerceIn(0f, 1f))

/**
 * A round button made of exactly the tab bar's glass (same lens, tint, sheen, rim and shadow from
 * Settings › Glass & blur), so it looks like a drop of the bar. Used for the back-to-top button.
 */
@Composable
fun GlassBarCircle(size: Dp, onClick: () -> Unit, contentDescription: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val c = AppTheme.colors
    val haze = LocalHazeState.current
    val backdrop = LocalGlassBackdrop.current
    val tune by appContainer().navTune.flow(c.isDark).collectAsState()
    val look = tune.glassLook().let { it.copy(bezel = minOf(it.bezel, size / 2)) }
    val shape = androidx.compose.foundation.shape.CircleShape
    val w = Color.White
    val sheen = if (c.isDark) {
        Brush.verticalGradient(0f to w.copy(alpha = 0.09f).scaled(tune.sheen), 0.45f to w.copy(alpha = 0.02f).scaled(tune.sheen), 1f to Color.Transparent)
    } else {
        Brush.verticalGradient(0f to w.copy(alpha = 0.34f).scaled(tune.sheen), 0.5f to w.copy(alpha = 0.06f).scaled(tune.sheen), 1f to w.copy(alpha = 0.12f).scaled(tune.sheen))
    }
    val rim = Brush.verticalGradient(
        if (c.isDark) listOf(w.copy(alpha = 0.18f).scaled(tune.rim), w.copy(alpha = 0.05f).scaled(tune.rim))
        else listOf(w.copy(alpha = 0.95f).scaled(tune.rim), w.copy(alpha = 0.45f).scaled(tune.rim)),
    )
    val tint = (if (c.isDark) Color(0xFF1C1C20) else Color(0xFFF6F8FB)).copy(alpha = tune.tint.coerceIn(0f, 1f))
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val lens by animateFloatAsState(if (pressed) tune.lens else 1f, com.steamtracker.ui.feel.Motion.bouncy(), label = "lens")
    Box(
        modifier
            .size(size)
            .graphicsLayer { scaleX = lens; scaleY = lens }
            .shadow((if (c.isDark) 24.dp else 18.dp) * tune.shadow.coerceIn(0f, 2f), shape, ambientColor = c.shadow, spotColor = c.shadow.copy(alpha = (if (c.isDark) 0.6f else 0.18f)).scaled(tune.shadow))
            .clip(shape)
            .then(
                when {
                    backdrop != null -> Modifier.liquidGlass(backdrop, size / 2, look)
                    haze != null -> Modifier.hazeEffect(haze, AppTheme.barStyle)
                    else -> Modifier.background(c.floating)
                },
            )
            .background(tint)
            .background(sheen)
            .border(if (c.isDark) 0.5.dp else 1.dp, rim, shape)
            .clickable(interaction, indication = null, role = androidx.compose.ui.semantics.Role.Button, onClickLabel = contentDescription, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { content() }
}

/**
 * Floating glass capsule tab bar (Agricompte GlassTabBar). On Android 13+ the bar and the sliding pill
 * are liquid glass lenses over the page (see LiquidGlass.kt); the pill magnifies while a tab is pressed.
 * On Android 12 the bar falls back to a frosted blur. Soft sheen, bright rim and drop shadow on both.
 */
@Composable
fun GlassTabBar(items: List<TabItem>, selectedIndex: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val haptic = com.steamtracker.ui.feel.haptics()
    val c = AppTheme.colors
    val haze = LocalHazeState.current
    val backdrop = LocalGlassBackdrop.current
    val tune by appContainer().navTune.flow(c.isDark).collectAsState()
    val look = tune.glassLook()
    val shape = Ui.Pill
    val w = Color.White
    val sheen = if (c.isDark) {
        Brush.verticalGradient(0f to w.copy(alpha = 0.09f).scaled(tune.sheen), 0.45f to w.copy(alpha = 0.02f).scaled(tune.sheen), 1f to Color.Transparent)
    } else {
        Brush.verticalGradient(0f to w.copy(alpha = 0.34f).scaled(tune.sheen), 0.5f to w.copy(alpha = 0.06f).scaled(tune.sheen), 1f to w.copy(alpha = 0.12f).scaled(tune.sheen))
    }
    val rim = Brush.verticalGradient(
        if (c.isDark) listOf(w.copy(alpha = 0.18f).scaled(tune.rim), w.copy(alpha = 0.05f).scaled(tune.rim))
        else listOf(w.copy(alpha = 0.95f).scaled(tune.rim), w.copy(alpha = 0.45f).scaled(tune.rim)),
    )
    val tint = (if (c.isDark) Color(0xFF1C1C20) else Color(0xFFF6F8FB)).copy(alpha = tune.tint.coerceIn(0f, 1f))
    val barH = tune.height.dp
    val barR = barH / 2
    val interactions = remember(items.size) { List(items.size) { MutableInteractionSource() } }
    val pressedIndex = interactions.map { it.collectIsPressedAsState().value }.indexOf(true)

    Box(modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = tune.bottom.dp), contentAlignment = Alignment.Center) {
        BoxWithConstraints(
            Modifier
                .widthIn(max = tune.width.dp)
                .fillMaxWidth(0.94f)
                .height(barH)
                .shadow((if (c.isDark) 24.dp else 18.dp) * tune.shadow.coerceIn(0f, 2f), shape, ambientColor = c.shadow, spotColor = c.shadow.copy(alpha = (if (c.isDark) 0.6f else 0.18f)).scaled(tune.shadow))
                .clip(shape)
                .then(
                    when {
                        backdrop != null -> Modifier.liquidGlass(backdrop, barR, look)
                        haze != null -> Modifier.hazeEffect(haze, AppTheme.barStyle)
                        else -> Modifier.background(c.floating)
                    },
                )
                .background(tint)
                .background(sheen)
                .border(if (c.isDark) 0.5.dp else 1.dp, rim, shape),
        ) {
            val n = items.size
            val itemW = (maxWidth - (PAD_X * 2).dp - (GAP * (n - 1)).dp) / n
            val x by animateDpAsState(PAD_X.dp + (itemW + GAP.dp) * selectedIndex, tween(tune.slide.toInt().coerceIn(0, 3000), easing = SlideEasing), label = "pill")
            val lens by animateFloatAsState(if (pressedIndex >= 0) tune.lens else 1f, com.steamtracker.ui.feel.Motion.bouncy(), label = "lens")
            val pillH: Dp = barH - (PAD_Y * 2).dp
            // The pill is a smaller lens; it magnifies what is under it while a tab is pressed.
            val pillLook = look.copy(
                refraction = look.refraction * 0.8f,
                bezel = minOf(look.bezel, pillH / 2),
                specular = look.specular * 1.2f,
                blur = if (pressedIndex >= 0) 0.dp else look.blur,
                zoom = if (pressedIndex >= 0) tune.magnify else look.zoom,
            )
            // Sliding pill under the active tab.
            Box(
                Modifier
                    .offset(x = x, y = PAD_Y.dp)
                    .width(itemW)
                    .height(pillH)
                    .graphicsLayer { scaleX = lens; scaleY = lens }
                    .shadow(if (c.isDark) 6.dp else 5.dp, shape, ambientColor = c.shadow, spotColor = c.shadow.copy(alpha = if (c.isDark) 0.45f else 0.14f))
                    .clip(shape)
                    .then(if (backdrop != null) Modifier.liquidGlass(backdrop, pillH / 2, pillLook) else Modifier)
                    .background(
                        when {
                            backdrop != null && pressedIndex >= 0 -> Color.Transparent
                            else -> Color.White.copy(alpha = tune.pill.coerceIn(0f, 1f))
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
                    // iOS 26 style: the selected tab is white (black in light mode) by default; tabColor picks another.
                    val selectedColor = when (tune.tabColor.toInt()) {
                        1 -> c.primary
                        2 -> c.success
                        3 -> c.gold
                        else -> c.text
                    }
                    val tabTint by animateColorAsState(
                        if (selected) selectedColor else c.text.copy(alpha = tune.tabDim.coerceIn(0f, 1f)),
                        label = "tabTint",
                    )
                    Column(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            // TalkBack: "Library, tab, selected" (once, not icon + label twice).
                            .selectable(
                                selected = selected,
                                interactionSource = interactions[index],
                                indication = null,
                                role = androidx.compose.ui.semantics.Role.Tab,
                            ) {
                                if (index != selectedIndex) haptic.tick()
                                onSelect(index)
                            },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(item.icon, contentDescription = null, tint = tabTint, modifier = Modifier.size(tune.icon.dp))
                        Text(tr(item.label), fontSize = tune.label.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium, color = tabTint, maxLines = 1)
                    }
                }
            }
        }
    }
}

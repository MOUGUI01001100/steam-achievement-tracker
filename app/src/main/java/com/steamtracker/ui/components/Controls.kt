package com.steamtracker.ui.components

import androidx.compose.ui.focus.focusRequester

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.MaterialTheme
import com.steamtracker.ui.i18n.tr
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.steamtracker.ui.theme.AppTheme
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.DropdownMenu
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.unit.sp
import com.steamtracker.data.settings.NavTune
import com.steamtracker.ui.appContainer
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import com.steamtracker.ui.theme.Radius

enum class ButtonVariant { Primary, Tinted, Gray, Danger }

/** Capsule button (Agricompte Button): filled primary, tinted, gray or destructive. */
@Composable
fun AppButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: ButtonVariant = ButtonVariant.Primary,
    icon: ImageVector? = null,
    large: Boolean = true,
    enabled: Boolean = true,
    loading: Boolean = false,
) {
    val c = AppTheme.colors
    val tune = buttonTune()
    val h = if (large) tune.pillHeight.dp else (tune.pillHeight - 12f).coerceAtLeast(32f).dp
    val shape = RoundedCornerShape(minOf(tune.pillCorner.dp, h / 2))
    val (bg, fg) = when (variant) {
        ButtonVariant.Primary -> c.primary to Color.White
        ButtonVariant.Tinted -> c.primarySoft to c.primary
        ButtonVariant.Gray -> c.surface to c.text
        ButtonVariant.Danger -> c.dangerSoft to c.danger
    }
    val interaction = remember { MutableInteractionSource() }
    val haptic = com.steamtracker.ui.feel.haptics()
    Box(
        modifier
            .heightIn(min = h)
            .squishy(interaction, tune.pillPress)
            .clip(shape)
            .background(bg)
            .then(
                if (variant == ButtonVariant.Primary) {
                    Modifier.background(Brush.verticalGradient(0f to Color.White.copy(alpha = 0.16f), 0.5f to Color.Transparent))
                } else Modifier
            )
            .clickable(interactionSource = interaction, indication = null, enabled = enabled && !loading, onClick = { haptic.light(); onClick() })
            .padding(horizontal = 22.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (loading) {
            CircularProgressIndicator(Modifier.size(22.dp), color = fg, strokeWidth = 2.5.dp)
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (icon != null) Icon(icon, null, tint = fg.copy(alpha = if (enabled) 1f else 0.4f), modifier = Modifier.size(if (large) 21.dp else 18.dp))
                Text(
                    tr(text),
                    style = (if (large) AppTheme.type.body else AppTheme.type.subheadline)
                        .copy(fontWeight = FontWeight.SemiBold, fontSize = if (large) tune.pillText.sp else (tune.pillText - 2f).sp),
                    color = fg.copy(alpha = if (enabled) 1f else 0.4f),
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                )
            }
        }
    }
}

/** Round iOS 26 glass button with only an icon (back, close…). */
@Composable
fun GlassIconButton(icon: ImageVector, contentDescription: String, onClick: () -> Unit, modifier: Modifier = Modifier, prominent: Boolean = false) {
    val c = AppTheme.colors
    val tune = buttonTune()
    val interaction = remember { MutableInteractionSource() }
    val fill = Color.White.copy(alpha = tune.roundFill.coerceIn(0f, 1f))
    // Liquid glass only in the floating layer (outside the page it bends); frosted elsewhere.
    val backdrop = LocalGlassBackdrop.current
    val glass = !prominent && backdrop != null && LocalInFloatingLayer.current && tune.roundGlass >= 0.5f
    val look = tune.glassLook().copy(refraction = tune.roundRefraction.dp, bezel = tune.roundBezel.dp, blur = tune.roundBlur.dp, zoom = 1f)
    val edge = (if (c.isDark) Color.White else Color.Black).copy(alpha = tune.roundBorder.coerceIn(0f, 1f))
    Box(
        modifier
            .size(tune.roundSize.dp)
            .squishy(interaction, tune.roundPress)
            .shadow(
                (if (c.isDark) 8.dp else 6.dp) * tune.roundShadow.coerceIn(0f, 2f),
                CircleShape,
                ambientColor = Color.Black,
                spotColor = Color.Black.copy(alpha = ((if (c.isDark) 0.5f else 0.12f) * tune.roundShadow).coerceIn(0f, 1f)),
            )
            .clip(CircleShape)
            .then(if (glass) Modifier.liquidGlass(backdrop, tune.roundSize.dp / 2, look) else Modifier)
            .background(if (prominent) c.primary else fill)
            .border(Ui.Hairline, if (prominent) Color.White.copy(alpha = 0.18f) else edge, CircleShape)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription, tint = if (prominent) Color.White else c.text, modifier = Modifier.size(tune.roundIcon.dp))
    }
}

/**
 * Pop-up menu under its anchor (call it inside the anchor's Box). Drawn in the app's overlay layer as
 * liquid glass, like iOS 26 menus; falls back to the system pop-up when there is no overlay host or
 * glass is off. Corners, opacity, border, shadow and glass come from Settings › Glass & blur.
 */
@Composable
fun BoxScope.AppDropdownMenu(expanded: Boolean, onDismissRequest: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val c = AppTheme.colors
    val tune = buttonTune()
    val shape = RoundedCornerShape(tune.menuRadius.dp)
    val backdrop = LocalGlassBackdrop.current
    val useOverlay = LocalOverlayHost.current != null && backdrop != null && tune.menuGlass >= 0.5f
    var anchor by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
    Box(Modifier.matchParentSize().onGloballyPositioned { anchor = it.boundsInRoot() })

    if (!useOverlay) {
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = onDismissRequest,
            shape = shape,
            containerColor = c.surface.copy(alpha = tune.menuOpacity.coerceIn(0f, 1f)),
            shadowElevation = tune.menuShadow.dp,
            border = BorderStroke(Ui.Hairline, (if (c.isDark) Color.White else Color.Black).copy(alpha = tune.menuBorder.coerceIn(0f, 1f))),
            content = content,
        )
        return
    }
    if (!expanded) return
    val look = tune.glassLook().copy(refraction = tune.menuRefraction.dp, bezel = tune.menuBezel.dp, blur = tune.menuBlur.dp, zoom = 1f)
    BackHandler(onBack = onDismissRequest)
    InAppOverlay {
        val density = LocalDensity.current
        Box(
            Modifier
                .fillMaxSize()
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismissRequest),
        ) {
            var menuW by remember { mutableIntStateOf(0) }
            val screenW = with(density) { LocalConfiguration.current.screenWidthDp.dp.toPx() }
            val margin = with(density) { 12.dp.toPx() }
            val x = anchor.left.coerceAtMost(screenW - menuW - margin).coerceAtLeast(margin)
            val y = anchor.bottom + with(density) { 6.dp.toPx() }
            GlassMenuPanel(
                backdrop,
                Modifier
                    .offset { IntOffset(x.roundToInt(), y.roundToInt()) }
                    .onSizeChanged { menuW = it.width },
                content = content,
            )
        }
    }
}

/**
 * The glass menu itself (used by real menus and by the preview in Glass & blur, so they match):
 * 200–280 dp wide, items in the body text size, and a liquid pop when it opens: it grows from the
 * top with a soft overshoot, a little wider than tall at first, then settles.
 */
@Composable
fun GlassMenuPanel(backdrop: GlassBackdrop?, modifier: Modifier = Modifier, animate: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
    val tune = buttonTune()
    val shape = RoundedCornerShape(tune.menuRadius.dp)
    val look = tune.glassLook().copy(refraction = tune.menuRefraction.dp, bezel = tune.menuBezel.dp, blur = tune.menuBlur.dp, zoom = 1f)
    val appear = remember { androidx.compose.animation.core.Animatable(if (animate) 0f else 1f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, com.steamtracker.ui.feel.Motion.bouncy()) }
    // Item text: 16 sp medium, with a soft shadow so it reads over busy pictures.
    val itemText = AppTheme.type.body.copy(
        fontSize = 16.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
        shadow = if (AppTheme.colors.isDark) androidx.compose.ui.graphics.Shadow(Color.Black.copy(alpha = 0.5f), androidx.compose.ui.geometry.Offset(0f, 1f), 6f) else null,
    )
    MaterialTheme(typography = MaterialTheme.typography.copy(labelLarge = itemText)) {
        Column(
            modifier
                .graphicsLayer {
                    val a = appear.value
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0f)
                    scaleX = 0.6f + 0.4f * a + (1f - a).coerceAtLeast(0f) * 0.15f
                    scaleY = 0.4f + 0.6f * a
                    alpha = a.coerceIn(0f, 1f)
                }
                // As wide as the longest item (not a fixed big box).
                .width(androidx.compose.foundation.layout.IntrinsicSize.Max)
                .widthIn(min = 150.dp, max = 260.dp)
                .shadow(tune.menuShadow.dp, shape)
                .clip(shape)
                .popupGlass(backdrop, tune.menuRadius.dp, look, tune.menuTint, tune.menuSheen, tune.menuRim)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {})
                .padding(vertical = 4.dp),
            content = content,
        )
    }
}

/**
 * Glass for menus and alerts, made like the tab bar's: the lens, then the same dark (or light) tint,
 * top sheen and light rim, each scaled by its own setting.
 */
@Composable
fun Modifier.popupGlass(backdrop: GlassBackdrop?, radius: androidx.compose.ui.unit.Dp, look: GlassLook, tint: Float, sheenK: Float, rimK: Float): Modifier {
    val c = AppTheme.colors
    val w = Color.White
    fun Color.k(x: Float) = copy(alpha = (alpha * x).coerceIn(0f, 1f))
    val shape = RoundedCornerShape(radius)
    val sheen = if (c.isDark) androidx.compose.ui.graphics.Brush.verticalGradient(0f to w.copy(alpha = 0.09f).k(sheenK), 0.45f to w.copy(alpha = 0.02f).k(sheenK), 1f to Color.Transparent)
    else androidx.compose.ui.graphics.Brush.verticalGradient(0f to w.copy(alpha = 0.34f).k(sheenK), 0.5f to w.copy(alpha = 0.06f).k(sheenK), 1f to w.copy(alpha = 0.12f).k(sheenK))
    val rim = androidx.compose.ui.graphics.Brush.verticalGradient(
        if (c.isDark) listOf(w.copy(alpha = 0.18f).k(rimK), w.copy(alpha = 0.05f).k(rimK))
        else listOf(w.copy(alpha = 0.95f).k(rimK), w.copy(alpha = 0.45f).k(rimK)),
    )
    val fill = (if (c.isDark) Color(0xFF1C1C20) else Color(0xFFF6F8FB)).copy(alpha = tint.coerceIn(0f, 1f))
    return this
        .then(if (backdrop != null) Modifier.liquidGlass(backdrop, radius, look) else Modifier.background(c.floating))
        .background(fill)
        .background(sheen)
        .border(if (c.isDark) 0.5.dp else 1.dp, rim, shape)
}

@Composable
private fun buttonTune(): NavTune = appContainer().navTune.flow(AppTheme.colors.isDark).collectAsState().value

/** White field on the grouped background (Agricompte input). */
@Composable
fun AppTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    background: Color = AppTheme.colors.surface,
    height: Dp = 52.dp,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    clearable: Boolean = false,
    /** Set to focus the field from outside (e.g. open the keyboard when a search page opens). */
    focusRequester: androidx.compose.ui.focus.FocusRequester? = null,
) {
    val c = AppTheme.colors
    Row(
        modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(if (height < 48.dp) Radius.sm else Radius.md))
            .background(background)
            .padding(horizontal = if (height < 48.dp) 10.dp else 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (leadingIcon != null) Icon(leadingIcon, null, tint = c.muted, modifier = Modifier.size(20.dp))
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) {
                Text(tr(placeholder), style = AppTheme.type.body, color = c.muted.copy(alpha = 0.8f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = AppTheme.type.body.copy(color = c.text),
                cursorBrush = SolidColor(c.primary),
                visualTransformation = visualTransformation,
                keyboardOptions = keyboardOptions,
                keyboardActions = keyboardActions,
                modifier = Modifier.fillMaxWidth()
                    .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier),
            )
        }
        if (clearable && value.isNotEmpty()) {
            // Small circle, but a finger-sized (40 dp) tap area around it.
            Box(
                Modifier.size(40.dp).clip(CircleShape).clickable(onClickLabel = tr("Clear")) { onValueChange("") },
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.size(18.dp).clip(CircleShape).background(c.faint), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Clear, "Clear", tint = c.surface, modifier = Modifier.size(12.dp))
                }
            }
        }
    }
}

/** iOS search field: gray capsule on the grouped background. */
@Composable
fun SearchField(value: String, onValueChange: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier, autoFocus: Boolean = false) {
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    val requester = remember { androidx.compose.ui.focus.FocusRequester() }
    if (autoFocus) androidx.compose.runtime.LaunchedEffect(Unit) {
        // After the page's enter animation has started, so the keyboard slides up with it.
        kotlinx.coroutines.delay(150)
        runCatching { requester.requestFocus() }
    }
    AppTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = placeholder,
        modifier = modifier,
        leadingIcon = Icons.Rounded.Search,
        background = AppTheme.colors.field,
        height = 40.dp,
        clearable = true,
        // The keyboard's action key reads "Search" and closes the keyboard (results are already live).
        keyboardOptions = KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
        focusRequester = requester,
    )
}

/** iOS segmented control: gray track, white thumb that slides to the selection. */
@Composable
fun SegmentedControl(options: List<String>, selectedIndex: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val c = AppTheme.colors
    val haptic = com.steamtracker.ui.feel.haptics()
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(40.dp)
            .clip(Ui.Pill)
            .background(c.field)
            .padding(2.dp),
    ) {
        val segment = maxWidth / options.size
        val x by animateDpAsState(segment * selectedIndex, com.steamtracker.ui.feel.Motion.normal(), label = "thumb")
        Box(
            Modifier
                .offset(x = x)
                .width(segment)
                .fillMaxHeight()
                .shadow(4.dp, Ui.Pill, ambientColor = Color.Black, spotColor = Color.Black.copy(alpha = 0.12f))
                .clip(Ui.Pill)
                .background(c.thumb),
        )
        Row(Modifier.fillMaxSize()) {
            options.forEachIndexed { index, label ->
                val selected = index == selectedIndex
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(Ui.Pill)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                            if (index != selectedIndex) haptic.tick()
                            onSelect(index)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        tr(label),
                        style = AppTheme.type.subheadline.copy(fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal),
                        color = c.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 6.dp),
                    )
                }
            }
        }
    }
}

/** Filter chip: white capsule, filled with the accent when active. */
@Composable
fun Chip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val haptic = com.steamtracker.ui.feel.haptics()
    val c = AppTheme.colors
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier
            .heightIn(min = 38.dp)
            .squishy(interaction)
            .clip(Ui.Pill)
            .background(if (selected) c.primary else c.surface)
            .clickable(interactionSource = interaction, indication = null, onClick = { haptic.tick(); onClick() })
            .padding(horizontal = 15.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            tr(text),
            style = AppTheme.type.subheadline.copy(fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium),
            color = if (selected) Color.White else c.text,
        )
    }
}

enum class Tone { Danger, Success, Warning, Neutral, Primary, Gold, Purple }

/** Small colored capsule label (Agricompte Pill). */
@Composable
fun Pill(text: String, tone: Tone, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    val c = AppTheme.colors
    val (fg, bg) = when (tone) {
        Tone.Danger -> c.danger to c.dangerSoft
        Tone.Success -> c.success to c.successSoft
        Tone.Warning -> c.warning to c.warningSoft
        Tone.Neutral -> c.textSoft to c.surfaceAlt
        Tone.Primary -> c.primary to c.primarySoft
        Tone.Gold -> c.gold to c.goldSoft
        Tone.Purple -> c.purple to c.purpleSoft
    }
    Row(
        modifier.clip(Ui.Pill).background(bg).padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (icon != null) Icon(icon, null, tint = fg, modifier = Modifier.size(12.dp))
        Text(text, style = AppTheme.type.footnote.copy(fontWeight = FontWeight.SemiBold), color = fg, maxLines = 1)
    }
}

/** Switch with the toggle haptic (use this everywhere instead of the plain Material switch). */
@Composable
fun AppSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val c = AppTheme.colors
    val haptic = com.steamtracker.ui.feel.haptics()
    androidx.compose.material3.Switch(
        checked = checked,
        onCheckedChange = { haptic.toggle(it); onCheckedChange(it) },
        modifier = modifier,
        colors = androidx.compose.material3.SwitchDefaults.colors(
            checkedTrackColor = c.successFill, checkedThumbColor = Color.White,
            uncheckedThumbColor = Color.White, uncheckedTrackColor = c.surfaceAlt, uncheckedBorderColor = Color.Transparent,
        ),
    )
}

/**
 * Press feedback for any tappable thing (cards, tiles, rows): a soft squeeze while pressed, no ripple,
 * like iOS. Use instead of a bare clickable.
 */
@Composable
fun Modifier.pressable(onClickLabel: String? = null, enabled: Boolean = true, onClick: () -> Unit): Modifier {
    val interaction = remember { MutableInteractionSource() }
    return this.squishy(interaction, 0.97f).clickable(interactionSource = interaction, indication = null, enabled = enabled, onClickLabel = onClickLabel, onClick = onClick)
}

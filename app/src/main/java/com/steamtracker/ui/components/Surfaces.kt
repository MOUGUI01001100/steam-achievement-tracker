package com.steamtracker.ui.components

import com.steamtracker.ui.i18n.tr
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.steamtracker.ui.theme.AppTheme
import com.steamtracker.ui.theme.Radius

object Ui {
    val ScreenPadding = 16.dp
    /** Space under scrolling content so it clears the floating tab bar. */
    val TabBarSpace = 112.dp
    val Hairline = 0.5.dp
    val Pill = RoundedCornerShape(percent = 50)

    /** Spacing scale: use these instead of one-off numbers so every screen breathes the same. */
    object Space { val xs = 4.dp; val s = 8.dp; val m = 12.dp; val l = 16.dp; val xl = 22.dp; val xxl = 32.dp }

    /** Corner scale: small chips and icons, cards, big cards and sheets. */
    object Radius { val s = 10.dp; val m = 16.dp; val l = 22.dp; val xl = 30.dp }
}

/** "Squishy" press feedback used across Agricompte: a quick spring scale while pressed. */
@Composable
fun Modifier.squishy(interaction: MutableInteractionSource, scaleTo: Float = 0.96f): Modifier {
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) scaleTo else 1f, spring(dampingRatio = 0.55f, stiffness = 700f), label = "squishy")
    return graphicsLayer { scaleX = scale; scaleY = scale }
}

/** Plain white (dark: gray) rounded block. */
@Composable
fun Card(
    modifier: Modifier = Modifier,
    padding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.lg))
            .background(AppTheme.colors.surface)
            .padding(padding),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

/** Deep blue wallet-style card for totals (Agricompte "darkCard"). */
@Composable
fun HeroCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val c = AppTheme.colors
    val shape = RoundedCornerShape(Radius.xl)
    Column(
        modifier
            .fillMaxWidth()
            .shadow(if (c.isDark) 20.dp else 16.dp, shape, ambientColor = Color.Black, spotColor = Color.Black.copy(alpha = if (c.isDark) 0.6f else 0.3f))
            .clip(shape)
            .background(Brush.linearGradient(listOf(c.heroTop, c.heroBottom)))
            .then(if (c.isDark) Modifier.border(Ui.Hairline, Color.White.copy(alpha = 0.14f), shape) else Modifier)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        content = content,
    )
}

/** Glass box inside a [HeroCard]: colored icon + label, big white value. */
@Composable
fun HeroStat(icon: ImageVector, tint: Color, label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(Radius.md - 2.dp))
            .background(Color.White.copy(alpha = 0.1f))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(15.dp))
            Text(label, style = AppTheme.type.footnote.copy(fontWeight = FontWeight.SemiBold), color = tint, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(value, style = AppTheme.type.title3, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Uppercase section title above a group. */
@Composable
fun GroupTitle(text: String, modifier: Modifier = Modifier, trailing: (@Composable () -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(tr(text).uppercase(), style = AppTheme.type.footnote.copy(fontWeight = FontWeight.Medium), color = AppTheme.colors.muted, modifier = Modifier.weight(1f))
        trailing?.invoke()
    }
}

@Composable
fun GroupFooter(text: String, modifier: Modifier = Modifier) {
    Text(tr(text), style = AppTheme.type.footnote, color = AppTheme.colors.muted, modifier = modifier.padding(horizontal = 16.dp, vertical = 6.dp))
}

/** Inset grouped list (iOS Settings style). Separate rows with [GroupDivider]. */
@Composable
fun Group(
    modifier: Modifier = Modifier,
    title: String? = null,
    footer: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxWidth()) {
        if (title != null) GroupTitle(title)
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.lg)).background(AppTheme.colors.surface), content = content)
        if (footer != null) GroupFooter(footer)
    }
}

@Composable
fun GroupDivider(start: Dp = 16.dp) {
    HorizontalDivider(Modifier.padding(start = start), thickness = Ui.Hairline, color = AppTheme.colors.divider)
}

/** Shape of one cell of a group rendered item-by-item in a lazy list. */
fun groupCellShape(index: Int, count: Int): Shape {
    val r = Radius.lg
    return when {
        count == 1 -> RoundedCornerShape(r)
        index == 0 -> RoundedCornerShape(topStart = r, topEnd = r)
        index == count - 1 -> RoundedCornerShape(bottomStart = r, bottomEnd = r)
        else -> RoundedCornerShape(0.dp)
    }
}

/** One cell of a lazily rendered group: rounded at the ends, hairline between cells. */
@Composable
fun GroupCell(index: Int, count: Int, modifier: Modifier = Modifier, dividerStart: Dp = 16.dp, content: @Composable () -> Unit) {
    Column(modifier.fillMaxWidth().clip(groupCellShape(index, count)).background(AppTheme.colors.surface)) {
        content()
        if (index < count - 1) GroupDivider(dividerStart)
    }
}

/** Solid colored square with a white glyph (iOS Settings icon). */
@Composable
fun IconTile(icon: ImageVector, color: Color, size: Dp = 30.dp) {
    Box(Modifier.size(size).clip(RoundedCornerShape(size * 0.26f)).background(color), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(size * 0.6f))
    }
}

/**
 * Standard list row: optional icon tile or custom leading, title, subtitle, extra line,
 * value, trailing content and chevron. Pressing highlights the row like UITableView.
 */
@Composable
fun ListRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    iconColor: Color = AppTheme.colors.primary,
    leading: (@Composable () -> Unit)? = null,
    value: String? = null,
    valueColor: Color? = null,
    below: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    chevron: Boolean = onClick != null,
    danger: Boolean = false,
    titleMaxLines: Int = 2,
) {
    val c = AppTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val bg by animateColorAsState(if (pressed) c.pressedRow else Color.Transparent, tween(if (pressed) 0 else 250), label = "row")
    Row(
        modifier
            .fillMaxWidth()
            .background(bg)
            .then(if (onClick != null) Modifier.clickable(interactionSource = interaction, indication = null, onClick = onClick) else Modifier)
            .heightIn(min = 52.dp)
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(13.dp),
    ) {
        when {
            leading != null -> leading()
            icon != null -> IconTile(icon, if (danger) c.dangerFill else iconColor)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(tr(title), style = AppTheme.type.body, color = if (danger) c.danger else c.text, maxLines = titleMaxLines, overflow = TextOverflow.Ellipsis)
            if (!subtitle.isNullOrBlank()) {
                Text(tr(subtitle), style = AppTheme.type.footnote.copy(fontSize = 14.sp, lineHeight = 19.sp), color = c.muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            below?.invoke()
        }
        if (value != null) {
            Text(
                tr(value),
                style = if (valueColor != null) AppTheme.type.body.copy(fontWeight = FontWeight.SemiBold) else AppTheme.type.body,
                color = valueColor ?: c.muted,
                maxLines = 1,
            )
        }
        trailing?.invoke()
        if (chevron) Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = c.faint, modifier = Modifier.size(20.dp))
    }
}

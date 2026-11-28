package com.steamtracker.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.steamtracker.ui.theme.GlassTheme

enum class GlassButtonStyle { Primary, Secondary, Destructive }

@Composable
fun GlassButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: GlassButtonStyle = GlassButtonStyle.Primary,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    loading: Boolean = false,
) {
    val c = GlassTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val shape = GlassDefaults.PillShape
    val content = when (style) {
        GlassButtonStyle.Primary -> c.onAccent
        GlassButtonStyle.Secondary -> c.textPrimary
        GlassButtonStyle.Destructive -> c.danger
    }
    Box(
        modifier = modifier
            .height(52.dp)
            .pressScale(interaction)
            .clip(shape)
            .then(
                if (style == GlassButtonStyle.Primary) {
                    Modifier.background(Brush.horizontalGradient(listOf(c.accent, c.accentSecondary)))
                } else Modifier.background(c.glassFillStrong)
            )
            .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.18f), Color.Transparent)))
            .glassBorder(shape)
            .clickable(interactionSource = interaction, indication = null, enabled = enabled && !loading, onClick = onClick)
            .padding(horizontal = 22.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (loading) {
            CircularProgressIndicator(Modifier.size(22.dp), color = content, strokeWidth = 2.5.dp)
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (icon != null) Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(20.dp))
                Text(text, style = GlassTheme.typography.headline, color = if (enabled) content else content.copy(alpha = 0.4f))
            }
        }
    }
}

@Composable
fun GlassIconButton(icon: ImageVector, contentDescription: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    GlassSurface(modifier = modifier.size(44.dp), shape = CircleShape, strong = true, onClick = onClick) {
        Icon(icon, contentDescription, tint = GlassTheme.colors.textPrimary, modifier = Modifier.align(Alignment.Center).size(22.dp))
    }
}

@Composable
fun GlassTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    val c = GlassTheme.colors
    GlassSurface(modifier = modifier.fillMaxWidth().height(52.dp), shape = GlassDefaults.RowShape) {
        Row(
            Modifier.fillMaxHeight().padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (leadingIcon != null) Icon(leadingIcon, null, tint = c.textSecondary, modifier = Modifier.size(20.dp))
            Box(Modifier.weight(1f)) {
                if (value.isEmpty()) {
                    Text(placeholder, style = GlassTheme.typography.body, color = c.textTertiary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = GlassTheme.typography.body.copy(color = c.textPrimary),
                    cursorBrush = SolidColor(c.accent),
                    visualTransformation = visualTransformation,
                    keyboardOptions = keyboardOptions,
                    keyboardActions = keyboardActions,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/** iOS-style segmented control on a glass track. */
@Composable
fun GlassSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = GlassTheme.colors
    GlassSurface(modifier = modifier.fillMaxWidth().height(40.dp), shape = GlassDefaults.PillShape) {
        Row(Modifier.fillMaxHeight().padding(3.dp)) {
            options.forEachIndexed { index, label ->
                val selected = index == selectedIndex
                val bg by animateColorAsState(if (selected) c.glassSelection else Color.Transparent, label = "segment")
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(GlassDefaults.PillShape)
                        .background(bg)
                        .clickable { onSelect(index) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label,
                        style = GlassTheme.typography.footnote,
                        color = if (selected) c.textPrimary else c.textSecondary,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
fun GlassChip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = GlassTheme.colors
    GlassSurface(
        modifier = modifier.height(34.dp),
        shape = GlassDefaults.PillShape,
        strong = selected,
        tint = if (selected) c.accent.copy(alpha = 0.35f) else Color.Unspecified,
        onClick = onClick,
    ) {
        Text(
            text,
            style = GlassTheme.typography.footnote,
            color = if (selected) c.textPrimary else c.textSecondary,
            modifier = Modifier.align(Alignment.Center).padding(horizontal = 14.dp),
        )
    }
}

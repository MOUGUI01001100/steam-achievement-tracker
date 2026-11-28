package com.steamtracker.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.steamtracker.ui.theme.GlassTheme
import com.steamtracker.ui.theme.LocalHazeState
import dev.chrisbanes.haze.hazeEffect

data class TabItem(val label: String, val icon: ImageVector)

/** Floating pill tab bar with real backdrop blur of the content scrolling beneath it. */
@Composable
fun GlassTabBar(
    items: List<TabItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = GlassTheme.colors
    val haze = LocalHazeState.current
    val shape = GlassDefaults.PillShape
    Row(
        modifier = modifier
            .navigationBarsPadding()
            .padding(horizontal = 40.dp, vertical = 10.dp)
            .height(64.dp)
            .clip(shape)
            .then(if (haze != null) Modifier.hazeEffect(haze, GlassTheme.barStyle) else Modifier.background(c.glassFillStrong))
            .background(c.glassFill)
            .glassBorder(shape)
            .padding(5.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        items.forEachIndexed { index, item ->
            val selected = index == selectedIndex
            val bg by animateColorAsState(if (selected) c.glassSelection else Color.Transparent, label = "tab")
            val tint by animateColorAsState(if (selected) c.accent else c.textSecondary, label = "tabTint")
            val interaction = remember { MutableInteractionSource() }
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .pressScale(interaction, 0.9f)
                    .clip(shape)
                    .background(bg)
                    .clickable(interactionSource = interaction, indication = null) { onSelect(index) },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(item.icon, contentDescription = item.label, tint = tint, modifier = Modifier.size(24.dp))
                Text(item.label, style = GlassTheme.typography.caption2, color = tint)
            }
        }
    }
}

package com.steamtracker.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.steamtracker.ui.theme.GlassTheme
import java.util.Locale

/** Remote image with a glass placeholder; optional grayscale for locked achievements. */
@Composable
fun SteamImage(
    url: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    shape: Shape = GlassDefaults.RowShape,
    grayscale: Boolean = false,
    contentScale: ContentScale = ContentScale.Crop,
) {
    AsyncImage(
        model = url,
        contentDescription = contentDescription,
        contentScale = contentScale,
        colorFilter = if (grayscale) ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }) else null,
        alpha = if (grayscale) 0.6f else 1f,
        modifier = modifier.clip(shape).background(GlassTheme.colors.glassFill),
    )
}

enum class Rarity(val label: String) { UltraRare("Ultra Rare"), VeryRare("Very Rare"), Rare("Rare"), Uncommon("Uncommon"), Common("Common") }

fun rarityOf(percent: Double): Rarity = when {
    percent < 5 -> Rarity.UltraRare
    percent < 10 -> Rarity.VeryRare
    percent < 20 -> Rarity.Rare
    percent < 50 -> Rarity.Uncommon
    else -> Rarity.Common
}

@Composable
fun rarityColor(rarity: Rarity): Color {
    val c = GlassTheme.colors
    return when (rarity) {
        Rarity.UltraRare -> c.gold
        Rarity.VeryRare -> Color(0xFFBF5AF2)
        Rarity.Rare -> c.accent
        Rarity.Uncommon -> c.success
        Rarity.Common -> c.textSecondary
    }
}

/** Small pill showing the global unlock percentage, colored by rarity tier. */
@Composable
fun RarityBadge(percent: Double, modifier: Modifier = Modifier) {
    if (percent < 0) return
    val color = rarityColor(rarityOf(percent))
    Box(
        modifier
            .clip(GlassDefaults.PillShape)
            .background(color.copy(alpha = 0.18f))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(formatPercent(percent), style = GlassTheme.typography.caption2, color = color)
    }
}

fun formatPercent(percent: Double): String =
    if (percent < 10) String.format(Locale.US, "%.1f%%", percent) else String.format(Locale.US, "%.0f%%", percent)

@Composable
fun StatTile(value: String, label: String, modifier: Modifier = Modifier, icon: ImageVector? = null, accent: Color? = null) {
    val c = GlassTheme.colors
    GlassCard(modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (icon != null) Icon(icon, null, tint = accent ?: c.accent, modifier = Modifier.size(20.dp))
            Text(value, style = GlassTheme.typography.title2, color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(label, style = GlassTheme.typography.footnote, color = c.textSecondary, maxLines = 1)
        }
    }
}

@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier, trailing: (@Composable () -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = GlassTheme.typography.title2, color = GlassTheme.colors.textPrimary, modifier = Modifier.weight(1f))
        trailing?.invoke()
    }
}

@Composable
fun LargeTitle(title: String, modifier: Modifier = Modifier, subtitle: String? = null) {
    Column(modifier.fillMaxWidth()) {
        Text(title, style = GlassTheme.typography.largeTitle, color = GlassTheme.colors.textPrimary)
        if (subtitle != null) Text(subtitle, style = GlassTheme.typography.subheadline, color = GlassTheme.colors.textSecondary)
    }
}

@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    val c = GlassTheme.colors
    Column(
        modifier.fillMaxWidth().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        GlassSurface(Modifier.size(72.dp), shape = GlassDefaults.PillShape, strong = true) {
            Icon(icon, null, tint = c.textSecondary, modifier = Modifier.align(Alignment.Center).size(32.dp))
        }
        Text(title, style = GlassTheme.typography.headline, color = c.textPrimary, textAlign = TextAlign.Center)
        Text(message, style = GlassTheme.typography.subheadline, color = c.textSecondary, textAlign = TextAlign.Center)
        if (action != null) {
            Spacer(Modifier.height(6.dp))
            action()
        }
    }
}

@Composable
fun LoadingState(message: String, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        CircularProgressIndicator(color = GlassTheme.colors.accent)
        Spacer(Modifier.height(16.dp))
        Text(message, style = GlassTheme.typography.subheadline, color = GlassTheme.colors.textSecondary)
    }
}

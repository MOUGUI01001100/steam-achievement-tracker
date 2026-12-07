package com.steamtracker.ui.components

import com.steamtracker.ui.i18n.tr
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import com.steamtracker.ui.feel.shimmer
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.border
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.draw.shadow
import com.steamtracker.ui.appContainer
import com.steamtracker.ui.theme.AppTheme
import com.steamtracker.ui.theme.Radius
import java.util.Locale

/** Remote image on a neutral placeholder; optional grayscale for locked achievements. */
@Composable
fun SteamImage(
    url: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(Radius.xs),
    grayscale: Boolean = false,
) {
    // Shines softly until the picture has loaded (skeleton), then shows it.
    var loaded by remember(url) { mutableStateOf(false) }
    AsyncImage(
        model = url,
        contentDescription = contentDescription,
        contentScale = ContentScale.Crop,
        colorFilter = if (grayscale) ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }) else null,
        alpha = if (grayscale) 0.55f else 1f,
        onSuccess = { loaded = true },
        onError = { loaded = true },
        modifier = modifier.clip(shape).then(if (loaded) Modifier.background(AppTheme.colors.surfaceAlt) else Modifier.shimmer()),
    )
}

enum class Rarity(val label: String, val tone: Tone) {
    UltraRare("Ultra rare", Tone.Gold),
    VeryRare("Very rare", Tone.Purple),
    Rare("Rare", Tone.Primary),
    Uncommon("Uncommon", Tone.Success),
    Common("Common", Tone.Neutral),
}

fun rarityOf(percent: Double): Rarity = when {
    percent < 5 -> Rarity.UltraRare
    percent < 10 -> Rarity.VeryRare
    percent < 20 -> Rarity.Rare
    percent < 50 -> Rarity.Uncommon
    else -> Rarity.Common
}

fun formatPercent(percent: Double): String =
    if (percent < 10) String.format(Locale.US, "%.1f%%", percent) else String.format(Locale.US, "%.0f%%", percent)

/** Global unlock percentage as a pill colored by rarity tier. */
@Composable
fun RarityPill(percent: Double, modifier: Modifier = Modifier) {
    if (percent < 0) return
    Pill(formatPercent(percent), rarityOf(percent).tone, modifier)
}

/** iOS large title (34 bold) with optional trailing content. */
@Composable
fun LargeTitle(title: String, modifier: Modifier = Modifier, subtitle: String? = null, trailing: (@Composable () -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(tr(title), style = AppTheme.type.largeTitle, color = AppTheme.colors.text)
            if (subtitle != null) Text(tr(subtitle), style = AppTheme.type.subheadline, color = AppTheme.colors.muted)
        }
        trailing?.invoke()
    }
}

@Composable
fun EmptyState(icon: ImageVector, title: String, message: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    val c = AppTheme.colors
    Column(
        modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // A soft circle behind the icon, like Apple's empty states.
        Box(Modifier.padding(bottom = 6.dp).size(84.dp).clip(androidx.compose.foundation.shape.CircleShape).background(c.primarySoft), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = c.primary, modifier = Modifier.size(40.dp))
        }
        Text(tr(title), style = AppTheme.type.title3, color = c.text, textAlign = TextAlign.Center)
        Text(tr(message), style = AppTheme.type.subheadline, color = c.muted, textAlign = TextAlign.Center)
        if (action != null) {
            Spacer(Modifier.height(8.dp))
            action()
        }
    }
}

@Composable
fun LoadingState(message: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        CircularProgressIndicator(color = AppTheme.colors.primary)
        Spacer(Modifier.height(16.dp))
        Text(message, style = AppTheme.type.subheadline, color = AppTheme.colors.muted)
    }
}

data class AlertAction(val text: String, val primary: Boolean = false, val destructive: Boolean = false, val onClick: () -> Unit)

/** iOS 26 alert (Agricompte iosAlert): rounded floating card, centered text, capsule buttons. */
@Composable
fun IOSAlert(
    title: String,
    message: String?,
    actions: List<AlertAction>,
    onDismiss: () -> Unit,
    dismissible: Boolean = true,
    content: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val c = AppTheme.colors
    val tune = appContainer().navTune.flow(c.isDark).collectAsState().value
    val backdrop = LocalGlassBackdrop.current
    val shape = RoundedCornerShape(tune.alertRadius.dp)
    com.steamtracker.ui.feel.BlurPageBehind()
    // iOS 26: a liquid glass alert drawn in the app's overlay layer; the system dialog otherwise.
    if (backdrop != null && tune.alertGlass >= 0.5f && LocalOverlayHost.current != null) {
        val look = tune.glassLook().copy(refraction = tune.alertRefraction.dp, bezel = tune.alertBezel.dp, blur = tune.alertBlur.dp, zoom = 1f)
        BackHandler(enabled = dismissible, onBack = onDismiss)
        InAppOverlay {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = tune.alertDim.coerceIn(0f, 1f)))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { if (dismissible) onDismiss() },
                contentAlignment = Alignment.Center,
            ) {
                AlertCard(
                    title, message, actions, content,
                    Modifier
                        .padding(horizontal = 36.dp)
                        .shadow(24.dp, shape)
                        .clip(shape)
                        .popupGlass(backdrop, tune.alertRadius.dp, look, tune.alertTint, tune.alertSheen, tune.alertRim)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
                )
            }
        }
        return
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(dismissOnBackPress = dismissible, dismissOnClickOutside = dismissible)) {
        AlertCard(title, message, actions, content, Modifier.clip(shape).background(c.floating))
    }
}

/** The alert card on its own (no overlay), with the alert glass: the live preview in Glass & blur. */
@Composable
fun AlertPreviewCard(backdrop: GlassBackdrop?, modifier: Modifier = Modifier) {
    val c = AppTheme.colors
    val tune = appContainer().navTune.flow(c.isDark).collectAsState().value
    val shape = RoundedCornerShape(tune.alertRadius.dp)
    val look = tune.glassLook().copy(refraction = tune.alertRefraction.dp, bezel = tune.alertBezel.dp, blur = tune.alertBlur.dp, zoom = 1f)
    AlertCard(
        "Liquid glass alert", "This is how alerts look with your current values.",
        listOf(AlertAction("Cancel") {}, AlertAction("OK", primary = true) {}), null,
        modifier.shadow(24.dp, shape).clip(shape).popupGlass(backdrop, tune.alertRadius.dp, look, tune.alertTint, tune.alertSheen, tune.alertRim),
    )
}

@Composable
private fun AlertCard(
    title: String,
    message: String?,
    actions: List<AlertAction>,
    content: (@Composable ColumnScope.() -> Unit)?,
    modifier: Modifier,
) {
    val c = AppTheme.colors
    run {
        Column(
            modifier
                .widthIn(max = 320.dp)
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(tr(title), style = AppTheme.type.headline, color = c.text, textAlign = TextAlign.Center)
            if (!message.isNullOrBlank()) Text(tr(message), style = AppTheme.type.subheadline, color = c.textSoft, textAlign = TextAlign.Center)
            content?.invoke(this)
            Spacer(Modifier.height(10.dp))
            val buttons: @Composable (Modifier) -> Unit = { m ->
                actions.forEach { a ->
                    val bg = when {
                        a.destructive -> c.dangerSoft
                        a.primary -> c.primary
                        else -> c.surfaceAlt
                    }
                    val fg = when {
                        a.destructive -> c.danger
                        a.primary -> Color.White
                        else -> c.text
                    }
                    val interaction = remember { MutableInteractionSource() }
                    Box(
                        m.squishy(interaction)
                            .heightIn(min = 46.dp)
                            .clip(RoundedCornerShape(com.steamtracker.ui.components.Ui.Radius.l))
                            .background(bg)
                            .clickable(interactionSource = interaction, indication = null, onClick = a.onClick),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(tr(a.text), style = AppTheme.type.body.copy(fontWeight = FontWeight.SemiBold), color = fg, modifier = Modifier.padding(horizontal = 12.dp))
                    }
                }
            }
            if (actions.size == 2) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { buttons(Modifier.weight(1f)) }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { buttons(Modifier.fillMaxWidth()) }
            }
        }
    }
}

/** Copies [text] to the clipboard (Android shows its own "Copied" confirmation on 13+). */
fun copyText(context: android.content.Context, text: String, label: String = "Steam Tracker") {
    val cm = context.getSystemService(android.content.ClipboardManager::class.java) ?: return
    cm.setPrimaryClip(android.content.ClipData.newPlainText(label, text))
}

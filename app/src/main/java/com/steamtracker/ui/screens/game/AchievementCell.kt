package com.steamtracker.ui.screens.game

import com.steamtracker.ui.components.pressable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.unit.sp
import com.steamtracker.data.settings.AchievementTag
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.steamtracker.data.FriendProgress
import com.steamtracker.data.local.Achievement
import com.steamtracker.ui.components.ListRow
import com.steamtracker.ui.components.RarityPill
import com.steamtracker.ui.components.SteamImage
import com.steamtracker.ui.formatUnixDate
import com.steamtracker.ui.theme.AppTheme
import java.net.URLEncoder
import java.util.Locale

private val YouTubeRed = Color(0xFFFF3B30)
private val GoogleBlue = Color(0xFF8EC5FF)

/** A push pin (not in the core icon set). */
val PinIcon: ImageVector by lazy {
    ImageVector.Builder("Pin", 24.dp, 24.dp, 24f, 24f).apply {
        path(fill = SolidColor(Color.Black)) {
            moveTo(9f, 3f); lineTo(15f, 3f); lineTo(14f, 9f); lineTo(18f, 13f); lineTo(18f, 15f)
            lineTo(13f, 15f); lineTo(13f, 21f); lineTo(12f, 22f); lineTo(11f, 21f); lineTo(11f, 15f)
            lineTo(6f, 15f); lineTo(6f, 13f); lineTo(10f, 9f); close()
        }
    }.build()
}

/**
 * One achievement (Steam style). Tap opens it: full description, how many players worldwide have
 * it, which friends have it, guide search on YouTube/Google, and pin to the top.
 */
@Composable
fun AchievementCell(
    a: Achievement,
    gameName: String,
    revealed: Boolean,
    expanded: Boolean,
    pinned: Boolean,
    friends: FriendsState,
    onToggle: () -> Unit,
    onPin: () -> Unit,
    tag: AchievementTag? = null,
    onTag: (AchievementTag) -> Unit = {},
    onIcon: () -> Unit = {},
) {
    val c = AppTheme.colors
    val haptic = com.steamtracker.ui.feel.haptics()
    val hiddenLocked = a.hidden && !a.achieved
    val secret = hiddenLocked && !revealed && !expanded
    Column(Modifier.background(if (expanded) c.text.copy(alpha = 0.04f) else Color.Transparent)) {
        ListRow(
            title = if (secret) "Hidden achievement" else a.displayName,
            subtitle = when {
                expanded -> null
                secret -> "Tap to reveal"
                a.description.isNotBlank() -> a.description
                hiddenLocked -> "No description on Steam yet."
                else -> null
            },
            leading = {
                // Tap the icon to see it big. Not clipped: the rare glow spreads outside the icon.
                Box(Modifier.clickable(remember { MutableInteractionSource() }, indication = null, onClickLabel = "View big", onClick = onIcon)) {
                when {
                    secret -> Box(
                        Modifier.size(52.dp).clip(RoundedCornerShape(com.steamtracker.ui.components.Ui.Radius.s)).background(c.surfaceAlt),
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Rounded.Lock, null, tint = c.muted, modifier = Modifier.size(20.dp)) }
                    a.achieved && isRare(a.globalPercent) -> RareGlowIcon(a.iconUrl, 52.dp, cornerRadius = 10.dp)
                    a.achieved -> SteamImage(a.iconUrl, null, Modifier.size(52.dp), shape = RoundedCornerShape(com.steamtracker.ui.components.Ui.Radius.s))
                    a.iconGrayUrl.isNotBlank() -> SteamImage(a.iconGrayUrl, null, Modifier.size(52.dp), shape = RoundedCornerShape(com.steamtracker.ui.components.Ui.Radius.s))
                    else -> SteamImage(a.iconUrl, null, Modifier.size(52.dp), shape = RoundedCornerShape(com.steamtracker.ui.components.Ui.Radius.s), grayscale = true)
                }
                }
            },
            below = belowContent(expanded, a, secret, tag),
            trailing = trailingContent(expanded, pinned, onPin),
            onClick = { haptic.light(); onToggle() },
            chevron = false,
        )
        AnimatedVisibility(expanded, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            Details(a, gameName, friends, tag, onTag)
        }
    }
}

private fun trailingContent(expanded: Boolean, pinned: Boolean, onPin: () -> Unit): (@Composable () -> Unit)? = when {
    expanded -> { { PinButton(pinned, onPin) } }
    pinned -> { { Icon(PinIcon, "Pinned", tint = RareGold, modifier = Modifier.size(16.dp)) } }
    else -> null
}

private fun belowContent(expanded: Boolean, a: Achievement, secret: Boolean, tag: AchievementTag?): (@Composable () -> Unit)? =
    if (expanded) null else {
                {
                    val c = AppTheme.colors
                    Row(Modifier.padding(top = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        RarityPill(a.globalPercent)
                        if (tag != null) TagPill(tag)
                        if (a.achieved) {
                            Icon(Icons.Rounded.CheckCircle, null, tint = c.successFill, modifier = Modifier.size(15.dp))
                            if (a.unlockTime > 0) Text(formatUnixDate(a.unlockTime), style = AppTheme.type.footnote, color = c.muted)
                        } else {
                            Icon(Icons.Rounded.Lock, null, tint = c.faint, modifier = Modifier.size(15.dp))
                            Text(if (secret) "Hidden" else "Locked", style = AppTheme.type.footnote.copy(fontWeight = FontWeight.Medium), color = c.muted)
                        }
                    }
                }
            }

@Composable
private fun PinButton(pinned: Boolean, onPin: () -> Unit) {
    val c = AppTheme.colors
    val haptic = com.steamtracker.ui.feel.haptics()
    Box(
        Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(if (pinned) RareGold.copy(alpha = 0.2f) else c.surfaceAlt)
            .clickable(role = Role.Button, onClickLabel = if (pinned) "Unpin" else "Pin to top") { haptic.confirm(); onPin() },
        contentAlignment = Alignment.Center,
    ) {
        Icon(PinIcon, if (pinned) "Unpin" else "Pin to top", tint = if (pinned) RareGold else c.muted, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun Details(a: Achievement, gameName: String, friends: FriendsState, tag: AchievementTag?, onTag: (AchievementTag) -> Unit) {
    val c = AppTheme.colors
    val uri = LocalUriHandler.current
    val query = remember(a.apiName) { "$gameName ${a.displayName} achievement" }
    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val text = a.description.ifBlank { "No description on Steam yet." }
        Text(text, style = AppTheme.type.subheadline, color = c.muted)
        a.achieved.takeIf { it && a.unlockTime > 0 }?.let {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.CheckCircle, null, tint = c.successFill, modifier = Modifier.size(15.dp))
                Text("Unlocked ${formatUnixDate(a.unlockTime)}", style = AppTheme.type.footnote, color = c.muted)
            }
        }
        if (a.globalPercent >= 0) GlobalBar(a.globalPercent)
        FriendsLine(a, friends)
        // Your own marks: easy to miss, or not going to do it.
        if (!a.achieved) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AchievementTag.entries.forEach { t ->
                val on = tag == t
                val col = if (t == AchievementTag.Missable) Color(0xFFFF9F0A) else c.muted
                Text(
                    com.steamtracker.ui.i18n.tr(if (t == AchievementTag.Missable) "Missable" else "Skip it"),
                    style = AppTheme.type.footnote.copy(fontWeight = FontWeight.SemiBold),
                    color = if (on) Color.White else col,
                    modifier = Modifier
                        .clip(RoundedCornerShape(com.steamtracker.ui.components.Ui.Radius.m))
                        .background(if (on) col.copy(alpha = 0.85f) else col.copy(alpha = 0.14f))
                        .clickable(role = Role.Button) { onTag(t) }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GuideButton("YouTube", Icons.Rounded.PlayArrow, YouTubeRed, Modifier.weight(1f)) {
                runCatching { uri.openUri("https://www.youtube.com/results?search_query=" + enc("$query guide")) }
            }
            GuideButton("Google", Icons.Rounded.Search, GoogleBlue, Modifier.weight(1f)) {
                runCatching { uri.openUri("https://www.google.com/search?q=" + enc(query)) }
            }
        }
    }
}

private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")


/** "4.2% of players · Rare" with a bar (gold when rare). */
@Composable
private fun GlobalBar(percent: Double) {
    val c = AppTheme.colors
    val rare = isRare(percent)
    val color = if (rare) RareGold else c.primary
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(c.text.copy(alpha = 0.1f))) {
            Box(Modifier.fillMaxHeight().fillMaxWidth((percent / 100.0).toFloat().coerceIn(0.02f, 1f)).clip(RoundedCornerShape(3.dp)).background(color))
        }
        Row {
            Text(String.format(Locale.US, "%.1f%% of players worldwide", percent), style = AppTheme.type.footnote, color = if (rare) RareGold else c.muted, modifier = Modifier.weight(1f))
            if (rare) Text("Rare", style = AppTheme.type.footnote.copy(fontWeight = FontWeight.SemiBold), color = RareGold)
        }
    }
}

@Composable
private fun FriendsLine(a: Achievement, friends: FriendsState) {
    val c = AppTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(Icons.Rounded.Person, null, tint = c.muted, modifier = Modifier.size(16.dp))
        when (friends) {
            FriendsState.Idle, FriendsState.Loading -> Text("Checking friends…", style = AppTheme.type.footnote, color = c.muted)
            is FriendsState.Failed -> Text(friends.message, style = AppTheme.type.footnote, color = c.muted)
            is FriendsState.Loaded -> {
                val owners = friends.friends
                val have = owners.filter { a.apiName in it.unlocked }.sortedBy { it.unlocked[a.apiName] ?: 0 }
                when {
                    owners.isEmpty() -> Text("None of your friends has this game.", style = AppTheme.type.footnote, color = c.muted)
                    have.isEmpty() -> Text("None of your ${owners.size} friends with this game has it yet.", style = AppTheme.type.footnote, color = c.muted)
                    else -> {
                        Avatars(have.take(4))
                        Text(
                            (if (have.size <= 2) have.joinToString(" and ") { it.name } else "${have[0].name}, ${have[1].name} +${have.size - 2}") +
                                " · ${have.size} of ${owners.size} friends",
                            style = AppTheme.type.footnote,
                            color = c.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Avatars(list: List<FriendProgress>) {
    val c = AppTheme.colors
    Box {
        list.forEachIndexed { i, f ->
            SteamImage(
                f.avatarUrl, f.name,
                Modifier.offset(x = (i * 15).dp).size(22.dp).border(2.dp, c.bg, CircleShape),
                shape = CircleShape,
            )
        }
        Box(Modifier.size(width = (22 + (list.size - 1) * 15).dp, height = 22.dp))
    }
}

@Composable
private fun GuideButton(label: String, icon: ImageVector, color: Color, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier
            .height(40.dp)
            .clip(RoundedCornerShape(com.steamtracker.ui.components.Ui.Radius.l))
            .background(color.copy(alpha = 0.16f))
            .clickable(role = Role.Button, onClickLabel = "Search $label for a guide", onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(icon, null, tint = color, modifier = Modifier.size(18.dp))
        Text(" $label", style = AppTheme.type.subheadline.copy(fontWeight = FontWeight.SemiBold), color = color)
    }
}

@Composable
private fun TagPill(tag: AchievementTag) {
    val col = if (tag == AchievementTag.Missable) Color(0xFFFF9F0A) else AppTheme.colors.muted
    Text(
        com.steamtracker.ui.i18n.tr(if (tag == AchievementTag.Missable) "Missable" else "Skipped"),
        style = AppTheme.type.caption.copy(fontWeight = FontWeight.SemiBold),
        color = col,
        modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(col.copy(alpha = 0.15f)).padding(horizontal = 7.dp, vertical = 2.dp),
    )
}

/** The achievement big, centred over a dark background, with its glow when rare. Tap anywhere to close. */
@Composable
fun AchievementViewer(a: Achievement, revealed: Boolean, onClose: () -> Unit) {
    val secret = a.hidden && !a.achieved && !revealed
    androidx.compose.ui.window.Dialog(onDismissRequest = onClose, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            Modifier.fillMaxWidth().fillMaxHeight().background(Color.Black.copy(alpha = 0.88f)).pressable(onClickLabel = "Close", onClick = onClose),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.padding(32.dp)) {
                when {
                    secret -> Box(Modifier.size(200.dp).clip(RoundedCornerShape(36.dp)).background(Color(0xFF2A2A2E)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Lock, null, tint = Color.White.copy(alpha = 0.6f), modifier = Modifier.size(64.dp))
                    }
                    a.achieved && isRare(a.globalPercent) -> RareGlowIcon(a.iconUrl, 200.dp, cornerRadius = 36.dp)
                    a.achieved -> SteamImage(a.iconUrl, a.displayName, Modifier.size(200.dp), shape = RoundedCornerShape(36.dp))
                    else -> SteamImage(a.iconGrayUrl.ifBlank { a.iconUrl }, a.displayName, Modifier.size(200.dp), shape = RoundedCornerShape(36.dp), grayscale = a.iconGrayUrl.isBlank())
                }
                Text(if (secret) "Hidden achievement" else a.displayName, style = androidx.compose.ui.text.TextStyle(fontSize = 26.sp, fontWeight = FontWeight.Black), color = Color.White, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                if (!secret && a.description.isNotBlank()) Text(a.description, style = AppTheme.type.body, color = Color.White.copy(alpha = 0.75f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                Text(
                    listOfNotNull(
                        if (a.globalPercent >= 0) String.format(Locale.US, "%.1f%% of players", a.globalPercent) else null,
                        if (a.achieved && a.unlockTime > 0) "Unlocked ${formatUnixDate(a.unlockTime)}" else if (!a.achieved) "Locked" else null,
                    ).joinToString(" · "),
                    style = AppTheme.type.subheadline.copy(fontWeight = FontWeight.SemiBold),
                    color = if (isRare(a.globalPercent)) RareGold else Color.White.copy(alpha = 0.6f),
                )
            }
        }
    }
}

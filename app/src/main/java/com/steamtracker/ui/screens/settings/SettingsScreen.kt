package com.steamtracker.ui.screens.settings

import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Home
import com.steamtracker.ui.components.pressable
import androidx.compose.foundation.shape.RoundedCornerShape
import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material.icons.rounded.Add
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.material.icons.rounded.Close
import com.steamtracker.ui.components.SearchField
import androidx.compose.material.icons.rounded.Warning
import com.steamtracker.ui.components.SegmentedControl
import com.steamtracker.ui.appContainer
import com.steamtracker.notify.Notifications
import com.steamtracker.notify.AchievementWatchService
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.remember
import androidx.compose.runtime.collectAsState
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Switch
import androidx.compose.material.icons.rounded.Notifications
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import android.os.Build
import android.Manifest
import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.steamtracker.BuildConfig
import com.steamtracker.data.SyncState
import com.steamtracker.data.update.UpdateState
import com.steamtracker.ui.appViewModel
import com.steamtracker.ui.components.AlertAction
import com.steamtracker.ui.components.Group
import com.steamtracker.ui.components.GroupDivider
import com.steamtracker.ui.components.ReportTopBlur
import com.steamtracker.ui.components.IOSAlert
import com.steamtracker.ui.components.LargeTitle
import com.steamtracker.ui.components.ListRow
import com.steamtracker.ui.components.SteamImage
import com.steamtracker.ui.components.Ui
import com.steamtracker.ui.theme.AppTheme

@Composable
fun SettingsScreen(
    onNavBar: () -> Unit = {},
    onGameList: () -> Unit = {},
    onSyncHealth: () -> Unit = {},
    onCrashes: () -> Unit = {},
    onHidden: () -> Unit = {},
    /** Opens a settings page: appearance, home, notifications, profiles. */
    onOpen: (String) -> Unit = {},
    viewModel: SettingsViewModel = appViewModel { SettingsViewModel(it.repository, it.updates) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val c = AppTheme.colors
    val uriHandler = LocalUriHandler.current
    var confirmSignOut by rememberSaveable { mutableStateOf(false) }
    val account = state.account
    val sync = state.sync

    val scroll = rememberScrollState()
    ReportTopBlur(scroll)
    com.steamtracker.ui.components.FloatingButtons(title = "Settings")
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            .statusBarsPadding()
            .padding(horizontal = Ui.ScreenPadding)
            .padding(top = 8.dp, bottom = Ui.TabBarSpace),
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        LargeTitle("Settings")
        var query by rememberSaveable { mutableStateOf("") }
        SearchField(query, { query = it }, "Search settings")
        if (query.isNotBlank()) {
            SettingsSearchResults(query, onNavBar = onNavBar, onGameList = onGameList, onSyncHealth = onSyncHealth, onCrashes = onCrashes, onUpdate = viewModel::checkForUpdates, onOpen = onOpen)
            return@Column
        }

        if (account != null) {
            Group {
                ListRow(
                    title = account.personaName.ifBlank { "Steam user" },
                    subtitle = account.steamId,
                    leading = { SteamImage(account.avatarUrl, "Avatar", Modifier.size(56.dp), shape = CircleShape) },
                    onClick = if (account.profileUrl.isNotBlank()) ({ uriHandler.openUri(account.profileUrl) }) else null,
                )
            }
        }

        Group(
            title = "Library",
            footer = "Sync refreshes only the games you played since the last sync. Full resync downloads everything again.",
        ) {
            ListRow(
                title = "Sync now",
                icon = Icons.Rounded.Refresh,
                value = when {
                    sync is SyncState.Running -> if (sync.total > 0) "${sync.done}/${sync.total}" else "Syncing…"
                    (account?.lastSync ?: 0) > 0 -> DateUtils.getRelativeTimeSpanString(account!!.lastSync).toString()
                    else -> "Never"
                },
                onClick = { viewModel.sync(false) },
                chevron = false,
            )
            GroupDivider(59.dp)
            ListRow(
                title = "Full resync",
                icon = Icons.Rounded.Build,
                iconColor = c.tileOrange,
                onClick = { viewModel.sync(true) },
                chevron = false,
            )
            if (sync is SyncState.Failed) {
                GroupDivider(16.dp)
                Text(sync.message, style = AppTheme.type.subheadline, color = c.danger, modifier = Modifier.padding(16.dp))
            }
        }

        // Like the iPhone Settings app: short groups of rows that open their own pages.
        Group {
            NavRow("Appearance", "Theme, accent colour, app icon, language", Icons.Rounded.Star, c.tileIndigo) { onOpen("appearance") }
            GroupDivider(59.dp)
            val notifyOn by appContainer().notify.enabled.collectAsState()
            NavRow("Notifications", if (notifyOn) "Alerts on" else "Alerts off", Icons.Rounded.Notifications, c.tileOrange) { onOpen("notifications") }
            GroupDivider(59.dp)
            val profileCount = appContainer().accounts.profiles.collectAsState().value.size
            NavRow("Profiles", if (profileCount > 1) "$profileCount profiles" else "Switch or add a Steam profile", Icons.Rounded.Person, c.tileIndigo) { onOpen("profiles") }
        }

        Group(title = "App") {
            val hiddenCount = appContainer().gameMarks.hidden.collectAsState().value.size
            ListRow(
                title = "Hidden games",
                icon = Icons.Rounded.Close,
                iconColor = c.tileGray,
                value = if (hiddenCount > 0) "$hiddenCount" else "None",
                onClick = onHidden,
            )
            GroupDivider(59.dp)
            ListRow(
                title = "Software update",
                icon = Icons.Rounded.Settings,
                iconColor = c.tileGray,
                value = when (state.update) {
                    UpdateState.Checking -> "Checking…"
                    UpdateState.UpToDate -> "Up to date"
                    is UpdateState.Available, is UpdateState.ReadyToInstall -> "Available"
                    is UpdateState.Downloading -> "Downloading…"
                    else -> BuildConfig.VERSION_NAME
                },
                onClick = viewModel::checkForUpdates,
            )
        }

        // Developer options: only after tapping the version below 7 times.
        val prefsDev = appContainer().uiPrefs
        val developer by prefsDev.developer.collectAsState()
        if (developer) {
            Group(title = "Developer", footer = "Tuning and diagnostics. Tap the version 7 times again to hide this.") {
                NavRow("Home and game list", "Home style and how games are shown", Icons.Rounded.Home, c.tileTeal) { onOpen("home") }
                GroupDivider(59.dp)
                ListRow(title = "Glass & blur", subtitle = "Tab bar glass, menus and alerts", icon = Icons.Rounded.Settings, iconColor = c.tileGray, onClick = onNavBar)
                GroupDivider(59.dp)
                val health by appContainer().syncHealth.report.collectAsState()
                ListRow(
                    title = "Sync health",
                    subtitle = "What was read from Steam, and what Steam refused",
                    icon = Icons.Rounded.Refresh,
                    iconColor = c.tileTeal,
                    value = when {
                        health?.offline == true -> "Offline"
                        (health?.problems?.size ?: 0) > 0 -> "${health?.problems?.size} issues"
                        else -> null
                    },
                    onClick = onSyncHealth,
                )
                GroupDivider(59.dp)
                val context = LocalContext.current
                // Read off the main thread: the crash folder can hold several files.
                val crashCount by androidx.compose.runtime.produceState(0) {
                    value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { com.steamtracker.data.health.CrashLog.list(context).size }
                }
                ListRow(
                    title = "Crash reports",
                    icon = Icons.Rounded.Warning,
                    iconColor = c.tileOrange,
                    value = if (crashCount > 0) "$crashCount" else "None",
                    onClick = onCrashes,
                )
                GroupDivider(59.dp)
                ListRow(
                    title = "Steam Web API key",
                    icon = Icons.Rounded.Person,
                    iconColor = c.tileTeal,
                    onClick = { uriHandler.openUri("https://steamcommunity.com/dev/apikey") },
                )
                GroupDivider(59.dp)
                ListRow(title = "Turn off developer options", danger = true, chevron = false, onClick = { prefsDev.setDeveloper(false) })
            }
        }

        Group {
            ListRow(
                title = "Sign out",
                icon = Icons.AutoMirrored.Rounded.ExitToApp,
                danger = true,
                onClick = { confirmSignOut = true },
                chevron = false,
            )
        }

        val versionCtx = androidx.compose.ui.platform.LocalContext.current
        var taps by remember { mutableIntStateOf(0) }
        var lastTap by remember { mutableLongStateOf(0L) }
        var toast by remember { mutableStateOf<android.widget.Toast?>(null) }
        val tapHaptic = com.steamtracker.ui.feel.haptics()
        fun say(text: String) {
            // One toast at a time, replaced on each tap (like Android's own build-number taps).
            toast?.cancel()
            toast = android.widget.Toast.makeText(versionCtx, text, android.widget.Toast.LENGTH_SHORT).also { it.show() }
        }
        Text(
            "Steam Tracker ${BuildConfig.VERSION_NAME}\nData from the Steam Web API. Not affiliated with Valve.",
            style = AppTheme.type.footnote,
            color = c.muted,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().align(Alignment.CenterHorizontally).clickable(remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) {
                val now = System.currentTimeMillis()
                // Taps must come in one go: a pause of 2 s starts the count again.
                taps = if (now - lastTap > 2_000) 1 else taps + 1
                lastTap = now
                tapHaptic.tick()
                val on = !prefsDev.developer.value
                when {
                    taps >= 7 -> {
                        taps = 0
                        prefsDev.setDeveloper(on)
                        tapHaptic.confirm()
                        say(if (on) "Developer options on" else "Developer options off")
                    }
                    taps >= 4 -> say("${7 - taps} " + (if (7 - taps == 1) "tap" else "taps") + if (on) " to developer options" else " to hide developer options")
                }
            },
        )
    }

    if (confirmSignOut) {
        IOSAlert(
            title = "Sign out?",
            message = "Your saved account, any API key and all saved achievements will be removed from this phone.",
            actions = listOf(
                AlertAction("Cancel", onClick = { confirmSignOut = false }),
                AlertAction("Sign out", destructive = true, onClick = { confirmSignOut = false; viewModel.signOut() }),
            ),
            onDismiss = { confirmSignOut = false },
        )
    }
}

/** Settings › Notifications: turn achievement notifications on (asks Android's permission first). */
@Composable
private fun NotificationsGroup() {
    val c = AppTheme.colors
    val context = LocalContext.current
    val notify = appContainer().notify
    val enabled by notify.enabled.collectAsState()
    var denied by remember { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        denied = !granted
        if (granted) {
            notify.setEnabled(true)
            AchievementWatchService.startIfEnabled(context)
        }
    }
    fun toggle(on: Boolean) {
        if (!on) {
            notify.setEnabled(false)
            AchievementWatchService.stop(context)
        } else if (Build.VERSION.SDK_INT >= 33 && !Notifications.allowed(context)) {
            ask.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            denied = false
            notify.setEnabled(true)
            AchievementWatchService.startIfEnabled(context)
        }
    }
    Group(
        title = "Notifications",
        footer = if (denied) "Android blocked notifications for this app. Allow them in Android Settings › Apps › Steam Tracker › Notifications."
        else "While you're in a game, the app checks Steam every 10 seconds and tells you the moment you unlock an achievement. Android shows a small ongoing notice while it watches.",
    ) {
        ListRow(
            title = "Achievement unlocked",
            subtitle = if (enabled) "On · within about 10 s while you play" else "Off",
            icon = Icons.Rounded.Notifications,
            iconColor = c.tileOrange,
            trailing = {
                com.steamtracker.ui.components.AppSwitch(checked = enabled,
                    onCheckedChange = ::toggle,
                )
            },
            onClick = { toggle(!enabled) },
            chevron = false,
        )
        val weekly by notify.weekly.collectAsState()
        val nudge by notify.nudge.collectAsState()
        GroupDivider(59.dp)
        ListRow(
            title = "Weekly summary",
            subtitle = "Sunday evening: your unlocks, rare ones and perfect games",
            trailing = { com.steamtracker.ui.components.AppSwitch(checked = weekly, onCheckedChange = notify::setWeekly) },
            chevron = false,
        )
        GroupDivider(59.dp)
        ListRow(
            title = "Almost there",
            subtitle = "A reminder when a game you play is 1–2 achievements from 100%",
            trailing = { com.steamtracker.ui.components.AppSwitch(checked = nudge, onCheckedChange = notify::setNudge) },
            chevron = false,
        )
    }
}

/** Home style right on the Settings page (also in Settings › Game list, with its sliders). */
@Composable
private fun HomeStyleGroup() {
    val c = AppTheme.colors
    val store = appContainer().listTune
    val tune by store.tune.collectAsState()
    Group(
        title = "Home style",
        footer = "The top of your Library. Glass hero (iOS 26), Art tint (iOS 27: colour from the game you play), Cards (HarmonyOS 7). Each comes with a matching list look; fine-tune both in Game list.",
    ) {
        Column(Modifier.padding(12.dp)) {
            SegmentedControl(listOf("Classic", "Glass hero", "Art tint", "Cards"), tune.index("home").coerceIn(0, 3), onSelect = { i ->
                // Each home style comes with its matching list look; Classic goes back to Grouped.
                val list = when (i) { 1 -> 4; 2 -> 5; 3 -> 6; else -> if (tune.style >= 4) 0 else tune.style }
                store.set(mapOf("home" to i.toFloat(), "style" to list.toFloat()))
            })
        }
    }
}

/** One searchable setting: its name, where it lives, extra words it can be found by, and how to open it. */
private class SettingHit(val title: String, val where: String, val words: String, val open: () -> Unit)

/** Settings search: every option in Settings, Game list and Glass & blur, by name. */
@Composable
private fun SettingsSearchResults(
    query: String,
    onNavBar: () -> Unit,
    onGameList: () -> Unit,
    onSyncHealth: () -> Unit,
    onCrashes: () -> Unit,
    onUpdate: () -> Unit,
    onOpen: (String) -> Unit = {},
) {
    val dev by appContainer().uiPrefs.developer.collectAsState()
    val all = remember(dev) {
        listOf(
            SettingHit("Achievement notifications", "Settings › Notifications", "alert unlock notify 10 seconds weekly summary almost", { onOpen("notifications") }),
            SettingHit("Appearance", "Settings", "theme light dark amoled black accent colour icon language french arabic", { onOpen("appearance") }),
            SettingHit("Profiles", "Settings", "account switch add steam profile", { onOpen("profiles") }),
            SettingHit("Software update", "Settings", "update version download apk", onUpdate),
        ) +
            // Home style and Game list are developer tools now, like Glass & blur.
            (if (dev) listOf(
                SettingHit("Home style", "Developer › Home and game list", "classic glass hero art tint cards ios harmony", { onOpen("home") }),
                SettingHit("Game list", "Developer › Home and game list", "list layout art progress perfect animation", onGameList),
            ) + com.steamtracker.data.settings.ListSpecs.map { SettingHit(it.label, "Game list › ${it.section.title}", it.key, onGameList) } else emptyList()) +
            (if (dev) listOf(
                SettingHit("Glass & blur", "Developer", "liquid glass tab bar navbar blur", onNavBar),
                SettingHit("Sync health", "Developer", "missing games refused offline sync refresh", onSyncHealth),
                SettingHit("Crash reports", "Developer", "crash bug error report", onCrashes),
            ) + com.steamtracker.data.settings.TuneSpecs.map { SettingHit(it.label, "Glass & blur › ${it.section.title}", it.key, onNavBar) } else emptyList())
    }
    val q = query.trim().lowercase()
    val hits = all.filter { q in it.title.lowercase() || q in it.where.lowercase() || q in it.words.lowercase() }.take(40)
    if (hits.isEmpty()) {
        Group { ListRow(title = "No settings match “$query”") }
        return
    }
    Group(title = "${hits.size} found") {
        hits.forEachIndexed { i, h ->
            if (i > 0) GroupDivider(16.dp)
            ListRow(title = h.title, subtitle = h.where, onClick = h.open)
        }
    }
}

/** Settings › Language: phone language, English, French or Arabic (right to left). */
@Composable
private fun LanguageGroup() {
    val store = appContainer().lang
    val lang by store.lang.collectAsState()
    Group(title = "Language", footer = "Arabic switches the layout to right to left.") {
        Column(Modifier.padding(12.dp)) {
            SegmentedControl(
                listOf("Phone", "English", "Français", "العربية"),
                com.steamtracker.ui.i18n.Lang.entries.indexOf(lang),
                onSelect = { store.set(com.steamtracker.ui.i18n.Lang.entries[it]) },
            )
        }
    }
}

/** Settings › Accent colour: a row of colour dots; "Game" follows the game you're playing. */
@Composable
private fun AccentGroup() {
    val c = AppTheme.colors
    val store = appContainer().accent
    val accent by store.accent.collectAsState()
    val haptic = com.steamtracker.ui.feel.haptics()
    Group(title = "Accent colour", footer = "Buttons, links, progress and switches. Game takes the colour of the game you're playing.") {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            com.steamtracker.ui.theme.Accent.entries.forEach { a ->
                val selected = a == accent
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(
                                if (a == com.steamtracker.ui.theme.Accent.Game) androidx.compose.ui.graphics.Brush.sweepGradient(listOf(Color(0xFFFF5A5F), Color(0xFFE8B04A), Color(0xFF30D158), Color(0xFF0A84FF), Color(0xFFA77BFF), Color(0xFFFF5A5F)))
                                else androidx.compose.ui.graphics.SolidColor(a.color ?: Color(0xFF0A84FF)),
                            )
                            .border(if (selected) 3.dp else 0.dp, if (selected) c.text else Color.Transparent, CircleShape)
                            .clickable(onClickLabel = a.label) { haptic.tick(); store.set(a) },
                    )
                    Text(com.steamtracker.ui.i18n.tr(a.label), style = AppTheme.type.caption, color = if (selected) c.text else c.muted)
                }
            }
        }
    }
}

/** Settings › Appearance: follow the phone, light, dark or AMOLED black. */
@Composable
private fun ThemeGroup() {
    val prefs = appContainer().uiPrefs
    val mode by prefs.theme.collectAsState()
    Group(title = "Appearance", footer = "AMOLED uses true black everywhere, which saves battery on OLED screens.") {
        Column(Modifier.padding(12.dp)) {
            SegmentedControl(
                com.steamtracker.data.settings.ThemeMode.entries.map { it.label },
                com.steamtracker.data.settings.ThemeMode.entries.indexOf(mode),
                onSelect = { prefs.setTheme(com.steamtracker.data.settings.ThemeMode.entries[it]) },
            )
        }
    }
}

private val IconNames = listOf("Default" to "Blue", "Gold" to "Gold", "Purple" to "Purple", "Black" to "Black", "Red" to "Red")

/** Settings › App icon: pick the home-screen icon colour (the launcher may take a moment to update). */
@Composable
private fun AppIconGroup() {
    val c = AppTheme.colors
    val context = androidx.compose.ui.platform.LocalContext.current
    val pm = context.packageManager
    fun enabled(name: String): Boolean {
        val state = pm.getComponentEnabledSetting(android.content.ComponentName(context, "com.steamtracker.Icon$name"))
        return state == android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_ENABLED ||
            (state == android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DEFAULT && name == "Default")
    }
    var current by remember { mutableStateOf(IconNames.firstOrNull { enabled(it.first) }?.first ?: "Default") }
    val haptic = com.steamtracker.ui.feel.haptics()
    Group(title = "App icon", footer = "Your phone's home screen can take a few seconds to show the new icon.") {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            IconNames.forEach { (name, label) ->
                val bg = when (name) {
                    "Gold" -> com.steamtracker.R.drawable.ic_launcher_background_gold
                    "Purple" -> com.steamtracker.R.drawable.ic_launcher_background_purple
                    "Black" -> com.steamtracker.R.drawable.ic_launcher_background_black
                    "Red" -> com.steamtracker.R.drawable.ic_launcher_background_red
                    else -> com.steamtracker.R.drawable.ic_launcher_background
                }
                val selected = name == current
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        Modifier.size(54.dp).clip(RoundedCornerShape(com.steamtracker.ui.components.Ui.Radius.m))
                            .border(if (selected) 3.dp else 0.dp, if (selected) c.primary else Color.Transparent, RoundedCornerShape(com.steamtracker.ui.components.Ui.Radius.m))
                            .pressable {
                                haptic.confirm()
                                IconNames.forEach { (n, _) ->
                                    pm.setComponentEnabledSetting(
                                        android.content.ComponentName(context, "com.steamtracker.Icon$n"),
                                        if (n == name) android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_ENABLED else android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                                        android.content.pm.PackageManager.DONT_KILL_APP,
                                    )
                                }
                                current = name
                            },
                    ) {
                        androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(bg), null, contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = Modifier.matchParentSize().graphicsLayer { scaleX = 1.5f; scaleY = 1.5f })
                        androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(com.steamtracker.R.drawable.ic_launcher_foreground), null, modifier = Modifier.matchParentSize().graphicsLayer { scaleX = 1.5f; scaleY = 1.5f })
                    }
                    Text(com.steamtracker.ui.i18n.tr(label), style = AppTheme.type.caption, color = if (selected) c.text else c.muted)
                }
            }
        }
    }
}

/** Settings › Profiles: switch between Steam profiles signed in on this phone, or add another. */
@Composable
private fun ProfilesGroup() {
    val c = AppTheme.colors
    val container = appContainer()
    val profiles by container.accounts.profiles.collectAsState()
    val account by container.repository.account.collectAsState()
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    Group(title = "Profiles", footer = "Switching reads that profile's library from Steam again.") {
        profiles.forEachIndexed { i, p ->
            if (i > 0) GroupDivider(59.dp)
            val current = p.steamId == account?.steamId
            ListRow(
                title = p.personaName.ifBlank { p.steamId },
                subtitle = if (current) "Signed in" else "Tap to switch",
                leading = { com.steamtracker.ui.components.SteamImage(p.avatarUrl, null, Modifier.size(32.dp), shape = androidx.compose.foundation.shape.CircleShape) },
                value = if (current) "✓" else null,
                onClick = if (current) null else ({ scope.launch { container.repository.switchProfile(p) } }),
                chevron = false,
            )
        }
        if (profiles.isNotEmpty()) GroupDivider(59.dp)
        ListRow(
            title = "Add another profile",
            icon = Icons.Rounded.Add,
            iconColor = c.tileIndigo,
            onClick = { scope.launch { container.repository.signOut() } },
            chevron = false,
        )
    }
}

@Composable
private fun NavRow(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector, color: Color, onClick: () -> Unit) {
    ListRow(title = title, subtitle = subtitle, icon = icon, iconColor = color, onClick = onClick)
}

/** One Settings page (Appearance, Home and game list, Notifications, Profiles). */
@Composable
fun SettingsPage(kind: String, onBack: () -> Unit, onGameList: () -> Unit) {
    val scroll = rememberScrollState()
    ReportTopBlur(scroll)
    val title = when (kind) { "appearance" -> "Appearance"; "home" -> "Home and game list"; "notifications" -> "Notifications"; else -> "Profiles" }
    com.steamtracker.ui.components.FloatingButtons(left = { com.steamtracker.ui.components.GlassIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onBack) }, title = title)
    Column(
        Modifier.fillMaxSize().verticalScroll(scroll).statusBarsPadding().padding(horizontal = Ui.ScreenPadding).padding(top = 64.dp, bottom = Ui.TabBarSpace),
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        LargeTitle(title)
        when (kind) {
            "appearance" -> { ThemeGroup(); AccentGroup(); AppIconGroup(); LanguageGroup() }
            "home" -> {
                HomeStyleGroup()
                Group(footer = "Layout, pictures, progress, 100% games, animation and the home card's glass.") {
                    ListRow(title = "Game list", subtitle = "Every option for the list and the home card", icon = Icons.Rounded.Settings, iconColor = AppTheme.colors.tileTeal, onClick = onGameList)
                }
            }
            "notifications" -> {
                NotificationsGroup()
                val prefs = appContainer().uiPrefs
                val sounds by prefs.sounds.collectAsState()
                val context = LocalContext.current
                Group(footer = "A soft chime when you unlock an achievement or finish a game. Off by default.") {
                    ListRow(title = "Sounds", icon = Icons.Rounded.Notifications, iconColor = AppTheme.colors.tileOrange, trailing = { com.steamtracker.ui.components.AppSwitch(sounds, onCheckedChange = { on -> prefs.setSounds(on); if (on) com.steamtracker.ui.feel.Chime.play(context) }) }, chevron = false)
                }
            }
            else -> ProfilesGroup()
        }
    }
}

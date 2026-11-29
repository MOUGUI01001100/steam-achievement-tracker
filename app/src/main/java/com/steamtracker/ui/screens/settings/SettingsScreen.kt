package com.steamtracker.ui.screens.settings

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

        Group(title = "App") {
            ListRow(
                title = "Glass & blur",
                subtitle = "Tab bar glass and the blur at the top",
                icon = Icons.Rounded.Settings,
                iconColor = c.tileIndigo,
                onClick = onNavBar,
            )
            GroupDivider(59.dp)
            ListRow(
                title = "Game list",
                subtitle = "Layout, art, progress, 100% games, animation",
                icon = Icons.Rounded.Settings,
                iconColor = c.tileTeal,
                onClick = onGameList,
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
            GroupDivider(59.dp)
            ListRow(
                title = "Steam Web API key",
                icon = Icons.Rounded.Person,
                iconColor = c.tileTeal,
                onClick = { uriHandler.openUri("https://steamcommunity.com/dev/apikey") },
            )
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

        Text(
            "Steam Tracker ${BuildConfig.VERSION_NAME}\nData from the Steam Web API. Not affiliated with Valve.",
            style = AppTheme.type.footnote,
            color = c.muted,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().align(Alignment.CenterHorizontally),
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

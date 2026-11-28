package com.steamtracker.ui.screens.settings

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.steamtracker.BuildConfig
import com.steamtracker.data.SyncState
import com.steamtracker.ui.appViewModel
import com.steamtracker.ui.components.GlassButton
import com.steamtracker.ui.components.GlassButtonStyle
import com.steamtracker.ui.components.GlassCard
import com.steamtracker.ui.components.GlassDefaults
import com.steamtracker.ui.components.LargeTitle
import com.steamtracker.ui.components.SectionHeader
import com.steamtracker.ui.components.SteamImage
import com.steamtracker.ui.theme.GlassTheme

@Composable
fun SettingsScreen(viewModel: SettingsViewModel = appViewModel { SettingsViewModel(it) }) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val c = GlassTheme.colors
    val uriHandler = LocalUriHandler.current
    var confirmSignOut by rememberSaveable { mutableStateOf(false) }
    val account = state.account
    val syncing = state.sync is SyncState.Running

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = GlassDefaults.ScreenPadding)
            .padding(top = 12.dp, bottom = GlassDefaults.TabBarClearance),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        LargeTitle("Settings")
        if (account != null) {
            GlassCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    SteamImage(account.avatarUrl, "Avatar", Modifier.size(56.dp), shape = CircleShape)
                    Column(Modifier.weight(1f)) {
                        Text(account.personaName, style = GlassTheme.typography.headline, color = c.textPrimary)
                        Text(account.steamId, style = GlassTheme.typography.footnote, color = c.textSecondary)
                        Text(
                            if (account.lastSync > 0) "Synced " + DateUtils.getRelativeTimeSpanString(account.lastSync) else "Never synced",
                            style = GlassTheme.typography.footnote,
                            color = c.textTertiary,
                        )
                    }
                }
            }
        }

        SectionHeader("Sync")
        GlassCard(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Normal sync only refreshes games played since the last sync. Full resync re-downloads every game.",
                    style = GlassTheme.typography.footnote,
                    color = c.textSecondary,
                )
                if (state.sync is SyncState.Failed) {
                    Text((state.sync as SyncState.Failed).message, style = GlassTheme.typography.footnote, color = c.danger)
                }
                GlassButton("Sync now", onClick = { viewModel.sync(false) }, icon = Icons.Rounded.Refresh, loading = syncing, modifier = Modifier.fillMaxWidth())
                GlassButton("Full resync", onClick = { viewModel.sync(true) }, style = GlassButtonStyle.Secondary, enabled = !syncing, modifier = Modifier.fillMaxWidth())
            }
        }

        SectionHeader("Account")
        GlassCard(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!account?.profileUrl.isNullOrBlank()) {
                    GlassButton(
                        "Open Steam profile",
                        onClick = { uriHandler.openUri(account!!.profileUrl) },
                        style = GlassButtonStyle.Secondary,
                        icon = Icons.Rounded.Person,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                GlassButton(
                    "Sign out",
                    onClick = { confirmSignOut = true },
                    style = GlassButtonStyle.Destructive,
                    icon = Icons.AutoMirrored.Rounded.ExitToApp,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        Text(
            "Steam Tracker ${BuildConfig.VERSION_NAME} · Data from the Steam Web API. Not affiliated with Valve.",
            style = GlassTheme.typography.caption,
            color = c.textTertiary,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
    }

    if (confirmSignOut) {
        AlertDialog(
            onDismissRequest = { confirmSignOut = false },
            title = { Text("Sign out?") },
            text = { Text("Your API key and all cached achievements will be removed from this device.") },
            confirmButton = {
                TextButton(onClick = { confirmSignOut = false; viewModel.signOut() }) { Text("Sign out", color = c.danger) }
            },
            dismissButton = { TextButton(onClick = { confirmSignOut = false }) { Text("Cancel") } },
        )
    }
}

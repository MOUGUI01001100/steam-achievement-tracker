package com.steamtracker.ui.screens.setup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.steamtracker.ui.appViewModel
import com.steamtracker.ui.components.GlassButton
import com.steamtracker.ui.components.GlassButtonStyle
import com.steamtracker.ui.components.GlassCard
import com.steamtracker.ui.components.GlassDefaults
import com.steamtracker.ui.components.GlassTextField
import com.steamtracker.ui.components.LiquidBackground
import com.steamtracker.ui.components.ProgressRing
import com.steamtracker.ui.theme.GlassTheme

private const val API_KEY_URL = "https://steamcommunity.com/dev/apikey"

@Composable
fun SetupScreen(viewModel: SetupViewModel = appViewModel { SetupViewModel(it) }) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val c = GlassTheme.colors
    val uriHandler = LocalUriHandler.current

    LiquidBackground {
        Column(
            Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(GlassDefaults.ScreenPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Spacer(Modifier.height(32.dp))
            ProgressRing(progress = 0.72f, size = 96.dp, stroke = 9.dp) {
                Icon(Icons.Rounded.Star, null, tint = c.gold, modifier = Modifier.size(40.dp))
            }
            Text("Steam Tracker", style = GlassTheme.typography.largeTitle, color = c.textPrimary)
            Text(
                "Track every achievement across your Steam library.",
                style = GlassTheme.typography.callout,
                color = c.textSecondary,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))

            GlassCard(Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Connect your account", style = GlassTheme.typography.headline, color = c.textPrimary)
                    GlassTextField(
                        value = state.profile,
                        onValueChange = viewModel::onProfileChange,
                        placeholder = "Profile URL, custom URL or SteamID64",
                        leadingIcon = Icons.Rounded.Person,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next),
                    )
                    GlassTextField(
                        value = state.apiKey,
                        onValueChange = viewModel::onApiKeyChange,
                        placeholder = "Steam Web API key",
                        leadingIcon = Icons.Rounded.Lock,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { viewModel.submit() }),
                    )
                    if (state.error != null) {
                        Text(state.error!!, style = GlassTheme.typography.footnote, color = c.danger)
                    }
                    GlassButton(
                        text = "Continue",
                        onClick = viewModel::submit,
                        enabled = state.canSubmit,
                        loading = state.loading,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    GlassButton(
                        text = "Get a free API key",
                        onClick = { uriHandler.openUri(API_KEY_URL) },
                        style = GlassButtonStyle.Secondary,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            GlassCard(Modifier.fillMaxWidth()) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Rounded.Info, null, tint = c.accent, modifier = Modifier.size(20.dp))
                    Text(
                        "Your profile's \"Game details\" must be Public in Steam privacy settings. " +
                            "Your key is stored only on this device and sent only to Steam.",
                        style = GlassTheme.typography.footnote,
                        color = c.textSecondary,
                    )
                }
            }
        }
    }
}

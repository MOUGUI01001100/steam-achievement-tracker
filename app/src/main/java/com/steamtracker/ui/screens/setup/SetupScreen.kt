package com.steamtracker.ui.screens.setup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Star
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
import com.steamtracker.ui.components.AppButton
import com.steamtracker.ui.components.AppTextField
import com.steamtracker.ui.components.ButtonVariant
import com.steamtracker.ui.components.GroupFooter
import com.steamtracker.ui.components.GroupTitle
import com.steamtracker.ui.components.IconTile
import com.steamtracker.ui.components.Ui
import com.steamtracker.ui.theme.AppTheme

private const val API_KEY_URL = "https://steamcommunity.com/dev/apikey"

@Composable
fun SetupScreen(viewModel: SetupViewModel = appViewModel { SetupViewModel(it.repository) }) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val c = AppTheme.colors
    val uriHandler = LocalUriHandler.current

    Column(
        Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Ui.ScreenPadding, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Spacer(Modifier.height(32.dp))
        IconTile(Icons.Rounded.Star, c.primary, size = 76.dp)
        Spacer(Modifier.height(6.dp))
        Text("Steam Tracker", style = AppTheme.type.largeTitle, color = c.text)
        Text(
            "Track every achievement across your Steam library.",
            style = AppTheme.type.callout,
            color = c.muted,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(18.dp))

        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            GroupTitle("Steam account")
            AppTextField(
                value = state.profile,
                onValueChange = viewModel::onProfileChange,
                placeholder = "Steam ID, profile URL or custom URL name",
                leadingIcon = Icons.Rounded.Person,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Uri,
                    imeAction = if (state.keyFieldVisible) ImeAction.Next else ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { viewModel.submit() }),
            )
            if (state.keyFieldVisible) {
                AppTextField(
                    value = state.apiKey,
                    onValueChange = viewModel::onApiKeyChange,
                    placeholder = if (state.keyOptional) "Your Steam Web API key (optional)" else "Steam Web API key",
                    leadingIcon = Icons.Rounded.Lock,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { viewModel.submit() }),
                )
            }
            GroupFooter(
                when {
                    !state.keyOptional ->
                        "Your profile's \"Game details\" must be Public in Steam privacy settings. " +
                            "The key stays on this phone and is only sent to Steam."
                    state.showKey ->
                        "Optional. With your own key, this phone talks to Steam directly. " +
                            "The key stays on this phone and is only sent to Steam."
                    else ->
                        "Your profile and \"Game details\" must be Public in Steam privacy settings."
                },
            )
            state.error?.let { Text(it, style = AppTheme.type.subheadline, color = c.danger, modifier = Modifier.padding(horizontal = 16.dp)) }
        }

        Spacer(Modifier.height(8.dp))
        AppButton("Continue", onClick = viewModel::submit, enabled = state.canSubmit, loading = state.loading, modifier = Modifier.fillMaxWidth())
        if (state.keyOptional) {
            AppButton(
                if (state.showKey) "Continue without an API key" else "Use my own API key",
                onClick = viewModel::toggleKeyField,
                variant = ButtonVariant.Tinted,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (state.keyFieldVisible) {
            AppButton("Get a free API key", onClick = { uriHandler.openUri(API_KEY_URL) }, variant = ButtonVariant.Gray, modifier = Modifier.fillMaxWidth())
        }
    }
}

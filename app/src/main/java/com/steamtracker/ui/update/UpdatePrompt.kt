package com.steamtracker.ui.update

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.steamtracker.data.update.UpdateState
import com.steamtracker.ui.appContainer
import com.steamtracker.ui.components.AlertAction
import com.steamtracker.ui.components.IOSAlert
import com.steamtracker.ui.components.ProgressBar
import com.steamtracker.ui.theme.AppTheme
import kotlin.math.roundToInt

/** Shows the update flow (offer → download → install) as iOS-style alerts over any screen. */
@Composable
fun UpdatePrompt() {
    val updates = appContainer().updates
    val state by updates.state.collectAsStateWithLifecycle()
    when (val s = state) {
        is UpdateState.Available -> IOSAlert(
            title = "Update available",
            message = buildString {
                append("Steam Tracker ${s.release.version} is ready to install.")
                if (s.release.notes.isNotBlank()) append("\n\n").append(s.release.notes.take(400))
            },
            actions = listOf(
                AlertAction("Later", onClick = updates::dismiss),
                AlertAction("Update", primary = true, onClick = { updates.download(s.release) }),
            ),
            onDismiss = updates::dismiss,
        )
        is UpdateState.Downloading -> IOSAlert(
            title = "Downloading update",
            message = "Version ${s.release.version}",
            actions = listOf(AlertAction("Cancel", onClick = updates::dismiss)),
            onDismiss = {},
            dismissible = false,
        ) {
            ProgressBar(s.progress, Modifier.padding(top = 10.dp))
            Text("${(s.progress * 100).roundToInt()}%", style = AppTheme.type.footnote, color = AppTheme.colors.muted)
        }
        is UpdateState.ReadyToInstall -> IOSAlert(
            title = "Ready to install",
            message = "If Android asks, allow Steam Tracker to install apps, come back, then tap Install.",
            actions = listOf(
                AlertAction("Later", onClick = updates::dismiss),
                AlertAction("Install", primary = true, onClick = updates::install),
            ),
            onDismiss = updates::dismiss,
        )
        is UpdateState.Failed -> IOSAlert(
            title = "Update",
            message = s.message,
            actions = listOf(AlertAction("OK", primary = true, onClick = updates::dismiss)),
            onDismiss = updates::dismiss,
        )
        UpdateState.Idle, UpdateState.Checking, UpdateState.UpToDate -> Unit
    }
}

package com.steamtracker.ui.screens.health

import android.content.Intent
import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.steamtracker.data.SyncState
import com.steamtracker.data.health.Crash
import com.steamtracker.data.health.CrashLog
import com.steamtracker.data.local.Game
import com.steamtracker.ui.appContainer
import com.steamtracker.ui.components.AppButton
import com.steamtracker.ui.components.ButtonVariant
import com.steamtracker.ui.components.FloatingButtons
import com.steamtracker.ui.components.ForceTopBlur
import com.steamtracker.ui.components.GlassIconButton
import com.steamtracker.ui.components.Group
import com.steamtracker.ui.components.GroupDivider
import com.steamtracker.ui.components.LargeTitle
import com.steamtracker.ui.components.ListRow
import com.steamtracker.ui.components.Ui
import com.steamtracker.ui.theme.AppTheme

private fun ago(ms: Long): String =
    if (ms <= 0) "never" else DateUtils.getRelativeTimeSpanString(ms, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS).toString()

@Composable
private fun Page(title: String, subtitle: String, onBack: () -> Unit, content: @Composable () -> Unit) {
    ForceTopBlur(on = true)
    FloatingButtons(left = { GlassIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onBack) })
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(top = 60.dp)
            .padding(horizontal = Ui.ScreenPadding)
            .navigationBarsPadding()
            .padding(bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        LargeTitle(title, subtitle = subtitle)
        content()
    }
}

/** Settings › Sync health: when the app last read Steam, and every game Steam didn't fully answer for. */
@Composable
fun SyncHealthScreen(onBack: () -> Unit) {
    val c = AppTheme.colors
    val container = appContainer()
    val report by container.syncHealth.report.collectAsState()
    val sync by container.repository.syncState.collectAsState()
    var stored by remember { mutableStateOf<List<Game>>(emptyList()) }
    LaunchedEffect(sync) { stored = container.repository.allStoredGames() }
    val unread = stored.filter { it.totalAchievements < 0 }
    val none = stored.count { it.totalAchievements == 0 }
    val shown = stored.count { it.totalAchievements > 0 }

    Page("Sync health", "What the app read from Steam, and what Steam refused.", onBack) {
        Group(
            title = "Last sync",
            footer = if (report?.offline == true) "Steam couldn't be reached, so the app shows your saved library. It refreshes on its own when you're back online."
            else "The app refreshes every 30 seconds while it's open.",
        ) {
            ListRow(title = "Status", value = when {
                sync is SyncState.Running -> "Syncing…"
                report?.offline == true -> "Offline"
                report?.error != null -> "Failed"
                else -> "OK"
            })
            GroupDivider(16.dp)
            ListRow(title = "Last full read", value = ago(report?.at ?: 0))
            GroupDivider(16.dp)
            ListRow(title = "Games read", value = report?.let { "${it.read} of ${it.checked}" } ?: "—")
            report?.error?.let {
                GroupDivider(16.dp)
                ListRow(title = "Last error", subtitle = it)
            }
        }
        Group(title = "Your library", footer = "Games without achievements aren't shown in the list.") {
            ListRow(title = "Shown in the list", value = "$shown")
            GroupDivider(16.dp)
            ListRow(title = "Without achievements", value = "$none")
            GroupDivider(16.dp)
            ListRow(title = "Not read yet", value = "${unread.size}")
        }
        val problems = report?.problems.orEmpty()
        if (problems.isNotEmpty() || unread.isNotEmpty()) {
            Group(title = "Games with problems", footer = "These are tried again on every sync.") {
                (problems.map { it.name to it.reason } + unread.filter { u -> problems.none { it.appId == u.appId } }
                    .map { it.name to "Not read yet. Steam hasn't answered for this game." })
                    .forEachIndexed { i, (name, reason) ->
                        if (i > 0) GroupDivider(16.dp)
                        ListRow(title = name, subtitle = reason)
                    }
            }
        }
        AppButton(
            "Refresh everything",
            onClick = { container.repository.fullRefresh() },
            variant = ButtonVariant.Primary,
            enabled = sync !is SyncState.Running,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** Settings › Crash reports: crashes saved on this phone, to share with the developer. */
@Composable
fun CrashReportsScreen(onBack: () -> Unit) {
    val c = AppTheme.colors
    val context = LocalContext.current
    var version by remember { mutableIntStateOf(0) }
    // Files are read off the main thread.
    val crashes by androidx.compose.runtime.produceState(emptyList<Crash>(), version) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { CrashLog.list(context) }
    }
    var open by remember { mutableStateOf<Crash?>(null) }

    Page("Crash reports", "Saved on this phone only. Share one to get it fixed.", onBack) {
        if (crashes.isEmpty()) {
            Group(footer = "If the app ever closes by itself, the report appears here.") {
                ListRow(title = "No crashes", subtitle = "Nothing has gone wrong.")
            }
        } else {
            Group(title = "${crashes.size} saved") {
                crashes.forEachIndexed { i, crash ->
                    if (i > 0) GroupDivider(16.dp)
                    ListRow(
                        title = ago(crash.time),
                        subtitle = crash.title.ifBlank { "Crash" },
                        onClick = { open = if (open == crash) null else crash },
                    )
                    if (open == crash) {
                        Text(
                            crash.text.take(4000),
                            style = AppTheme.type.footnote.copy(fontFamily = FontFamily.Monospace, fontSize = 11.sp),
                            color = c.muted,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            AppButton("Share", onClick = {
                                val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                                    .putExtra(Intent.EXTRA_SUBJECT, "Steam Tracker crash")
                                    .putExtra(Intent.EXTRA_TEXT, crash.text)
                                context.startActivity(Intent.createChooser(send, "Share crash report").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            }, variant = ButtonVariant.Primary, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
            AppButton("Delete all", onClick = { CrashLog.clear(context); version++ }, variant = ButtonVariant.Danger, modifier = Modifier.fillMaxWidth())
        }
    }
}

/** Settings › Hidden games: games hidden from the list with a long-press; tap to bring one back. */
@Composable
fun HiddenGamesScreen(onBack: () -> Unit) {
    val container = appContainer()
    val hidden by container.gameMarks.hidden.collectAsState()
    var games by remember { mutableStateOf<List<Game>>(emptyList()) }
    LaunchedEffect(hidden) { games = container.repository.allStoredGames().filter { it.appId in hidden }.sortedBy { it.name.lowercase() } }
    Page("Hidden games", "Long-press a game in your Library to hide it.", onBack) {
        if (games.isEmpty()) {
            Group { ListRow(title = "No hidden games") }
        } else {
            Group(title = "${games.size} hidden", footer = "Tap a game to show it in your Library again.") {
                games.forEachIndexed { i, g ->
                    if (i > 0) GroupDivider(16.dp)
                    ListRow(title = g.name, value = "Show", onClick = { container.gameMarks.toggleHidden(g.appId) }, chevron = false)
                }
            }
        }
    }
}

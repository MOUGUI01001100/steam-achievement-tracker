package com.steamtracker

import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import com.steamtracker.data.settings.ThemeMode
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import com.steamtracker.notify.AchievementWatchService
import com.steamtracker.ui.screens.game.prewarmRareGlow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import com.steamtracker.ui.navigation.SteamTrackerRoot
import com.steamtracker.ui.theme.SteamTrackerTheme

private const val LIVE_REFRESH_MS = 30_000L

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Opened from a notification: go to that game / achievement.
        com.steamtracker.ui.feel.DeepLinks.from(intent)
        // Rare-achievement glow masks are generated in code; build them in the background now.
        lifecycleScope.launch(Dispatchers.Default) { prewarmRareGlow() }
        enableEdgeToEdge()
        // Achievement notifications (Settings › Notifications), if turned on.
        AchievementWatchService.startIfEnabled(this)
        // While the app is on screen, keep "now playing", unlocks and the list order live.
        val repository = (application as SteamTrackerApp).container.repository
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    repository.syncIfStale()
                    delay(LIVE_REFRESH_MS)
                }
            }
        }
        setContent {
            val mode by (application as SteamTrackerApp).container.uiPrefs.theme.collectAsState()
            val systemDark = androidx.compose.foundation.isSystemInDarkTheme()
            val dark = when (mode) { ThemeMode.Light -> false; ThemeMode.Dark, ThemeMode.Amoled -> true; else -> systemDark }
            // Status and navigation bar icons follow the app's theme (also the in-app Light/Dark choice).
            androidx.compose.runtime.DisposableEffect(dark) {
                val transparent = android.graphics.Color.TRANSPARENT
                enableEdgeToEdge(
                    statusBarStyle = androidx.activity.SystemBarStyle.auto(transparent, transparent) { dark },
                    navigationBarStyle = androidx.activity.SystemBarStyle.auto(transparent, transparent) { dark },
                )
                onDispose { }
            }
            SteamTrackerTheme(
                darkTheme = dark,
                accent = com.steamtracker.ui.theme.rememberAccent(),
                amoled = mode == ThemeMode.Amoled,
            ) {
                SteamTrackerRoot()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Like Agricompte: look for a new version on launch and whenever the app comes back.
        val container = (application as SteamTrackerApp).container
        container.updates.check()
        // Small settings (tab bar values…) from config/remote.json: no new APK needed for those.
        container.remoteConfig.refresh()
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        com.steamtracker.ui.feel.DeepLinks.from(intent)
    }
}

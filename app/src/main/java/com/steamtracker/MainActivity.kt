package com.steamtracker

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
            SteamTrackerTheme(accent = com.steamtracker.ui.theme.rememberAccent()) {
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
}

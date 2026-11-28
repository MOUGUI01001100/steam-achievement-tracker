package com.steamtracker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.steamtracker.ui.navigation.SteamTrackerRoot
import com.steamtracker.ui.theme.SteamTrackerTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SteamTrackerTheme {
                SteamTrackerRoot()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Like Agricompte: look for a new version on launch and whenever the app comes back.
        (application as SteamTrackerApp).container.updates.check()
    }
}

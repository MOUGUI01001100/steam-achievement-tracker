package com.steamtracker.ui.screens.onboarding

import com.steamtracker.ui.i18n.tr
import android.Manifest
import android.content.Context
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.steamtracker.ui.appContainer
import com.steamtracker.ui.components.AppButton
import com.steamtracker.ui.components.ButtonVariant
import com.steamtracker.ui.feel.haptics
import com.steamtracker.ui.screens.library.PerfectBadge
import com.steamtracker.ui.theme.AppTheme

/** Shown once, before the first sign-in. */
object OnboardingPrefs {
    private const val KEY = "onboarded"
    fun done(context: Context) = context.getSharedPreferences("app", Context.MODE_PRIVATE).getBoolean(KEY, false)
    fun finish(context: Context) = context.getSharedPreferences("app", Context.MODE_PRIVATE).edit().putBoolean(KEY, true).apply()
}

private class Page(val title: String, val body: String, val art: @Composable () -> Unit)

/** Three short screens: what the app does, privacy, and achievement notifications. */
@Composable
fun OnboardingScreen(onDone: () -> Unit) {
    val c = AppTheme.colors
    val context = LocalContext.current
    val haptic = haptics()
    val notify = appContainer().notify
    var page by rememberSaveable { mutableIntStateOf(0) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) notify.setEnabled(true)
        OnboardingPrefs.finish(context); onDone()
    }
    val pages = listOf(
        Page("Every achievement, in one place", "Your whole Steam library with progress, rare unlocks and a badge for every game you finish 100%.") {
            PerfectBadge(size = 120.dp)
        },
        Page("Only your public profile", "Sign in with your Steam profile link. No password, nothing to install on your PC. The app only reads what your Steam profile already shows.") {
            Circle(Color(0xFF30D158)) { Icon(Icons.Rounded.Lock, null, tint = Color.White, modifier = Modifier.size(54.dp)) }
        },
        Page("Know the moment you unlock one", "While you play, the app checks Steam every 10 seconds and tells you about each new achievement. You can change this any time in Settings.") {
            Circle(Color(0xFFFF9F0A)) { Icon(Icons.Rounded.Notifications, null, tint = Color.White, modifier = Modifier.size(54.dp)) }
        },
    )
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF0B1A33), c.bg)))) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.weight(1f))
            AnimatedContent(
                page,
                transitionSpec = { (slideInHorizontally { it / 3 } + fadeIn()) togetherWith (slideOutHorizontally { -it / 3 } + fadeOut()) },
                label = "page",
            ) { i ->
                val p = pages[i]
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(22.dp)) {
                    Box(Modifier.height(160.dp), contentAlignment = Alignment.Center) { p.art() }
                    Text(tr(p.title), style = androidx.compose.ui.text.TextStyle(fontSize = 30.sp, fontWeight = FontWeight.Black, lineHeight = 36.sp), color = c.text, textAlign = TextAlign.Center)
                    Text(tr(p.body), style = AppTheme.type.body, color = c.muted, textAlign = TextAlign.Center)
                }
            }
            Spacer(Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 24.dp)) {
                pages.indices.forEach { i ->
                    Box(Modifier.height(8.dp).width(if (i == page) 24.dp else 8.dp).clip(CircleShape).background(if (i == page) c.primary else c.text.copy(alpha = 0.25f)))
                }
            }
            if (page < pages.lastIndex) {
                AppButton("Continue", onClick = { haptic.tick(); page++ }, modifier = Modifier.fillMaxWidth())
            } else {
                AppButton("Turn on notifications", onClick = {
                    haptic.confirm()
                    if (Build.VERSION.SDK_INT >= 33) ask.launch(Manifest.permission.POST_NOTIFICATIONS)
                    else { notify.setEnabled(true); OnboardingPrefs.finish(context); onDone() }
                }, modifier = Modifier.fillMaxWidth())
                AppButton("Not now", onClick = { OnboardingPrefs.finish(context); onDone() }, variant = ButtonVariant.Gray, modifier = Modifier.fillMaxWidth().padding(top = 10.dp))
            }
        }
    }
}

@Composable
private fun Circle(color: Color, content: @Composable () -> Unit) {
    Box(
        Modifier.size(120.dp).clip(CircleShape).background(Brush.linearGradient(listOf(color, color.copy(alpha = 0.6f)))),
        contentAlignment = Alignment.Center,
    ) { content() }
}

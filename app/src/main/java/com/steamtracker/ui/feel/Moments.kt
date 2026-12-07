package com.steamtracker.ui.feel

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.VibrationEffect
import android.os.VibratorManager
import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.steamtracker.ui.appContainer
import com.steamtracker.ui.i18n.tr
import kotlinx.coroutines.delay
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

// ------------------------------------------------------------------ staggered loading

/**
 * Rows appear in a short cascade (each a little after the one above) when a list first fills.
 * [since] is when the list filled; rows that appear later (scrolling) show at once.
 */
fun Modifier.cascade(index: Int, since: Long): Modifier = composed {
    val lift = with(LocalDensity.current) { 18.dp.toPx() }
    val fresh = System.currentTimeMillis() - since < 700
    val v = remember { Animatable(if (fresh) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (v.value < 1f) {
            delay(index.coerceIn(0, 12) * 32L)
            v.animateTo(1f, Motion.normal())
        }
    }
    graphicsLayer {
        alpha = v.value.coerceIn(0f, 1f)
        translationY = (1f - v.value) * lift
    }
}

// ------------------------------------------------------------------ blur choreography

/** While a menu, sheet or alert is open, the page behind it blurs in smoothly (see AppNavigation). */
object PageBlur {
    val count = mutableIntStateOf(0)
}

/** Call inside a menu, sheet or alert: the page blurs while it is shown. */
@Composable
fun BlurPageBehind() {
    DisposableEffect(Unit) {
        PageBlur.count.intValue++
        onDispose { PageBlur.count.intValue-- }
    }
}

// ------------------------------------------------------------------ big-moment haptics

/** Stronger haptics for big moments: a ring completes, a rare unlock, a game hits 100%. */
object BigHaptics {
    fun celebrate(context: Context, big: Boolean = true) {
        val v = runCatching { (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator }.getOrNull() ?: return
        if (!v.hasVibrator()) return
        val prims = intArrayOf(VibrationEffect.Composition.PRIMITIVE_THUD, VibrationEffect.Composition.PRIMITIVE_CLICK, VibrationEffect.Composition.PRIMITIVE_SPIN)
        val effect = if (v.areAllPrimitivesSupported(*prims)) {
            VibrationEffect.startComposition().apply {
                if (big) {
                    addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, 1f)
                    addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.8f, 90)
                    addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 1f, 70)
                } else {
                    addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.7f)
                    addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 1f, 80)
                }
            }.compose()
        } else {
            VibrationEffect.createWaveform(if (big) longArrayOf(0, 40, 80, 30, 60, 50) else longArrayOf(0, 25, 70, 35), -1)
        }
        runCatching { v.vibrate(effect) }
    }
}

// ------------------------------------------------------------------ optional sounds

/** A soft two-note chime, made in code (no sound files). Plays only when Sounds is on (off by default). */
object Chime {
    fun play(context: Context, big: Boolean = false) {
        if (!appContainerOf(context).uiPrefs.sounds.value) return
        thread(name = "chime") {
            runCatching {
                val rate = 44100
                val notes = if (big) listOf(784.0 to 0, 1046.5 to 110, 1318.5 to 220) else listOf(880.0 to 0, 1318.5 to 120)
                val len = rate * (if (big) 1100 else 800) / 1000
                val pcm = ShortArray(len)
                for ((freq, startMs) in notes) {
                    val start = rate * startMs / 1000
                    for (i in start until len) {
                        val t = (i - start).toDouble() / rate
                        val env = exp(-t * 5.5) * minOf(1.0, t * 200)
                        val s = (sin(2 * PI * freq * t) + 0.25 * sin(4 * PI * freq * t)) * env * 0.16
                        pcm[i] = (pcm[i] + (s * Short.MAX_VALUE)).toInt().coerceIn(-32767, 32767).toShort()
                    }
                }
                val track = AudioTrack.Builder()
                    .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                    .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(rate).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .setBufferSizeInBytes(pcm.size * 2)
                    .build()
                track.write(pcm, 0, pcm.size)
                track.play()
                Thread.sleep(len * 1000L / rate + 100)
                track.release()
            }
        }
    }
}

private fun appContainerOf(context: Context) = (context.applicationContext as com.steamtracker.SteamTrackerApp).container

// ------------------------------------------------------------------ live session

/** "● NOW PLAYING · 12:04": the label ticks every second while a game is running. */
@Composable
fun liveLabel(label: String): String {
    val since by appContainer().repository.playingSince.collectAsState()
    // Ticks only while a game is running (it used to recompose the home card every second regardless).
    val now by produceState(System.currentTimeMillis(), since) {
        while (since > 0L) { value = System.currentTimeMillis(); delay(1000) }
    }
    if (since <= 0L) return tr(label)
    val s = ((now - since) / 1000).coerceAtLeast(0)
    val time = if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%d:%02d".format(s / 60, s % 60)
    return tr(label) + " · " + time
}

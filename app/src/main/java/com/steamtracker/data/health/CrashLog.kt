package com.steamtracker.data.health

import android.content.Context
import android.os.Build
import com.steamtracker.BuildConfig
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** A saved crash: when, and the full report text. */
data class Crash(val file: File, val time: Long, val title: String, val text: String)

/**
 * Saves every crash to a file on the phone (Settings › Crash reports), so it can be shared and fixed.
 * Nothing leaves the phone unless the user shares a report.
 */
object CrashLog {
    private const val MAX = 20

    private fun dir(context: Context) = File(context.filesDir, "crashes").apply { mkdirs() }

    fun install(context: Context) {
        val app = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching { write(app, thread, error) }
            previous?.uncaughtException(thread, error)
        }
    }

    private fun write(context: Context, thread: Thread, error: Throwable) {
        val now = System.currentTimeMillis()
        val trace = StringWriter().also { error.printStackTrace(PrintWriter(it)) }.toString()
        val text = buildString {
            appendLine("Steam Tracker ${BuildConfig.VERSION_NAME} crash")
            appendLine("Time: ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(now))}")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
            appendLine("Thread: ${thread.name}")
            appendLine()
            append(trace)
        }
        File(dir(context), "crash-$now.txt").writeText(text)
        dir(context).listFiles()?.sortedByDescending { it.lastModified() }?.drop(MAX)?.forEach { it.delete() }
    }

    fun list(context: Context): List<Crash> =
        dir(context).listFiles { f -> f.name.startsWith("crash-") }.orEmpty()
            .sortedByDescending { it.lastModified() }
            .mapNotNull { f ->
                runCatching {
                    val text = f.readText()
                    // The first line of the stack trace, e.g. "java.lang.IllegalStateException: …".
                    val title = text.lineSequence().dropWhile { it.isNotBlank() }.drop(1).firstOrNull().orEmpty()
                    Crash(f, f.name.removePrefix("crash-").removeSuffix(".txt").toLongOrNull() ?: f.lastModified(), title, text)
                }.getOrNull()
            }

    fun clear(context: Context) {
        dir(context).listFiles()?.forEach { it.delete() }
    }
}

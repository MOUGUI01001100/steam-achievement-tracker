package com.steamtracker.data.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class ReleaseInfo(val version: String, val notes: String, val apkUrl: String, val size: Long)

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val release: ReleaseInfo) : UpdateState
    data class Downloading(val release: ReleaseInfo, val progress: Float) : UpdateState
    /** Downloaded; waiting for the user to allow installs from this app or to confirm. */
    data class ReadyToInstall(val release: ReleaseInfo, val file: File) : UpdateState
    data class Failed(val message: String) : UpdateState
}

/**
 * In-app updates from GitHub Releases (the native-app equivalent of Agricompte's EAS Update):
 * on launch and when the app returns to the foreground it looks for a newer release, offers it,
 * downloads the APK and hands it to Android's package installer.
 */
class UpdateManager(
    private val context: Context,
    /** "owner/repo" whose releases carry the APK. */
    private val repository: String,
    private val currentVersion: String,
    private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    /** Release the user dismissed with "Later"; not offered again until the next launch. */
    private var dismissedVersion: String? = null
    private var lastCheck = 0L
    private var job: Job? = null

    /** Quiet background check (throttled). [manual] reports "up to date" and errors to the UI. */
    fun check(manual: Boolean = false) {
        val now = System.currentTimeMillis()
        if (job?.isActive == true) return
        if (!manual && now - lastCheck < MIN_INTERVAL_MS) return
        if (_state.value is UpdateState.Downloading || _state.value is UpdateState.ReadyToInstall) return
        lastCheck = now
        if (manual) dismissedVersion = null
        job = scope.launch {
            if (manual) _state.value = UpdateState.Checking
            val result = runCatching { fetchLatest() }
            val release = result.getOrNull()
            _state.value = when {
                release != null && isNewer(release.version, currentVersion) && release.version != dismissedVersion ->
                    UpdateState.Available(release)
                result.isFailure && manual -> UpdateState.Failed("Couldn't check for updates. Check your connection and try again.")
                manual -> UpdateState.UpToDate
                else -> UpdateState.Idle
            }
        }
    }

    fun dismiss() {
        when (val s = _state.value) {
            is UpdateState.Available -> dismissedVersion = s.release.version
            is UpdateState.ReadyToInstall -> dismissedVersion = s.release.version
            else -> Unit
        }
        job?.cancel()
        _state.value = UpdateState.Idle
    }

    fun download(release: ReleaseInfo) {
        job?.cancel()
        job = scope.launch {
            _state.value = UpdateState.Downloading(release, 0f)
            val file = runCatching { downloadApk(release) }.getOrElse {
                _state.value = UpdateState.Failed("Download failed. Try again in a moment.")
                return@launch
            }
            _state.value = UpdateState.ReadyToInstall(release, file)
            install()
        }
    }

    /** Opens the system installer, or first the "Install unknown apps" setting for this app. */
    fun install() {
        val s = _state.value as? UpdateState.ReadyToInstall ?: return
        val pm = context.packageManager
        if (!pm.canRequestPackageInstalls()) {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            return
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", s.file)
        context.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    /**
     * Latest release. First from github.com's "latest release" redirect, which has no rate limit:
     * the anonymous GitHub API allows only 60 requests per hour per IP address, and mobile networks
     * share addresses, so it often refused ("Couldn't check for updates"). The API is the fallback.
     */
    private suspend fun fetchLatest(): ReleaseInfo? =
        runCatching { fetchLatestFromWeb() }.getOrNull() ?: fetchLatestFromApi()

    /** github.com/<repo>/releases/latest redirects to …/releases/tag/v1.2.3; the APK name follows the release workflow. */
    private suspend fun fetchLatestFromWeb(): ReleaseInfo? = withContext(Dispatchers.IO) {
        val conn = (URL("https://github.com/$repository/releases/latest").openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 15_000
            instanceFollowRedirects = false
            setRequestProperty("User-Agent", "SteamTracker-Android")
        }
        try {
            if (conn.responseCode !in 300..399) error("HTTP ${conn.responseCode}")
            val location = conn.getHeaderField("Location") ?: error("no redirect")
            val tag = location.substringAfter("/releases/tag/", "").substringBefore('?').substringBefore('#')
            if (tag.isBlank()) return@withContext null // no release yet
            val version = tag.removePrefix("v")
            ReleaseInfo(
                version = version,
                notes = "",
                apkUrl = "https://github.com/$repository/releases/download/$tag/steam-tracker-$version.apk",
                size = 0,
            )
        } finally {
            conn.disconnect()
        }
    }

    private suspend fun fetchLatestFromApi(): ReleaseInfo? = withContext(Dispatchers.IO) {
        val conn = (URL("https://api.github.com/repos/$repository/releases/latest").openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 15_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "SteamTracker-Android")
        }
        try {
            if (conn.responseCode == 404) return@withContext null // no release yet (or repository not public)
            if (conn.responseCode !in 200..299) error("HTTP ${conn.responseCode}")
            val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
            val assets = json.optJSONArray("assets") ?: return@withContext null
            val apk = (0 until assets.length()).map { assets.getJSONObject(it) }
                .firstOrNull { it.optString("name").endsWith(".apk") } ?: return@withContext null
            ReleaseInfo(
                version = json.getString("tag_name").removePrefix("v"),
                notes = json.optString("body").trim(),
                apkUrl = apk.getString("browser_download_url"),
                size = apk.optLong("size"),
            )
        } finally {
            conn.disconnect()
        }
    }

    private suspend fun downloadApk(release: ReleaseInfo): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val target = File(dir, "steam-tracker-${release.version}.apk")
        val conn = (URL(release.apkUrl).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "SteamTracker-Android")
            // Raw bytes, so the length check below compares like with like.
            setRequestProperty("Accept-Encoding", "identity")
        }
        try {
            if (conn.responseCode !in 200..299) error("HTTP ${conn.responseCode}")
            val total = conn.contentLengthLong.takeIf { it > 0 } ?: release.size
            conn.inputStream.use { input ->
                target.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var read = 0L
                    var lastEmit = 0L
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        output.write(buffer, 0, n)
                        read += n
                        if (total > 0 && read - lastEmit > 256 * 1024) {
                            lastEmit = read
                            _state.value = UpdateState.Downloading(release, (read.toFloat() / total).coerceIn(0f, 1f))
                        }
                    }
                    // A connection cut short must not hand a broken APK to the installer
                    // ("There was a problem parsing the package").
                    if (total > 0 && read != total) error("Download incomplete ($read of $total bytes)")
                }
            }
            target
        } catch (e: Exception) {
            target.delete()
            throw e
        } finally {
            conn.disconnect()
        }
    }

    companion object {
        private const val MIN_INTERVAL_MS = 2 * 60 * 1000L

        /** Compares dotted versions numerically: 1.10.0 > 1.9.3. */
        fun isNewer(candidate: String, current: String): Boolean {
            val a = candidate.split('.', '-').map { it.toIntOrNull() ?: 0 }
            val b = current.split('.', '-').map { it.toIntOrNull() ?: 0 }
            for (i in 0 until maxOf(a.size, b.size)) {
                val x = a.getOrElse(i) { 0 }
                val y = b.getOrElse(i) { 0 }
                if (x != y) return x > y
            }
            return false
        }
    }
}

package at.aktionen.app.data.update

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.FileProvider
import at.aktionen.app.data.model.DataJson
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

sealed interface UpdateState {
    data object None : UpdateState
    data class Available(val info: UpdateInfo, val failed: Boolean = false) : UpdateState
    /** [progress] from 0 to 1. */
    data class Downloading(val info: UpdateInfo, val progress: Float) : UpdateState
    /** Downloaded and checked; Android's install window is the next step. */
    data class Ready(val info: UpdateInfo) : UpdateState
}

/**
 * Finds new versions on the GitHub release page and hands the APK to
 * Android's installer. Android asks before it installs, and accepts only an
 * APK signed with the same key as the installed app.
 */
class UpdateRepository(private val context: Context, private val currentVersion: String = installedVersion(context)) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()
    private val infoFile = File(context.filesDir, "update.json")
    private val checkedAtFile = File(context.filesDir, "update_checked_at")
    /** Shared with the installer, see res/xml/update_paths.xml. */
    private val dir = File(context.cacheDir, "update")

    private val _state = MutableStateFlow<UpdateState>(UpdateState.None)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    /** For the screens: looks for a new version in the background. */
    fun check() {
        scope.launch { checkNow() }
    }

    /** Asks GitHub at most every [MAX_AGE_MS]. A failure changes nothing; the next check tries again. */
    suspend fun checkNow() = mutex.withLock {
        if (_state.value is UpdateState.Downloading) return@withLock
        try {
            val checkedAt = checkedAtFile.takeIf { it.exists() }?.readText()?.trim()?.toLongOrNull() ?: 0L
            if (System.currentTimeMillis() - checkedAt >= MAX_AGE_MS) {
                val info = Releases.parse(open(Releases.LATEST_URL).use { it.inputStream.bufferedReader().readText() })
                if (info != null) infoFile.writeText(DataJson.encodeToString(UpdateInfo.serializer(), info))
                checkedAtFile.writeText(System.currentTimeMillis().toString())
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "update check failed: ${e.javaClass.name}: ${e.message}")
        }
        val info = infoFile.takeIf { it.exists() }
            ?.let { runCatching { DataJson.decodeFromString(UpdateInfo.serializer(), it.readText()) }.getOrNull() }
        _state.value = when {
            info == null || !Releases.isNewer(info.version, currentVersion) -> {
                dir.deleteRecursively() // the APK of the version that is now installed
                UpdateState.None
            }
            isComplete(info) -> UpdateState.Ready(info)
            else -> UpdateState.Available(info)
        }
    }

    /** Downloads the new version and opens Android's install window. */
    fun downloadAndInstall() {
        scope.launch {
            mutex.withLock {
                val info = when (val s = _state.value) {
                    is UpdateState.Available -> s.info
                    is UpdateState.Ready -> s.info
                    else -> return@withLock
                }
                try {
                    if (!isComplete(info)) download(info)
                    _state.value = UpdateState.Ready(info)
                    openInstaller(info)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "update failed: ${e.javaClass.name}: ${e.message}")
                    _state.value = UpdateState.Available(info, failed = true)
                }
            }
        }
    }

    private fun apk(info: UpdateInfo) = File(dir, "Aktionen-${info.version}.apk")

    private fun isComplete(info: UpdateInfo): Boolean {
        val file = apk(info)
        return file.exists() && file.length() == info.size && (info.sha256 == null || sha256(file) == info.sha256)
    }

    private fun download(info: UpdateInfo) {
        _state.value = UpdateState.Downloading(info, 0f)
        dir.deleteRecursively()
        dir.mkdirs()
        val part = File(dir, "download.part")
        open(info.url).use { conn ->
            conn.inputStream.use { input ->
                part.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var done = 0L
                    var shown = 0
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        output.write(buffer, 0, n)
                        done += n
                        if (done > info.size) throw IOException("File is larger than expected")
                        val percent = (done * 100 / info.size).toInt()
                        if (percent != shown) {
                            shown = percent
                            _state.value = UpdateState.Downloading(info, percent / 100f)
                        }
                    }
                }
            }
        }
        if (!part.renameTo(apk(info))) throw IOException("Could not save the file")
        if (!isComplete(info)) {
            dir.deleteRecursively()
            throw IOException("Downloaded file is damaged")
        }
    }

    private fun openInstaller(info: UpdateInfo) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.update", apk(info))
        context.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION),
        )
    }

    private fun open(url: String): HttpURLConnection {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 20_000
        conn.readTimeout = 60_000
        conn.setRequestProperty("User-Agent", "Aktionen-App (Android; private family app)")
        if (conn.responseCode != HttpURLConnection.HTTP_OK) {
            val code = conn.responseCode
            conn.disconnect()
            throw IOException("HTTP $code")
        }
        return conn
    }

    private inline fun <T> HttpURLConnection.use(block: (HttpURLConnection) -> T): T =
        try {
            block(this)
        } finally {
            disconnect()
        }

    companion object {
        private const val TAG = "UpdateRepository"
        const val MAX_AGE_MS = 6 * 60 * 60 * 1000L

        fun installedVersion(context: Context): String =
            context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()

        private fun sha256(file: File): String {
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    digest.update(buffer, 0, n)
                }
            }
            return digest.digest().joinToString("") { "%02x".format(it) }
        }
    }
}

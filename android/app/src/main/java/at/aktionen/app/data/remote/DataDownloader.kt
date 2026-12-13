package at.aktionen.app.data.remote

import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** The scraper's output in the public repo (see docs/DECISIONS.md, "Hosting"). */
const val DATA_BASE_URL = "https://raw.githubusercontent.com/gfhhgfhj/aktionen-app/main/data/"

/**
 * Downloads one data file into [dir], keeping the server's ETag so an
 * unchanged file costs one small request (HTTP 304) instead of 5 MB.
 * Blocking: call it on Dispatchers.IO.
 */
class DataDownloader(private val dir: File, private val baseUrl: String = DATA_BASE_URL) {

    fun file(name: String): File = File(dir, name)

    /** Returns true if the file on disk changed. Throws [IOException] on failure. */
    fun fetch(name: String): Boolean {
        dir.mkdirs()
        val target = file(name)
        val etagFile = File(dir, "$name.etag")
        val conn = URL(baseUrl + name).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 20_000
            conn.readTimeout = 60_000
            conn.setRequestProperty("User-Agent", USER_AGENT)
            if (target.exists() && etagFile.exists()) conn.setRequestProperty("If-None-Match", etagFile.readText())
            return when (val code = conn.responseCode) {
                HttpURLConnection.HTTP_NOT_MODIFIED -> false
                HttpURLConnection.HTTP_OK -> {
                    val tmp = File(dir, "$name.tmp")
                    conn.inputStream.use { input -> tmp.outputStream().use { input.copyTo(it) } }
                    if (!tmp.renameTo(target)) {
                        target.delete()
                        if (!tmp.renameTo(target)) throw IOException("Could not save $name")
                    }
                    val etag = conn.getHeaderField("ETag")
                    if (etag != null) etagFile.writeText(etag) else etagFile.delete()
                    true
                }
                else -> throw IOException("HTTP $code for $name")
            }
        } finally {
            conn.disconnect()
        }
    }

    /** Forces a full download next time, e.g. after a file failed to parse. */
    fun forget(name: String) {
        File(dir, "$name.etag").delete()
    }

    private companion object {
        const val USER_AGENT = "Aktionen-App/0.1 (Android; private family app)"
    }
}

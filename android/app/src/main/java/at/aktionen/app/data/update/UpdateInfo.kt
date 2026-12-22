package at.aktionen.app.data.update

import at.aktionen.app.data.model.DataJson
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** A newer version of this app on the GitHub release page. */
@Serializable
data class UpdateInfo(
    val version: String,
    val url: String,
    val size: Long,
    /** Checksum GitHub calculated for the file, lower-case hex. */
    val sha256: String? = null,
    /** The release text, German and English (see CHANGELOG.md). */
    val notes: String = "",
)

@Serializable
private data class Release(
    @SerialName("tag_name") val tag: String,
    val body: String? = null,
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    val assets: List<Asset> = emptyList(),
)

@Serializable
private data class Asset(
    val name: String,
    val size: Long,
    val digest: String? = null,
    @SerialName("browser_download_url") val url: String,
)

object Releases {
    private const val REPO = "gfhhgfhj/aktionen-app"
    const val LATEST_URL = "https://api.github.com/repos/$REPO/releases/latest"
    private const val DOWNLOADS = "https://github.com/$REPO/releases/download/"

    /** Reads GitHub's answer; null if the release has no APK we could install. */
    fun parse(json: String): UpdateInfo? {
        val release = DataJson.decodeFromString(Release.serializer(), json)
        if (release.draft || release.prerelease) return null
        val apk = release.assets.firstOrNull { it.name.endsWith(".apk") && it.url.startsWith(DOWNLOADS) } ?: return null
        return UpdateInfo(
            version = release.tag.removePrefix("v"),
            url = apk.url,
            size = apk.size,
            sha256 = apk.digest?.substringAfter("sha256:", "")?.lowercase()?.takeIf { it.isNotEmpty() },
            notes = release.body.orEmpty(),
        )
    }

    /** True if [version] is higher than [current]: "1.10.0" is newer than "1.9.2". */
    fun isNewer(version: String, current: String): Boolean {
        val a = numbers(version) ?: return false
        val b = numbers(current) ?: return false
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    private val heading = Regex("^\\*\\*(.+?)\\*\\*")

    private fun numbers(version: String): List<Int>? =
        version.split('.').map { it.toIntOrNull() ?: return null }

    /**
     * The bullet points of the German or English part, short enough for the
     * card: only the bold heading if a point has one ("**Produkte ändern:** …").
     */
    fun notes(body: String, german: Boolean): List<String> {
        val part = body.replace("\r\n", "\n")
            .substringAfter(if (german) "**Deutsch**" else "**English**", "")
            .substringBefore("\n\n")
        return part.split(Regex("(?m)^- ")).drop(1)
            .map { it.replace(Regex("\\s+"), " ").trim() }
            .map { heading.find(it)?.groupValues?.get(1)?.trimEnd(':', ' ') ?: it.replace("**", "") }
            .filter { it.isNotEmpty() }
    }
}

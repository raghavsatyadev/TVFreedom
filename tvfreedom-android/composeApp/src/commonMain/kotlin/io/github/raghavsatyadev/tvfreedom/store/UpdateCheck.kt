package io.github.raghavsatyadev.tvfreedom.store

import io.github.raghavsatyadev.tvfreedom.core.TvInfo
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import okio.ByteString.Companion.encodeUtf8
import kotlin.time.Clock

data class ReleaseInfo(
    val tag: String,
    val name: String,
    val notes: String,
    val htmlUrl: String,
    val publishedAt: String,
    val isNewer: Boolean,
    /** The phone app's APK among the release files; empty when the release has none. */
    val apkUrl: String = "",
)

/** Checks GitHub Releases for TVFreedom updates (30-min cache) and builds pre-filled GitHub issue links. */
object UpdateCheck {
    const val REPO = "raghavsatyadev/TVFreedom"
    private const val RELEASES_API = "https://api.github.com/repos/$REPO/releases?per_page=10"
    const val RELEASES_URL = "https://github.com/$REPO/releases/latest"
    private const val CACHE_MS = 30 * 60 * 1000L

    private var lastFetchMs = 0L
    private var cached: List<ReleaseInfo> = emptyList()

    suspend fun fetch(net: Net, currentVersion: String, force: Boolean = false): List<ReleaseInfo> {
        val now = Clock.System.now().toEpochMilliseconds()
        if (!force && cached.isNotEmpty() && now - lastFetchMs < CACHE_MS) return cached
        val raw = net.get(RELEASES_API).decodeToString()
        val arr = Json.parseToJsonElement(raw) as? JsonArray ?: return cached
        val parsed = arr.mapNotNull { el ->
            val o = el as? JsonObject ?: return@mapNotNull null
            if ((o["draft"] as? JsonPrimitive)?.content == "true") return@mapNotNull null
            val tag = (o["tag_name"] as? JsonPrimitive)?.content.orEmpty()
            if (tag.isEmpty()) return@mapNotNull null
            val name = (o["name"] as? JsonPrimitive)?.content.orEmpty().ifEmpty { tag }
            val notes = (o["body"] as? JsonPrimitive)?.content.orEmpty().trim()
            val url = (o["html_url"] as? JsonPrimitive)?.content.orEmpty().ifEmpty { RELEASES_URL }
            val date = (o["published_at"] as? JsonPrimitive)?.content.orEmpty().take(10)
            ReleaseInfo(tag, name, notes, url, date, isNewerVersion(tag, currentVersion), phoneApkUrl(o))
        }
        cached = parsed
        lastFetchMs = now
        return parsed
    }

    /** "TVFreedom-<version>.apk" as release.yml names it; TVFreedomHome.apk (the TV launcher) is not it. */
    private fun phoneApkUrl(release: JsonObject): String =
        (release["assets"] as? JsonArray).orEmpty().firstNotNullOfOrNull { el ->
            val asset = el as? JsonObject ?: return@firstNotNullOfOrNull null
            val file = (asset["name"] as? JsonPrimitive)?.content.orEmpty()
            (asset["browser_download_url"] as? JsonPrimitive)?.content
                ?.takeIf { file.startsWith("TVFreedom-") && file.endsWith(".apk") }
        }.orEmpty()

    /** Compare semantic version strings like "v0.6.0" vs "0.5.1". */
    fun isNewerVersion(candidateTag: String, current: String): Boolean {
        fun nums(s: String) = s.trim().removePrefix("v").removePrefix("V")
            .substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
        val a = nums(candidateTag)
        val b = nums(current)
        val len = maxOf(a.size, b.size)
        for (i in 0 until len) {
            val av = a.getOrElse(i) { 0 }
            val bv = b.getOrElse(i) { 0 }
            if (av != bv) return av > bv
        }
        return false
    }

    /** Build a pre-filled GitHub Issue URL with non-personal TV facts (never serial number or IP). */
    fun issueUrl(info: TvInfo?, appVersion: String, deviceReport: Boolean): String {
        val title = if (deviceReport && info != null) {
            "Device report: ${info.brand} ${info.model}".trim()
        } else if (info != null) {
            "Issue on ${info.brand} ${info.model}".trim()
        } else {
            "TVFreedom feedback"
        }
        val body = buildString {
            appendLine("## Device")
            if (info != null) {
                appendLine("- Brand: ${info.brand}")
                appendLine("- Model: ${info.model}")
                appendLine("- Device: ${info.device}")
                appendLine("- Android: ${info.android} (API ${info.sdk})")
            } else {
                appendLine("- TV model: (not connected)")
            }
            appendLine("- TVFreedom version: $appVersion")
            appendLine()
            if (deviceReport) {
                appendLine("## Notes for community debloat list")
                appendLine("Describe which preinstalled apps are safe to turn off or must be kept on this TV.")
            } else {
                appendLine("## What happened")
                appendLine("Describe what you tried and what happened.")
            }
        }
        return "https://github.com/$REPO/issues/new?title=${urlParam(title)}&body=${urlParam(body)}"
    }

    private fun urlParam(s: String): String = buildString {
        s.encodeUtf8().toByteArray().forEach { b ->
            val ch = b.toInt() and 0xFF
            if (ch in 'a'.code..'z'.code || ch in 'A'.code..'Z'.code || ch in '0'.code..'9'.code || ch == '-'.code || ch == '_'.code || ch == '.'.code) {
                append(ch.toChar())
            } else if (ch == ' '.code) {
                append('+')
            } else {
                append('%')
                append("0123456789ABCDEF"[ch ushr 4])
                append("0123456789ABCDEF"[ch and 0x0F])
            }
        }
    }
}

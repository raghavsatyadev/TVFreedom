package io.github.raghavsatyadev.tvfreedom.store

import io.github.raghavsatyadev.tvfreedom.core.ListFiles
import io.github.raghavsatyadev.tvfreedom.tv.TvApp
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import okio.FileSystem
import okio.Path
import kotlin.time.Clock

data class CachedApps(val savedAtMs: Long, val apps: List<TvApp>)

/** Per-TV disk cache of the last apps list so screens open with last-seen data immediately while refreshing. */
class TvCacheStore(private val fs: FileSystem, private val dir: Path) {

    fun loadApps(tvId: String): CachedApps? = runCatching {
        val f = file(tvId)
        if (!fs.isFile(f)) return null
        val root = Json.parseToJsonElement(fs.readText(f)) as? JsonObject ?: return null
        val ts = (root["savedAtMs"] as? JsonPrimitive)?.longOrNull ?: 0L
        val arr = root["apps"] as? JsonArray ?: return null
        val apps = arr.mapNotNull { el ->
            val o = el as? JsonObject ?: return@mapNotNull null
            val pkg = o.str("pkg").ifEmpty { return@mapNotNull null }
            TvApp(
                pkg = pkg,
                label = o.str("label").ifEmpty { pkg },
                isUser = o.bool("isUser"),
                isDisabled = o.bool("isDisabled"),
                isRunning = false,
                guardReason = o.str("guardReason"),
                breakageWarning = o.str("breakageWarning").takeIf { it.isNotEmpty() },
                iconPng = null,
            )
        }
        CachedApps(ts, apps)
    }.getOrNull()

    fun saveApps(tvId: String, apps: List<TvApp>, nowMs: Long = Clock.System.now().toEpochMilliseconds()) {
        val json = buildJsonObject {
            put("savedAtMs", nowMs)
            put("apps", buildJsonArray {
                apps.forEach { a ->
                    add(buildJsonObject {
                        put("pkg", a.pkg)
                        put("label", a.label)
                        put("isUser", a.isUser)
                        put("isDisabled", a.isDisabled)
                        if (a.guardReason.isNotEmpty()) put("guardReason", a.guardReason)
                        a.breakageWarning?.let { put("breakageWarning", it) }
                    })
                }
            })
        }.toString()
        fs.writeText(file(tvId), json)
    }

    private fun file(tvId: String): Path = dir / "${ListFiles.slug(tvId)}-apps.json"
    private fun JsonObject.str(k: String) = (this[k] as? JsonPrimitive)?.content.orEmpty()
    private fun JsonObject.bool(k: String) = (this[k] as? JsonPrimitive)?.booleanOrNull ?: false
}

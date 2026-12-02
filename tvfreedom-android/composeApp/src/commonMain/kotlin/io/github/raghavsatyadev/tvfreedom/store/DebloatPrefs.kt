package io.github.raghavsatyadev.tvfreedom.store

import io.github.raghavsatyadev.tvfreedom.core.Community
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import okio.FileSystem
import okio.Path

/** Packages the user asked TVFreedom to stop suggesting when debloating. */
class IgnoredAppsStore(private val fs: FileSystem, private val file: Path) {
    fun all(): Set<String> = runCatching {
        if (!fs.isFile(file)) return emptySet()
        Json.parseToJsonElement(fs.readText(file)).jsonArray
            .mapNotNull { it.jsonPrimitive.content.trim().takeIf { s -> s.isNotEmpty() } }
            .toSet()
    }.getOrDefault(emptySet())

    fun add(pkg: String): Set<String> = write(all() + pkg)
    fun remove(pkg: String): Set<String> = write(all() - pkg)
    fun clear(): Set<String> = write(emptySet())
    fun replace(pkgs: Set<String>): Set<String> = write(pkgs)

    private fun write(set: Set<String>): Set<String> {
        val sorted = set.sorted()
        fs.writeText(file, buildJsonArray { sorted.forEach { add(JsonPrimitive(it)) } }.toString())
        return sorted.toSet()
    }
}

/**
 * Optional user-supplied community debloat list cached locally.
 * Supports TVFreedom `.lst` format and cleanyourtv / tellyscope-devices JSON lists.
 * Custom lists can NEVER bypass [io.github.raghavsatyadev.tvfreedom.core.Guard] or the built-in keep list.
 */
class CustomListStore(private val fs: FileSystem, private val file: Path) {
    fun load(): Community? = runCatching {
        if (!fs.isFile(file)) return null
        parseAny(fs.readText(file))
    }.getOrNull()

    fun save(rawText: String): Community {
        val parsed = parseAny(rawText) ?: error("That file is not a supported debloat list (.lst or JSON).")
        fs.writeText(file, rawText)
        return parsed
    }

    fun clear() {
        fs.delete(file, mustExist = false)
    }

    fun hasCustom(): Boolean = fs.isFile(file)

    /** The list exactly as it was saved, or null when there is none. */
    fun raw(): String? = runCatching { if (fs.isFile(file)) fs.readText(file) else null }.getOrNull()

    companion object {
        /** Parse either TVFreedom `.lst` format or a JSON device list into a [Community]. */
        fun parseAny(raw: String): Community? {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return null
            if (!trimmed.startsWith("{") && !trimmed.startsWith("[")) {
                val c = Community(trimmed)
                return c.takeIf { it.models.isNotEmpty() }
            }
            val converted = convertJsonToLst(trimmed) ?: return null
            val c = Community(converted)
            return c.takeIf { it.models.isNotEmpty() }
        }

        /** Convert cleanyourtv / tellyscope-devices style JSON (single device or array of devices) to `.lst`. */
        private fun convertJsonToLst(jsonText: String): String? = runCatching {
            val el = Json.parseToJsonElement(jsonText)
            val devices = when (el) {
                is JsonArray -> el.mapNotNull { it as? JsonObject }
                is JsonObject -> {
                    val nested = el["devices"] as? JsonArray ?: el["models"] as? JsonArray
                    if (nested != null) nested.mapNotNull { it as? JsonObject } else listOf(el)
                }
                else -> emptyList()
            }
            if (devices.isEmpty()) return null
            buildString {
                devices.forEachIndexed { idx, d ->
                    val id = d.str("id").ifEmpty { d.str("name").ifEmpty { "custom-$idx" } }
                    val brand = d.str("brand").ifEmpty { d.str("manufacturer").ifEmpty { "Custom" } }
                    val models = d.strList("models").ifEmpty { listOfNotNull(d.str("model").takeIf { it.isNotEmpty() }) }
                    val devs = d.strList("devices").ifEmpty { listOfNotNull(d.str("device").takeIf { it.isNotEmpty() }) }
                    appendLine("@ $id|$brand|${models.joinToString(",")}|${devs.joinToString(",")}|||")
                    val never = d.strList("protected") + d.strList("never") + d.strList("keep")
                    if (never.isNotEmpty()) appendLine("! ${never.distinct().joinToString(" ")}")
                    val pkgs = d["packages"] as? JsonArray ?: d["apps"] as? JsonArray ?: d["bloat"] as? JsonArray
                    pkgs?.forEach { item ->
                        when (item) {
                            is JsonPrimitive -> {
                                val pkg = item.content.trim()
                                if (pkg.isNotEmpty()) appendLine("brand $pkg # Custom list")
                            }
                            is JsonObject -> {
                                val pkg = item.str("package").ifEmpty { item.str("pkg").ifEmpty { item.str("id") } }
                                if (pkg.isEmpty()) return@forEach
                                val rawCat = item.str("category").ifEmpty { item.str("group") }.lowercase()
                                val cat = mapCategory(rawCat)
                                val note = item.str("description").ifEmpty { item.str("reason").ifEmpty { item.str("note") } }
                                    .replace('\n', ' ').replace('#', ' ').trim()
                                appendLine("$cat $pkg # ${note.ifEmpty { "Custom list" }}")
                            }
                            else -> Unit
                        }
                    }
                }
            }
        }.getOrNull()

        private fun mapCategory(raw: String): String = when {
            "ad" in raw || "promo" in raw || "sponsor" in raw -> "ads"
            "track" in raw || "telemetr" in raw || "analytic" in raw -> "tracking"
            "demo" in raw -> "demo"
            "preload" in raw || "stream" in raw || "game" in raw || "bloat" in raw -> "preloads"
            "brand" in raw || "oem" in raw || "vendor" in raw -> "brand"
            else -> "other"
        }

        private fun JsonObject.str(k: String) = (this[k] as? JsonPrimitive)?.content?.trim().orEmpty()
        private fun JsonObject.strList(k: String): List<String> =
            (this[k] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.content?.trim()?.takeIf { s -> s.isNotEmpty() } }.orEmpty()
    }
}

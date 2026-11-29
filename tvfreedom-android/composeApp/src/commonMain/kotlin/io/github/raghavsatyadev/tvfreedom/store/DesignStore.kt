package io.github.raghavsatyadev.tvfreedom.store

import io.github.raghavsatyadev.tvfreedom.core.ListFiles
import io.github.raghavsatyadev.tvfreedom.core.TvInfo
import io.github.raghavsatyadev.tvfreedom.design.A2uiCodec
import io.github.raghavsatyadev.tvfreedom.design.A2uiDocument
import io.github.raghavsatyadev.tvfreedom.design.A2uiTemplates
import io.github.raghavsatyadev.tvfreedom.design.Design
import io.github.raghavsatyadev.tvfreedom.design.Looks
import io.github.raghavsatyadev.tvfreedom.design.TvLook
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okio.FileSystem
import okio.Path

/** A look or A2UI v1.0 surface the TV's home screen took: its name, timestamp, and serialized JSON. */
data class Take(val name: String, val stamp: String, val json: String) {
    /** Parsed A2UI v1.0 document, upgrading legacy 8-key look takes automatically. */
    val a2ui: A2uiDocument?
        get() = A2uiCodec.parse(json).getOrNull()
            ?: Looks.fromJson(json).getOrNull()?.let { A2uiTemplates.fromLegacyLook(it) }

    /** Legacy [TvLook] summary, or null when invalid. */
    val look: TvLook?
        get() = A2uiCodec.parse(json).getOrNull()?.toLegacyLook()
            ?: Looks.fromJson(json).getOrNull()
}

/**
 * Stores each TV's applied design history (for Undo) plus the user's saved custom / AI A2UI launchers.
 */
class DesignStore(private val fs: FileSystem, private val dir: Path) {

    fun takes(info: TvInfo): List<Take> = runCatching {
        Json.parseToJsonElement(fs.readText(file(info))).jsonArray.map {
            val o = it as JsonObject
            Take(o.str("name"), o.str("stamp"), o.str("json"))
        }.filter { it.a2ui != null }
    }.getOrDefault(emptyList())

    fun add(info: TvInfo, take: Take) = write(info, pushed(takes(info), take))

    /** Drop the newest take and return the one the TV should show now (null: none left). */
    fun undo(info: TvInfo): Take? {
        val left = takes(info).dropLast(1)
        write(info, left)
        return left.lastOrNull()
    }

    /** User's saved custom / AI-generated A2UI launchers (newest first). */
    fun presets(): List<Design> = runCatching {
        Json.parseToJsonElement(fs.readText(presetsFile())).jsonArray.mapNotNull { el ->
            val o = el as? JsonObject ?: return@mapNotNull null
            val doc = A2uiCodec.parse(o.str("json")).getOrNull() ?: return@mapNotNull null
            val name = o.str("name").ifEmpty { doc.dataStr("title", "Custom A2UI") }
            val about = o.str("about").ifEmpty { doc.dataStr("tagline", "Custom A2UI launcher") }
            val badge = o.str("badge").ifEmpty { "Custom" }
            Design(name, about, doc.toLegacyLook(), doc, badge = badge, custom = true)
        }
    }.getOrDefault(emptyList())

    fun savePreset(design: Design) {
        val existing = presets().filterNot { it.name.equals(design.name, ignoreCase = true) }
        val next = listOf(design.copy(custom = true)) + existing.take(MAX_PRESETS - 1)
        writePresets(next)
    }

    fun deletePreset(name: String) {
        writePresets(presets().filterNot { it.name.equals(name, ignoreCase = true) })
    }

    /** Custom wallpaper JPEG kept on the host phone app and sent to the TV when a wallpaper design is applied. */
    fun saveWallpaper(jpg: ByteArray) = fs.writeBytes(wallpaperFile(), jpg)

    fun readWallpaper(): ByteArray? = runCatching {
        val f = wallpaperFile()
        if (fs.isFile(f)) fs.readBytes(f) else null
    }.getOrNull()

    fun clearWallpaper() {
        runCatching { fs.delete(wallpaperFile()) }
    }

    private fun write(info: TvInfo, list: List<Take>) = fs.writeText(file(info), buildJsonArray {
        list.forEach { t -> add(buildJsonObject { put("name", t.name); put("stamp", t.stamp); put("json", t.json) }) }
    }.toString())

    private fun writePresets(list: List<Design>) = fs.writeText(presetsFile(), buildJsonArray {
        list.forEach { d ->
            add(buildJsonObject {
                put("name", d.name)
                put("about", d.about)
                put("badge", d.badge.ifEmpty { "Custom" })
                put("json", A2uiCodec.toJson(d.a2ui))
            })
        }
    }.toString())

    private fun file(info: TvInfo) =
        dir / "${ListFiles.slug(info.model)}-${ListFiles.slug(info.serial.ifEmpty { "noserial" })}.json"

    private fun presetsFile() = dir / "a2ui-presets.json"

    private fun wallpaperFile() = dir / "a2ui-wallpaper.jpg"

    private fun JsonObject.str(k: String) = this[k]?.jsonPrimitive?.content.orEmpty()

    companion object {
        const val KEEP = 20
        const val MAX_PRESETS = 24

        /** [list] with [take] last, the oldest dropped past [KEEP]. */
        fun pushed(list: List<Take>, take: Take): List<Take> = (list + take).takeLast(KEEP)
    }
}

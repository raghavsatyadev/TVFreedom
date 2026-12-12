package io.github.raghavsatyadev.tvfreedom.store

import io.github.raghavsatyadev.tvfreedom.core.TvInfo
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import okio.FileSystem
import okio.Path
import kotlin.time.Clock

/** One TV remembered on this phone: custom name, last address, and cached vitals for instant display. */
data class SavedTv(
    val id: String,
    val name: String,
    val brand: String,
    val model: String,
    val device: String = "",
    val android: String = "",
    val sdk: String = "",
    val serial: String = "",
    val host: String,
    val port: Int = 5555,
    val lastSeenMs: Long = 0L,
    val cachedRamUsedMb: Int? = null,
    val cachedRamTotalMb: Int? = null,
    val cachedStorageUsedMb: Long? = null,
    val cachedStorageTotalMb: Long? = null,
    val cachedAppsCount: Int? = null,
    val cachedDisabledCount: Int? = null,
) {
    val address: String get() = "$host:$port"
    val defaultName: String get() = listOf(brand, model).filter { it.isNotBlank() }.joinToString(" ").ifEmpty { host }
    val displayName: String get() = name.ifBlank { defaultName }

    fun toTvInfo(): TvInfo = TvInfo(
        host = address,
        model = model,
        device = device,
        brand = brand,
        android = android,
        sdk = sdk,
        serial = serial,
    )
}

/** Persistent list of TVs connected from this phone, newest first. */
class SavedTvStore(private val fs: FileSystem, private val file: Path) {

    fun all(): List<SavedTv> = parse() ?: emptyList()

    /** The saved list, or null when the file exists but cannot be parsed. */
    private fun parse(): List<SavedTv>? {
        if (!fs.isFile(file)) return emptyList()
        return runCatching {
            Json.parseToJsonElement(fs.readText(file)).jsonArray.mapNotNull { el ->
                val o = el as? JsonObject ?: return@mapNotNull null
                val host = o.str("host").ifEmpty { return@mapNotNull null }
                SavedTv(
                    id = o.str("id").ifEmpty { host },
                    name = o.str("name"),
                    brand = o.str("brand"),
                    model = o.str("model"),
                    device = o.str("device"),
                    android = o.str("android"),
                    sdk = o.str("sdk"),
                    serial = o.str("serial"),
                    host = host,
                    port = o.int("port") ?: 5555,
                    lastSeenMs = o.long("lastSeenMs") ?: 0L,
                    cachedRamUsedMb = o.int("cachedRamUsedMb"),
                    cachedRamTotalMb = o.int("cachedRamTotalMb"),
                    cachedStorageUsedMb = o.long("cachedStorageUsedMb"),
                    cachedStorageTotalMb = o.long("cachedStorageTotalMb"),
                    cachedAppsCount = o.int("cachedAppsCount"),
                    cachedDisabledCount = o.int("cachedDisabledCount"),
                )
            }.sortedByDescending { it.lastSeenMs }
        }.getOrNull()
    }

    fun find(info: TvInfo): SavedTv? {
        val list = all()
        return info.serial.takeIf { it.isNotEmpty() }?.let { s -> list.firstOrNull { it.serial == s } }
            ?: list.firstOrNull { it.address == info.host || it.host == info.host.substringBeforeLast(':') }
    }

    /** Remember or update [info] at [host]:[port], keeping any custom name and cached stats. */
    fun upsert(info: TvInfo, host: String, port: Int, nowMs: Long = Clock.System.now().toEpochMilliseconds()): SavedTv {
        val list = all().toMutableList()
        val id = idFor(info, host)
        // Same host alone is not enough: another TV may now hold an old address, so only merge into an entry
        // whose serial is unknown or the same.
        val idx = list.indexOfFirst { e ->
            (info.serial.isNotEmpty() && e.serial == info.serial) || e.id == id ||
                (e.host == host && (e.serial.isEmpty() || info.serial.isEmpty() || e.serial == info.serial))
        }
        val prev = list.getOrNull(idx)
        val entry = SavedTv(
            id = prev?.id ?: id,
            name = prev?.name?.ifBlank { "" }.orEmpty(),
            brand = info.brand,
            model = info.model,
            device = info.device,
            android = info.android,
            sdk = info.sdk,
            serial = info.serial.ifEmpty { prev?.serial.orEmpty() },
            host = host,
            port = port,
            lastSeenMs = nowMs,
            cachedRamUsedMb = prev?.cachedRamUsedMb,
            cachedRamTotalMb = prev?.cachedRamTotalMb,
            cachedStorageUsedMb = prev?.cachedStorageUsedMb,
            cachedStorageTotalMb = prev?.cachedStorageTotalMb,
            cachedAppsCount = prev?.cachedAppsCount,
            cachedDisabledCount = prev?.cachedDisabledCount,
        )
        if (idx >= 0) list[idx] = entry else list.add(0, entry)
        write(list.sortedByDescending { it.lastSeenMs })
        return entry
    }

    fun rename(id: String, name: String): List<SavedTv> {
        val next = all().map { if (it.id == id) it.copy(name = name.trim()) else it }
        write(next)
        return next
    }

    fun forget(id: String): List<SavedTv> {
        val next = all().filterNot { it.id == id }
        write(next)
        return next
    }

    fun updateCache(
        id: String,
        ramUsedMb: Int? = null,
        ramTotalMb: Int? = null,
        storageUsedMb: Long? = null,
        storageTotalMb: Long? = null,
        appsCount: Int? = null,
        disabledCount: Int? = null,
        nowMs: Long = Clock.System.now().toEpochMilliseconds(),
    ): List<SavedTv> {
        val current = all()
        if (current.none { it.id == id }) return current
        val next = current.map {
            if (it.id != id) it else it.copy(
                lastSeenMs = nowMs,
                cachedRamUsedMb = ramUsedMb ?: it.cachedRamUsedMb,
                cachedRamTotalMb = ramTotalMb ?: it.cachedRamTotalMb,
                cachedStorageUsedMb = storageUsedMb ?: it.cachedStorageUsedMb,
                cachedStorageTotalMb = storageTotalMb ?: it.cachedStorageTotalMb,
                cachedAppsCount = appsCount ?: it.cachedAppsCount,
                cachedDisabledCount = disabledCount ?: it.cachedDisabledCount,
            )
        }
        write(next)
        return next
    }

    private fun write(list: List<SavedTv>) {
        // An unreadable file would be replaced by this list and every other saved TV lost: keep a copy first.
        if (fs.isFile(file) && parse() == null) {
            runCatching { fs.copy(file, file.parent!! / "saved_tvs.unreadable.json") }
        }
        fs.writeText(file, buildJsonArray {
            list.forEach { t ->
                add(buildJsonObject {
                    put("id", t.id)
                    put("name", t.name)
                    put("brand", t.brand)
                    put("model", t.model)
                    put("device", t.device)
                    put("android", t.android)
                    put("sdk", t.sdk)
                    put("serial", t.serial)
                    put("host", t.host)
                    put("port", t.port)
                    put("lastSeenMs", t.lastSeenMs)
                    t.cachedRamUsedMb?.let { put("cachedRamUsedMb", it) }
                    t.cachedRamTotalMb?.let { put("cachedRamTotalMb", it) }
                    t.cachedStorageUsedMb?.let { put("cachedStorageUsedMb", it) }
                    t.cachedStorageTotalMb?.let { put("cachedStorageTotalMb", it) }
                    t.cachedAppsCount?.let { put("cachedAppsCount", it) }
                    t.cachedDisabledCount?.let { put("cachedDisabledCount", it) }
                })
            }
        }.toString())
    }

    private fun idFor(info: TvInfo, host: String): String =
        info.serial.takeIf { it.isNotBlank() } ?: "${info.brand}_${info.model}_$host".lowercase().replace(Regex("[^a-z0-9._-]"), "_")

    private fun JsonObject.str(k: String) = this[k]?.jsonPrimitive?.content.orEmpty()
    private fun JsonObject.int(k: String) = this[k]?.jsonPrimitive?.intOrNull
    private fun JsonObject.long(k: String) = this[k]?.jsonPrimitive?.longOrNull
}

/** Plain "just now / 5m ago / 2h ago / 3d ago" label for a saved TV's last-seen timestamp. */
fun formatAge(lastSeenMs: Long, nowMs: Long = Clock.System.now().toEpochMilliseconds()): String {
    if (lastSeenMs <= 0L) return ""
    val secs = ((nowMs - lastSeenMs) / 1000L).coerceAtLeast(0L)
    return when {
        secs < 60 -> "just now"
        secs < 3600 -> "${secs / 60}m ago"
        secs < 86_400 -> "${secs / 3600}h ago"
        else -> "${secs / 86_400}d ago"
    }
}

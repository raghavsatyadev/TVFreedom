package io.github.raghavsatyadev.tvfreedom.store

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put

/**
 * Every TVFreedom phone setting as one JSON document, so an AI agent can read or set all of them at
 * once. The format is published as `docs/settings.schema.json`; see `docs/agent-settings.md`.
 *
 * Import applies only the fields present and checks each one: a bad field is reported and skipped,
 * the rest still apply. Unknown keys are reported as ignored.
 */
class SettingsTransfer(private val storage: Storage) {
    private val s get() = storage.settings

    fun exportJson(): String = json.encodeToString(JsonObject.serializer(), buildJsonObject {
        put("\$schema", SCHEMA_URL)
        put("schemaVersion", SCHEMA_VERSION)
        put("app", APP_ID)
        put("ai", s.ai.name)
        put("termuxModel", s.termuxModel.name)
        put("claudeKey", s.claudeKey)
        put("claudeModel", s.claudeModel)
        put("uninstallUserApps", s.uninstallUserApps)
        put("stopUpdates", s.stopUpdates)
        put("brandColor", s.brandColor)
        put("onboarded", s.onboarded)
        put("lastAddress", s.lastAddress)
        put("customListUrl", s.customListUrl)
        put("remoteHaptics", s.remoteHaptics)
        put("remoteShortcuts", strings(split(s.remoteShortcuts)))
        put("checkUpdates", s.checkUpdates)
        put("knownClients", strings(split(s.knownClients)))
        put("ignoredApps", strings(storage.ignoredApps.all().sorted()))
        put("customList", storage.customLists.raw()?.let(::JsonPrimitive) ?: JsonNull)
    })

    /** Applies [text] and returns the result document as JSON. */
    fun importJson(text: String): String {
        val root = try {
            json.parseToJsonElement(text).jsonObject
        } catch (e: Exception) {
            return result(emptyList(), emptyList(), listOf("Not a valid settings file: ${e.message}"))
        }
        val applied = mutableListOf<String>()
        val ignored = (root.keys - KNOWN_KEYS).toList()
        val errors = mutableListOf<String>()
        val app = (root["app"] as? JsonPrimitive)?.takeIf { it.isString }?.content ?: APP_ID
        if (app != APP_ID) return result(emptyList(), ignored, listOf("This file is for \"$app\""))

        fun field(key: String, rule: String, apply: (JsonElement) -> Boolean) {
            val value = root[key] ?: return
            val ok = runCatching { apply(value) }.getOrDefault(false)
            if (ok) applied += key else errors += "$key: must be $rule"
        }

        field("ai", "one of ${Settings.Ai.entries.map { it.name }}") { v ->
            Settings.Ai.entries.firstOrNull { it.name == v.str() }?.also { s.ai = it } != null
        }
        field("termuxModel", "one of ${Settings.TermuxModel.entries.map { it.name }}") { v ->
            Settings.TermuxModel.entries.firstOrNull { it.name == v.str() }?.also { s.termuxModel = it } != null
        }
        field("claudeKey", "a string (\"\" for none)") { v -> v.str()?.also { s.claudeKey = it } != null }
        field("claudeModel", "a model id such as ${Settings.DEFAULT_CLAUDE_MODEL}") { v ->
            v.str()?.takeIf { it.isNotBlank() }?.also { s.claudeModel = it } != null
        }
        field("uninstallUserApps", "true or false") { v -> v.bool()?.also { s.uninstallUserApps = it } != null }
        field("stopUpdates", "true or false") { v -> v.bool()?.also { s.stopUpdates = it } != null }
        field("brandColor", "\"\" or a color like #1A2B3C") { v ->
            v.str()?.takeIf { it.isEmpty() || COLOR.matches(it) }?.also { s.brandColor = it.uppercase() } != null
        }
        field("onboarded", "true or false") { v -> v.bool()?.also { s.onboarded = it } != null }
        field("lastAddress", "a string such as 192.168.1.20 (\"\" for none)") { v ->
            v.str()?.also { s.lastAddress = it.trim() } != null
        }
        field("customListUrl", "\"\" or an https:// address") { v ->
            v.str()?.trim()?.takeIf { it.isEmpty() || it.startsWith("https://") }?.also { s.customListUrl = it } != null
        }
        field("remoteHaptics", "true or false") { v -> v.bool()?.also { s.remoteHaptics = it } != null }
        field("remoteShortcuts", "a list of up to 3 package names") { v ->
            v.packages()?.takeIf { it.size <= 3 }?.also { s.remoteShortcuts = it.joinToString(",") } != null
        }
        field("checkUpdates", "true or false") { v -> v.bool()?.also { s.checkUpdates = it } != null }
        field("knownClients", "a list of IP addresses") { v ->
            v.list()?.takeIf { l -> l.all { IP.matches(it) } }?.also { s.knownClients = it.joinToString(",") } != null
        }
        field("ignoredApps", "a list of package names") { v ->
            v.packages()?.also { storage.ignoredApps.replace(it.toSet()) } != null
        }
        field("customList", "null or the text of a .lst or JSON debloat list") { v ->
            if (v is JsonNull) {
                storage.customLists.clear()
                true
            } else {
                v.str()?.also { storage.customLists.save(it) } != null
            }
        }
        return result(applied, ignored, errors)
    }

    private fun result(applied: List<String>, ignored: List<String>, errors: List<String>): String =
        json.encodeToString(JsonObject.serializer(), buildJsonObject {
            put("ok", errors.isEmpty())
            put("applied", strings(applied))
            put("ignored", strings(ignored))
            put("errors", strings(errors))
        })

    private companion object {
        const val SCHEMA_VERSION = 1
        const val APP_ID = "tvfreedom"
        const val SCHEMA_URL =
            "https://raw.githubusercontent.com/raghavsatyadev/TVFreedom/master/docs/settings.schema.json"
        val KNOWN_KEYS = setOf(
            "\$schema", "schemaVersion", "app", "ai", "termuxModel", "claudeKey", "claudeModel",
            "uninstallUserApps", "stopUpdates", "brandColor", "onboarded", "lastAddress", "customListUrl",
            "remoteHaptics", "remoteShortcuts", "checkUpdates", "knownClients", "ignoredApps", "customList",
        )
        val COLOR = Regex("^#[0-9A-Fa-f]{6}$")
        val IP = Regex("^[0-9A-Fa-f:.]{2,45}$")
        val PACKAGE = Regex("^[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+$")
        val json = Json { prettyPrint = true }

        fun split(csv: String) = csv.split(',').map { it.trim() }.filter { it.isNotEmpty() }
        fun strings(list: List<String>) = JsonArray(list.map(::JsonPrimitive))
        fun JsonElement.str() = (this as? JsonPrimitive)?.takeIf { it.isString }?.content
        fun JsonElement.bool() = (this as? JsonPrimitive)?.takeUnless { it.isString }?.booleanOrNull
        fun JsonElement.list(): List<String>? = (this as? JsonArray)?.map { it.str()?.trim() ?: return null }
        fun JsonElement.packages() = list()?.takeIf { l -> l.all { PACKAGE.matches(it) } }
    }
}

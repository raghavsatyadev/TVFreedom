package io.github.raghavsatyadev.tvfreedom.store

import io.github.raghavsatyadev.tvfreedom.tv.Parse
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class RestoreImportOp(
    val action: String,
    val pkg: String,
)

@Serializable
data class RestoreImportBundle(
    val version: Int = 1,
    val ops: List<RestoreImportOp> = emptyList(),
)

/**
 * Strict schema validator for imported backup/restore JSON bundles.
 * Rejects any unknown operation or invalid package name so corrupted or untrusted files
 * can never inject arbitrary shell commands.
 */
object RestoreValidator {
    private val json = Json { ignoreUnknownKeys = false }
    private val ALLOWED_ACTIONS = setOf("disable", "enable", "uninstall", "reinstall")

    fun parseAndValidate(rawJson: String): Result<RestoreImportBundle> = runCatching {
        val bundle = json.decodeFromString(RestoreImportBundle.serializer(), rawJson)
        require(bundle.version == 1) { "Unsupported restore bundle version: ${bundle.version}" }
        require(bundle.ops.size <= 500) { "Too many operations in restore bundle (${bundle.ops.size})" }
        for (op in bundle.ops) {
            require(op.action in ALLOWED_ACTIONS) { "Disallowed restore action: ${op.action}" }
            Parse.safePackage(op.pkg)
        }
        bundle
    }
}

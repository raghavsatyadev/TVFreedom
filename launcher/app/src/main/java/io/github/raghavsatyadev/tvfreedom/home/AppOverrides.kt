package io.github.raghavsatyadev.tvfreedom.home

import android.content.Context
import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * On-TV app customization & family controls persisted atomically:
 * - Soft-hide OEM clutter (e.g. `org.droidtv.eum`) without disabling the package
 * - Custom display-name aliases per package
 * - Zero-bitmap 2x2 Mosaic App Folders (up to 24 folders, surviving temporary uninstalls)
 * - PIN-protected Kids / Guest Mode (salted SHA-256 with brute-force throttling) & Lobby Kiosk lock
 */
object AppOverrides {

    data class Folder(val id: String, val name: String, val packages: List<String>)

    private const val FILE_NAME = "app_overrides.json"
    private const val MAX_FOLDERS = 24
    private const val MAX_PIN_FAILS = 5
    private const val LOCKOUT_MS = 30_000L

    private var failedAttempts = 0
    private var lockoutUntilMs = 0L
    private var lastGoodJson: String? = null
    private var readFailed = false

    fun isHidden(ctx: Context, pkg: String): Boolean = pkg in hiddenSet(ctx)

    fun hiddenSet(ctx: Context): Set<String> {
        val arr = readJson(ctx).optJSONArray("hidden") ?: return emptySet()
        return (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotEmpty() } }.toSet()
    }

    fun setHidden(ctx: Context, pkg: String, hide: Boolean) {
        val root = readJson(ctx)
        val set = hiddenSet(ctx).toMutableSet()
        if (hide) set.add(pkg) else set.remove(pkg)
        root.put("hidden", JSONArray(set.sorted()))
        writeJson(ctx, root)
    }

    fun alias(ctx: Context, pkg: String): String? =
        readJson(ctx).optJSONObject("aliases")?.optString(pkg)?.trim()?.ifEmpty { null }

    fun setAlias(ctx: Context, pkg: String, name: String) {
        val root = readJson(ctx)
        val obj = root.optJSONObject("aliases") ?: JSONObject().also { root.put("aliases", it) }
        if (name.isBlank()) obj.remove(pkg) else obj.put(pkg, name.trim())
        writeJson(ctx, root)
    }

    fun folders(ctx: Context): List<Folder> {
        val arr = readJson(ctx).optJSONArray("folders") ?: return emptyList()
        val out = ArrayList<Folder>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optString("id").trim()
            val name = o.optString("name").trim()
            val pkgsArr = o.optJSONArray("packages") ?: JSONArray()
            val pkgs = (0 until pkgsArr.length()).mapNotNull { pkgsArr.optString(it).takeIf { s -> s.isNotEmpty() } }
            if (id.isNotEmpty() && name.isNotEmpty()) out += Folder(id, name, pkgs)
        }
        return out
    }

    fun saveFolder(ctx: Context, folder: Folder) {
        val list = folders(ctx).filterNot { it.id == folder.id }.toMutableList()
        if (list.size < MAX_FOLDERS) list.add(folder)
        val root = readJson(ctx)
        val arr = JSONArray()
        for (f in list) {
            arr.put(JSONObject().apply {
                put("id", f.id)
                put("name", f.name)
                put("packages", JSONArray(f.packages))
            })
        }
        root.put("folders", arr)
        writeJson(ctx, root)
    }

    fun deleteFolder(ctx: Context, id: String) {
        val list = folders(ctx).filterNot { it.id == id }
        val root = readJson(ctx)
        val arr = JSONArray()
        for (f in list) {
            arr.put(JSONObject().apply {
                put("id", f.id); put("name", f.name); put("packages", JSONArray(f.packages))
            })
        }
        root.put("folders", arr)
        writeJson(ctx, root)
    }

    // ---- Kids / Kiosk Mode -------------------------------------------------------------------

    fun isKioskLocked(ctx: Context): Boolean = readJson(ctx).optBoolean("kiosk", false)

    fun setKioskLocked(ctx: Context, locked: Boolean) {
        val root = readJson(ctx)
        root.put("kiosk", locked)
        writeJson(ctx, root)
    }

    fun isKidsMode(ctx: Context): Boolean = readJson(ctx).optBoolean("kids_mode", false)

    fun kidsAllowlist(ctx: Context): Set<String> {
        val arr = readJson(ctx).optJSONArray("kids_allow") ?: return emptySet()
        return (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotEmpty() } }.toSet()
    }

    fun setKidsMode(ctx: Context, enabled: Boolean, allowlist: Set<String>? = null) {
        val root = readJson(ctx)
        root.put("kids_mode", enabled)
        if (allowlist != null) root.put("kids_allow", JSONArray(allowlist.sorted()))
        writeJson(ctx, root)
    }

    fun hasPin(ctx: Context): Boolean = readJson(ctx).optString("pin_hash").isNotEmpty()

    fun setPin(ctx: Context, pin: String) {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it) }
        val root = readJson(ctx)
        root.put("pin_salt", salt)
        root.put("pin_hash", sha256("$salt:$pin"))
        writeJson(ctx, root)
    }

    /** Verify PIN with brute-force throttling (5 failures -> 30s lockout). */
    fun verifyPin(ctx: Context, pin: String): Boolean {
        val now = System.currentTimeMillis()
        if (now < lockoutUntilMs) return false
        val root = readJson(ctx)
        val salt = root.optString("pin_salt")
        val hash = root.optString("pin_hash")
        if (hash.isEmpty()) return true
        val ok = sha256("$salt:$pin") == hash
        if (ok) {
            failedAttempts = 0
            lockoutUntilMs = 0L
        } else if (++failedAttempts >= MAX_PIN_FAILS) {
            lockoutUntilMs = now + LOCKOUT_MS
            failedAttempts = 0
        }
        return ok
    }

    private fun sha256(s: String): String =
        MessageDigest.getInstance("SHA-256").digest(s.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    private fun readJson(ctx: Context): JSONObject {
        val file = File(ctx.filesDir, FILE_NAME)
        if (!file.isFile) {
            readFailed = false
            return JSONObject()
        }
        return try {
            val text = AtomicFile(file).readFully().toString(Charsets.UTF_8)
            val obj = JSONObject(text)
            lastGoodJson = text
            readFailed = false
            obj
        } catch (_: Throwable) {
            readFailed = true
            lastGoodJson?.let { runCatching { JSONObject(it) }.getOrNull() } ?: JSONObject()
        }
    }

    private fun writeJson(ctx: Context, obj: JSONObject) {
        if (readFailed) return // never overwrite an existing file we failed to read
        try {
            val text = obj.toString()
            val af = AtomicFile(File(ctx.filesDir, FILE_NAME))
            val out = af.startWrite()
            try {
                out.write(text.toByteArray(Charsets.UTF_8))
                af.finishWrite(out)
                lastGoodJson = text
            } catch (t: Throwable) {
                af.failWrite(out)
            }
        } catch (_: Throwable) {
        }
    }
}

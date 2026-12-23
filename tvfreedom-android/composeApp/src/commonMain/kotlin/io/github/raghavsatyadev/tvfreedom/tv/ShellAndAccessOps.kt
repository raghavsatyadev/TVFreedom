package io.github.raghavsatyadev.tvfreedom.tv

import okio.ByteString.Companion.decodeBase64

data class AdbClient(
    val ip: String,
    val remotePort: Int,
    val localPort: Int,
    val isThisPhone: Boolean,
    val markedMine: Boolean,
)

data class AuthorizedKey(
    val label: String,
    val fingerprint: String,
    val lastSeen: String,
    val isThisPhone: Boolean,
    val keyBase64: String,
)

data class AccessReport(
    val connected: List<AdbClient> = emptyList(),
    val keys: List<AuthorizedKey> = emptyList(),
    val allowPromptVisible: Boolean = false,
    val keysReadable: Boolean = true,
)

/** Classifies whether an `adb shell` command can modify the TV, so mutating commands always ask first. */
object ShellSafety {
    private val READ_ONLY_PREFIXES = listOf(
        "getprop", "pm list", "pm path", "pm dump", "dumpsys", "df", "du", "ps", "top",
        "cat ", "head ", "tail ", "ls", "pwd", "id", "whoami", "uname", "uptime", "date",
        "ip ", "ifconfig", "netstat", "ss ", "ping ", "which ", "env", "printenv", "echo ",
        "settings get", "settings list", "appops get", "wm size", "wm density", "logcat -d",
        "cmd package resolve-activity", "cmd package query-activities", "cmd package list",
    )

    private val MUTATING_TOKENS = Regex(
        """(\s|^)(rm|rmdir|mv|cp|mkdir|touch|chmod|chown|dd|kill|killall|pkill|reboot|shutdown|setprop|input|svc|monkey|tee|install|uninstall|disable|disable-user|enable|clear|grant|revoke|force-stop|trim-caches|put|delete|set|write)(\s|$)|>|>>"""
    )

    /** True if [command] might change files, apps, settings or state on the TV. */
    fun isMutating(command: String): Boolean {
        val c = command.trim()
        if (c.isEmpty()) return false
        if (MUTATING_TOKENS.containsMatchIn(c)) return true
        val segments = c.split(Regex("""&&|\|\||;|\|""")).map { it.trim() }.filter { it.isNotEmpty() }
        return segments.any { seg ->
            READ_ONLY_PREFIXES.none { p -> seg == p.trim() || seg.startsWith(p) }
        }
    }
}

/** Reads active ADB clients, authorized ADB keys (with MD5 fingerprints), and active debugging prompt on the TV. */
class AccessOps(private val tv: Tv) {

    suspend fun inspect(
        myIp: String?,
        myKeyBase64: String,
        myFingerprint: String,
        knownIps: Set<String>,
    ): AccessReport {
        val raw = tv.sh(
            "echo ===TCP===; cat /proc/net/tcp 2>/dev/null; " +
                "echo ===TCP6===; cat /proc/net/tcp6 2>/dev/null; " +
                "echo ===DUMPSYS===; dumpsys adb 2>/dev/null; " +
                "echo ===KEYS===; cat /data/misc/adb/adb_keys 2>/dev/null; " +
                "echo ===TEMP===; cat /data/misc/adb/adb_temp_keys.xml 2>/dev/null; " +
                "echo ===WIN===; dumpsys window 2>/dev/null | grep -E 'mCurrentFocus|mFocusedApp' | head -n 4"
        )
        val s = MonitorParse.sections(raw)
        val adbPorts = setOf(5555, tv.port)
        val clients = (parseAdbSockets(s["TCP"].orEmpty(), false, adbPorts, myIp, knownIps) +
            parseAdbSockets(s["TCP6"].orEmpty(), true, adbPorts, myIp, knownIps))
            .distinctBy { "${it.ip}:${it.remotePort}" }
            .sortedWith(compareByDescending<AdbClient> { it.isThisPhone }.thenBy { it.ip })

        val lastSeenByKey = parseTempKeyTimes(s["TEMP"].orEmpty())
        val keys = parseAuthorizedKeys(s["KEYS"].orEmpty(), s["DUMPSYS"].orEmpty(), lastSeenByKey, myKeyBase64, myFingerprint)
        val win = s["WIN"].orEmpty()
        val promptVisible = "UsbDebuggingActivity" in win || "AdbDebuggingActivity" in win || "AdbWifi" in win
        return AccessReport(
            connected = clients,
            keys = keys,
            allowPromptVisible = promptVisible,
            keysReadable = keys.isNotEmpty() || s["KEYS"].orEmpty().isNotBlank() || s["DUMPSYS"].orEmpty().isNotBlank(),
        )
    }

    /**
     * Remove every authorized ADB key except this phone where permissions allow;
     * if SELinux blocks direct writes on stock firmware, open Developer options on the TV so the user can revoke.
     */
    suspend fun revokeOthers(myKeyBase64: String, onBackupKeys: (String) -> Unit = {}): Pair<Boolean, String> {
        val keptLine = if (myKeyBase64.isNotEmpty()) "$myKeyBase64 TVFreedom" else ""
        if (keptLine.isNotEmpty()) {
            val oldKeys = runCatching { tv.sh("cat /data/misc/adb/adb_keys 2>/dev/null") }.getOrDefault("")
            if (oldKeys.isNotBlank()) onBackupKeys(oldKeys)
            val tmp = "/data/misc/adb/adb_keys.tmp"
            val qLine = HomeOps.quote(keptLine)
            val qKey = HomeOps.quote(myKeyBase64)
            val test = tv.sh(
                "printf '%s\\n' $qLine > $tmp 2>&1 && grep -Fq -- $qKey $tmp && mv $tmp /data/misc/adb/adb_keys 2>&1 && echo OK || (rm -f $tmp 2>/dev/null; echo FAIL)"
            )
            if (test.lines().any { it.trim() == "OK" }) {
                runCatching { tv.sh("rm -f /data/misc/adb/adb_temp_keys.xml 2>/dev/null") }
                return true to "Removed every other authorized computer; kept only this phone."
            }
        }
        // Fallback on stock Android TVs where SELinux locks /data/misc/adb/adb_keys to system_server:
        tv.sh("am start -a android.settings.APPLICATION_DEVELOPMENT_SETTINGS 2>/dev/null")
        return false to "This TV protects its key file from shell writes. Opened Developer options on the TV — select Revoke USB debugging authorizations there."
    }

    /** Answer the TV's "Allow debugging?" dialog right from the phone. */
    suspend fun answerDebugPrompt(allow: Boolean, alwaysAllow: Boolean): String {
        val win = tv.sh("dumpsys window 2>/dev/null | grep -E 'mCurrentFocus|mFocusedApp' | head -n 4")
        if ("UsbDebuggingActivity" !in win && "AdbDebuggingActivity" !in win && "AdbWifi" !in win) {
            return "No prompt on the TV."
        }
        if (!allow) {
            tv.sh("input keyevent ${KeyCodes.BACK}")
            return "Dismissed the debugging prompt on the TV."
        }
        if (alwaysAllow) {
            // Focus checkbox (often first focusable) then move to Allow and press OK.
            tv.sh("input keyevent ${KeyCodes.DPAD_DOWN}; input keyevent ${KeyCodes.DPAD_CENTER}")
        }
        tv.sh("input keyevent ${KeyCodes.DPAD_RIGHT}; input keyevent ${KeyCodes.DPAD_CENTER}")
        return "Sent Allow to the TV's debugging prompt."
    }

    private fun parseAdbSockets(
        raw: String,
        ipv6: Boolean,
        adbPorts: Set<Int>,
        myIp: String?,
        knownIps: Set<String>,
    ): List<AdbClient> {
        val out = mutableListOf<AdbClient>()
        raw.lines().drop(1).forEach { line ->
            val cols = line.trim().split(Regex("\\s+"))
            if (cols.size < 4) return@forEach
            if (cols[3].uppercase() != "01") return@forEach // ESTABLISHED only
            val localPort = cols[1].substringAfter(':').toIntOrNull(16) ?: return@forEach
            if (localPort !in adbPorts) return@forEach
            val remHex = cols[2].substringBefore(':')
            val remPort = cols[2].substringAfter(':').toIntOrNull(16) ?: return@forEach
            val ip = if (ipv6) MonitorParse.decodeHexIp6(remHex) else MonitorParse.decodeHexIp4(remHex)
            if (ip == "127.0.0.1" || ip == "::1" || ip == "0.0.0.0") return@forEach
            val isMe = myIp != null && ip == myIp
            out += AdbClient(ip, remPort, localPort, isMe, isMe || ip in knownIps)
        }
        return out
    }

    private fun parseAuthorizedKeys(
        keysFile: String,
        dumpsys: String,
        lastSeenMap: Map<String, String>,
        myKeyBase64: String,
        myFingerprint: String,
    ): List<AuthorizedKey> {
        val out = mutableListOf<AuthorizedKey>()
        val seenFp = mutableSetOf<String>()
        val lines = (keysFile.lines() + extractDumpsysKeys(dumpsys)).map { it.trim() }.filter { it.length > 40 }
        lines.forEach { line ->
            val keyB64 = line.substringBefore(' ').trim()
            val decoded = keyB64.decodeBase64() ?: return@forEach
            val fp = decoded.md5().hex().uppercase().chunked(2).joinToString(":")
            if (fp in seenFp) return@forEach
            seenFp += fp
            val comment = line.substringAfter(' ', "").trim().ifEmpty { "Authorized computer" }
            val isMe = (myKeyBase64.isNotEmpty() && keyB64 == myKeyBase64) || (myFingerprint.isNotEmpty() && fp == myFingerprint)
            val label = if (isMe) "This phone ($comment)" else comment
            val lastSeen = lastSeenMap[keyB64] ?: lastSeenMap[fp] ?: ""
            out += AuthorizedKey(label, fp, lastSeen, isMe, keyB64)
        }
        if (out.isEmpty() && myFingerprint.isNotEmpty()) {
            out += AuthorizedKey("This phone (TVFreedom)", myFingerprint, "Connected now", true, myKeyBase64)
        }
        return out.sortedByDescending { it.isThisPhone }
    }

    private fun extractDumpsysKeys(dumpsys: String): List<String> {
        val out = mutableListOf<String>()
        val rx = Regex("""(QAAAA[A-Za-z0-9+/=]{200,})(?:\s+([^\n]+))?""")
        rx.findAll(dumpsys).forEach { m ->
            val key = m.groupValues[1]
            val label = m.groupValues[2].trim()
            out += if (label.isNotEmpty()) "$key $label" else key
        }
        return out
    }

    private fun parseTempKeyTimes(xml: String): Map<String, String> {
        val out = mutableMapOf<String, String>()
        val rx = Regex("""key="([^"]+)"[^>]*lastConnection="(\d+)"""")
        rx.findAll(xml).forEach { m ->
            val key = m.groupValues[1].substringBefore(' ').trim()
            val ts = m.groupValues[2].toLongOrNull() ?: return@forEach
            if (ts > 0L) out[key] = io.github.raghavsatyadev.tvfreedom.store.formatAge(ts)
        }
        return out
    }
}

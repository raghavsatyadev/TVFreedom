package io.github.raghavsatyadev.tvfreedom.tv

import okio.Path

/** A persistent interactive stream to the TV (used by the low-latency Remote helper). */
interface InteractiveStream {
    val isOpen: Boolean
    suspend fun writeLine(line: String)
    suspend fun readLine(): String?
    fun close()
}

/** One TV over adb. The Android app talks to it with libadb ([io.github.raghavsatyadev.tvfreedom.tv.AdbTv]). */
interface Tv : Shell {
    val host: String
    val port: Int
    val address: String get() = "$host:$port"
    val connected: Boolean

    /** Connect; waits up to [timeoutS] for the user to accept "Allow debugging?" on the TV. */
    suspend fun connect(timeoutS: Long = 90): ConnectResult

    /**
     * Run [cmd] with the raw exec: service (no terminal, so binary output such as a PNG arrives untouched),
     * writing [input] to its stdin first. Returns every byte of stdout.
     */
    suspend fun exec(cmd: String, input: ByteArray? = null, timeoutMs: Long = 120_000): ByteArray

    /** Open a persistent exec stream for bidirectional line-based commands (e.g. Remote helper). */
    suspend fun openInteractive(cmd: String): InteractiveStream = error("interactive stream not supported")

    /** Stream [bytes] to [remotePath] on the TV (ADB sync SEND with exec fallback). */
    suspend fun pushBytes(remotePath: String, bytes: ByteArray, onProgress: (Long, Long) -> Unit = { _, _ -> }) {
        exec("head -c ${bytes.size} > ${HomeOps.quote(remotePath)}", bytes, 180_000)
        onProgress(bytes.size.toLong(), bytes.size.toLong())
    }

    /** Stream a local file [localPath] to [remotePath] on the TV without loading it all into RAM. */
    suspend fun pushFile(localPath: Path, remotePath: String, onProgress: (Long, Long) -> Unit = { _, _ -> }): Unit =
        error("file push not supported")

    /** Stream [remotePath] from the TV to a local file [localPath] without loading it all into RAM. */
    suspend fun pullFile(remotePath: String, localPath: Path, onProgress: (Long) -> Unit = {}): Unit =
        error("file pull not supported")

    suspend fun reboot()

    fun close()
}

sealed interface ConnectResult {
    data object Ok : ConnectResult
    data object PairingRequired : ConnectResult
    data class Failed(val why: String) : ConnectResult
}

/** A TV found on the network: [why] says how (mDNS service or open port 5555); [pairing] is a pairing port. */
data class Candidate(val address: String, val why: String, val pairing: Boolean = false, val hostname: String = "")

/** Finds TVs and opens adb connections to them, with this phone's adb key. */
interface TvLink {
    fun tv(host: String, port: Int): Tv

    /** Pair with a TV's "Pair device with pairing code" screen; "paired" when it worked. */
    suspend fun pair(host: String, port: Int, code: String): String

    /** This phone's Wi-Fi address, or null when it isn't on Wi-Fi. */
    fun localIp(): String?

    /** mDNS and a port 5555 scan of the local network. */
    suspend fun find(): List<Candidate>

    /** mDNS only (quick): used to find a TV again after its wireless debugging port moved. */
    suspend fun mdns(): List<Candidate>

    /** Quick TCP reachability check before waiting on ADB authorization. */
    suspend fun isReachable(host: String, port: Int, timeoutMs: Int = 2500): Boolean = true

    /** Uppercase colon-separated MD5 fingerprint matching the TV's "Allow debugging?" dialog. */
    fun keyFingerprint(): String = ""

    /** Base64 ADB public key (without comment), used to recognize this phone in adb_keys. */
    fun keyBase64(): String = ""

    companion object {
        /** "192.168.1.20:5555" or "192.168.1.20" (port 5555) to host and port, or null if it isn't an address. */
        fun parseAddress(text: String): Pair<String, Int>? {
            val t = text.trim()
            val host = t.substringBeforeLast(':', t).ifEmpty { return null }
            val port = if (':' in t) t.substringAfterLast(':').toIntOrNull() ?: return null else 5555
            if (port !in 1..65535 || validateHost(host) != null) return null
            return host to port
        }

        /** Validation error for a TV IPv4 address or hostname, or null when valid. */
        fun validateHost(text: String): String? {
            val host = text.trim()
            if (host.isEmpty()) return "Enter the TV's IP address or host name."
            if (host.any { it.isWhitespace() } || ':' in host || '/' in host) {
                return "Enter only the IP address or host name here."
            }
            if (!Regex("^[A-Za-z0-9.-]+$").matches(host)) {
                return "Use letters, numbers, dots, or hyphens only."
            }
            if (host.all { it.isDigit() || it == '.' }) {
                val parts = host.split('.')
                val validIpv4 = parts.size == 4 && parts.all { p ->
                    p.isNotEmpty() && (p == "0" || !p.startsWith("0")) && (p.toIntOrNull() in 0..255)
                }
                if (!validIpv4) return "Enter a valid IPv4 address (for example 192.168.1.20)."
            }
            return null
        }

        /** Validation error for an ADB port (1..65535), or null when valid. */
        fun validatePort(text: String): String? {
            val port = text.trim().toIntOrNull()
            return if (port != null && port in 1..65535) null else "Enter a port from 1 to 65535."
        }
    }
}

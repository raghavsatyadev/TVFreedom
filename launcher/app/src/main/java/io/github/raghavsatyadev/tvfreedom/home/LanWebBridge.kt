package io.github.raghavsatyadev.tvfreedom.home

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Handler
import android.os.Looper
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.OutputStream
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.security.SecureRandom
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Ephemeral, strictly on-demand LAN Web Bridge for iOS / browser guests (OFF by default).
 * Security controls:
 * - Binds site-local IPv4 only on ports 8080..8089, auto-shuts down after 10 minutes idle or on close.
 * - Host-header IPv4 allowlist (blocks DNS-rebinding attacks with HTTP 403).
 * - Zero wildcard CORS headers.
 * - Per-session 6-digit `SecureRandom` PIN + 5-failure lockout.
 * - Supports: iCal `.ics` URL save, Wallpaper JPEG upload, Open URL / Wake (iOS Shortcuts).
 */
class LanWebBridge(
    private val ctx: Context,
    private val onOpenIntent: (Intent) -> Unit,
    private val onConfigChanged: () -> Unit,
) {
    private val running = AtomicBoolean(false)
    private val main = Handler(Looper.getMainLooper())
    private var server: ServerSocket? = null
    private var hostIp: String = ""
    private var port: Int = 0
    private var pin: String = ""
    private var failedPins = 0
    private var lockedUntilMs = 0L

    private val idleShutdown = Runnable { stop() }

    val url: String get() = if (hostIp.isNotEmpty() && port > 0) "http://$hostIp:$port" else ""
    val sessionPin: String get() = pin

    fun start(): Boolean {
        if (running.get()) return true
        val ip = findLocalIpv4() ?: return false
        val bindAddr = InetAddress.getByName(ip)
        var sock: ServerSocket? = null
        for (p in 8080..8089) {
            try {
                sock = ServerSocket(p, 50, bindAddr)
                port = p
                break
            } catch (_: Exception) {
            }
        }
        val bound = sock ?: return false
        server = bound
        hostIp = ip
        pin = "%06d".format(SecureRandom().nextInt(1_000_000))
        failedPins = 0
        lockedUntilMs = 0L
        running.set(true)
        resetIdleTimer()
        Thread({ acceptLoop(bound) }, "tvf-web-bridge").start()
        return true
    }

    fun stop() {
        if (!running.getAndSet(false)) return
        main.removeCallbacks(idleShutdown)
        runCatching { server?.close() }
        server = null
    }

    private fun resetIdleTimer() {
        main.removeCallbacks(idleShutdown)
        main.postDelayed(idleShutdown, IDLE_TIMEOUT_MS)
    }

    /** Stops for this socket only: after a quick stop and start, [running] is true again for the new session. */
    private fun acceptLoop(sock: ServerSocket) {
        while (running.get() && !sock.isClosed) {
            try {
                val client = sock.accept()
                client.soTimeout = 10_000
                handleClient(client)
            } catch (_: Exception) {
                if (!running.get() || sock.isClosed) break
            }
        }
    }

    private fun handleClient(client: Socket) {
        client.use { s ->
            val input = BufferedInputStream(s.getInputStream())
            val out = s.getOutputStream()
            val headerBytes = readUntilHeadersEnd(input) ?: return
            val headerText = headerBytes.toString(Charsets.UTF_8)
            val lines = headerText.split("\r\n")
            val reqLine = lines.firstOrNull().orEmpty().split(' ')
            if (reqLine.size < 2) return
            val method = reqLine[0]
            val path = reqLine[1]
            val headers = HashMap<String, String>()
            for (l in lines.drop(1)) {
                val idx = l.indexOf(':')
                if (idx > 0) headers[l.substring(0, idx).trim().lowercase()] = l.substring(idx + 1).trim()
            }
            // DNS-rebinding defense: Host must match our exact local IPv4:port.
            val host = headers["host"].orEmpty()
            if (host != "$hostIp:$port" && host != hostIp) {
                respond(out, 403, "text/plain", "Forbidden host")
                return
            }
            if (method == "GET" && path == "/") {
                respond(out, 200, "text/html; charset=utf-8", htmlPage())
                return
            }
            val now = System.currentTimeMillis()
            if (now < lockedUntilMs) {
                respond(out, 429, "text/plain", "Too many failed PIN attempts. Try again shortly.")
                return
            }
            val token = headers["x-tvf-pin"].orEmpty()
            if (token != pin) {
                if (++failedPins >= 5) {
                    lockedUntilMs = now + 60_000L
                    failedPins = 0
                }
                respond(out, 401, "text/plain", "Invalid PIN")
                return
            }
            resetIdleTimer()
            val contentLen = headers["content-length"]?.toIntOrNull()?.coerceIn(0, MAX_BODY_BYTES) ?: 0
            val body = ByteArray(contentLen)
            var read = 0
            while (read < contentLen) {
                val n = input.read(body, read, contentLen - read)
                if (n <= 0) break
                read += n
            }
            if (read < contentLen) {
                // The client dropped mid-body: never save or act on a zero-padded body.
                respond(out, 400, "text/plain", "Upload cut short")
                return
            }
            when {
                method == "POST" && path == "/api/ical" -> {
                    val icsUrl = body.toString(Charsets.UTF_8).trim()
                    if (icsUrl.isNotEmpty() && !icsUrl.startsWith("https://") && !icsUrl.startsWith("http://")) {
                        respond(out, 400, "text/plain", "URL must start with http:// or https://")
                    } else {
                        Config.prefs(ctx).edit().putString(Config.ICAL_URL, icsUrl).commit()
                        respond(out, 200, "text/plain", "Saved iCal URL")
                    }
                }
                method == "POST" && path == "/api/wallpaper" -> {
                    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(body, 0, body.size, opts)
                    if (body.size < 128 || opts.outWidth <= 0 || opts.outHeight <= 0) {
                        respond(out, 400, "text/plain", "Not a valid image")
                    } else {
                        val dst = LogoProvider.wallpaperFile(ctx)
                        val tmp = File(dst.parentFile, "${dst.name}.tmp")
                        tmp.writeBytes(body)
                        if (!tmp.renameTo(dst)) {
                            dst.writeBytes(body)
                            tmp.delete()
                        }
                        main.post { onConfigChanged() }
                        respond(out, 200, "text/plain", "Wallpaper updated (${body.size / 1024} KB)")
                    }
                }
                method == "POST" && path == "/api/open" -> {
                    val targetUrl = URLDecoder.decode(body.toString(Charsets.UTF_8).trim(), "UTF-8")
                    if (targetUrl.startsWith("https://") || targetUrl.startsWith("http://")) {
                        main.post { onOpenIntent(Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl))) }
                        respond(out, 200, "text/plain", "Opened URL on TV")
                    } else {
                        respond(out, 400, "text/plain", "Unsupported URL")
                    }
                }
                else -> respond(out, 404, "text/plain", "Not found")
            }
        }
    }

    private fun readUntilHeadersEnd(input: BufferedInputStream): ByteArray? {
        val buf = ByteArrayOutputStream()
        var matched = 0
        val seq = byteArrayOf('\r'.code.toByte(), '\n'.code.toByte(), '\r'.code.toByte(), '\n'.code.toByte())
        while (buf.size() < 16_384) {
            val b = input.read()
            if (b == -1) return null
            buf.write(b)
            matched = if (b.toByte() == seq[matched]) matched + 1 else if (b.toByte() == seq[0]) 1 else 0
            if (matched == 4) return buf.toByteArray()
        }
        return null
    }

    private fun respond(out: OutputStream, code: Int, contentType: String, body: String) {
        val bytes = body.toByteArray(Charsets.UTF_8)
        val status = when (code) {
            200 -> "OK"
            400 -> "Bad Request"
            401 -> "Unauthorized"
            403 -> "Forbidden"
            429 -> "Too Many Requests"
            else -> "Not Found"
        }
        val header = "HTTP/1.1 $code $status\r\nContent-Type: $contentType\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n"
        out.write(header.toByteArray(Charsets.US_ASCII))
        out.write(bytes)
        out.flush()
    }

    private fun htmlPage(): String = """<!doctype html>
<html><head><meta name="viewport" content="width=device-width,initial-scale=1"><title>TVFreedom Bridge</title>
<style>body{font-family:system-ui;background:#0e1118;color:#fff;max-width:440px;margin:24px auto;padding:0 16px}
input,button{width:100%;padding:12px;margin:8px 0;border-radius:12px;border:1px solid #334;background:#181d29;color:#fff;box-sizing:border-box}
button{background:#38bdf8;color:#081018;font-weight:700;border:none}</style></head><body>
<h2>TVFreedom Web Bridge</h2>
<label>6-digit TV PIN</label><input id="pin" inputmode="numeric" maxlength="6" placeholder="Enter PIN shown on TV">
<h3>Send Wallpaper (JPEG)</h3><input id="wp" type="file" accept="image/jpeg,image/png"><button onclick="sendWp()">Upload Wallpaper</button>
<h3>ClockDream Calendar (.ics URL)</h3><input id="ics" placeholder="https://.../calendar.ics"><button onclick="post('/api/ical',ics.value)">Save iCal URL</button>
<h3>Open URL on TV</h3><input id="u" placeholder="https://..."><button onclick="post('/api/open',u.value)">Open on TV</button>
<p id="st"></p>
<script>async function post(p,b){const r=await fetch(p,{method:'POST',headers:{'X-TVF-Pin':pin.value},body:b});st.textContent=await r.text();}
async function sendWp(){const f=wp.files[0];if(!f)return;const r=await fetch('/api/wallpaper',{method:'POST',headers:{'X-TVF-Pin':pin.value},body:await f.arrayBuffer()});st.textContent=await r.text();}</script>
</body></html>"""

    private fun findLocalIpv4(): String? = try {
        NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
            .filter { it.isUp && !it.isLoopback }
            .flatMap { it.inetAddresses.toList() }
            .filterIsInstance<Inet4Address>()
            .firstOrNull { it.isSiteLocalAddress }?.hostAddress
    } catch (_: Exception) {
        null
    }

    companion object {
        private const val IDLE_TIMEOUT_MS = 10L * 60_000L
        private const val MAX_BODY_BYTES = 8 * 1024 * 1024 // 8 MB max wallpaper
    }
}

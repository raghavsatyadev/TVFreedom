package io.github.raghavsatyadev.tvfreedom.tv

import io.github.raghavsatyadev.tvfreedom.store.Net
import okio.ByteString.Companion.encodeUtf8

enum class TvFileKind { FOLDER, VIDEO, AUDIO, IMAGE, APK, OTHER }

data class TvFile(
    val name: String,
    val path: String,
    val isDir: Boolean,
    val sizeBytes: Long,
    val modified: String,
    val kind: TvFileKind,
    val mimeType: String,
)

sealed interface OpenMediaResult {
    data class Opened(val handler: String) : OpenMediaResult
    data object NeedsPlayer : OpenMediaResult
    data class Failed(val why: String) : OpenMediaResult
}

/** Browse /sdcard/Download, /sdcard/Movies, Music, Pictures on the TV, transfer files, delete, or play on TV. */
class FileOps(private val tv: Tv) {

    suspend fun list(dir: String): List<TvFile> {
        val clean = sanitizeRemoteDir(dir)
        tv.sh("mkdir -p ${HomeOps.quote(clean)}")
        val out = tv.sh("ls -la ${HomeOps.quote(clean)} 2>/dev/null")
        return FileParse.parseLs(clean, out)
    }

    suspend fun delete(file: TvFile) {
        val p = file.path
        require(p.startsWith("/sdcard/") || p.startsWith("/storage/emulated/0/")) { "Refusing to delete outside shared TV storage." }
        require(".." !in p.split('/')) { "Invalid path." }
        tv.sh("rm -rf -- ${HomeOps.quote(p)}")
    }

    /** Play a video, song or picture on the TV using a player, gallery or browser, or report [OpenMediaResult.NeedsPlayer]. */
    suspend fun openOnTv(file: TvFile): OpenMediaResult {
        if (file.kind == TvFileKind.APK) {
            val out = tv.sh("pm install -r ${HomeOps.quote(file.path)}").trim()
            return if ("Success" in out) OpenMediaResult.Opened("Package installer")
            else OpenMediaResult.Failed("Install failed: $out")
        }
        val uri = "file://" + urlEncodePath(file.path)
        val hasVlc = VLC_PKG in Parse.names(tv.sh("pm list packages $VLC_PKG"))
        if (hasVlc && (file.kind == TvFileKind.VIDEO || file.kind == TvFileKind.AUDIO)) {
            tv.sh("am start -a android.intent.action.VIEW -d ${HomeOps.quote(uri)} -t ${HomeOps.quote(file.mimeType)} $VLC_PKG")
            return OpenMediaResult.Opened("VLC")
        }
        val handler = findHandler(file.mimeType)
        if (handler != null) {
            tv.sh("am start -a android.intent.action.VIEW -d ${HomeOps.quote(uri)} -t ${HomeOps.quote(file.mimeType)} --grant-read-uri-permission")
            return OpenMediaResult.Opened(handler)
        }
        // Images or media can also fall back to a TV browser when no dedicated gallery/player is installed.
        if (file.kind == TvFileKind.IMAGE || file.kind == TvFileKind.VIDEO || file.kind == TvFileKind.AUDIO) {
            val browser = findBrowser()
            if (browser != null && file.kind == TvFileKind.IMAGE) {
                tv.sh("am start -a android.intent.action.VIEW -d ${HomeOps.quote(uri)} -n $browser")
                return OpenMediaResult.Opened(browser.substringBefore('/'))
            }
            return OpenMediaResult.NeedsPlayer
        }
        return OpenMediaResult.Failed("No app on the TV can open this file type.")
    }

    private suspend fun findHandler(mime: String): String? {
        val out = tv.sh("cmd package query-activities --brief -a android.intent.action.VIEW -t ${HomeOps.quote(mime)} 2>/dev/null")
        return out.lines().map { it.trim() }.firstOrNull { '/' in it && !it.startsWith("android/") }?.substringBefore('/')
    }

    private suspend fun findBrowser(): String? {
        val out = tv.sh("cmd package query-activities --brief -a android.intent.action.VIEW -d https://example.com 2>/dev/null")
        return out.lines().map { it.trim() }.firstOrNull { '/' in it && !it.startsWith("android/") }
    }

    companion object {
        const val DIR_DOWNLOAD = "/sdcard/Download"
        const val DIR_MOVIES = "/sdcard/Movies"
        const val DIR_MUSIC = "/sdcard/Music"
        const val DIR_PICTURES = "/sdcard/Pictures"

        val QUICK_FOLDERS = listOf(
            "Download" to DIR_DOWNLOAD,
            "Movies" to DIR_MOVIES,
            "Music" to DIR_MUSIC,
            "Pictures" to DIR_PICTURES,
        )

        const val VLC_PKG = "org.videolan.vlc"
        /** Official VideoLAN signing certificate SHA-256 (Jean-Baptiste Kempf, VideoLAN Mobile). */
        const val VLC_CERT_SHA256 = "C8768D2CEA0C4B622E419B4B4715981946821E4EBC035FB41776CAD395A7F68E"
        private const val VLC_BASE = "https://get.videolan.org/vlc-android/"

        /** Discover the latest official VLC APK URL for the TV's CPU ABI from VideoLAN's release directory. */
        suspend fun resolveVlcApkUrl(net: Net, tvAbi: String): String {
            val rootHtml = net.get(VLC_BASE).decodeToString()
            val versions = Regex("""href="(\d+\.\d+\.\d+)/"""").findAll(rootHtml)
                .map { it.groupValues[1] }
                .distinct()
                .sortedWith(compareByDescending<String> { verPart(it, 0) }
                    .thenByDescending { verPart(it, 1) }
                    .thenByDescending { verPart(it, 2) })
                .toList()
            val latest = versions.firstOrNull() ?: error("Could not find latest VLC version on get.videolan.org.")
            val dirUrl = "$VLC_BASE$latest/"
            val dirHtml = net.get(dirUrl).decodeToString()
            val apks = Regex("""href="([^"]+\.apk)"""").findAll(dirHtml).map { it.groupValues[1] }.toList()
            val wantAbi = when {
                "arm64" in tvAbi -> "arm64-v8a"
                "armeabi" in tvAbi -> "armeabi-v7a"
                "x86_64" in tvAbi -> "x86_64"
                "x86" in tvAbi -> "x86"
                else -> "armeabi-v7a"
            }
            val match = apks.firstOrNull { wantAbi in it }
                ?: apks.firstOrNull { "armeabi-v7a" in it }
                ?: apks.firstOrNull()
                ?: error("No VLC APK found for $wantAbi in $dirUrl.")
            return if (match.startsWith("http")) match else "$dirUrl$match"
        }

        private fun verPart(v: String, idx: Int) = v.split('.').getOrNull(idx)?.toIntOrNull() ?: 0

        fun sanitizeRemoteDir(dir: String): String {
            val clean = dir.trim().trimEnd('/').ifEmpty { DIR_DOWNLOAD }
            return if (clean.startsWith("/sdcard") || clean.startsWith("/storage/emulated/0")) clean else DIR_DOWNLOAD
        }

        fun urlEncodePath(path: String): String = path.split('/').joinToString("/") { seg ->
            if (seg.isEmpty()) "" else buildString {
                seg.encodeUtf8().toByteArray().forEach { b ->
                    val ch = b.toInt() and 0xFF
                    if (ch in 'a'.code..'z'.code || ch in 'A'.code..'Z'.code || ch in '0'.code..'9'.code || ch == '-' .code || ch == '_'.code || ch == '.'.code) {
                        append(ch.toChar())
                    } else {
                        append('%')
                        append("0123456789ABCDEF"[ch ushr 4])
                        append("0123456789ABCDEF"[ch and 0x0F])
                    }
                }
            }
        }
    }
}

object FileParse {
    fun parseLs(dir: String, out: String): List<TvFile> {
        val list = mutableListOf<TvFile>()
        // Toybox/Android `ls -la`: drwxrwx--- 2 u0_a12 media_rw 4096 2026-10-01 12:30 My Movie.mp4
        val rx = Regex("""^([d\-l])[rwxstST\-]{9}\s+\d+\s+\S+\s+\S+\s+(\d+)\s+(\d{4}-\d{2}-\d{2}\s+\d{2}:\d{2}|\S+\s+\d+\s+\S+)\s+(.+)$""")
        out.lines().forEach { line ->
            val m = rx.matchEntire(line.trim()) ?: return@forEach
            val type = m.groupValues[1]
            val size = m.groupValues[2].toLongOrNull() ?: 0L
            val mod = m.groupValues[3]
            val rawName = m.groupValues[4].substringBefore(" -> ").trim()
            if (rawName == "." || rawName == ".." || rawName.isEmpty()) return@forEach
            val isDir = type == "d"
            val (kind, mime) = if (isDir) TvFileKind.FOLDER to "inode/directory" else classify(rawName)
            list += TvFile(
                name = rawName,
                path = "$dir/$rawName",
                isDir = isDir,
                sizeBytes = size,
                modified = mod,
                kind = kind,
                mimeType = mime,
            )
        }
        return list.sortedWith(compareBy<TvFile> { !it.isDir }.thenBy { it.name.lowercase() })
    }

    fun classify(name: String): Pair<TvFileKind, String> {
        val ext = name.substringAfterLast('.', "").lowercase()
        return when (ext) {
            "mp4", "m4v" -> TvFileKind.VIDEO to "video/mp4"
            "mkv" -> TvFileKind.VIDEO to "video/x-matroska"
            "webm" -> TvFileKind.VIDEO to "video/webm"
            "avi" -> TvFileKind.VIDEO to "video/x-msvideo"
            "mov" -> TvFileKind.VIDEO to "video/quicktime"
            "ts", "m2ts" -> TvFileKind.VIDEO to "video/mp2t"
            "mp3" -> TvFileKind.AUDIO to "audio/mpeg"
            "flac" -> TvFileKind.AUDIO to "audio/flac"
            "wav" -> TvFileKind.AUDIO to "audio/wav"
            "m4a", "aac" -> TvFileKind.AUDIO to "audio/mp4"
            "ogg", "opus" -> TvFileKind.AUDIO to "audio/ogg"
            "jpg", "jpeg" -> TvFileKind.IMAGE to "image/jpeg"
            "png" -> TvFileKind.IMAGE to "image/png"
            "webp" -> TvFileKind.IMAGE to "image/webp"
            "gif" -> TvFileKind.IMAGE to "image/gif"
            "apk" -> TvFileKind.APK to "application/vnd.android.package-archive"
            else -> TvFileKind.OTHER to "application/octet-stream"
        }
    }
}

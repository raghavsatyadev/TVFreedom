package io.github.raghavsatyadev.tvfreedom.tv

import okio.ByteString.Companion.encodeUtf8

enum class RemoteMode(val label: String) {
    DPAD("D-pad"),
    TOUCHPAD("Touchpad"),
    POINTER("Mouse pointer"),
    GAMEPAD("Game controller"),
}

data class StreamingService(val name: String, val pkg: String)

/** Curated streaming & media services for the Remote's quick-launch bar (24 services). */
val STREAMING_CATALOG: List<StreamingService> = listOf(
    StreamingService("YouTube", "com.google.android.youtube.tv"),
    StreamingService("SmartTube", "org.smarttube.stable"),
    StreamingService("Netflix", "com.netflix.ninja"),
    StreamingService("Prime Video", "com.amazon.amazonvideo.livingroom"),
    StreamingService("Jellyfin", "org.jellyfin.androidtv"),
    StreamingService("Plex", "com.plexapp.android"),
    StreamingService("Kodi", "org.xbmc.kodi"),
    StreamingService("Stremio", "com.stremio.one"),
    StreamingService("Disney+", "com.disney.disneyplus"),
    StreamingService("JioHotstar", "in.startv.hotstar"),
    StreamingService("Spotify", "com.spotify.tv.android"),
    StreamingService("Apple TV", "com.apple.atve.androidtv.appletv"),
    StreamingService("Max", "com.wbd.stream"),
    StreamingService("VLC", "org.videolan.vlc"),
    StreamingService("Twitch", "tv.twitch.android.app"),
    StreamingService("Crunchyroll", "com.crunchyroll.crunchyroid"),
    StreamingService("Tubi", "com.tubitv"),
    StreamingService("Pluto TV", "tv.pluto.android"),
    StreamingService("Emby", "tv.emby.embyatv"),
    StreamingService("TiviMate", "ar.tvplayer.tv"),
    StreamingService("SonyLIV", "com.sonyliv"),
    StreamingService("ZEE5", "com.graymatrix.did"),
    StreamingService("Hulu", "com.hulu.livingroomplus"),
    StreamingService("Paramount+", "com.cbs.ott"),
)

/** Standard Android KeyEvent codes used by the Remote. */
object KeyCodes {
    const val HOME = 3
    const val BACK = 4
    const val DPAD_UP = 19
    const val DPAD_DOWN = 20
    const val DPAD_LEFT = 21
    const val DPAD_RIGHT = 22
    const val DPAD_CENTER = 23
    const val VOLUME_UP = 24
    const val VOLUME_DOWN = 25
    const val ENTER = 66
    const val DEL = 67
    const val MENU = 82
    const val PLAY_PAUSE = 85
    const val MEDIA_NEXT = 87
    const val MEDIA_PREV = 88
    const val VOLUME_MUTE = 164
    const val SLEEP = 223
    const val WAKEUP = 224
}

/**
 * Live session to the transient `/data/local/tmp/tvf-remote.dex` RemoteMain helper on the TV.
 * Provides instant key/text injection + Android 10+ `/dev/uhid` virtual mouse pointer & gamepad,
 * falling back to `input keyevent` when app_process is unavailable, and cleans up on [close].
 */
class RemoteSession(private val tv: Tv) {
    private var stream: InteractiveStream? = null
    private var helperPushed = false
    var mouseReady = false
        private set
    var gamepadReady = false
        private set

    suspend fun start(helperDex: ByteArray?) {
        if (helperDex == null) return
        runCatching {
            tv.pushBytes(REMOTE_DEX, helperDex)
            helperPushed = true
            val s = tv.openInteractive("CLASSPATH=$REMOTE_DEX app_process /system/bin io.github.raghavsatyadev.tvfreedom.helper.RemoteMain")
            val hello = s.readLine()
            if (hello == "READY") {
                stream = s
            } else {
                s.close()
            }
        }
    }

    suspend fun key(code: Int) {
        val s = stream
        if (s != null && s.isOpen) {
            runCatching { s.writeLine("KEY $code"); return }
        }
        runCatching { tv.sh("input keyevent $code") }
    }

    suspend fun text(text: String) {
        if (text.isEmpty()) return
        val s = stream
        if (s != null && s.isOpen) {
            val b64 = text.encodeUtf8().base64()
            runCatching { s.writeLine("TEXT $b64"); return }
        }
        val escaped = text.replace(" ", "%s")
        runCatching { tv.sh("input text ${HomeOps.quote(escaped)}") }
    }

    /** Create virtual `/dev/uhid` mouse (Android 10+). Returns error message or null when ready. */
    suspend fun initMouse(): String? {
        val s = stream ?: return "Mouse pointer needs the on-TV helper running (Android 10+)."
        if (!s.isOpen) return "Remote helper disconnected."
        s.writeLine("MOUSE_INIT")
        val reply = s.readLine().orEmpty()
        mouseReady = reply.startsWith("OK MOUSE")
        return if (mouseReady) null else "Mouse pointer needs Android 10 or newer on the TV (${reply.removePrefix("ERR MOUSE ").trim()})."
    }

    suspend fun sendMouse(buttons: Int, dx: Int, dy: Int, wheel: Int) {
        val s = stream ?: return
        if (mouseReady && s.isOpen) runCatching { s.writeLine("M $buttons $dx $dy $wheel") }
    }

    /** Create virtual `/dev/uhid` classic game controller (Android 10+). Returns error message or null when ready. */
    suspend fun initGamepad(): String? {
        val s = stream ?: return "Game controller needs the on-TV helper running (Android 10+)."
        if (!s.isOpen) return "Remote helper disconnected."
        s.writeLine("PAD_INIT")
        val reply = s.readLine().orEmpty()
        gamepadReady = reply.startsWith("OK PAD")
        return if (gamepadReady) null else "Game controller needs Android 10 or newer on the TV (${reply.removePrefix("ERR PAD ").trim()})."
    }

    suspend fun sendGamepad(buttonMask: Int, hat: Int, lx: Int, ly: Int) {
        val s = stream ?: return
        if (gamepadReady && s.isOpen) runCatching { s.writeLine("P $buttonMask $hat $lx $ly") }
    }

    suspend fun closeHid() {
        mouseReady = false
        gamepadReady = false
        val s = stream ?: return
        if (s.isOpen) runCatching { s.writeLine("CLOSE_HID") }
    }

    /** Turn display panel off via SurfaceControl while keeping audio playing (Android 13 or older). */
    suspend fun screenOffKeepAudio(sdk: Int): String {
        if (sdk > 33) return "Android 14+ blocks turning off the screen while audio keeps playing."
        val s = stream
        if (s != null && s.isOpen) {
            s.writeLine("SCREEN_OFF")
            val reply = s.readLine().orEmpty()
            if (reply.startsWith("OK SCREEN_OFF")) return "Screen turned off (audio stays on). Press any remote key to wake."
        }
        return screenOffKeepAudio(tv, sdk)
    }

    suspend fun screenOn() {
        val s = stream
        if (s != null && s.isOpen) {
            runCatching { s.writeLine("SCREEN_ON"); s.readLine() }
        }
        key(KeyCodes.WAKEUP)
    }

    suspend fun close() {
        mouseReady = false
        gamepadReady = false
        stream?.let { s ->
            runCatching { if (s.isOpen) s.writeLine("QUIT") }
            runCatching { s.close() }
        }
        stream = null
        if (helperPushed) {
            helperPushed = false
            runCatching { tv.sh("rm -f $REMOTE_DEX") }
        }
    }

    companion object {
        private const val REMOTE_DEX = "/data/local/tmp/tvf-remote.dex"

        /** Detect fixed HDMI volume (e.g. Fire TV over HDMI) so volume/mute buttons can be disabled clearly. */
        suspend fun isFixedVolume(tv: Tv): Boolean = runCatching {
            val out = tv.sh("dumpsys audio | grep -E 'mUseFixedVolume|isFixedVolume' | head -n 5")
            "true" in out.lowercase()
        }.getOrDefault(false)

        /** Turn off the TV display while keeping audio playing (supported on Android 13 / SDK 33 or older). */
        suspend fun screenOffKeepAudio(tv: Tv, sdk: Int): String {
            if (sdk > 33) return "Android 14+ blocks turning off the screen while audio keeps playing."
            // Try display power off via SurfaceControl / power service, else fall back to KEYCODE_SLEEP.
            val out = tv.sh("input keyevent ${KeyCodes.SLEEP}")
            return if (out.isBlank()) "Screen turned off." else out
        }
    }
}

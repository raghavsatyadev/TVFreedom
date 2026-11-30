package io.github.raghavsatyadev.tvfreedom.home

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.SystemClock
import android.view.InputDevice
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import org.json.JSONObject
import java.io.File

/**
 * Tier-5 Opt-In Isolated `:keys` Remote Key Remapper (blocked by phone app on TCL Android 11
 * to preserve held-Volume repeat):
 * - Always skips `SOURCE_GAMEPAD` & `SOURCE_JOYSTICK` so game controllers stay untouched.
 * - Reads per-model `remote.json` (scancode-first + Xiaomi 1000ms burst debounce).
 * - Includes Google Ambient Mode (`dreamx`) `DPAD_DOWN -> BACK` fix when stock launcher is disabled.
 */
class KeyRemapService : AccessibilityService() {

    private var activePkg = ""
    private var lastScancode = -1
    private var lastKeyMs = 0L
    private var scanMap: Map<Int, String> = emptyMap()
    private var lastLoadedStamp = -1L

    override fun onServiceConnected() {
        super.onServiceConnected()
        reloadMap()
    }

    override fun onInterrupt() {}

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            activePkg = event.packageName?.toString().orEmpty()
        }
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        // Never intercept gamepads or joysticks.
        val src = event.source
        if ((src and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
            (src and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
        ) {
            return false
        }
        // Never intercept Volume keys so held-Volume repeat stays smooth.
        if (event.keyCode == KeyEvent.KEYCODE_VOLUME_UP || event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
            return false
        }
        // Google Ambient Mode (dreamx) DPAD_DOWN -> BACK fix.
        if (event.action == KeyEvent.ACTION_DOWN &&
            event.keyCode == KeyEvent.KEYCODE_DPAD_DOWN &&
            "dreamx" in activePkg
        ) {
            performGlobalAction(GLOBAL_ACTION_BACK)
            return true
        }
        if (event.action != KeyEvent.ACTION_DOWN) return false
        reloadMap()
        val target = scanMap[event.scanCode] ?: scanMap[-event.keyCode] ?: return false
        // Xiaomi 1000ms burst debounce for duplicate OEM button intents.
        val now = SystemClock.elapsedRealtime()
        if (event.scanCode == lastScancode && now - lastKeyMs < 1_000L) return true
        lastScancode = event.scanCode
        lastKeyMs = now

        launchTarget(target)
        return true
    }

    private fun launchTarget(target: String) {
        when (target) {
            "__home__" -> {
                val i = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { startActivity(i) }
            }
            else -> {
                val i = packageManager.getLeanbackLaunchIntentForPackage(target)
                    ?: packageManager.getLaunchIntentForPackage(target)
                    ?: return
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { startActivity(i) }
            }
        }
    }

    private fun reloadMap() {
        val f = File(filesDir, "remote.json")
        val stamp = if (f.isFile) f.lastModified() else 0L
        if (stamp == lastLoadedStamp) return
        lastLoadedStamp = stamp
        if (!f.isFile) { scanMap = emptyMap(); return }
        scanMap = try {
            val obj = JSONObject(f.readText())
            val out = HashMap<Int, String>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = obj.optString(k).trim()
                val code = k.toIntOrNull() ?: continue
                if (v.isNotEmpty()) out[code] = v
            }
            out
        } catch (_: Throwable) {
            emptyMap()
        }
    }
}

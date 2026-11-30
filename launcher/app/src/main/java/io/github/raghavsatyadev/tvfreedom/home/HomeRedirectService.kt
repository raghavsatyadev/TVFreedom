package io.github.raghavsatyadev.tvfreedom.home

import android.accessibilityservice.AccessibilityService
import android.app.ActivityManager
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent

/**
 * Opt-in, privacy-scoped Non-Destructive Home Redirect Service (`canRetrieveWindowContent=false`,
 * NEVER sets `flagRequestFilterKeyEvents` so held-Volume key repeat stays 100% intact).
 *
 * Unlocks fragile Google TV 14 (`setupwraith` Wi-Fi lock), TCL G10/G03, and Amazon Fire OS 6/7/8
 * without disabling the stock launcher:
 * - Intercepts ONLY stock Home windows (never Settings, Inputs, Dashboard, or Voice Search)
 * - 3s grace pause after Voice Search (`GatewayActivity`)
 * - Double-press Home within 3s intentionally stays on stock Home
 * - Fire OS 5s hold bypass via fail-open `#0E0F12` curtain + `moveToFront()` / `AlarmManager(min_futurity=0)`
 */
class HomeRedirectService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())
    private var lastRedirectMs = 0L
    private var voiceGraceUntilMs = 0L
    private var curtainView: View? = null
    private val removeCurtain = Runnable { dismissCurtain() }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        dismissCurtain()
        super.onDestroy()
    }

    override fun onInterrupt() {}

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString().orEmpty()
        val cls = event.className?.toString().orEmpty()
        if (pkg.isEmpty() || pkg == packageName) {
            dismissCurtain()
            return
        }
        val now = SystemClock.elapsedRealtime()
        // Never interrupt Google Assistant / Voice Search results (3s grace).
        if ("GatewayActivity" in cls || "Assistant" in cls || "Search" in cls || "katniss" in pkg) {
            voiceGraceUntilMs = now + 3_000L
            return
        }
        if (now < voiceGraceUntilMs) return
        // Never intercept Settings, Dashboard, Inputs, or dialogs.
        if ("Settings" in cls || "Dashboard" in cls || "Input" in cls || "Dialog" in cls) return

        val isStockHome = pkg in STOCK_HOME_PKGS && (cls.isEmpty() || STOCK_HOME_CLASSES.any { it in cls })
        if (!isStockHome) return

        // Double-press Home within 3s intentionally stays on stock Home.
        if (now - lastRedirectMs in 300L..3_000L) {
            lastRedirectMs = 0L
            return
        }
        lastRedirectMs = now
        redirectToHome(isFireOs = pkg == FIRE_OS_LAUNCHER)
    }

    private fun redirectToHome(isFireOs: Boolean) {
        if (isFireOs) showCurtain()
        // Fast path: bring existing Home task to front.
        try {
            val am = getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val task = am?.appTasks?.firstOrNull()
            if (task != null) {
                task.moveToFront()
                return
            }
        } catch (_: Exception) {
        }
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        if (isFireOs) {
            // Fire OS 5s background-launch bypass using AlarmManager (paired with min_futurity=0).
            try {
                val pi = PendingIntent.getActivity(this, 101, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
                val alarm = getSystemService(Context.ALARM_SERVICE) as? AlarmManager
                alarm?.setExact(AlarmManager.ELAPSED_REALTIME, SystemClock.elapsedRealtime(), pi)
                return
            } catch (_: Exception) {
            }
        }
        try {
            startActivity(intent)
        } catch (_: Exception) {
        }
    }

    private fun showCurtain() {
        if (curtainView != null) return
        try {
            val wm = getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return
            val v = View(this).apply { setBackgroundColor(0xFF0E0F12.toInt()) }
            val lp = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
                PixelFormat.OPAQUE,
            )
            wm.addView(v, lp)
            curtainView = v
            // Fail-open auto-dismiss so the screen can never stay covered.
            handler.removeCallbacks(removeCurtain)
            handler.postDelayed(removeCurtain, 1_200L)
        } catch (_: Exception) {
        }
    }

    private fun dismissCurtain() {
        handler.removeCallbacks(removeCurtain)
        val v = curtainView ?: return
        curtainView = null
        try {
            (getSystemService(Context.WINDOW_SERVICE) as? WindowManager)?.removeViewImmediate(v)
        } catch (_: Exception) {
        }
    }

    companion object {
        @Volatile
        var instance: HomeRedirectService? = null
            private set

        private const val FIRE_OS_LAUNCHER = "com.amazon.tv.launcher"
        private val STOCK_HOME_PKGS = setOf(
            "com.google.android.apps.tv.launcherx",
            "com.google.android.tvlauncher",
            "com.google.android.tungsten.setupwraith",
            FIRE_OS_LAUNCHER,
            "com.mitv.tvhome",
            "com.xiaomi.mitv.tvhome",
            "com.tcl.tv.launcher",
            "com.sony.dtv.osat.home",
        )
        private val STOCK_HOME_CLASSES = listOf(
            "HomeActivity", "Launcher", "MainActivity", "RecoveryActivity", "HomeActivity_vNext",
        )
    }
}

package io.github.raghavsatyadev.tvfreedom.home

import android.accessibilityservice.AccessibilityService
import android.app.Activity
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.StatFs
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import kotlin.math.roundToInt

/**
 * Translucent right-side Quick Settings & Live Glass Settings Drawer (388dp frosted panel):
 * - Live RAM / Storage summary + one-click Free Memory (shows MemAvailable delta)
 * - Stackable +30 min Sleep Timer
 * - Direct Android Settings sub-pages (Wi-Fi, Bluetooth, Display, Sound) + Google Home Smart-Home
 * - Live `< value >` Left/Right steppers for Columns, OLED Care, ClockDream Mode, and Kiosk Lock
 */
class QuickPanel(
    private val act: Activity,
    private val root: FrameLayout,
    private val apps: A2uiApps,
    private val open: (Intent) -> Unit,
    private val hasFixedColumns: Boolean = false,
    private val onRemount: (reopenRow: String?) -> Unit = {},
    private val onLiveSettingChanged: () -> Unit,
) {
    private val density = act.resources.displayMetrics.density
    private var overlay: FrameLayout? = null
    private var previousFocus: View? = null
    private var webBridge: LanWebBridge? = null
    private var voiceLiftOn = false

    val isOpen: Boolean get() = overlay != null

    fun openPanel(focusRowTitle: String? = null) {
        if (overlay != null) return
        previousFocus = act.currentFocus
        val sc = FrameLayout(act).apply {
            setBackgroundColor(0x66000000)
            alpha = 0f
            isClickable = true
        }
        val panelW = dp(388f)
        val panel = LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL
            val pad = dp(24f)
            setPadding(pad, pad, pad, pad)
            background = BlurGlassDrawable(this, dp(24f).toFloat(), tintColor = 0xCC111520.toInt(), rimColor = 0x3DFFFFFF)
        }

        val title = TextView(act).apply {
            text = "Quick Settings"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
            Flex.use(this, Flex.MEDIUM)
        }
        panel.addView(title)

        val stats = TextView(act).apply {
            text = resourcesLine()
            setTextColor(0xB8FFFFFF.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setPadding(0, dp(4f), 0, dp(14f))
            Flex.use(this, Flex.REGULAR)
        }
        panel.addView(stats)

        val scroll = ScrollView(act).apply { isVerticalScrollBarEnabled = false }
        val list = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL }

        var firstRow: View? = null
        var targetRow: View? = null
        fun trackRow(label: String, row: View) {
            if (firstRow == null) firstRow = row
            if (focusRowTitle != null && label == focusRowTitle) targetRow = row
        }
        fun addAction(label: String, sub: String, onClick: () -> Unit): View {
            val row = buildRow(label, sub)
            row.setOnClickListener { onClick() }
            row.setOnKeyListener { _, code, e ->
                if (e.action != KeyEvent.ACTION_DOWN) return@setOnKeyListener false
                when (code) {
                    KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT -> true
                    KeyEvent.KEYCODE_BACK -> { close(); true }
                    else -> false
                }
            }
            trackRow(label, row)
            list.addView(row)
            return row
        }

        fun addStepper(label: String, valueText: () -> String, notifyLive: Boolean = true, step: (Int) -> Unit) {
            val row = buildRow(label, valueText())
            val subView = row.getChildAt(1) as TextView
            fun refresh() {
                subView.text = "\u2039  ${valueText()}  \u203A"
            }
            refresh()
            row.setOnClickListener { step(1); refresh(); if (notifyLive) onLiveSettingChanged() }
            row.setOnKeyListener { _, code, e ->
                if (e.action != KeyEvent.ACTION_DOWN) return@setOnKeyListener false
                when (code) {
                    KeyEvent.KEYCODE_DPAD_LEFT -> { step(-1); refresh(); if (notifyLive) onLiveSettingChanged(); true }
                    KeyEvent.KEYCODE_DPAD_RIGHT -> { step(1); refresh(); if (notifyLive) onLiveSettingChanged(); true }
                    KeyEvent.KEYCODE_BACK -> { close(); true }
                    else -> false
                }
            }
            trackRow(label, row)
            list.addView(row)
        }

        val kidsMode = AppOverrides.isKidsMode(act)
        val locked = kidsMode || AppOverrides.isKioskLocked(act)
        addAction("Free memory", "Stop idle background apps") {
            val freed = freeMemoryMb()
            stats.text = resourcesLine()
            Toast.makeText(act, if (freed > 0) "Freed ~$freed MB RAM" else "Background apps trimmed", Toast.LENGTH_SHORT).show()
        }

        if (Build.VERSION.SDK_INT >= 28 && HomeRedirectService.instance != null) {
            addAction("Sleep timer", if (sleepMinutes > 0) "Active: $sleepMinutes min (tap to cycle)" else "Off (tap for 30 min)") {
                sleepMinutes = when (sleepMinutes) {
                    0 -> 30
                    30 -> 60
                    60 -> 90
                    90 -> 120
                    else -> 0
                }
                sleepHandler.removeCallbacks(sleepTick)
                if (sleepMinutes > 0) {
                    sleepHandler.postDelayed(sleepTick, sleepMinutes * 60_000L)
                    Toast.makeText(act, "Sleep timer set for $sleepMinutes min", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(act, "Sleep timer turned off", Toast.LENGTH_SHORT).show()
                }
                close()
            }
        }

        if (!locked) {
            if (!hasFixedColumns) {
                addStepper("Dock columns", { "${Config.columns(act)} per row" }, notifyLive = false) { delta ->
                    val next = (Config.columns(act) + delta).coerceIn(3, 7)
                    Config.prefs(act).edit().putInt(Config.COLUMNS, next).commit()
                    onRemount("Dock columns")
                }
            }

            addStepper("OLED Burn-In Care", { if (Config.oledCare(act)) "On" else "Off" }) { _ ->
                val next = !Config.oledCare(act)
                Config.prefs(act).edit().putString(Config.OLED_CARE, if (next) "1" else "0").commit()
            }

            val modes = listOf("classic", "dots24", "museum", "splitflap")
            addStepper("ClockDream mode", { Config.dreamMode(act) }) { delta ->
                val cur = modes.indexOf(Config.dreamMode(act)).coerceAtLeast(0)
                val next = modes[(cur + delta + modes.size) % modes.size]
                Config.prefs(act).edit().putString(Config.DREAM_MODE, next).commit()
            }

            addAction("App Folders", "Open or create zero-bitmap 2x2 folders") {
                close()
                OnTvDialogs.showFoldersOverlay(act, root, apps)
            }
        }

        val hiddenPkgs = AppOverrides.hiddenSet(act).sorted()
        if (hiddenPkgs.isNotEmpty() && !kidsMode) {
            addAction("Hidden apps (${hiddenPkgs.size})", "Show hidden apps on Home again") {
                close()
                val showMenu = {
                    val menu = GlassMenu(act, root, dp(300f))
                    menu.addTitle("Hidden apps")
                    for (pkg in hiddenPkgs) {
                        val label = runCatching {
                            act.packageManager.getApplicationLabel(act.packageManager.getApplicationInfo(pkg, 0)).toString()
                        }.getOrDefault(pkg)
                        menu.addRow(R.drawable.ic_star, "Show $label", -1) {
                            AppOverrides.setHidden(act, pkg, false)
                            onLiveSettingChanged()
                        }
                    }
                    menu.showAbove(root)
                }
                if (AppOverrides.hasPin(act) && AppOverrides.isKioskLocked(act)) {
                    OnTvDialogs.showPinDialog(act, root, "Enter 4-digit PIN", isSetup = false) { ok -> if (ok) showMenu() }
                } else {
                    showMenu()
                }
            }
        }

        if (!locked) {
            addStepper("Night Voice-Lift EQ", { if (voiceLiftOn) "On" else "Off" }) { _ ->
                voiceLiftOn = !voiceLiftOn
                AudioAndLightExtras.setNightVoiceLift(act, voiceLiftOn)
            }
        }

        addAction("Kids Mode (PIN)", if (kidsMode) "Active — enter PIN to exit" else "Off — restrict to allowlisted apps") {
            if (!kidsMode && AppOverrides.kidsAllowlist(act).isEmpty() && apps.favouriteApps.isEmpty()) {
                Toast.makeText(act, "Pin at least one app first", Toast.LENGTH_LONG).show()
                return@addAction
            }
            close()
            val setup = !AppOverrides.hasPin(act)
            val title = if (setup) "Set 4-digit Kids PIN" else "Enter 4-digit PIN"
            OnTvDialogs.showPinDialog(act, root, title, isSetup = setup) { ok ->
                if (ok) {
                    val next = !AppOverrides.isKidsMode(act)
                    val allow = if (next && AppOverrides.kidsAllowlist(act).isEmpty()) apps.favouriteApps.map { it.pkg }.toSet() else null
                    if (next && allow != null && allow.isEmpty()) {
                        Toast.makeText(act, "Pin at least one app first", Toast.LENGTH_LONG).show()
                        return@showPinDialog
                    }
                    AppOverrides.setKidsMode(act, next, allow)
                    onRemount(null)
                }
            }
        }

        addAction("Lobby Kiosk Lock (PIN)", if (AppOverrides.isKioskLocked(act)) "Locked — enter PIN to unlock" else "Off — lock Home layout & menus") {
            close()
            val setup = !AppOverrides.hasPin(act)
            val title = if (setup) "Set 4-digit Kiosk PIN" else "Enter 4-digit PIN"
            OnTvDialogs.showPinDialog(act, root, title, isSetup = setup) { ok ->
                if (ok) {
                    AppOverrides.setKioskLocked(act, !AppOverrides.isKioskLocked(act))
                    onRemount(null)
                }
            }
        }

        if (!locked) {
            addAction("Wi-Fi & Network", "Open TV network settings") { close(); open(Intent(Settings.ACTION_WIFI_SETTINGS)) }
            addAction("Bluetooth & Remotes", "Pair remotes and audio") { close(); open(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }
            addAction("Display & Sound", "Picture and audio settings") { close(); open(Intent(Settings.ACTION_DISPLAY_SETTINGS)) }
            addAction("Google Home Controls", "Smart-home panel (if installed)") {
                close()
                open(Intent("com.google.android.libraries.tv.smarthome.intent.action.OPEN_SMART_HOME"))
            }

            val bridgeRow = buildRow("Phone Web Bridge (On-Demand)", "Off — click to open local browser & PIN for iOS/guests")
            val bridgeSub = bridgeRow.getChildAt(1) as TextView
            bridgeRow.setOnClickListener {
                val existing = webBridge
                if (existing != null) {
                    existing.stop()
                    webBridge = null
                    bridgeSub.text = "Off — click to open local browser & PIN for iOS/guests"
                } else {
                    val b = LanWebBridge(act, open) { onRemount(null) }
                    if (b.start()) {
                        webBridge = b
                        bridgeSub.text = "Open ${b.url}  \u00B7  PIN: ${b.sessionPin} (closes when panel exits)"
                    } else {
                        bridgeSub.text = "Could not find local Wi-Fi/Ethernet IPv4 address"
                    }
                }
            }
            list.addView(bridgeRow)
        }

        scroll.addView(list)
        panel.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))

        val lp = FrameLayout.LayoutParams(panelW, FrameLayout.LayoutParams.MATCH_PARENT, Gravity.END).apply {
            setMargins(0, dp(24f), dp(24f), dp(24f))
        }
        sc.addView(panel, lp)
        OnTvDialogs.blockHome()
        root.addView(sc, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        overlay = sc
        sc.animate().alpha(1f).setDuration(160L).start()
        val focus = targetRow ?: firstRow
        focus?.post { focus.requestFocus() }
    }

    fun close(): Boolean {
        webBridge?.stop()
        webBridge = null
        val sc = overlay ?: return false
        overlay = null
        val restore = previousFocus
        previousFocus = null
        sc.animate().alpha(0f).setDuration(140L).withEndAction {
            root.removeView(sc)
            OnTvDialogs.unblockHome()
            restore?.post { restore.requestFocus() }
        }.start()
        return true
    }

    fun dispose() {
        webBridge?.stop()
        webBridge = null
        previousFocus = null
    }

    private fun buildRow(title: String, subtitle: String): LinearLayout {
        val bg = GradientDrawable().apply {
            cornerRadius = dp(14f).toFloat()
            setColor(0x14FFFFFF)
        }
        return LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL
            isFocusable = true
            isClickable = true
            background = bg
            setPadding(dp(14f), dp(11f), dp(14f), dp(11f))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { bottomMargin = dp(8f) }
            addView(TextView(act).apply {
                text = title
                setTextColor(Color.WHITE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                Flex.use(this, Flex.MEDIUM)
            })
            addView(TextView(act).apply {
                text = subtitle
                setTextColor(0xB3FFFFFF.toInt())
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                Flex.use(this, Flex.REGULAR)
            })
            setOnFocusChangeListener { _, f ->
                bg.setColor(if (f) 0x38FFFFFF else 0x14FFFFFF)
                bg.setStroke(if (f) dp(1.5f) else 0, if (f) Color.WHITE else 0)
            }
            setOnKeyListener { _, code, e ->
                if (e.action == KeyEvent.ACTION_DOWN && code == KeyEvent.KEYCODE_BACK) {
                    close(); true
                } else false
            }
        }
    }

    private fun resourcesLine(): String {
        val am = act.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(mi)
        val freeRam = mi.availMem / (1024 * 1024)
        val totalRam = mi.totalMem / (1024 * 1024)
        val stat = StatFs(act.filesDir.path)
        val freeStorageGb = stat.availableBytes / (1024.0 * 1024.0 * 1024.0)
        return "RAM ${freeRam}MB free / ${totalRam}MB  \u00B7  Storage ${"%.1f".format(freeStorageGb)} GB free"
    }

    private fun freeMemoryMb(): Long {
        val am = act.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return 0L
        val before = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }.availMem
        for (proc in am.runningAppProcesses.orEmpty()) {
            for (pkg in proc.pkgList) {
                if (pkg != act.packageName) runCatching { am.killBackgroundProcesses(pkg) }
            }
        }
        val after = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }.availMem
        return ((after - before) / (1024 * 1024)).coerceAtLeast(0L)
    }

    private fun dp(v: Float): Int = (v * density).roundToInt()

    companion object {
        private val sleepHandler = Handler(Looper.getMainLooper())
        private var sleepMinutes = 0
        private val sleepTick = Runnable {
            sleepMinutes = 0
            if (Build.VERSION.SDK_INT >= 28) {
                HomeRedirectService.instance?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN)
            }
        }
    }
}

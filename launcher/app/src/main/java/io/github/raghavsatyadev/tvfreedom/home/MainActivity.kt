package io.github.raghavsatyadev.tvfreedom.home

import android.app.Activity
import android.app.ActivityManager
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.PixelFormat
import android.os.Build
import android.os.Bundle
import android.os.UserManager
import android.view.ViewTreeObserver
import android.widget.FrameLayout
import android.widget.Toast

/**
 * TVFreedom Home — lightweight native-View A2UI v1.0 Android TV launcher.
 * Loads any A2UI surface JSON sent from the TVFreedom phone app (or builds a refined default A2UI surface),
 * keeps RAM low on 1.5–2 GB TVs, and avoids font clipping across every screen resolution.
 */
class MainActivity : Activity() {

    private lateinit var root: FrameLayout
    private lateinit var apps: A2uiApps
    private lateinit var renderer: A2uiRenderer
    private lateinit var castKeepAlive: CastKeepAlive
    private var loadedStamp: Long = -1L
    private var lastMuteMs: Long = 0L
    private var lastHdmiToggle: Int = 2
    private var resumed = false
    /** Started during Direct Boot (before unlock): settings and favourites so far are the built-in defaults. */
    private var lockedStart = false
    private var unlockReceiver: BroadcastReceiver? = null
    private var backCallback: Any? = null
    private val stopStickyBg = Runnable { stopStickyBackgroundApps() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Force 32-bit surface to eliminate dark gradient banding on 8-bit TV panels.
        window.setFormat(PixelFormat.RGBA_8888)
        COLUMNS = Config.columns(this)
        Look.load(this)

        root = FrameLayout(this).apply {
            id = R.id.root
            setBackgroundColor(0xFF000000.toInt())
        }
        setContentView(root)

        if (Build.VERSION.SDK_INT >= 33) {
            val cb = android.window.OnBackInvokedCallback {
                if (::renderer.isInitialized) renderer.onBackPressed()
            }
            onBackInvokedDispatcher.registerOnBackInvokedCallback(
                android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT,
                cb,
            )
            backCallback = cb
        }

        lockedStart = !isUserUnlocked()
        if (lockedStart) registerUnlockReceiver()
        apps = A2uiApps(this)
        castKeepAlive = CastKeepAlive(this).also { it.start() }
        mountSurface()
        if (savedInstanceState == null) handleMarketLaunch(intent)
        reportFullyDrawnAfterFirstDraw()
    }

    /** Tells the system (and Macrobenchmark's startup metric) the launcher content is on screen: once the mounted surface has been laid out and drawn. */
    private fun reportFullyDrawnAfterFirstDraw() {
        root.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                root.viewTreeObserver.removeOnPreDrawListener(this)
                // Posted so it fires after this frame has been drawn.
                root.post { reportFullyDrawn() }
                return true
            }
        })
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleMarketLaunch(intent)
    }

    /** Home Assistant / automation hook: `market://launch?id=<package>`. */
    private fun handleMarketLaunch(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme == "market" && data.host == "launch") {
            val pkg = data.getQueryParameter("id")?.trim().orEmpty()
            if (pkg.isNotEmpty()) {
                if (AppOverrides.isKidsMode(this) && pkg !in AppOverrides.kidsAllowlist(this)) return
                val launch = packageManager.getLeanbackLaunchIntentForPackage(pkg)
                    ?: packageManager.getLaunchIntentForPackage(pkg)
                if (launch != null) open(launch)
            }
        }
    }

    private fun mountSurface(reopenPanelRow: String? = null) {
        if (::renderer.isInitialized) {
            renderer.quickPanel.dispose()
            renderer.onPause()
            renderer.onDestroy()
        }
        Look.load(this)
        COLUMNS = Config.columns(this)
        val a2uiFile = LogoProvider.a2uiFile(this)
        val wpFile = LogoProvider.wallpaperFile(this)
        loadedStamp = (if (a2uiFile.isFile) a2uiFile.lastModified() else 0L) xor
            ((if (wpFile.isFile) wpFile.lastModified() else 0L) shl 1)
        val spec = A2uiSurfaceSpec.load(this)
        val liveTvPkg = getString(R.string.live_tv_package).trim()
        val remount: (String?) -> Unit = { row ->
            mountSurface(reopenPanelRow = row)
            if (resumed) renderer.onResume()
        }
        try {
            renderer = A2uiRenderer(this, root, spec, apps, liveTvPkg, ::open, remount)
            renderer.mount()
        } catch (_: Throwable) {
            if (::renderer.isInitialized) {
                runCatching { renderer.quickPanel.dispose() }
                runCatching { renderer.onDestroy() }
            }
            root.removeAllViews()
            renderer = A2uiRenderer(this, root, A2uiSurfaceSpec.fromLegacyLook(this), apps, liveTvPkg, ::open, remount)
            renderer.mount()
        }
        if (reopenPanelRow != null) renderer.quickPanel.openPanel(reopenPanelRow)
    }

    override fun onResume() {
        super.onResume()
        resumed = true
        forceOpaque()
        // Unlocked while paused (the broadcast only acts on a resumed Home): swap the defaults now.
        refreshAfterUnlock()
        // If phone updated a2ui.json or wallpaper.jpg while launcher was paused, remount smoothly.
        val a2uiFile = LogoProvider.a2uiFile(this)
        val wpFile = LogoProvider.wallpaperFile(this)
        val stamp = (if (a2uiFile.isFile) a2uiFile.lastModified() else 0L) xor
            ((if (wpFile.isFile) wpFile.lastModified() else 0L) shl 1)
        if (stamp != loadedStamp) mountSurface()
        renderer.onResume()
        BootReceiver.selfHealRedirect(this)
        LanDiscovery.announceOnce(Build.MODEL)
        root.removeCallbacks(stopStickyBg)
        stopStickyBackgroundApps()
        root.postDelayed(stopStickyBg, STICKY_BG_DELAY_MS)
    }

    override fun onPause() {
        super.onPause()
        resumed = false
        root.removeCallbacks(stopStickyBg)
        renderer.onPause()
    }

    override fun onStop() {
        super.onStop()
        renderer.onStop()
    }

    override fun onDestroy() {
        super.onDestroy()
        if (Build.VERSION.SDK_INT >= 33) {
            (backCallback as? android.window.OnBackInvokedCallback)?.let {
                onBackInvokedDispatcher.unregisterOnBackInvokedCallback(it)
            }
            backCallback = null
        }
        root.removeCallbacks(stopStickyBg)
        unregisterUnlockReceiver()
        castKeepAlive.stop()
        AudioAndLightExtras.release()
        renderer.quickPanel.dispose()
        renderer.onDestroy()
    }

    private fun isUserUnlocked(): Boolean =
        runCatching { getSystemService(UserManager::class.java)?.isUserUnlocked != false }.getOrDefault(true)

    private fun registerUnlockReceiver() {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                // Not resumed: onResume() picks it up, so a paused or stopped Home never remounts.
                if (resumed && refreshAfterUnlock()) renderer.onResume()
            }
        }
        val filter = IntentFilter(Intent.ACTION_USER_UNLOCKED)
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(receiver, filter, RECEIVER_NOT_EXPORTED)
        else registerReceiver(receiver, filter)
        unlockReceiver = receiver
    }

    private fun unregisterUnlockReceiver() {
        val receiver = unlockReceiver ?: return
        unlockReceiver = null
        runCatching { unregisterReceiver(receiver) }
    }

    /**
     * After a Direct Boot start, once the user unlocks: folds the old credential-encrypted settings into
     * device storage, re-reads favourites and the app list, and remounts with the real columns and look.
     * Without this the Direct Boot defaults would stay on screen, and the next favourites change would
     * save them over the migrated list. Returns true when it remounted.
     */
    private fun refreshAfterUnlock(): Boolean {
        if (!lockedStart || !isUserUnlocked()) return false
        lockedStart = false
        unregisterUnlockReceiver()
        Config.prefs(this) // runs the one-time migration now that CE storage is readable
        apps.favourites.reload()
        apps.reloadIfNeeded(force = true)
        // Started in onCreate against the defaults: honour a migrated opt-out (start() is a no-op if bound).
        if (Config.castKeepAlive(this)) castKeepAlive.start() else castKeepAlive.stop()
        mountSurface() // reloads Look and COLUMNS too
        return true
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_UI_HIDDEN) apps.trimMemory()
    }

    @Deprecated("Home screen: Back closes overlays, otherwise stays on Home.")
    @Suppress("MissingSuperCall")
    override fun onBackPressed() {
        renderer.onBackPressed()
    }

    override fun dispatchKeyEvent(event: android.view.KeyEvent): Boolean {
        if (event.action == android.view.KeyEvent.ACTION_DOWN) {
            if (::renderer.isInitialized) renderer.onUserActivity()
            // Numeric keys 1-4 quick-switch HDMI 1-4, Menu/Notification opens Quick Settings panel on Home.
            if (::renderer.isInitialized && !renderer.drawer.isOpen && !renderer.quickPanel.isOpen && !OnTvDialogs.hasOpenOverlay) {
                val locked = AppOverrides.isKidsMode(this) || AppOverrides.isKioskLocked(this)
                if (event.keyCode == android.view.KeyEvent.KEYCODE_MENU ||
                    event.keyCode == android.view.KeyEvent.KEYCODE_NOTIFICATION
                ) {
                    // Let focused app tiles handle KEYCODE_MENU to open their context menu unless Kids/Kiosk is active.
                    if (!locked && event.keyCode == android.view.KeyEvent.KEYCODE_MENU &&
                        currentFocus?.let { it.isLongClickable } == true
                    ) {
                        return super.dispatchKeyEvent(event)
                    }
                    renderer.quickPanel.openPanel()
                    return true
                }
                if (!locked) {
                    if (event.keyCode == android.view.KeyEvent.KEYCODE_VOLUME_MUTE) {
                        val now = android.os.SystemClock.elapsedRealtime()
                        if (now - lastMuteMs in 80L..600L) {
                            lastMuteMs = 0L
                            lastHdmiToggle = if (lastHdmiToggle == 1) 2 else 1
                            if (BrandInputs.openHdmiNumber(this, lastHdmiToggle, ::open)) return true
                        } else {
                            lastMuteMs = now
                        }
                    }
                    val hdmiNum = when (event.keyCode) {
                        android.view.KeyEvent.KEYCODE_1 -> 1
                        android.view.KeyEvent.KEYCODE_2 -> 2
                        android.view.KeyEvent.KEYCODE_3 -> 3
                        android.view.KeyEvent.KEYCODE_4 -> 4
                        else -> 0
                    }
                    if (hdmiNum > 0 && BrandInputs.openHdmiNumber(this, hdmiNum, ::open)) return true
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }

    /**
     * Mi TV workaround: clears accidental translucent window state on resume so Home redraws cleanly.
     */
    private fun forceOpaque() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                setTranslucent(false)
            } else {
                Activity::class.java.getMethod("convertFromTranslucent").invoke(this)
            }
        } catch (_: Exception) {
        }
    }

    fun open(i: Intent) {
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            startActivity(i)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, R.string.not_available, Toast.LENGTH_SHORT).show()
        } catch (_: SecurityException) {
            Toast.makeText(this, R.string.not_available, Toast.LENGTH_SHORT).show()
        }
    }

    /** Stop kept streaming apps (such as Mi TV+) that stay resident after pressing Home, without disabling them. */
    private fun stopStickyBackgroundApps() {
        val am = getSystemService(ACTIVITY_SERVICE) as? ActivityManager ?: return
        for (pkg in STICKY_BG_PACKAGES) {
            try {
                am.killBackgroundProcesses(pkg)
            } catch (_: Exception) {
            }
        }
    }

    companion object {
        var COLUMNS = 4
        val TILE_SCALE get() = (4f / COLUMNS).coerceIn(1f, 1.3f)
        private const val STICKY_BG_DELAY_MS = 1200L
        private val STICKY_BG_PACKAGES = listOf("com.mitv.tvhome.mitvplus")
    }
}

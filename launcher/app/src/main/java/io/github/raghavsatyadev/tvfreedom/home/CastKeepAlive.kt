package io.github.raghavsatyadev.tvfreedom.home

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Build
import android.os.IBinder

/**
 * Android 14+ App Freezer freezes `com.google.android.apps.mediashell` within minutes when stock
 * Google TV launcher is disabled, silently breaking Chromecast discovery.
 * Lazily binding `com.google.cast.action.BIND` keeps Cast at visible OOM priority with ~0 CPU cost.
 */
class CastKeepAlive(private val ctx: Context) {

    private var bound = false
    private val conn = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {}
        override fun onServiceDisconnected(name: ComponentName?) {
            bound = false
        }
    }

    fun start() {
        if (Build.VERSION.SDK_INT < 34 || bound) return
        if (!Config.castKeepAlive(ctx)) return
        try {
            val intent = Intent(ACTION_CAST_BIND).setPackage(MEDIASHELL_PKG)
            bound = ctx.bindService(intent, conn, Context.BIND_AUTO_CREATE)
        } catch (_: SecurityException) {
            bound = false
        } catch (_: Exception) {
            bound = false
        }
    }

    fun stop() {
        if (!bound) return
        bound = false
        try {
            ctx.unbindService(conn)
        } catch (_: Exception) {
        }
    }

    companion object {
        private const val MEDIASHELL_PKG = "com.google.android.apps.mediashell"
        private const val ACTION_CAST_BIND = "com.google.cast.action.BIND"
    }
}

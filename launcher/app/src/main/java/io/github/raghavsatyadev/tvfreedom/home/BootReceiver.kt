package io.github.raghavsatyadev.tvfreedom.home

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import kotlin.math.abs

/**
 * Boot-probe & Safe Redirect self-healing receiver:
 * - On `BOOT_COMPLETED`, if `WRITE_SECURE_SETTINGS` is granted and `HomeRedirectService` is listed
 *   in `enabled_accessibility_services` but unbound (`instance == null`), toggles it cleanly so Android/TCL rebinds it.
 * - Supports zero-permission "Launch App on Cold Boot" using boot-epoch detection with 120s NTP tolerance.
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(ctx: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED) return
        selfHealRedirect(ctx)
        maybeLaunchColdBootApp(ctx)
    }

    companion object {
        private const val KEY_BOOT_EPOCH = "last_boot_epoch"
        private const val KEY_BOOT_APP = "cold_boot_app"

        fun selfHealRedirect(ctx: Context) {
            if (HomeRedirectService.instance != null) return
            if (ctx.checkSelfPermission(android.Manifest.permission.WRITE_SECURE_SETTINGS) != PackageManager.PERMISSION_GRANTED) return
            val comp = "${ctx.packageName}/${HomeRedirectService::class.java.name}"
            val shortComp = "${ctx.packageName}/.HomeRedirectService"
            val cur = Settings.Secure.getString(ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
            if (comp !in cur && shortComp !in cur) return
            val parts = cur.split(':').filter { it.isNotBlank() }
            val without = parts.filterNot { it == comp || it == shortComp }.joinToString(":")
            try {
                Settings.Secure.putString(ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, without)
                Handler(Looper.getMainLooper()).postDelayed({
                    try {
                        val latest = Settings.Secure.getString(ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
                        val latestParts = latest.split(':').filter { it.isNotBlank() }.toMutableList()
                        val toRestore = parts.firstOrNull { it == comp || it == shortComp } ?: shortComp
                        if (comp !in latestParts && shortComp !in latestParts) latestParts.add(toRestore)
                        Settings.Secure.putString(ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, latestParts.joinToString(":"))
                        Settings.Secure.putInt(ctx.contentResolver, Settings.Secure.ACCESSIBILITY_ENABLED, 1)
                    } catch (_: Exception) {
                    }
                }, 1_500L)
            } catch (_: Exception) {
            }
        }

        private fun maybeLaunchColdBootApp(ctx: Context) {
            val target = Config.prefs(ctx).getString(KEY_BOOT_APP, "").orEmpty().trim()
            if (target.isEmpty()) return
            val epoch = System.currentTimeMillis() - SystemClock.elapsedRealtime()
            val prev = Config.prefs(ctx).getLong(KEY_BOOT_EPOCH, 0L)
            if (abs(epoch - prev) < 120_000L) return // same boot (within 120s NTP drift)
            Config.prefs(ctx).edit().putLong(KEY_BOOT_EPOCH, epoch).commit()
            val launch = ctx.packageManager.getLeanbackLaunchIntentForPackage(target)
                ?: ctx.packageManager.getLaunchIntentForPackage(target) ?: return
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                ctx.startActivity(launch)
            } catch (_: Exception) {
            }
        }
    }
}

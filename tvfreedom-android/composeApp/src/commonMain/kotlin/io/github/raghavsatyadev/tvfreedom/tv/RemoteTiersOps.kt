package io.github.raghavsatyadev.tvfreedom.tv

import kotlinx.coroutines.delay

/**
 * Advanced Remote Remapping Tiers 3-5 & USB-OTG to Wi-Fi ADB Bridge:
 * - Tier 3: Bounded ADB Keyboard-Layout trial (auto-reverts after timeout unless confirmed)
 * - Tier 4: Non-filtering `READ_LOGS` grant (100% repeat-safe on TCL G03/AS50 & Sony)
 * - Tier 5: Isolated `:keys` `KeyRemapService` toggle (automatically blocked on TCL Android 11
 *   where `flagRequestFilterKeyEvents` breaks held-Volume repeat!)
 * - USB-OTG -> Wi-Fi ADB Bridge (`tcpip 5555`) helper
 */
object RemoteTiersOps {

    const val KEY_REMAP_COMPONENT = "${HomeOps.LAUNCHER}/.KeyRemapService"

    /** True when this TV is TCL Android 11 (SDK 30), where key-filtering services break held Volume. */
    fun isTclAndroid11(brand: String, sdk: Int): Boolean =
        "tcl" in brand.lowercase() && sdk == 30

    /** Tier 4: Grant `READ_LOGS` so non-filtering watchers can observe OEM button launches safely. */
    suspend fun grantReadLogs(tv: Tv): String {
        val out = tv.sh("pm grant ${HomeOps.LAUNCHER} android.permission.READ_LOGS").trim()
        return out.ifEmpty { "Granted READ_LOGS for repeat-safe button watching." }
    }

    /** Tier 5: Enable or disable the isolated `:keys` KeyRemapService (refused on TCL Android 11). */
    suspend fun setKeyRemapService(tv: Tv, enable: Boolean, brand: String, sdk: Int): Pair<Boolean, String> {
        if (enable && isTclAndroid11(brand, sdk)) {
            return false to "Blocked on TCL Android 11: key-filtering services break held Volume repeat on this firmware. Use Tier 1/2/4 instead."
        }
        val cur = tv.sh("settings get secure enabled_accessibility_services").trim()
        val parts = if (cur.isEmpty() || cur == "null") emptyList() else cur.split(':').filter { it.isNotBlank() }
        val next = if (enable) {
            (parts.filterNot { it == KEY_REMAP_COMPONENT } + KEY_REMAP_COMPONENT).joinToString(":")
        } else {
            parts.filterNot { it == KEY_REMAP_COMPONENT }.joinToString(":")
        }
        if (next.isEmpty()) {
            tv.sh("settings delete secure enabled_accessibility_services")
        } else {
            tv.sh("settings put secure enabled_accessibility_services ${HomeOps.quote(next)}")
            if (enable) tv.sh("settings put secure accessibility_enabled 1")
        }
        return true to if (enable) "Key Remap (:keys) enabled (gamepads & Volume keys untouched)." else "Key Remap (:keys) disabled."
    }

    /**
     * Tier 3: Bounded ADB trial helper — executes [applyCmd], waits [trialSeconds], and rolls back via [revertCmd]
     * unless [isConfirmed] returns true.
     */
    suspend fun runBoundedTrial(
        tv: Tv,
        applyCmd: String,
        revertCmd: String,
        trialSeconds: Int = 15,
        isConfirmed: () -> Boolean,
    ): Boolean {
        tv.sh(applyCmd)
        val clamped = trialSeconds.coerceIn(5, 180)
        repeat(clamped) {
            if (isConfirmed()) return true
            delay(1_000)
        }
        if (!isConfirmed()) {
            tv.sh(revertCmd)
            return false
        }
        return true
    }

    /** Enable TCP/IP ADB on port 5555 (for TVs connected over USB-OTG lacking a Wireless Debugging toggle). */
    suspend fun enableTcpip5555(tv: Tv): String {
        val out = tv.sh("setprop service.adb.tcp.port 5555 && stop adbd && start adbd").trim()
        return out.ifEmpty { "Enabled Wi-Fi ADB on port 5555." }
    }
}

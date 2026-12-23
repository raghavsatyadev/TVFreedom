package io.github.raghavsatyadev.tvfreedom.tv

/**
 * ADB provisioner for Milestone 4:
 * - Opt-in Non-Destructive Safe Redirect Mode (for fragile Google TV 14 `setupwraith`, TCL G10/G03, Fire OS 6/7/8)
 * - Repeat-safe Tier-1 manifest alias toggles (`AllAppsToInputsAlias`, `NetflixRedirectAlias`)
 * - Zero `flagRequestFilterKeyEvents` so held-Volume key repeat stays 100% intact.
 */
object SafeRedirectOps {

    const val REDIRECT_COMPONENT = "${HomeOps.LAUNCHER}/.HomeRedirectService"
    const val ALIAS_ALL_APPS_INPUTS = "${HomeOps.LAUNCHER}/.AllAppsToInputsAlias"
    const val ALIAS_NETFLIX_REDIRECT = "${HomeOps.LAUNCHER}/.NetflixRedirectAlias"

    /**
     * Enable Non-Destructive Safe Redirect Mode without disabling the stock launcher.
     * Appends cleanly to `enabled_accessibility_services`, grants `WRITE_SECURE_SETTINGS` for self-healing,
     * sets `alarm_manager_constants min_futurity=0` on Fire OS, and grants TCL `APP_AUTO_START`.
     */
    suspend fun enableSafeRedirect(tv: Tv, brand: String, onUndo: (String) -> Unit = {}): Pair<Boolean, String> {
        val b = brand.lowercase()
        val notes = mutableListOf<String>()
        val ops = ExtraOps(tv)
        // Grant WRITE_SECURE_SETTINGS so BootReceiver can self-heal after reboot/upgrade.
        tv.sh("pm grant ${HomeOps.LAUNCHER} android.permission.WRITE_SECURE_SETTINGS")
        val cur = tv.sh("settings get secure enabled_accessibility_services").trim()
        val parts = if (cur.isEmpty() || cur == "null") emptyList() else cur.split(':').filter { it.isNotBlank() }
        val next = (parts.filterNot { it == REDIRECT_COMPONENT } + REDIRECT_COMPONENT).joinToString(":")
        tv.sh("settings put secure enabled_accessibility_services ${HomeOps.quote(next)}")
        tv.sh("settings put secure accessibility_enabled 1")
        if (!isSafeRedirectEnabled(tv)) {
            return false to "Could not turn on Safe Redirect on this TV."
        }
        notes += "Safe Redirect enabled (stock launcher stays intact)"

        if ("amazon" in b || "fire" in b) {
            val oldAlarm = ops.setting("global", "alarm_manager_constants")
            onUndo(Undo.setting("global", "alarm_manager_constants", oldAlarm))
            tv.sh("settings put global alarm_manager_constants min_futurity=0")
            if (ops.setting("global", "alarm_manager_constants") == "min_futurity=0") {
                notes += "Fire OS 5s delay bypass configured"
            }
        }
        if ("tcl" in b) {
            tv.sh("cmd appops set ${HomeOps.LAUNCHER} APP_AUTO_START allow 2>/dev/null || true")
            tv.sh("cmd appops set ${HomeOps.LAUNCHER} WRITE_SETTINGS allow 2>/dev/null || true")
            notes += "TCL auto-start granted"
        }
        return true to notes.joinToString(" · ")
    }

    /** Disable Safe Redirect Mode, removing TVFreedom's service component and restoring Fire OS alarm_manager_constants. */
    suspend fun disableSafeRedirect(tv: Tv, oldAlarmConstants: String? = null): Pair<Boolean, String> {
        val cur = tv.sh("settings get secure enabled_accessibility_services").trim()
        val parts = if (cur.isEmpty() || cur == "null") emptyList() else cur.split(':').filter { it.isNotBlank() }
        val without = parts.filterNot { it == REDIRECT_COMPONENT || it.startsWith("${HomeOps.LAUNCHER}/") }.joinToString(":")
        if (without.isEmpty()) {
            tv.sh("settings delete secure enabled_accessibility_services")
        } else {
            tv.sh("settings put secure enabled_accessibility_services ${HomeOps.quote(without)}")
        }
        val ops = ExtraOps(tv)
        if (oldAlarmConstants != null) {
            ops.putSetting("global", "alarm_manager_constants", oldAlarmConstants)
        } else if (ops.setting("global", "alarm_manager_constants") == "min_futurity=0") {
            ops.putSetting("global", "alarm_manager_constants", "null")
        }
        runCatching { tv.sh("pm revoke ${HomeOps.LAUNCHER} android.permission.WRITE_SECURE_SETTINGS 2>/dev/null") }
        return if (!isSafeRedirectEnabled(tv)) true to "Safe Redirect disabled."
        else false to "Could not turn off Safe Redirect on this TV."
    }

    /** Check if Safe Redirect Mode is currently enabled in `enabled_accessibility_services`. */
    suspend fun isSafeRedirectEnabled(tv: Tv): Boolean {
        val cur = runCatching { tv.sh("settings get secure enabled_accessibility_services").trim() }.getOrDefault("")
        return REDIRECT_COMPONENT in cur
    }

    /** Enable or disable a Tier-1 repeat-safe manifest alias (zero background service). */
    suspend fun setManifestAlias(tv: Tv, component: String, enabled: Boolean): String {
        val safe = Parse.safeComponent(component)
        val cmd = if (enabled) "pm enable $safe" else "pm disable-user --user 0 $safe"
        return tv.sh(cmd).trim().ifEmpty { "ok" }
    }
}

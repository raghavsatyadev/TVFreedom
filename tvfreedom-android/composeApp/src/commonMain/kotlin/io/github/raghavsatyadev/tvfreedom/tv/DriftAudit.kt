package io.github.raghavsatyadev.tvfreedom.tv

import io.github.raghavsatyadev.tvfreedom.core.DISABLE
import io.github.raghavsatyadev.tvfreedom.core.ListEntry
import kotlin.math.roundToInt

/** Result of a Post-OTA Firmware Drift Audit comparing live TV state against TVFreedom's saved marker. */
data class DriftReport(
    val firmwareChanged: Boolean,
    val savedBuild: String,
    val liveBuild: String,
    val reEnabledPackages: List<String>,
    val currentHome: String,
    val homeDrifted: Boolean,
    val currentScreensaver: String,
    val screensaverDrifted: Boolean,
    val mediaListenerActive: Boolean,
) {
    val hasDrift: Boolean
        get() = firmwareChanged || reEnabledPackages.isNotEmpty() || homeDrifted || screensaverDrifted || !mediaListenerActive
}

/** Read-only performance benchmark snapshot (derived from Glass Home SPEED.md guide). */
data class BenchmarkSnapshot(
    val launcherPssMb: Int?,
    val usedRamMb: Int?,
    val jankPercent: Float?,
    val totalFrames: Int,
    val jankyFrames: Int,
    val dontKeepActivities: Boolean,
    val warnings: List<String>,
)

/** Budget/generic TV firmware integrity audit (read-only). */
data class FirmwareAudit(
    val release: String,
    val sdk: Int,
    val adbSecure: String,
    val memTotalMb: Int?,
    val zramPresent: Boolean,
    val warnings: List<String>,
)

/**
 * Post-OTA Drift Audit, Before/After Performance Benchmark, and Budget TV Firmware Integrity Audit.
 * All inspection methods are read-only; only [reapplyDrift] modifies the TV when explicitly triggered by the user.
 */
object DriftAudit {

    /** Compare live TV state against the saved TV-side backup marker (`/marker`). */
    suspend fun checkDrift(tv: Tv): DriftReport {
        val marker = SafetyGates.readTvMarker(tv)
        val raw = tv.sh(
            "echo ===INC===; getprop ro.build.version.incremental; " +
                "echo ===DIS===; pm list packages -d; " +
                "echo ===HOME===; cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME; " +
                "echo ===DREAM===; settings get secure ${HomeOps.SCREENSAVER}; " +
                "echo ===NL===; settings get secure ${HomeOps.LISTENERS}"
        )
        val s = MonitorParse.sections(raw)
        val liveBuild = s["INC"].orEmpty().trim()
        val disabled = Parse.names(s["DIS"].orEmpty())
        val currentHome = s["HOME"].orEmpty().lines().map { it.trim() }.lastOrNull { '/' in it }.orEmpty()
        val currentDream = s["DREAM"].orEmpty().trim()
        val listeners = s["NL"].orEmpty().trim()

        val savedBuild = marker?.buildIncremental.orEmpty()
        val fwChanged = savedBuild.isNotEmpty() && liveBuild.isNotEmpty() && savedBuild != liveBuild
        val reEnabled = marker?.disabledByTvFreedom.orEmpty().filter { it !in disabled }
        val homeDrifted = marker != null && !currentHome.startsWith(HomeOps.LAUNCHER)
        val dreamDrifted = marker != null && currentDream != HomeOps.CLOCK_DREAM &&
            marker.previousScreensaver != currentDream

        return DriftReport(
            firmwareChanged = fwChanged,
            savedBuild = savedBuild,
            liveBuild = liveBuild,
            reEnabledPackages = reEnabled,
            currentHome = currentHome,
            homeDrifted = homeDrifted,
            currentScreensaver = currentDream,
            screensaverDrifted = dreamDrifted,
            mediaListenerActive = HomeOps.MEDIA_LISTENER in listeners,
        )
    }

    /** Re-apply drifted items (only when user taps "Fix drift"). */
    suspend fun reapplyDrift(tv: Tv, report: DriftReport, log: (String) -> Unit) {
        val ops = TvOps(tv, tv.address)
        val home = HomeOps(tv)
        for (pkg in report.reEnabledPackages) {
            log("disable $pkg: ${ops.apply(ListEntry(DISABLE, pkg, "drift")).ifEmpty { "ok" }}")
        }
        if (report.homeDrifted) {
            log("setHome: ${home.setHome("${HomeOps.LAUNCHER}/.MainActivity").ifEmpty { "ok" }}")
        }
        if (report.screensaverDrifted) {
            log("setScreensaver: ${home.setScreensaver(HomeOps.CLOCK_DREAM).ifEmpty { "ok" }}")
        }
        if (!report.mediaListenerActive) {
            log("allowMediaListener: ${home.allowMediaListener()}")
        }
        SafetyGates.syncDisk(tv)
    }

    /** Read-only performance benchmark: PSS RAM, gfxinfo jank %, and "Don't keep activities" check. */
    suspend fun runBenchmark(tv: Tv): BenchmarkSnapshot {
        val raw = tv.sh(
            "echo ===MEM===; cat /proc/meminfo; " +
                "echo ===PSS===; dumpsys meminfo ${HomeOps.LAUNCHER} | grep -E 'TOTAL PSS|TOTAL:' | head -2; " +
                "echo ===GFX===; dumpsys gfxinfo ${HomeOps.LAUNCHER} | grep -E 'Total frames rendered|Janky frames'; " +
                "echo ===DKA===; settings get global always_finish_activities"
        )
        val s = MonitorParse.sections(raw)
        val usedRam = Parse.memUsedMb(s["MEM"].orEmpty())
        val pssKb = Regex("""TOTAL(?:\s+PSS)?:\s+(\d+)""").find(s["PSS"].orEmpty())?.groupValues?.get(1)?.toIntOrNull()
        val pssMb = pssKb?.let { (it / 1024f).roundToInt() }
        val gfx = s["GFX"].orEmpty()
        val totalFrames = Regex("""Total frames rendered:\s+(\d+)""").find(gfx)?.groupValues?.get(1)?.toIntOrNull() ?: 0
        val jankyFrames = Regex("""Janky frames:\s+(\d+)""").find(gfx)?.groupValues?.get(1)?.toIntOrNull() ?: 0
        val jankPct = if (totalFrames > 0) (jankyFrames * 100f / totalFrames) else null
        val dka = s["DKA"].orEmpty().trim() == "1"

        val warnings = mutableListOf<String>()
        if (dka) warnings += "\"Don't keep activities\" is ON in Developer Options — this slows Home and breaks multitasking."
        if (jankPct != null && jankPct > 5f) warnings += "Frame jank is ${jankPct.roundToInt()}% (>5%). Try AOT compile or reduce backdrop effects."
        if (pssMb != null && pssMb > 80) warnings += "Launcher RAM is $pssMb MB (target <60 MB)."

        return BenchmarkSnapshot(
            launcherPssMb = pssMb,
            usedRamMb = usedRam,
            jankPercent = jankPct,
            totalFrames = totalFrames,
            jankyFrames = jankyFrames,
            dontKeepActivities = dka,
            warnings = warnings,
        )
    }

    /** Read-only firmware integrity audit for budget/generic TVs (spoofed SDK, insecure ADB, ZRAM). */
    suspend fun auditFirmware(tv: Tv): FirmwareAudit {
        val raw = tv.sh(
            "echo ===REL===; getprop ro.build.version.release; " +
                "echo ===SDK===; getprop ro.build.version.sdk; " +
                "echo ===ADB===; getprop ro.adb.secure; " +
                "echo ===MEM===; cat /proc/meminfo | head -3; " +
                "echo ===SWAP===; cat /proc/swaps"
        )
        val s = MonitorParse.sections(raw)
        val rel = s["REL"].orEmpty().trim()
        val sdk = s["SDK"].orEmpty().trim().toIntOrNull() ?: 0
        val adbSecure = s["ADB"].orEmpty().trim()
        val memTotalKb = Regex("""MemTotal:\s+(\d+)\s+kB""").find(s["MEM"].orEmpty())?.groupValues?.get(1)?.toLongOrNull()
        val memTotalMb = memTotalKb?.let { (it / 1024L).toInt() }
        val zramPresent = "zram" in s["SWAP"].orEmpty().lowercase()

        val warnings = mutableListOf<String>()
        val relInt = rel.substringBefore('.').toIntOrNull()
        if (relInt != null && sdk > 0 && expectedSdkForRelease(relInt) > sdk + 1) {
            warnings += "Possible spoofed Android version: reports Android $rel but API level is $sdk."
        }
        if (adbSecure == "0") {
            warnings += "ro.adb.secure=0: this TV accepts ADB connections without pairing approval. Turn off USB/Wi-Fi debugging when not in use."
        }
        if (memTotalMb != null && memTotalMb <= 1100) {
            warnings += "Low-RAM TV ($memTotalMb MB): Ultra-Low-RAM mode is recommended."
        }
        if (!zramPresent && memTotalMb != null && memTotalMb <= 2200) {
            warnings += "No ZRAM swap active on a ${memTotalMb} MB TV — background apps may reload more often."
        }

        return FirmwareAudit(rel, sdk, adbSecure, memTotalMb, zramPresent, warnings)
    }

    private fun expectedSdkForRelease(rel: Int): Int = when (rel) {
        9 -> 28
        10 -> 29
        11 -> 30
        12 -> 31
        13 -> 33
        14 -> 34
        15 -> 35
        16 -> 36
        else -> 0
    }
}

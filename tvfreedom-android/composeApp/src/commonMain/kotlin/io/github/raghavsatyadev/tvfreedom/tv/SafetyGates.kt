package io.github.raghavsatyadev.tvfreedom.tv

import io.github.raghavsatyadev.tvfreedom.core.Guard
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * TV-side backup marker written inside TVFreedom Home's private files so Restore works
 * safely even from a different phone or PC.
 */
@Serializable
data class TvBackupMarker(
    val previousHome: String = "",
    val previousScreensaver: String = "",
    val disabledByTvFreedom: List<String> = emptyList(),
    val buildIncremental: String = "",
)

/** Result of live pre-flight safety checks run before touching TV packages or Home. */
data class CapabilityCheck(
    val blocked: Map<String, String>,
    val error: String? = null,
)

/**
 * Live ADB anti-brick safety gates derived from real consumer TV failure reports:
 * - Google TV 12-14 `setupwraith` Wi-Fi credential ownership check
 * - Last-remaining Home / Settings / TvInputService refusal gate
 * - Transactional Home swap preflight (`am start -W`) & post-swap verification
 * - On-TV JSON restore marker (`content://.../marker`)
 * - Post-install AOT compile (`cmd package compile -m speed -f`)
 * - Accessibility service rebind after APK upgrade
 * - Pre-reboot eMMC `sync`
 */
object SafetyGates {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    /** Known OEM Live TV hijackers that steal focus when stock Home is disabled. */
    val HOME_HIJACKERS = listOf("com.tcl.tv")

    /** Packages known to revert `pm disable-user` on boot on CVTE/CloudWalker/Seraphic boards. */
    val PERSISTENT_ADWARE = setOf(
        "com.cvte.ad.spider",
        "com.sraf.launcher.ext",
    )

    val PERSISTENT_ADWARE_PREFIXES = listOf("tv.cloudwalker.")

    /** Plain-English note when [pkg] is known to revert `pm disable-user` after reboot. */
    fun persistentAdwareNote(pkg: String): String? =
        if (pkg in PERSISTENT_ADWARE || PERSISTENT_ADWARE_PREFIXES.any { pkg.startsWith(it) }) {
            "This OEM adware can re-enable itself after reboot; if it returns, use reversible uninstall for user 0."
        } else null

    val FALLBACK_HOMES = setOf("com.android.settings", "com.android.tv.settings")

    /** Parse all `cname=<pkg>` Wi-Fi profile owners from `dumpsys wifi`. Pure for unit tests. */
    fun parseWifiOwners(dumpsysWifi: String): Set<String> =
        Regex("""cname=([A-Za-z0-9_.]+)""").findAll(dumpsysWifi)
            .map { it.groupValues[1] }
            .toSet()

    /** True when `com.google.android.tungsten.setupwraith` owns an active Wi-Fi profile on this TV. */
    suspend fun isSetupWraithWifiOwner(tv: Tv): Boolean {
        val out = runCatching { tv.sh("dumpsys wifi | grep -o 'cname=[^ ]*'") }.getOrDefault("")
        return Guard.SETUP_WRAITH in parseWifiOwners(out)
    }

    /**
     * Refuse disabling the last enabled package providing `CATEGORY_HOME`, `ACTION_SETTINGS`,
     * or `TvInputService` (`android.media.tv.TvInputService`).
     */
    suspend fun checkLastCapabilities(tv: Tv, candidates: Set<String>): CapabilityCheck {
        if (candidates.isEmpty()) return CapabilityCheck(emptyMap())
        val raw = try {
            tv.sh(
                "echo ===HOME===; cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.HOME; " +
                    "echo ===SETTINGS===; cmd package query-activities --brief -a android.settings.SETTINGS; " +
                    "echo ===TVINPUT===; cmd package query-services --brief -a android.media.tv.TvInputService"
            )
        } catch (e: TimeoutCancellationException) {
            return CapabilityCheck(emptyMap(), error = "could not check: timed out")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return CapabilityCheck(emptyMap(), error = "could not check: ${e.message ?: "no reply"}")
        }
        val s = MonitorParse.sections(raw)
        val homes = parsePackages(s["HOME"].orEmpty()) - FALLBACK_HOMES
        if (homes.isEmpty()) {
            return CapabilityCheck(emptyMap(), error = "could not check the TV's home screen")
        }
        val blocked = linkedMapOf<String, String>()
        protectLast(homes, candidates, "last HOME screen on this TV", blocked)
        protectLast(parsePackages(s["SETTINGS"].orEmpty()), candidates, "last Settings app on this TV", blocked)
        protectLast(parsePackages(s["TVINPUT"].orEmpty()), candidates, "last TV Input service on this TV", blocked)
        return CapabilityCheck(blocked)
    }

    private fun parsePackages(out: String): Set<String> =
        out.lines().map { it.trim() }.filter { '/' in it }.map { it.substringBefore('/') }.toSet()

    private fun protectLast(providers: Set<String>, candidates: Set<String>, label: String, out: MutableMap<String, String>) {
        if (providers.isEmpty()) return
        val remaining = providers - candidates
        if (remaining.isEmpty()) {
            // Keep at least one provider (prefer TVFreedom Home if present, else first sorted).
            val keepPkg = if (HomeOps.LAUNCHER in providers) HomeOps.LAUNCHER else providers.sorted().first()
            out[keepPkg] = "safety gate: $label"
        }
    }

    /** Force-stop OEM Live TV hijackers that may jump ahead on the backstack during Home swap. */
    suspend fun stopHomeHijackers(tv: Tv, installed: Set<String>, log: (String) -> Unit) {
        for (pkg in HOME_HIJACKERS) {
            if (pkg in installed) {
                runCatching { tv.sh("am force-stop ${Parse.safePackage(pkg)}") }
                log("stopped OEM hijacker $pkg before Home swap")
            }
        }
    }

    /**
     * Preflight-launch TVFreedom Home via `am start -W` before disabling stock Home.
     * Returns true only when `Status: ok` is reported.
     */
    suspend fun preflightHome(tv: Tv): Pair<Boolean, String> {
        val out = runCatching {
            tv.sh(
                "am start -W -a android.intent.action.MAIN -c android.intent.category.HOME " +
                    "-n ${HomeOps.LAUNCHER}/.MainActivity"
            )
        }.getOrDefault("")
        val ok = out.lines().any { it.trim().equals("Status: ok", ignoreCase = true) }
        return ok to out.trim()
    }

    /**
     * Verify Home stuck after `set-home-activity` + `KEYCODE_HOME`:
     * both `resolve-activity` AND focused window (`mFocusedApp` / `topResumedActivity`) must match [expectedPkg].
     */
    suspend fun verifyHomeSwap(tv: Tv, expectedPkg: String): Triple<Boolean, String, String> {
        val ops = TvOps(tv, tv.address)
        ops.key("KEYCODE_HOME")
        delay(3_000)
        val resolved = ops.homeActivity().substringBefore('/')
        val focused = ops.focusedPackage()
        val ok = resolved == expectedPkg && focused == expectedPkg
        return Triple(ok, resolved, focused)
    }

    /** Write TV-side JSON backup marker into TVFreedom Home's private storage (`/marker`). */
    suspend fun writeTvMarker(tv: Tv, marker: TvBackupMarker): String {
        val bytes = json.encodeToString(TvBackupMarker.serializer(), marker).encodeToByteArray()
        return runCatching {
            tv.exec("head -c ${bytes.size} | content write --uri ${HomeOps.MARKER_URI}", bytes, 30_000)
                .decodeToString().trim()
        }.getOrElse { it.message ?: "marker write failed" }
    }

    /** Read TV-side JSON backup marker from TVFreedom Home, or null when absent. */
    suspend fun readTvMarker(tv: Tv): TvBackupMarker? {
        val raw = runCatching { tv.sh("content read --uri ${HomeOps.MARKER_URI} 2>/dev/null").trim() }.getOrDefault("")
        if (!raw.startsWith("{")) return null
        return runCatching { json.decodeFromString(TvBackupMarker.serializer(), raw) }.getOrNull()
    }

    /** Flush filesystem buffers before reboot so budget MediaTek/eMMC TVs keep `pm disable-user` state. */
    suspend fun syncDisk(tv: Tv) {
        runCatching { tv.sh("sync") }
    }

    /** AOT-compile TVFreedom Home immediately after `pm install -r` for fast day-1 cold start. */
    suspend fun compileLauncherAot(tv: Tv): String =
        runCatching { tv.sh("cmd package compile -m speed -f ${HomeOps.LAUNCHER}").trim() }
            .getOrElse { it.message ?: "compile skipped" }

    /**
     * Android unbinds active AccessibilityServices on `pm install -r` while keeping them listed.
     * Removing and re-adding our component after 1.5s forces Android to rebind cleanly.
     */
    suspend fun rebindTvFreedomAccessibility(tv: Tv): String {
        val cur = runCatching { tv.sh("settings get secure enabled_accessibility_services").trim() }.getOrDefault("")
        if (cur.isEmpty() || cur == "null" || HomeOps.LAUNCHER !in cur) return "none active"
        val parts = cur.split(':').filter { it.isNotBlank() }
        val ours = parts.filter { it.startsWith("${HomeOps.LAUNCHER}/") }
        if (ours.isEmpty()) return "none active"
        val without = parts.filterNot { it.startsWith("${HomeOps.LAUNCHER}/") }.joinToString(":")
        if (without.isEmpty()) {
            tv.sh("settings delete secure enabled_accessibility_services")
        } else {
            tv.sh("settings put secure enabled_accessibility_services ${HomeOps.quote(without)}")
        }
        delay(1_500)
        tv.sh("settings put secure enabled_accessibility_services ${HomeOps.quote(parts.joinToString(":"))}")
        tv.sh("settings put secure accessibility_enabled 1")
        return "rebound ${ours.size} service(s)"
    }
}

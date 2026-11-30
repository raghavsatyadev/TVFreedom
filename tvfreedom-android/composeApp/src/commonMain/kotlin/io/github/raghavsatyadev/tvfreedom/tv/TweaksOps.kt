package io.github.raghavsatyadev.tvfreedom.tv

import io.github.raghavsatyadev.tvfreedom.store.Net
import kotlinx.coroutines.delay
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

data class AltLauncher(
    val id: String,
    val name: String,
    val pkg: String,
    val summary: String,
    val githubRepo: String,
    val assetHint: String = "",
    val accessibilityService: String? = null,
    val playStoreAvailable: Boolean = true,
)

data class TweaksState(
    val sdk: Int = 0,
    val currentHomePkg: String = "",
    val stockHomePkg: String = "",
    val stockHomeDisabled: Boolean = false,
    val installedLaunchers: Set<String> = emptySet(),
    val dnsEnabled: Boolean = false,
    val dnsHost: String = ExtraOps.DNS_HOST,
    val fastAnimations: Boolean = false,
    val animScale: String = "1.0",
    val freeStorageMb: Long = 0L,
    val safeRedirectEnabled: Boolean = false,
)

/** Standalone Tweaks: live Private DNS, animation speed, clear caches, screenshot, and 3rd-party home screens. */
class TweaksOps(private val tv: Tv) {

    suspend fun readState(): TweaksState {
        val raw = tv.sh(
            "echo ===SDK===; getprop ro.build.version.sdk; " +
                "echo ===HOME===; cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME; " +
                "echo ===HOMES===; cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.HOME; " +
                "echo ===ALL===; pm list packages; " +
                "echo ===DIS===; pm list packages -d; " +
                "echo ===DNSMODE===; settings get global private_dns_mode; " +
                "echo ===DNSHOST===; settings get global private_dns_specifier; " +
                "echo ===ANIM===; settings get global window_animation_scale; " +
                "echo ===DF===; df -k /data"
        )
        val s = MonitorParse.sections(raw)
        val sdk = s["SDK"].orEmpty().trim().toIntOrNull() ?: 0
        val currentHome = s["HOME"].orEmpty().lines().map { it.trim() }.lastOrNull { '/' in it }?.substringBefore('/').orEmpty()
        val allHomes = s["HOMES"].orEmpty().lines().filter { '/' in it }.map { it.trim().substringBefore('/') }.distinct()
        val allPkgs = Parse.names(s["ALL"].orEmpty())
        val disabled = Parse.names(s["DIS"].orEmpty())
        val altPkgs = ALT_LAUNCHERS.map { it.pkg }.toSet()
        val stockHome = allHomes.firstOrNull { it !in altPkgs }
            ?: KNOWN_STOCK_LAUNCHERS.firstOrNull { it in allPkgs || it in disabled }
            ?: ""
        val dnsMode = s["DNSMODE"].orEmpty().trim()
        val dnsHost = s["DNSHOST"].orEmpty().trim().takeIf { it.isNotEmpty() && it != "null" } ?: ExtraOps.DNS_HOST
        val anim = s["ANIM"].orEmpty().trim().takeIf { it.isNotEmpty() && it != "null" } ?: "1.0"
        val (used, total) = MonitorParse.dfDataMb(s["DF"].orEmpty())
        val safeRedirect = SafeRedirectOps.isSafeRedirectEnabled(tv)
        return TweaksState(
            sdk = sdk,
            currentHomePkg = currentHome,
            stockHomePkg = stockHome,
            stockHomeDisabled = stockHome.isNotEmpty() && stockHome in disabled,
            installedLaunchers = altPkgs.filter { it in allPkgs && it !in disabled }.toSet(),
            dnsEnabled = dnsMode == "hostname",
            dnsHost = dnsHost,
            fastAnimations = anim == "0.5" || anim == "0" || anim == "0.0",
            animScale = anim,
            freeStorageMb = (total - used).coerceAtLeast(0L),
            safeRedirectEnabled = safeRedirect,
        )
    }

    suspend fun setPrivateDns(enable: Boolean, host: String): Pair<Boolean, String> {
        val ops = ExtraOps(tv)
        if (!enable) {
            ops.putSetting("global", "private_dns_mode", "off")
            return true to "Private DNS turned off."
        }
        val clean = Parse.hostname(host)
        val oldMode = ops.setting("global", "private_dns_mode")
        val oldHost = ops.setting("global", "private_dns_specifier")
        ops.putSetting("global", "private_dns_specifier", clean)
        ops.putSetting("global", "private_dns_mode", "hostname")
        var ok = false
        for (attempt in 1..4) {
            if (ops.resolves()) { ok = true; break }
            if (attempt < 4) delay(5_000)
        }
        if (!ok) {
            ops.putSetting("global", "private_dns_mode", oldMode)
            ops.putSetting("global", "private_dns_specifier", oldHost)
            return false to "DNS check failed for $clean after 20s — reverted to previous DNS so the TV keeps internet."
        }
        return true to "Private DNS set to $clean and verified. Note: some streaming apps (e.g. JioHotstar) may need allowlisting in your DNS dashboard."
    }

    /** Check and recover Chromecast (`com.google.android.apps.mediashell`) on Android TV / Google TV. */
    suspend fun fixChromecast(): Pair<Boolean, String> {
        val pkg = "com.google.android.apps.mediashell"
        val ops = ExtraOps(tv)
        val present = ops.present(pkg)
        val enabled = ops.enabled(pkg)
        if (!present) {
            val out = tv.sh("cmd package install-existing --user 0 $pkg").trim()
            if ("installed" !in out.lowercase()) return false to "Chromecast ($pkg) is not installed on this TV."
        }
        if (!enabled) {
            tv.sh("pm enable $pkg")
        }
        tv.sh("am startservice -a com.google.cast.action.BIND -p $pkg 2>/dev/null || true")
        return true to "Chromecast ($pkg) is enabled and awakened. If Cast still stays hidden on Google TV Basic Mode, reboot the TV."
    }

    /** Fix RTC-less budget TVs losing clock after boot by configuring NTP server & 10s timeout. */
    suspend fun fixNtpClock(): String {
        val ops = ExtraOps(tv)
        ops.putSetting("global", "ntp_server", "time.google.com")
        ops.putSetting("global", "ntp_timeout", "10000")
        return "NTP clock sync set to time.google.com (10s timeout)."
    }

    /** Reset HDMI overscan (`wm overscan reset`) for TVs clipping screen edges. */
    suspend fun resetOverscan(): String {
        tv.sh("wm overscan reset 2>/dev/null || true")
        return "HDMI overscan reset to default."
    }

    suspend fun setAnimations(scale: String): String {
        val clean = Parse.settingValue(scale)
        val ops = ExtraOps(tv)
        ops.putSetting("global", "window_animation_scale", clean)
        ops.putSetting("global", "transition_animation_scale", clean)
        return when (clean) {
            "0.5" -> "Animations set to 0.5x (faster)."
            "0", "0.0" -> "Animations turned off."
            else -> "Animations restored to default (1.0x)."
        }
    }

    /** Safely trim all app caches via Android's `pm trim-caches` and report how much free storage changed. */
    suspend fun clearCaches(): Long {
        val (u0, t0) = MonitorParse.dfDataMb(tv.sh("df -k /data"))
        val freeBefore = (t0 - u0).coerceAtLeast(0L)
        tv.sh("pm trim-caches 999999999999")
        val (u1, t1) = MonitorParse.dfDataMb(tv.sh("df -k /data"))
        val freeAfter = (t1 - u1).coerceAtLeast(0L)
        return (freeAfter - freeBefore).coerceAtLeast(0L)
    }

    /**
     * Switch Home safely to [targetPkg].
     * Never disables any launcher until Home resolves to [targetPkg]; only the TV's own built-in launcher
     * is ever turned off (when [disableStock] is true and Home is verified).
     */
    suspend fun switchHome(targetPkg: String, stockPkg: String, disableStock: Boolean): Pair<Boolean, String> {
        val safeTarget = Parse.safePackage(targetPkg)
        val activities = tv.sh("cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.HOME")
            .lines().map { it.trim() }.filter { '/' in it }
        val component = activities.firstOrNull { it.startsWith("$safeTarget/") }
            ?: return false to "$safeTarget is not installed as a home screen on this TV."
        val homeOps = HomeOps(tv)
        homeOps.setHome(component)
        var resolved = TvOps(tv, tv.address).homeActivity().substringBefore('/')
        var stockTurnedOff = false
        if (disableStock && stockPkg.isNotEmpty() && stockPkg != safeTarget && stockPkg !in ALT_LAUNCHERS.map { it.pkg }) {
            // Only disable stock launcher when target is confirmed installed & resolvable.
            val safeStock = Parse.safePackage(stockPkg)
            tv.sh("pm disable-user --user 0 $safeStock")
            homeOps.setHome(component)
            resolved = TvOps(tv, tv.address).homeActivity().substringBefore('/')
            if (resolved != safeTarget) {
                // Safety rollback: immediately re-enable stock launcher if target didn't take Home!
                tv.sh("pm enable $safeStock")
                return false to "Could not verify $safeTarget as Home — kept the TV's built-in home screen enabled."
            }
            stockTurnedOff = true
        }
        tv.sh("input keyevent ${KeyCodes.HOME}")
        val detail = if (stockTurnedOff) "Home switched to $safeTarget (TV's built-in launcher turned off; switch back anytime)."
        else "Home set to $safeTarget."
        return true to detail
    }

    /** Switch back to the TV's own built-in home screen, re-enabling it if it was turned off. */
    suspend fun restoreStockHome(stockPkg: String): Pair<Boolean, String> {
        if (stockPkg.isEmpty()) return false to "Could not identify the TV's built-in home screen."
        val safeStock = Parse.safePackage(stockPkg)
        tv.sh("pm enable $safeStock")
        val activities = tv.sh("cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.HOME")
            .lines().map { it.trim() }.filter { '/' in it }
        val component = activities.firstOrNull { it.startsWith("$safeStock/") }
        if (component != null) HomeOps(tv).setHome(component)
        tv.sh("input keyevent ${KeyCodes.HOME}")
        return true to "Switched back to the TV's built-in home screen ($safeStock)."
    }

    /** Enable a launcher's accessibility service ONLY after explicit user consent. */
    suspend fun enableAccessibility(serviceComponent: String): String {
        val safe = Parse.safeComponent(serviceComponent)
        val cur = tv.sh("settings get secure enabled_accessibility_services").trim()
        val next = when {
            cur.isEmpty() || cur == "null" -> safe
            safe in cur.split(':') -> cur
            else -> "$cur:$safe"
        }
        tv.sh("settings put secure enabled_accessibility_services ${HomeOps.quote(next)}")
        tv.sh("settings put secure accessibility_enabled 1")
        return "Accessibility service enabled for $safe."
    }

    companion object {
        val DNS_PRESETS = listOf(
            "AdGuard DNS" to "dns.adguard-dns.com",
            "Mullvad Adblock" to "adblock.dns.mullvad.net",
            "Control D Ads" to "p2.freedns.controld.com",
            "Quad9 Security" to "dns.quad9.net",
        )

        val ALT_LAUNCHERS = listOf(
            AltLauncher(
                id = "tvfreedom",
                name = "TVFreedom Home",
                pkg = HomeOps.LAUNCHER,
                summary = "TVFreedom's clean, lightweight home screen with custom Designs.",
                githubRepo = "raghavsatyadev/TVFreedom",
                assetHint = "TVFreedomHome.apk",
                playStoreAvailable = false,
            ),
            AltLauncher(
                id = "projectivy",
                name = "Projectivy Launcher",
                pkg = "com.spocky.projengmenu",
                summary = "Popular customizable launcher for Android TV, Google TV and Fire TV.",
                githubRepo = "spocky/miproja1",
                assetHint = "ProjectivyLauncher",
                accessibilityService = "com.spocky.projengmenu/.services.ProjectivyAccessibilityService",
            ),
            AltLauncher(
                id = "flauncher",
                name = "FLauncher",
                pkg = "me.efesser.flauncher",
                summary = "Open-source minimalist grid launcher (maintained community fork).",
                githubRepo = "osrosal/flauncher",
                assetHint = "flauncher",
            ),
            AltLauncher(
                id = "at4k",
                name = "AT4K Launcher",
                pkg = "com.overdevs.at4k",
                summary = "Fast, clean 4K launcher for Android TV.",
                githubRepo = "avadhesh18/at4k",
                assetHint = ".apk",
            ),
            AltLauncher(
                id = "monet",
                name = "Monet Launcher",
                pkg = "com.klevico.monet",
                summary = "Material You themed home screen for Android TV.",
                githubRepo = "Klevico/Monet-Launcher",
                assetHint = "monet",
            ),
        )

        val KNOWN_STOCK_LAUNCHERS = listOf(
            "com.google.android.apps.tv.launcherx",
            "com.google.android.tvlauncher",
            "com.amazon.tv.launcher",
            "com.mitv.tvhome",
            "com.xiaomi.mitv.tvhome",
            "com.sony.dtv.osat.home",
            "com.tcl.tv.launcher",
        )

        /** Resolve the latest APK asset download URL from a GitHub repository's latest release. */
        suspend fun resolveGitHubApkUrl(net: Net, repo: String, hint: String, tvAbi: String): Pair<String, String> {
            val raw = net.get("https://api.github.com/repos/$repo/releases/latest").decodeToString()
            val obj = Json.parseToJsonElement(raw) as? JsonObject ?: error("Unexpected GitHub reply for $repo.")
            val tag = (obj["tag_name"] as? JsonPrimitive)?.content.orEmpty()
            val assets = (obj["assets"] as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()
                .mapNotNull { a ->
                    val n = (a["name"] as? JsonPrimitive)?.content ?: return@mapNotNull null
                    val u = (a["browser_download_url"] as? JsonPrimitive)?.content ?: return@mapNotNull null
                    if (n.endsWith(".apk", ignoreCase = true)) n to u else null
                }
            if (assets.isEmpty()) error("No APK asset found in latest release of $repo.")
            val picked = assets.firstOrNull { (n, _) -> hint.isNotEmpty() && hint in n && (tvAbi.isNotEmpty() && tvAbi in n) }
                ?: assets.firstOrNull { (n, _) -> "universal" in n.lowercase() }
                ?: assets.firstOrNull { (n, _) -> hint.isNotEmpty() && hint.lowercase() in n.lowercase() }
                ?: assets.first()
            return picked.second to tag.ifEmpty { picked.first }
        }
    }
}

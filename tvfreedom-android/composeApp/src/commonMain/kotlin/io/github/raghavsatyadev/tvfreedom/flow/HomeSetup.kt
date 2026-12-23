package io.github.raghavsatyadev.tvfreedom.flow

import io.github.raghavsatyadev.tvfreedom.core.DISABLE
import io.github.raghavsatyadev.tvfreedom.core.Guard
import io.github.raghavsatyadev.tvfreedom.core.ListEntry
import io.github.raghavsatyadev.tvfreedom.core.Removal
import io.github.raghavsatyadev.tvfreedom.core.TvInfo
import io.github.raghavsatyadev.tvfreedom.core.UNINSTALL
import io.github.raghavsatyadev.tvfreedom.store.Storage
import io.github.raghavsatyadev.tvfreedom.tv.ExtraOps
import io.github.raghavsatyadev.tvfreedom.tv.Tv
import io.github.raghavsatyadev.tvfreedom.tv.HomeOps
import io.github.raghavsatyadev.tvfreedom.tv.LauncherConfig
import io.github.raghavsatyadev.tvfreedom.tv.Parse
import io.github.raghavsatyadev.tvfreedom.tv.SafetyGates
import io.github.raghavsatyadev.tvfreedom.tv.TvBackupMarker
import io.github.raghavsatyadev.tvfreedom.tv.TvOps
import io.github.raghavsatyadev.tvfreedom.tv.Undo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay

/**
 * What the home-screen setup would do on this TV, read before anything changes (shown above the typed GO).
 * [apps] are the TV's home-screen apps; [config] starts from what the launcher on the TV uses now, if it has one.
 */
data class HomeDraft(
    val apps: List<String>,
    val config: LauncherConfig,
    /** The stock home screen packages to turn off, then the stock screensaver ones. */
    val homeOff: List<ListEntry>,
    val dreamOff: List<ListEntry>,
    val oldScreensaver: String,
    /** The launcher's versionCode on the TV now (null: not installed) and in TVFreedom. */
    val installed: Long?,
    val bundled: Long,
    /** True when the packages come from this model's own tested lists, not from a guess. */
    val fromLists: Boolean,
    /** The launcher on the TV already reported its settings (so the screen shows them, not defaults). */
    val reported: Boolean,
    /** What the TV opens on Home now. */
    val currentHome: String = "",
    /** Current background appop mode for Mi TV+ when installed & enabled on this TV, else null. */
    val miTvPlusBgMode: String? = null,
    /** True when `setupwraith` owns the active Wi-Fi profile (must stay enabled so Wi-Fi stays connected). */
    val wifiOwnedBySetupWraith: Boolean = false,
) {
    /** Phase 4 has something to do: the launcher is missing or old, not Home yet, or a stock home screen is still on. */
    val launcherDue get() = installed == null || installed < bundled || homeOff.isNotEmpty() ||
        !currentHome.startsWith(HomeOps.LAUNCHER)

    /** Phase 5 has something to do: the clock isn't the screensaver yet, or a stock screensaver is still on. */
    val screensaverDue get() = oldScreensaver != HomeOps.CLOCK_DREAM || dreamOff.isNotEmpty()

    /** An older launcher on the TV couldn't say what it uses, so its favourites are kept unless changed. */
    val olderLauncher get() = installed != null && !reported
}

/**
 * tv.py phases 4 and 5 from the phone, as the last two phases of a debloat: 4 installs the launcher and turns off the
 * stock home screen, 5 makes ClockDream the screensaver and turns off the stock one. Each phase is saved first (so
 * Restore can undo it) and is undone at once if it fails or the run's check after the restart does.
 */
class HomeSetup(private val storage: Storage, private val runner: Runner, private val log: (String) -> Unit) {

    suspend fun draft(
        tv: Tv,
        info: TvInfo,
        bundled: Long,
        preferredStyle: String = "tvfreedom_clean",
        brandColor: String = "",
    ): HomeDraft {
        runner.begin(tv, "Reading the TV")
        val home = HomeOps(tv)
        val ops = TvOps(tv, tv.address)
        val installed = home.launcherVersion()
        val reported = if (installed != null) runCatching { home.config() }.getOrNull() else null
        val apps = home.tvApps().filter { it != HomeOps.LAUNCHER }
        val fromModel4 = storage.modelList(info, 4)
        val fromModel5 = storage.modelList(info, 5)
        val all = ops.packages()
        val off = ops.packages("-d")
        val oldScreensaver = home.screensaver()
        val wifiOwnedBySetupWraith = SafetyGates.isSetupWraithWifiOwner(tv)
        // Another installed launcher (say Clean Your TV's TVGO) is an old home screen too, even when the list skips it.
        val rawHomeOff = (fromModel4?.plus(otherLaunchers(ops)) ?: guessHome(ops)).distinctBy { it.pkg }
            .filter { it.pkg in all && it.pkg !in off }
        val homeOff = if (wifiOwnedBySetupWraith) {
            rawHomeOff.filterNot { it.pkg == Guard.SETUP_WRAITH }
        } else rawHomeOff
        if (wifiOwnedBySetupWraith) {
            log("Wi-Fi is owned by Setup Wizard (${Guard.SETUP_WRAITH}); keeping it enabled so Wi-Fi stays connected")
        }
        val dreamOff = (fromModel5 ?: guessDream(oldScreensaver)).filter { it.pkg in all && it.pkg !in off }
        val config = reported ?: defaultConfig(
            apps = apps,
            columns = home.columns(),
            preferredStyle = preferredStyle,
            brandColor = brandColor,
        )
        val extra = ExtraOps(tv)
        val sdk = info.sdk.toIntOrNull() ?: home.sdk()
        val miTvPlusBg = if (ExtraOps.MI_TV_PLUS in all && ExtraOps.MI_TV_PLUS !in off) {
            runCatching { extra.appop(ExtraOps.MI_TV_PLUS, extra.backgroundOp(sdk)) }.getOrNull()
        } else null
        log("launcher on the TV: ${installed ?: "not installed"}, newest: $bundled; ${apps.size} TV apps")
        log("would turn off: ${(homeOff + dreamOff).joinToString { it.pkg }.ifEmpty { "nothing" }}; screensaver now $oldScreensaver")
        return HomeDraft(apps, config, homeOff, dreamOff, oldScreensaver, installed, bundled,
            fromLists = fromModel4 != null && fromModel5 != null, reported = reported != null,
            currentHome = ops.homeActivity(), miTvPlusBgMode = miTvPlusBg,
            wifiOwnedBySetupWraith = wifiOwnedBySetupWraith)
    }

    private fun defaultConfig(
        apps: List<String>,
        columns: Int,
        preferredStyle: String,
        brandColor: String,
    ): LauncherConfig {
        val base = LauncherConfig(
            favourites = DEFAULT_FAVOURITES.filter { it in apps },
            columns = columns,
        )
        return when (preferredStyle) {
            "tvfreedom_oled" -> base.copy(trueBlack = true, background = "plain")
            "tvfreedom_brand" -> base.copy(brandColor = brandColor, accent = brandColor, background = "glow")
            else -> base
        }
    }

    /** Every other app with a HOME screen, when this model has no tested list (core and TV settings stay). */
    private suspend fun guessHome(ops: TvOps): List<ListEntry> = ops.homePackages().sorted()
        .filter { it != HomeOps.LAUNCHER && Guard.keepReason(it).let { why -> why.isEmpty() || why == "launcher/setup" } }
        .map { ListEntry(DISABLE, it, "stock home screen") }

    /** Home screens someone installed (not part of the TV), other than ours: disabled so rollback keeps their data. */
    private suspend fun otherLaunchers(ops: TvOps): List<ListEntry> = (ops.homePackages() intersect ops.packages("-3"))
        .filter { it != HomeOps.LAUNCHER }.sorted().map { ListEntry(DISABLE, it, "another home screen") }

    /** The current screensaver's app, when this model has no tested list and the guard allows it. */
    private fun guessDream(current: String): List<ListEntry> {
        val pkg = current.substringBefore('/').takeIf { '/' in current } ?: return emptyList()
        if (pkg == HomeOps.LAUNCHER || Guard.keepReason(pkg).isNotEmpty()) return emptyList()
        return listOf(ListEntry(DISABLE, pkg, "stock screensaver"))
    }

    /**
     * What the user chose on the plan: [config] for the launcher (its brandColor included), whether to keep the
     * favourites an older one saved, and the company [logo] as PNG (null: no logo, so any on the TV is taken off).
     */
    class Choice(
        val config: LauncherConfig,
        val keepTvFavourites: Boolean,
        val apk: ByteArray,
        val logo: ByteArray? = null,
        val stopMiTvPlusBackground: Boolean = false,
    )

    /**
     * Phase 4, after the typed GO: install or update the launcher, set it up and turn off the stock home screen.
     * The run's restart at the end checks the new one opens; if it doesn't, the stock one is turned back on.
     */
    suspend fun launcherPhase(tv: Tv, info: TvInfo, draft: HomeDraft, choice: Choice): Pending {
        val rows = draft.homeOff.map { Removal(it.pkg, it.action, 4, it.comment, "home setup") }
        val runDir = storage.writeHomeRun(info, 4, rows, emptyMap())
        log("phase 4 saved: ${runDir.name}")
        val undo: suspend (Tv) -> List<String> = {
            val failed = rollBack(it, rows, null, draft.currentHome).toMutableList()
            val res = Undo.run(it, storage.undoLines(runDir))
            res.messages.forEach(log)
            storage.writeUndoLines(runDir, res.failed)
            failed += res.failed.map(Undo::describe)
            failed
        }
        try {
            ensureLauncher(tv, draft, choice)
            val ops = TvOps(tv, tv.address)
            SafetyGates.stopHomeHijackers(tv, ops.packages(), log)
            val (preflightOk, preflightOut) = SafetyGates.preflightHome(tv)
            if (!preflightOk) {
                error("TVFreedom Home preflight launch failed ($preflightOut). Kept the stock home screen enabled.")
            }
            val marker = TvBackupMarker(
                previousHome = draft.currentHome,
                previousScreensaver = draft.oldScreensaver,
                disabledByTvFreedom = rows.map { it.pkg },
                buildIncremental = runCatching { ops.getprop("ro.build.version.incremental") }.getOrDefault(""),
            )
            log("TV backup marker: ${SafetyGates.writeTvMarker(tv, marker).ifEmpty { "saved" }}")
            runner.begin(tv, "Turning off the old home screen")
            val capCheck = SafetyGates.checkLastCapabilities(tv, rows.map { it.pkg }.toSet())
            if (capCheck.error != null) {
                error("Could not check TV safety gates (${capCheck.error}). Kept the stock home screen enabled.")
            }
            rows.forEach { r ->
                val blocked = capCheck.blocked[r.pkg]
                if (blocked != null) log("skipped ${r.pkg}: $blocked")
                else log("${r.action} ${r.pkg}: ${ops.apply(ListEntry(r.action, r.pkg, r.reason)).ifEmpty { "ok" }}")
            }
            if (rows.isEmpty()) log("the old home screen is already off")
            log("home screen set to TVFreedom: ${HomeOps(tv).setHome("${HomeOps.LAUNCHER}/.MainActivity").ifEmpty { "ok" }}")
            val (stuckOk, resolvedPkg, focusedPkg) = SafetyGates.verifyHomeSwap(tv, HomeOps.LAUNCHER)
            log("home swap verify: resolved=$resolvedPkg focused=$focusedPkg")
            if (!stuckOk) {
                error("TVFreedom Home did not stick (resolved=$resolvedPkg, focused=$focusedPkg). Restoring stock home screen.")
            }
            if (choice.stopMiTvPlusBackground && draft.miTvPlusBgMode != null && draft.miTvPlusBgMode != "ignore") {
                val extra = ExtraOps(tv)
                val sdk = info.sdk.toIntOrNull() ?: HomeOps(tv).sdk()
                val op = extra.backgroundOp(sdk)
                storage.addUndo(runDir, Undo.appop(ExtraOps.MI_TV_PLUS, op, draft.miTvPlusBgMode))
                val (old, out) = extra.restrictBackground(ExtraOps.MI_TV_PLUS, sdk)
                log("${ExtraOps.MI_TV_PLUS} $op ignore (was $old): $out")
            }
        } catch (e: Exception) {
            if (e is CancellationException && e !is TimeoutCancellationException) throw e
            runner.verified(runDir, false)
            val rollbackFailed = try {
                undo(tv)
            } catch (_: TimeoutCancellationException) {
                rows.map { it.pkg }
            } catch (u: CancellationException) {
                throw u
            } catch (_: Exception) {
                rows.map { it.pkg }
            }
            if (rollbackFailed.isNotEmpty()) {
                throw IllegalStateException(
                    "${e.message ?: "Phase failed"}; could not restore ${rollbackFailed.joinToString(", ")}; use Restore",
                    e,
                )
            }
            throw e
        }
        return Pending(runDir, undo = undo)
    }

    /**
     * Phase 5, after the typed GO: make ClockDream the screensaver (installing the launcher first if phase 4 didn't),
     * check it starts and turn off the stock screensaver. After the run's restart the clock must still be the
     * screensaver; if not, the old one comes back.
     */
    suspend fun screensaverPhase(tv: Tv, info: TvInfo, draft: HomeDraft, choice: Choice): Pending {
        val rows = draft.dreamOff.map { Removal(it.pkg, DISABLE, 5, it.comment, "home setup") }
        val runDir = storage.writeHomeRun(info, 5, rows, mapOf(HomeOps.SCREENSAVER to draft.oldScreensaver))
        log("phase 5 saved: ${runDir.name}")
        val undo: suspend (Tv) -> List<String> = { rollBack(it, rows, draft.oldScreensaver) }
        try {
            ensureLauncher(tv, draft, choice)
            val home = HomeOps(tv)
            val ops = TvOps(tv, tv.address)
            runner.begin(tv, "Setting the screensaver")
            log("screensaver: ${home.setScreensaver(HomeOps.CLOCK_DREAM).ifEmpty { "ok" }}")
            home.startDream(home.sdk())
            delay(5_000)
            val runs = "ClockDream" in home.dreaming()
            log(if (runs) "the clock screensaver runs" else "could not see the clock screensaver start")
            ops.key("KEYCODE_WAKEUP")
            if (!runs) error("the clock screensaver did not start, so the old one was put back")
            runner.begin(tv, "Turning off the old screensaver")
            rows.forEach { r -> log("disable ${r.pkg}: ${ops.apply(ListEntry(DISABLE, r.pkg, r.reason)).ifEmpty { "ok" }}") }
            if (rows.isEmpty()) log("the old screensaver is already off")
        } catch (e: Exception) {
            if (e is CancellationException && e !is TimeoutCancellationException) throw e
            runner.verified(runDir, false)
            val rollbackFailed = try {
                undo(tv)
            } catch (_: TimeoutCancellationException) {
                rows.map { it.pkg } + "screensaver"
            } catch (u: CancellationException) {
                throw u
            } catch (_: Exception) {
                rows.map { it.pkg } + "screensaver"
            }
            if (rollbackFailed.isNotEmpty()) {
                throw IllegalStateException(
                    "${e.message ?: "Phase failed"}; could not restore ${rollbackFailed.joinToString(", ")}; use Restore",
                    e,
                )
            }
            throw e
        }
        val check: suspend (Tv) -> Boolean = { back ->
            val kept = HomeOps(back).screensaver() == HomeOps.CLOCK_DREAM
            log(if (kept) "the screensaver is still the clock after the restart" else "the screensaver setting did not stay")
            kept
        }
        return Pending(runDir, check, undo)
    }

    /** Set once the launcher is installed, set up and seen to open in this run. */
    private var ready = false

    /** A new run starts: install and set up the launcher again if a phase needs it. */
    fun reset() {
        ready = false
    }

    /** Install or update the launcher once per run, grant its permissions, send the settings and check it opens. */
    private suspend fun ensureLauncher(tv: Tv, draft: HomeDraft, choice: Choice) {
        if (ready) return
        val home = HomeOps(tv)
        val ops = TvOps(tv, tv.address)
        val installed = home.launcherVersion()
        if (installed == null || installed < draft.bundled) {
            runner.begin(tv, if (installed == null) "Installing the new home screen" else "Updating the home screen")
            val out = try {
                home.install(choice.apk)
            } catch (e: TimeoutCancellationException) {
                error("the TV did not finish installing the home screen. If it shows a Google Play Protect message, " +
                    "close it; nothing was turned off")
            }
            log("install: $out")
            if ("INSTALL_FAILED_UPDATE_INCOMPATIBLE" in out) error(
                "the home screen on the TV was built on another computer, so it can't be updated. Uninstall " +
                    "${HomeOps.LAUNCHER} on the TV (its settings go with it), then try again")
            // Google TV on Android 14+ has Play Protect block apps that target older Android: the install then
            // ends with no answer, or a verification failure, and a "blocked" dialog on the TV.
            if (out.isEmpty() || "VERIFICATION" in out) error(
                "the TV blocked the home screen (Google Play Protect). Close the message on the TV; nothing was turned off")
            if (!out.contains("Success")) error("the TV did not install the home screen ($out)")
            runner.begin(tv, "Optimizing home screen startup")
            log("AOT compile: ${SafetyGates.compileLauncherAot(tv).ifEmpty { "ok" }}")
            delay(4_000)
        }
        HomeOps.PERMISSIONS.forEach { log("grant $it: ${home.grant(it).ifEmpty { "ok" }}") }
        log("now playing access: ${home.allowMediaListener()}")
        log("accessibility rebind: ${SafetyGates.rebindTvFreedomAccessibility(tv)}")

        runner.begin(tv, "Setting up the home screen")
        val c = choice.config
        val send = if (choice.keepTvFavourites) home.config()?.let { c.copy(favourites = it.favourites) } ?: c else c
        home.config(send) ?: error("the new home screen did not take its settings")
        log("settings sent: ${send.favourites.size} favourites, ${send.columns} per row, weather ${send.place.ifEmpty { "off" }}, " +
            "colour ${send.brandColor.ifEmpty { "black" }}")
        sendLogo(home, choice.logo)
        home.stopLauncher()
        home.openLauncher()
        delay(4_000)
        val focus = ops.focusedPackage()
        if (focus != HomeOps.LAUNCHER) error("the new home screen did not open (the TV shows $focus). Nothing was turned off")
        ready = true
    }

    /** The logo is a nice-to-have: if it doesn't arrive, say so and go on with the home screen. */
    private suspend fun sendLogo(home: HomeOps, logo: ByteArray?) {
        val out = runCatching { home.setLogo(logo) }.getOrElse { io.github.raghavsatyadev.tvfreedom.core.Text.why(it) }
        var onTv = home.config()?.logoBytes ?: -1
        // content can still be writing when its stream closes: look once more before calling it lost.
        if (logo != null && onTv != logo.size.toLong()) {
            delay(1_500)
            onTv = home.config()?.logoBytes ?: -1
        }
        log(when {
            logo == null -> "no logo: ${if (onTv == 0L) "none on the TV" else "could not take the old one off ($out)"}"
            onTv == logo.size.toLong() -> "logo sent (${logo.size / 1024} KB)"
            else -> "the logo did not reach the TV, so the home screen shows none (${out.ifEmpty { "size $onTv" }})"
        })
    }

    private fun saysError(out: String) = out.contains("error", true) || out.contains("exception", true)

    /** A phase didn't check out: turn back on what it turned off (and the old screensaver) rather than leave it half done. */
    private suspend fun rollBack(tv: Tv, rows: List<Removal>, oldScreensaver: String?, oldHome: String? = null): List<String> {
        runner.begin(tv, "Undoing a change")
        val ops = TvOps(tv, tv.address)
        val failed = mutableListOf<String>()
        rows.asReversed().forEach { r ->
            try {
                when (r.action) {
                    DISABLE -> {
                        val out = ops.enable(r.pkg)
                        log("enable ${r.pkg}: ${out.ifEmpty { "ok" }}")
                        if (!Parse.isEnableOk(out)) failed += r.pkg
                    }
                    UNINSTALL -> {
                        val out = ops.reinstall(r.pkg)
                        log("reinstall ${r.pkg}: $out")
                        if (!Parse.isReinstallOk(out)) failed += r.pkg
                    }
                }
            } catch (_: TimeoutCancellationException) {
                log("rollback ${r.pkg}: timed out")
                failed += r.pkg
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                log("rollback ${r.pkg}: ${e.message}")
                failed += r.pkg
            }
        }
        // Two home screens on make the TV ask which to use: open the one it had before.
        oldHome?.takeIf { '/' in it && !it.startsWith(HomeOps.LAUNCHER) && !it.startsWith("android/") }?.let {
            try {
                val out = HomeOps(tv).setHome(it)
                log("home screen back to $it: ${out.ifEmpty { "ok" }}")
                if (saysError(out)) failed += "home screen"
            } catch (_: TimeoutCancellationException) {
                log("home screen back to $it: timed out")
                failed += "home screen"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                log("home screen back to $it: ${e.message}")
                failed += "home screen"
            }
        }
        oldScreensaver?.let {
            try {
                val out = HomeOps(tv).setScreensaver(it)
                log("screensaver back to $it: ${out.ifEmpty { "ok" }}")
                if (saysError(out)) failed += "screensaver"
            } catch (_: TimeoutCancellationException) {
                log("screensaver back to $it: timed out")
                failed += "screensaver"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                log("screensaver back to $it: ${e.message}")
                failed += "screensaver"
            }
        }
        try {
            ops.key("KEYCODE_HOME")
        } catch (_: TimeoutCancellationException) {
            log("KEYCODE_HOME: timed out")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            log("KEYCODE_HOME: ${e.message}")
        }
        if (failed.isNotEmpty()) log("rollback could not restore: ${failed.joinToString(", ")}")
        return failed
    }

    companion object {
        /** The launcher's own default dock (launcher/app/src/main/res/values/config.xml), kept where installed. */
        val DEFAULT_FAVOURITES = listOf(
            "com.netflix.ninja", "com.amazon.amazonvideo.livingroom", "in.startv.hotstar", "com.mitv.tvhome.mitvplus",
            "com.google.android.youtube.tv", "org.jellyfin.androidtv", "com.plexapp.android", "com.android.vending",
        )
    }
}

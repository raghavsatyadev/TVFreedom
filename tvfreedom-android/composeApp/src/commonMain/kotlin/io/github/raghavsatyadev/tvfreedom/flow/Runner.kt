package io.github.raghavsatyadev.tvfreedom.flow

import io.github.raghavsatyadev.tvfreedom.core.Classifier
import io.github.raghavsatyadev.tvfreedom.core.Known
import io.github.raghavsatyadev.tvfreedom.core.ListEntry
import io.github.raghavsatyadev.tvfreedom.core.Plan
import io.github.raghavsatyadev.tvfreedom.core.Planner
import io.github.raghavsatyadev.tvfreedom.core.Removal
import io.github.raghavsatyadev.tvfreedom.core.Text
import io.github.raghavsatyadev.tvfreedom.core.TvInfo
import io.github.raghavsatyadev.tvfreedom.store.RestoreOption
import io.github.raghavsatyadev.tvfreedom.store.Storage
import io.github.raghavsatyadev.tvfreedom.tv.ConnectResult
import io.github.raghavsatyadev.tvfreedom.tv.HomeOps
import io.github.raghavsatyadev.tvfreedom.tv.Parse
import io.github.raghavsatyadev.tvfreedom.tv.SafetyGates
import io.github.raghavsatyadev.tvfreedom.tv.Tv
import io.github.raghavsatyadev.tvfreedom.tv.TvLink
import io.github.raghavsatyadev.tvfreedom.tv.TvOps
import io.github.raghavsatyadev.tvfreedom.tv.Undo
import kotlinx.coroutines.delay
import okio.Path
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/**
 * How a run that restarts the TV ended. [tv] is the connection to use afterwards (the port can move after a
 * reboot), null if the TV never came back. RAM is memory in use in MB; [screen] is a PNG taken after the restart.
 */
data class RunResult(
    val tv: Tv?,
    val ok: Boolean,
    val ramBefore: Int? = null,
    val ramAfter: Int? = null,
    val screen: Path? = null,
    val failedPackages: List<String> = emptyList(),
    val failedUndo: List<String> = emptyList(),
    val rebooted: Boolean = true,
)

/** Result of restoring a list or a backup. */
data class RestoreResult(
    val restored: Int,
    val failed: List<String>,
    val failedUndo: List<String> = emptyList(),
)

/**
 * The steps of tvfreedom.py go / restore / verify, with every TV write logged.
 * The UI owns the confirmations (typed GO / RESTORE); this class never asks and never decides on its own.
 */
class Runner(
    private val storage: Storage,
    private val link: TvLink,
    private val log: (String) -> Unit,
    /** A short plain-language name for the step starting now, for the screen. */
    private val step: (String) -> Unit = {},
) {
    /** Put before every step name while a phase-by-phase run is on ("Phase 2 (step 1 of 3): "). */
    var stepPrefix = ""

    /**
     * Name the step on screen and wake the TV, so a TV that dozed off mid-run takes the next command
     * (sh() reconnects first if the connection dropped).
     */
    suspend fun begin(tv: Tv, name: String) {
        step(stepPrefix + name)
        runCatching { tv.sh("input keyevent KEYCODE_WAKEUP") }
    }

    suspend fun backup(tv: Tv, info: TvInfo): Path {
        begin(tv, "Backing up the TV")
        log("backing up the package lists")
        val files = TvOps(tv, tv.address).backupFiles()
        if (!Parse.validPackageList(files["packages-all.txt"].orEmpty(), allowEmpty = false) ||
            !Parse.validPackageList(files["packages-enabled.txt"].orEmpty(), allowEmpty = false) ||
            !Parse.validPackageList(files["packages-disabled.txt"].orEmpty(), allowEmpty = true)
        ) {
            error("The backup did not work. Nothing was changed.")
        }
        val dir = storage.writeBackup(info, files)
        log("backup saved: ${dir.name}")
        return dir
    }

    /** Read the TV, then guard, lists, community lists and AI. Changes nothing on the TV. */
    suspend fun plan(tv: Tv, info: TvInfo, classifier: Classifier?): Pair<Plan, Path> =
        planWithFacts(tv, info, classifier).let { (p, d, _) -> p to d }

    /** Same as [plan], also returning the TV's [io.github.raghavsatyadev.tvfreedom.core.Facts] for manual picking. */
    suspend fun planWithFacts(tv: Tv, info: TvInfo, classifier: Classifier?): Triple<Plan, Path, io.github.raghavsatyadev.tvfreedom.core.Facts> {
        begin(tv, "Reading the TV's apps")
        log("reading packages")
        val facts = TvOps(tv, tv.address).facts()
        log("${facts.paths.size} packages, ${facts.disabled.size} already off")
        val planner = Planner(Known(storage.knownFiles()), storage.keep(), storage.activeCommunity())
        val plan = planner.build(info, facts, classifier, storage.settings.uninstallUserApps, log,
            stopUpdates = storage.settings.stopUpdates, ignored = storage.ignoredApps.all())
        val dir = storage.savePlan(plan)
        log("plan: ${plan.remove.size} to remove, ${plan.kept.size} kept, ${plan.alreadyOff.size} already off")
        return Triple(plan, dir, facts)
    }

    /**
     * Apply [rows] (disable-user / uninstall --user 0 only); the run restarts and checks the TV once at the end.
     * [applied] is everything this run has applied so far, rows included: applied.txt always lists all of it,
     * so a run applied one phase at a time is undone as one. Undone from Restore, not at once.
     */
    suspend fun apply(tv: Tv, info: TvInfo, runDir: Path, phases: List<Int>, rows: List<Removal>,
                      applied: List<Removal> = rows): Pending {
        val prior = applied.dropLast(rows.size)
        begin(tv, "Changing ${Text.count(rows.size, "app")}")
        val ops = TvOps(tv, tv.address)
        val capCheck = SafetyGates.checkLastCapabilities(tv, rows.map { it.pkg }.toSet())
        if (capCheck.error != null) {
            error("Could not check TV safety gates (${capCheck.error}). Nothing was changed.")
        }
        storage.writeApplied(runDir, info, phases, applied)
        val succeeded = mutableListOf<Removal>()
        val failed = mutableListOf<String>()
        rows.forEach { r ->
            val blockedWhy = capCheck.blocked[r.pkg]
            if (blockedWhy != null) {
                log("skipped ${r.pkg}: $blockedWhy")
            } else {
                SafetyGates.persistentAdwareNote(r.pkg)?.let { log("note ${r.pkg}: $it") }
                val out = ops.apply(ListEntry(r.action, r.pkg, r.reason))
                log("${r.action} ${r.pkg}: ${out.ifEmpty { "ok" }}")
                if (Parse.isApplyOk(r.action, out)) succeeded += r else failed += r.pkg
            }
        }
        storage.writeApplied(runDir, info, phases, prior + succeeded)
        return Pending(runDir, succeeded = succeeded, failedApps = failed)
    }

    /** Mark a run as checked (learned from) or not, after the restart at the end. */
    fun verified(dir: Path, ok: Boolean) = storage.markVerified(dir, ok)

    /**
     * Undo a list (newest line first, like tv.py restore), then put back any setting the run changed.
     * A run that is undone is no longer learned from.
     */
    suspend fun restoreList(tv: Tv, option: RestoreOption): RestoreResult {
        begin(tv, "Restoring ${Text.count(option.entries.size, "app")}")
        val ops = TvOps(tv, tv.address)
        var restored = 0
        val failed = mutableListOf<String>()
        option.entries.asReversed().forEach { e ->
            val verb = if (e.action == "disable") "enable" else "reinstall"
            val out = ops.undo(e)
            log("$verb ${e.pkg}: ${out.ifEmpty { "ok" }}")
            val ok = if (e.action == "disable") Parse.isEnableOk(out) else Parse.isReinstallOk(out)
            if (ok) restored++ else failed += e.pkg
        }
        option.dir?.let { storage.savedSettings(it) }?.forEach { (key, value) ->
            if (key != HomeOps.SCREENSAVER) return@forEach
            log("screensaver back to $value: ${HomeOps(tv).setScreensaver(value).ifEmpty { "ok" }}")
        }
        val failedUndo = mutableListOf<String>()
        option.dir?.let { dir ->
            val undoRes = Undo.run(tv, storage.undoLines(dir))
            undoRes.messages.forEach(log)
            failedUndo += undoRes.failed
            if (failed.isEmpty() && failedUndo.isEmpty()) {
                storage.markVerified(dir, false)
                if (dir.name.startsWith("extra-")) storage.clearRun(dir) // undone: not offered (or replayed) again
            } else {
                storage.writeUndoLines(dir, undoRes.failed)
            }
        }
        saveWait(tv)
        return RestoreResult(restored, failed, failedUndo)
    }

    /** What "everything back to this backup" would do: (to enable, to reinstall). */
    suspend fun diffToBackup(tv: Tv, backupDir: Path): Pair<List<String>, List<String>> {
        val backupAllRaw = storage.readFile(backupDir / "packages-all.txt")
        val backupOffRaw = storage.readFile(backupDir / "packages-disabled.txt")
        if (!Parse.validPackageList(backupAllRaw, allowEmpty = false) ||
            !Parse.validPackageList(backupOffRaw, allowEmpty = true)
        ) {
            error("This backup is incomplete or damaged and cannot be used to restore.")
        }
        val ops = TvOps(tv, tv.address)
        val nowAllRaw = ops.packagesRaw()
        val nowOffRaw = ops.packagesRaw("-d")
        if (!Parse.validPackageList(nowAllRaw, allowEmpty = false) ||
            !Parse.validPackageList(nowOffRaw, allowEmpty = true)
        ) {
            error("Could not read the TV's current apps. Nothing was changed.")
        }
        val thenAll = Parse.backupNames(backupAllRaw)
        val thenOff = Parse.names(backupOffRaw)
        val nowAll = Parse.names(nowAllRaw)
        val nowOff = Parse.names(nowOffRaw)
        return ((nowOff - thenOff) intersect thenAll).sorted() to (thenAll - nowAll).sorted()
    }

    suspend fun restoreBackup(tv: Tv, info: TvInfo, backupDir: Path): RestoreResult {
        begin(tv, "Restoring the backup")
        val (enable, reinstall) = diffToBackup(tv, backupDir)
        val failedUndo = mutableListOf<String>()
        // The backup only has package lists: phase 6's other changes are put back from their own runs.
        storage.extraRunsSince(info, backupDir).forEach { run ->
            val undoRes = Undo.run(tv, storage.undoLines(run))
            undoRes.messages.forEach(log)
            if (undoRes.failed.isEmpty()) storage.clearRun(run) else {
                storage.writeUndoLines(run, undoRes.failed)
                failedUndo += undoRes.failed
            }
        }
        val ops = TvOps(tv, tv.address)
        var restored = 0
        val failed = mutableListOf<String>()
        reinstall.forEach {
            val out = ops.reinstall(it)
            log("reinstall $it: $out")
            if (Parse.isReinstallOk(out)) restored++ else failed += it
        }
        enable.forEach {
            val out = ops.enable(it)
            log("enable $it: ${out.ifEmpty { "ok" }}")
            if (Parse.isEnableOk(out)) restored++ else failed += it
        }
        if (failed.isEmpty() && failedUndo.isEmpty()) storage.unlearnSince(info, backupDir)
        saveWait(tv)
        return RestoreResult(restored, failed, failedUndo)
    }

    /** Android saves package state lazily; flush buffers and wait so a reboot keeps it. */
    suspend fun saveWait(tv: Tv) {
        begin(tv, "Letting the TV save the changes")
        SafetyGates.syncDisk(tv)
        log("waiting 30 s so the TV saves its changes")
        delay(30_000)
    }

    suspend fun usedRam(tv: Tv): Int? = runCatching { HomeOps(tv).usedRamMb() }.getOrNull()?.also { log("RAM in use $it MB") }

    /**
     * Reboot, wait for sys.boot_completed, press Home and check the focused window is the HOME package
     * (or exactly [expectHome], when a run has just set one). Then read free RAM and, with [shotDir], take a screenshot.
     */
    suspend fun rebootAndCheck(tv: Tv, info: TvInfo, shotDir: Path? = null, expectHome: String? = null): RunResult {
        begin(tv, "Restarting the TV")
        val preOps = TvOps(tv, tv.address)
        val bootBefore = preOps.bootId()
        val uptimeBefore = if (bootBefore.isEmpty()) preOps.uptimeSeconds() else null
        log("rebooting the TV")
        tv.reboot()
        val (back, rebooted) = waitBoot(tv, info.serial, bootBefore, uptimeBefore)
        if (back == null) {
            log("the TV did not come back over adb within 4 min. Check it on screen.")
            return RunResult(null, false, rebooted = false)
        }
        if (!rebooted) {
            log("the TV did not restart")
            return RunResult(back, false, rebooted = false)
        }
        begin(back, "Checking the home screen")
        val ok = homeOk(back, expectHome)
        log(if (ok) "home screen OK" else "home screen NOT reached")
        val ram = usedRam(back)
        val shot = shotDir?.let { screenshot(back, it) }
        return RunResult(back, ok, ramAfter = ram, screen = shot, rebooted = true)
    }

    /** What the TV shows now, saved as [dir]/screen.png; null if screencap gave no PNG. */
    suspend fun screenshot(tv: Tv, dir: Path): Path? {
        val png = runCatching { HomeOps(tv).screenshot() }.getOrNull() ?: return null.also { log("no screenshot") }
        return storage.writePng(dir / "screen.png", png)
    }

    private suspend fun waitBoot(tv: Tv, serial: String, bootBefore: String, uptimeBefore: Double?): Pair<Tv?, Boolean> {
        delay(20_000)
        var current = tv
        var misses = 0
        var seenSameBoot = false
        val deadline = TimeSource.Monotonic.markNow() + 240.seconds
        while (deadline.hasNotPassedNow()) {
            if (current.connect(15) == ConnectResult.Ok) {
                val ops = TvOps(current, current.address)
                if (runCatching { ops.getprop("sys.boot_completed") }.getOrNull() == "1") {
                    val bootAfter = ops.bootId()
                    val restarted = when {
                        bootBefore.isNotEmpty() && bootAfter.isNotEmpty() -> bootAfter != bootBefore
                        uptimeBefore != null -> ops.uptimeSeconds()?.let { it < uptimeBefore } ?: true
                        else -> true
                    }
                    if (!restarted) {
                        if (seenSameBoot) return current to false
                        seenSameBoot = true
                        delay(10_000)
                        continue
                    }
                    delay(10_000) // the TV's adbd may restart once more right after boot; let it settle
                    return current to true
                }
            } else if (current.port != 5555 || ++misses % 3 == 0) {
                // Wireless debugging may move the port; a router may give the TV a new address after a restart.
                relocate(serial, wide = current.port == 5555)?.let { current = it; log("TV is now at ${it.address}") }
            }
            delay(10_000)
        }
        current.close()
        return null to false
    }

    /**
     * Find the TV with this serial again after a reboot: over mDNS when its wireless-debugging port moved, or also
     * with a port 5555 scan ([wide]) when the router gave it a new address.
     */
    private suspend fun relocate(serial: String, wide: Boolean = false): Tv? {
        for (c in (if (wide) link.find() else link.mdns()).filter { !it.pairing }) {
            val (host, port) = TvLink.parseAddress(c.address) ?: continue
            val t = link.tv(host, port)
            if (t.connect(10) == ConnectResult.Ok && runCatching { TvOps(t, c.address).getprop("ro.serialno") }.getOrNull() == serial)
                return t
            t.close()
        }
        return null
    }

    /**
     * Press Home and compare the focused app with the HOME package. With [expect], both must be exactly that
     * package: a setup screen that took over Home would otherwise match itself.
     */
    suspend fun homeOk(tv: Tv, expect: String? = null): Boolean {
        val ops = TvOps(tv, tv.address)
        ops.key("KEYCODE_WAKEUP")
        delay(2_000)
        ops.key("KEYCODE_HOME")
        delay(6_000)
        val home = ops.homeActivity().substringBefore('/')
        val focus = ops.focusedPackage()
        log("home package ${home.ifEmpty { "?" }}, focused ${focus.ifEmpty { "?" }}")
        return home.isNotEmpty() && focus == home && (expect == null || home == expect)
    }
}

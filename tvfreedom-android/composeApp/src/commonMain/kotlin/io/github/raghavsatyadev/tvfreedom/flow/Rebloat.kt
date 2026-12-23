package io.github.raghavsatyadev.tvfreedom.flow

import io.github.raghavsatyadev.tvfreedom.core.Text
import io.github.raghavsatyadev.tvfreedom.core.TvInfo
import io.github.raghavsatyadev.tvfreedom.core.UNINSTALL
import io.github.raghavsatyadev.tvfreedom.store.Storage
import io.github.raghavsatyadev.tvfreedom.tv.ExtraOps
import io.github.raghavsatyadev.tvfreedom.tv.HomeOps
import io.github.raghavsatyadev.tvfreedom.tv.Parse
import io.github.raghavsatyadev.tvfreedom.tv.Tv
import io.github.raghavsatyadev.tvfreedom.tv.TvOps
import io.github.raghavsatyadev.tvfreedom.tv.Undo

/**
 * What putting the TV back the way it came would do. Turned-off apps come from the TV itself, so ones turned off
 * before TVFreedom go back on too; [undo] is every phase 6 change TVFreedom recorded, newest first.
 */
data class RebloatPlan(
    val undo: List<String>,
    /** TVFreedom's settings still set with no run on this phone to undo them (an older install made them). */
    val reset: List<String> = emptyList(),
    val screensaver: String?,
    val enable: List<String>,
    val reinstall: List<String>,
    val launcher: Boolean,
) {
    val isEmpty get() = undo.isEmpty() && reset.isEmpty() && screensaver == null && enable.isEmpty() && reinstall.isEmpty() && !launcher

    fun describe(): String = if (isEmpty) "" else listOfNotNull(
        (undo + reset).takeIf { it.isNotEmpty() }?.let { "Undo TVFreedom's other changes:\n" + it.map(Undo::describe).distinct().joinToString("\n") },
        screensaver?.let { "Screensaver back to ${it.ifEmpty { "the TV's own" }}" },
        enable.takeIf { it.isNotEmpty() }?.let { "Turn back on (${it.size}): ${it.joinToString(", ")}" },
        reinstall.takeIf { it.isNotEmpty() }?.let { "Reinstall (${it.size}): ${it.joinToString(", ")}" },
        "Uninstall the TVFreedom home screen, with its logo and settings".takeIf { launcher },
        "Then restart the TV and check its own home screen opens.",
    ).joinToString("\n\n")
}

/** Everything back to how the TV came: every app on, every TVFreedom change undone, the TVFreedom home gone. */
class Rebloat(private val storage: Storage, private val runner: Runner, private val log: (String) -> Unit) {

    suspend fun plan(tv: Tv, info: TvInfo): RebloatPlan {
        val ops = TvOps(tv, tv.address)
        val home = HomeOps(tv)
        val runs = storage.allRuns(info)
        val launcher = home.launcherVersion() != null
        // The oldest run's saved screensaver is the one the TV came with; with none, only ours has to go.
        val saved = runs.asReversed().firstNotNullOfOrNull { storage.savedSettings(it)[HomeOps.SCREENSAVER] }
        val now = home.screensaver()
        val target = (saved ?: now).let { if (it == "null" || HomeOps.LAUNCHER in it) "" else it }
        val screensaver = target.takeIf { it != now.let { n -> if (n == "null") "" else n } }
        val undo = runs.flatMap { storage.undoLines(it).asReversed() }
        val undone = undo.mapNotNull { l -> l.split(' ').takeIf { it.firstOrNull() == "setting" }?.getOrNull(2) }.toSet()
        val extras = ExtraOps(tv)
        val extraChecks = ExtraOps.SETTINGS + listOf(
            Triple("global", "ntp_server", "time.google.com"),
            Triple("global", "ntp_timeout", "10000"),
            Triple("global", "private_dns_mode", "hostname"),
            Triple("global", "alarm_manager_constants", "min_futurity=0"),
        )
        val reset = buildList {
            extraChecks.filter { (ns, key, value) -> key !in undone && extras.setting(ns, key) == value }
                .forEach { (ns, key, _) -> add(Undo.setting(ns, key, "null")) }
            if ("private_dns_specifier" !in undone) {
                val spec = extras.setting("global", "private_dns_specifier")
                if (spec.isNotEmpty() && spec != "null") add(Undo.setting("global", "private_dns_specifier", "null"))
            }
        }
        return RebloatPlan(
            undo = undo,
            reset = reset,
            screensaver = screensaver,
            enable = (ops.userDisabled() - HomeOps.LAUNCHER).sorted(),
            reinstall = (ops.uninstalledForUser() intersect knownOnTv(info)).sorted(),
            launcher = launcher,
        )
    }

    /**
     * Packages known to have been on this TV: in a backup, or taken off by a run or a repo list. Android keeps some
     * packages off user 0 on purpose (a private space app, say), so only these are put back.
     */
    private fun knownOnTv(info: TvInfo): Set<String> =
        storage.restoreOptions(info).flatMap { it.entries }.filter { it.action == UNINSTALL }.map { it.pkg }.toSet() +
            storage.backupsFor(info).flatMap { Parse.backupNames(storage.readFile(it / "packages-all.txt")) }

    /** Only called after the user typed RESTORE. Ends with a restart and a home-screen check. */
    suspend fun run(tv: Tv, info: TvInfo): RunResult {
        runner.begin(tv, "Reading what TVFreedom changed")
        val p = plan(tv, info)
        val ops = TvOps(tv, tv.address)
        val failedUndo = mutableListOf<String>()
        val runs = storage.allRuns(info)
        runner.begin(tv, "Undoing TVFreedom's other changes")
        runs.forEach { run ->
            val undoRes = Undo.run(tv, storage.undoLines(run))
            undoRes.messages.forEach(log)
            if (undoRes.failed.isEmpty()) {
                storage.writeUndoLines(run, emptyList())
            } else {
                storage.writeUndoLines(run, undoRes.failed)
                failedUndo += undoRes.failed
            }
        }
        val resetRes = Undo.run(tv, p.reset)
        resetRes.messages.forEach(log)
        failedUndo += resetRes.failed
        runner.begin(tv, "Turning ${Text.count(p.reinstall.size + p.enable.size, "app")} back on")
        val failedPkgs = mutableListOf<String>()
        // Stock home screens first, so the TV has its own one before the TVFreedom home goes.
        p.reinstall.forEach {
            val out = ops.reinstall(it)
            log("reinstall $it: $out")
            if (!Parse.isReinstallOk(out)) failedPkgs += it
        }
        p.enable.forEach {
            val out = ops.enable(it)
            log("enable $it: ${out.ifEmpty { "ok" }}")
            if (!Parse.isEnableOk(out)) failedPkgs += it
        }
        if (p.launcher) {
            val stockHomes = ops.homePackages() - ops.userDisabled() - HomeOps.LAUNCHER - ChangeRestore.FALLBACK_HOMES
            if (stockHomes.isEmpty()) {
                log("kept ${HomeOps.LAUNCHER}: no stock home screen is enabled")
                failedPkgs += HomeOps.LAUNCHER
            } else {
                runner.begin(tv, "Removing the TVFreedom home screen")
                val out = ExtraOps(tv).uninstall(HomeOps.LAUNCHER)
                log("uninstall ${HomeOps.LAUNCHER}: $out")
                if ("Success" !in out && ExtraOps(tv).present(HomeOps.LAUNCHER)) failedPkgs += HomeOps.LAUNCHER
            }
        }
        p.screensaver?.let { want ->
            val home = HomeOps(tv)
            log("screensaver back to ${want.ifEmpty { "default" }}: ${home.setScreensaver(want).ifEmpty { "ok" }}")
            val actual = home.screensaver()
            val wantEmpty = want.isEmpty() || want == "null"
            val actualEmpty = actual.isEmpty() || actual == "null"
            val matched = if (wantEmpty) actualEmpty else actual == want
            if (!matched) {
                log("screensaver did not stick (wanted ${want.ifEmpty { "default" }}, got ${actual.ifEmpty { "default" }})")
                failedUndo += "setting secure ${HomeOps.SCREENSAVER} ${want.ifEmpty { "null" }}"
            }
        }
        if (failedPkgs.isEmpty() && failedUndo.isEmpty()) {
            runs.forEach { run ->
                storage.markVerified(run, false) // nothing on the TV is learned from any more
                storage.clearRun(run) // the TV is back to how it came: nothing in it is left to undo
            }
        }
        runner.saveWait(tv)
        return runner.rebootAndCheck(tv, info, storage.shotDir())
            .copy(failedPackages = failedPkgs, failedUndo = failedUndo)
    }
}

package io.github.raghavsatyadev.tvfreedom.ui

import io.github.raghavsatyadev.tvfreedom.core.Text
import io.github.raghavsatyadev.tvfreedom.flow.ChangeRestore
import io.github.raghavsatyadev.tvfreedom.store.RestoreOption
import io.github.raghavsatyadev.tvfreedom.tv.HomeOps
import io.github.raghavsatyadev.tvfreedom.tv.Undo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext

fun TvFreedomViewModel.openRestore() = job {
    val info = state.info ?: return@job
    val options = withContext(Dispatchers.IO) { storage.restoreOptions(info) }
    update {
        copy(
            restoreOptions = options, restoreChoice = null, restorePreview = "",
            screen = Screen.RESTORE, restoreTab = 0, changes = null, picked = emptySet(),
        )
    }
}

fun TvFreedomViewModel.restoreTab(tab: Int) {
    update { copy(restoreTab = tab) }
    if (tab == 1 && state.changes == null) readChanges()
}

private fun TvFreedomViewModel.readChanges() = job("Checking what is still changed") {
    val t = tv ?: return@job
    val info = state.info ?: return@job
    val groups = changeRestore.list(t, info)
    update {
        copy(
            changes = groups,
            picked = picked.filterTo(mutableSetOf()) { id -> groups.any { g -> g.changes.any { it.id == id } } },
        )
    }
}

fun TvFreedomViewModel.pickChange(id: String) =
    update { copy(picked = if (id in picked) picked - id else picked + id) }

/** Only called after the user typed RESTORE. */
fun TvFreedomViewModel.undoChanges() = job("Restoring") {
    val t = tv ?: return@job
    val info = state.info ?: return@job
    val picked = state.picked.takeIf { it.isNotEmpty() } ?: return@job
    update { copy(screen = Screen.RUN, log = emptyList(), outcome = null, runSteps = emptyList(), changes = null) }
    val r = changeRestore.undo(t, info, picked)
    val home = if (r.keptHome) "The TVFreedom home screen stayed, because the TV's own home screen is off. " +
        "Turn it back on first (it is in the list), then remove ours." else ""
    update {
        copy(
            outcome = if (r.left.isEmpty()) Outcome(true, "Undone", "Restart the TV and check the home screen if you like.")
            else Outcome(
                false, "Some changes stayed",
                (listOf(home) + r.left.filter { it.id != ChangeRestore.HOME_ID }.map { "Still changed: ${it.title}" })
                    .filter { it.isNotEmpty() }.joinToString("\n"),
            ),
        )
    }
}

fun TvFreedomViewModel.previewRestore(option: RestoreOption) = job {
    val t = tv ?: return@job
    val preview = if (option.kind == RestoreOption.Kind.FACTORY) rebloat.plan(t, state.info ?: return@job).describe()
    else if (option.kind == RestoreOption.Kind.BACKUP) {
        val (enable, reinstall) = runner.diffToBackup(t, option.dir!!)
        listOfNotNull(
            enable.takeIf { it.isNotEmpty() }?.let { "Turn back on (${it.size}): ${it.joinToString(", ")}" },
            reinstall.takeIf { it.isNotEmpty() }?.let { "Reinstall (${it.size}): ${it.joinToString(", ")}" },
        ).joinToString("\n\n")
    } else (option.entries.map { "${if (it.action == "disable") "Turn back on" else "Reinstall"} ${it.pkg}" } +
        option.dir?.let { storage.savedSettings(it) }.orEmpty().filterKeys { it == HomeOps.SCREENSAVER }
            .map { "Screensaver back to ${it.value}" } +
        option.dir?.let { storage.undoLines(it) }.orEmpty().asReversed().map(Undo::describe)).joinToString("\n")
    update { copy(restoreChoice = option, restorePreview = preview) }
}

/** Only called after the user typed RESTORE. */
fun TvFreedomViewModel.restore() = job("Restoring") {
    val t = tv ?: return@job
    val info = state.info ?: return@job
    val option = state.restoreChoice ?: return@job
    update { copy(screen = Screen.RUN, log = emptyList(), outcome = null, runSteps = emptyList()) }
    if (option.kind == RestoreOption.Kind.FACTORY) {
        val r = rebloat.run(t, info)
        r.tv?.let { tv = it }
        val issues = listOfNotNull(
            r.failedPackages.takeIf { it.isNotEmpty() }?.let { "These need the Play Store: ${it.joinToString(", ")}" },
            r.failedUndo.takeIf { it.isNotEmpty() }?.let { "${Text.count(it.size, "setting")} could not be undone" },
        ).joinToString(". ")
        return@job update {
            copy(
                outcome = when {
                    !r.rebooted -> outcome(r, false, "The TV didn't restart", "Restart the TV yourself, then check its home screen.")
                    !r.ok -> outcome(r, false, "Home screen not reached", issues.ifEmpty { "Check the TV's home screen." })
                    issues.isNotEmpty() -> outcome(r, false, "Mostly restored", issues)
                    else -> outcome(r, true, "Back to how it came", "Every app is back and the TV's own home screen opened.")
                },
            )
        }
    }
    val res = if (option.kind == RestoreOption.Kind.BACKUP) runner.restoreBackup(t, info, option.dir!!) else runner.restoreList(t, option)
    update {
        copy(
            outcome = if (res.failed.isEmpty() && res.failedUndo.isEmpty()) {
                Outcome(true, "Restored", "Restart the TV and check the home screen if you like.")
            } else {
                val msg = listOfNotNull(
                    res.failed.takeIf { it.isNotEmpty() }?.let {
                        "Restored ${Text.count(res.restored, "app")}, these need the Play Store: ${it.joinToString(", ")}"
                    },
                    res.failedUndo.takeIf { it.isNotEmpty() }?.let { "${Text.count(it.size, "change")} could not be undone; try again" },
                ).joinToString(". ")
                Outcome(false, "Some items could not be restored", msg)
            },
        )
    }
}

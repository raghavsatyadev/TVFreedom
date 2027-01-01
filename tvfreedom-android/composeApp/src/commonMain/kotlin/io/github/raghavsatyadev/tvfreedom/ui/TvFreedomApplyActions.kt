package io.github.raghavsatyadev.tvfreedom.ui

import androidx.lifecycle.viewModelScope
import io.github.raghavsatyadev.tvfreedom.core.Text
import io.github.raghavsatyadev.tvfreedom.flow.ExtrasChoice
import io.github.raghavsatyadev.tvfreedom.flow.HomeSetup
import io.github.raghavsatyadev.tvfreedom.tv.LauncherConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The settings from the home-screen form, used if phase 4 or 5 runs. */
fun TvFreedomViewModel.saveHome(
  config: LauncherConfig,
  keepTvFavourites: Boolean,
  stopMiTvPlusBg: Boolean = false,
) = update {
  copy(
    homeConfig = config,
    keepTvFavourites = keepTvFavourites,
    stopMiTvPlusBg = stopMiTvPlusBg,
    screen = Screen.PLAN,
  )
}

fun TvFreedomViewModel.togglePhase(p: Int) = update {
  copy(phases = if (p in phases) phases - p else phases + p)
}

/** Switching an extra on that has something to do includes phase 6 too. */
fun TvFreedomViewModel.setExtras(c: ExtrasChoice) = update {
  copy(
    extras = c,
    phases = if (extrasDraft?.let { c.due(it) && !extras.due(it) } == true) phases + 6 else phases,
  )
}

/** The switched-on phases that have something to do, in order. */
fun TvFreedomViewModel.chosenPhases(): List<Int> {
  val plan = effectivePlan() ?: return emptyList()
  val extra = state.extrasDraft
  return state.phases
    .filter {
      it < 4 && plan.remove.any { r -> r.phase == it } ||
        it in 4..5 && state.homeDraft != null ||
        it == 6 && extra != null && state.extras.due(extra)
    }
    .sorted()
}

/**
 * Only called after the user typed GO: the chosen phases, then one restart and check at the end.
 */
fun TvFreedomViewModel.apply() =
  job("Changing the TV") {
    val t = tv ?: return@job
    val plan = effectivePlan() ?: return@job
    val dir = state.runDir ?: return@job
    val draft = state.homeDraft
    val phases = chosenPhases()
    if (phases.isEmpty()) return@job tell("Nothing chosen.")
    val choice =
      if (phases.any { it in 4..5 })
        HomeSetup.Choice(
          (state.homeConfig ?: draft!!.config).copy(brandColor = brand.color),
          state.keepTvFavourites,
          launcher().first,
          withContext(Dispatchers.IO) { brand.logo },
          state.stopMiTvPlusBg,
        )
      else null
    update {
      copy(
        screen = Screen.RUN,
        log = emptyList(),
        outcome = null,
        runPhase = null,
        runDone = emptyList(),
        runSteps =
          plainSteps(
            plan,
            draft,
            phases,
            brand.hasLogo,
            state.extrasDraft?.let { it to state.extras },
          ),
      )
    }
    val o =
      phaseRun.run(
        t,
        plan.info,
        plan,
        dir,
        phases,
        draft,
        choice,
        state.extrasDraft,
        state.extras,
      ) { now, done ->
        update { copy(runPhase = now, runDone = done) }
      }
    o.last.tv?.let { tv = it }
    val undone =
      listOfNotNull(
        "home screen".takeIf { 4 in o.done },
        "screensaver".takeIf { 5 in o.done },
        "extras".takeIf { 6 in o.done },
      )
    val back =
      when {
        o.rollbackFailed.isNotEmpty() ->
          "Could not restore ${o.rollbackFailed.joinToString(", ")}; use Restore. "
        undone.isEmpty() -> ""
        else -> "The old " + undone.joinToString(" and ") + " were put back. "
      }
    val restore =
      if (o.done.any { it < 4 })
        "To bring back the apps, open Restore and undo this run (the newest one)."
      else ""
    update {
      copy(
        outcome =
          when {
            o.failed == null && o.failedApps.isNotEmpty() ->
              outcome(
                o.last,
                false,
                "${Text.count(o.failedApps.size, "app")} could not be changed",
                "Could not change: ${o.failedApps.joinToString(", ")}. Undo any time from Restore.",
              )
            o.failed == null ->
              outcome(
                o.last,
                true,
                "All done",
                "The TV restarted once and its home screen opened. Undo any time from Restore.",
              )
            o.last.tv == null ->
              outcome(
                o.last,
                false,
                "The TV didn't come back",
                "It didn't reconnect after the restart. Check the TV, then undo from Restore.",
              )
            !o.last.rebooted ->
              outcome(
                o.last,
                false,
                "The TV didn't restart",
                "The TV refused to restart. Restart it yourself, then check the home screen.",
              )
            else ->
              outcome(
                o.last,
                false,
                "The TV didn't check out after the restart",
                (back + restore).trim(),
              )
          }
      )
    }
  }

fun TvFreedomViewModel.rebootAndCheck() =
  job("Restarting the TV") {
    val t = tv ?: return@job
    val info = state.info ?: return@job
    update {
      copy(screen = Screen.RUN, log = emptyList(), outcome = null, runSteps = emptyList())
    }
    val r = runner.rebootAndCheck(t, info, storage.shotDir())
    r.tv?.let { tv = it }
    update {
      copy(
        outcome =
          when {
            !r.rebooted ->
              outcome(
                r,
                false,
                "The TV didn't restart",
                "The TV refused to restart. Restart it yourself.",
              )
            r.ok ->
              outcome(r, true, "Home screen OK", "The TV restarted and its home screen opened.")
            else ->
              outcome(
                r,
                false,
                "Home screen not reached",
                "Check the TV. If it's stuck, open Restore and undo the newest run.",
              )
          }
      )
    }
  }

fun TvFreedomViewModel.pickLogo(image: ByteArray) = job {
  val colors = withContext(Dispatchers.IO) { brand.import(image) }
  update { copy(brandColors = colors, brandStamp = brandStamp + 1) }
}

fun TvFreedomViewModel.loadBrand() = viewModelScope.launch {
  val colors = withContext(Dispatchers.IO) { brand.suggestions() }
  update { copy(brandColors = colors) }
}

fun TvFreedomViewModel.setBrandColor(c: String) {
  brand.color = c
  update { copy(brandStamp = brandStamp + 1) }
}

fun TvFreedomViewModel.clearBrand() {
  brand.clear()
  update { copy(brandColors = emptyList(), brandStamp = brandStamp + 1) }
}

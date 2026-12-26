package io.github.raghavsatyadev.tvfreedom.ui

import androidx.lifecycle.viewModelScope
import io.github.raghavsatyadev.tvfreedom.core.Community
import io.github.raghavsatyadev.tvfreedom.core.DISABLE
import io.github.raghavsatyadev.tvfreedom.core.Guard
import io.github.raghavsatyadev.tvfreedom.core.ListFiles
import io.github.raghavsatyadev.tvfreedom.core.Plan
import io.github.raghavsatyadev.tvfreedom.core.Removal
import io.github.raghavsatyadev.tvfreedom.core.sortedByKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// Per-app debloat selection, ignore list ("stop suggesting"), manual picker, brand-list picker, and
// custom list URL.

fun TvFreedomViewModel.loadDebloatPrefs() {
  viewModelScope.launch {
    val ignored = withContext(Dispatchers.IO) { storage.ignoredApps.all() }
    val customModels =
      withContext(Dispatchers.IO) {
        if (storage.customLists.hasCustom()) storage.customLists.load()?.models?.size else null
      }
    update { copy(ignoredApps = ignored, customListModels = customModels) }
  }
}

fun TvFreedomViewModel.togglePlanApp(pkg: String) = update {
  copy(skippedPkgs = if (pkg in skippedPkgs) skippedPkgs - pkg else skippedPkgs + pkg)
}

fun TvFreedomViewModel.ignorePlanApp(pkg: String) {
  viewModelScope.launch {
    val next = withContext(Dispatchers.IO) { storage.ignoredApps.add(pkg) }
    update { copy(ignoredApps = next, skippedPkgs = skippedPkgs + pkg) }
  }
}

fun TvFreedomViewModel.unignorePlanApp(pkg: String) {
  viewModelScope.launch {
    val next = withContext(Dispatchers.IO) { storage.ignoredApps.remove(pkg) }
    update { copy(ignoredApps = next, skippedPkgs = skippedPkgs - pkg) }
  }
}

fun TvFreedomViewModel.toggleManualApp(pkg: String) = update {
  val facts = planFacts
  val info = info
  if (facts != null && info != null) {
    val why =
      Guard.keepReason(
        pkg,
        facts.paths[pkg].orEmpty(),
        facts.home,
        info.ime,
        storage.keep(),
        facts.uids[pkg],
      )
    if (why.isNotEmpty())
      return@update copy(
        notice = NoticeMessage("$pkg is protected ($why) and cannot be turned off.", isError = true)
      )
  }
  val next = if (pkg in extraPickedPkgs) extraPickedPkgs - pkg else extraPickedPkgs + pkg
  copy(extraPickedPkgs = next, phases = if (next.isNotEmpty()) phases + 3 else phases)
}

/**
 * Build a plan from another community model's list (for TVs without an exact model match). Guard
 * still wins.
 */
fun TvFreedomViewModel.applyCommunityModel(model: Community.Model) {
  val facts = state.planFacts ?: return
  val info = state.info ?: return
  val keepAll = storage.keep() + model.never
  val ignored = state.ignoredApps
  val usable = Community.usable(model.rows)
  val remove = mutableListOf<Removal>()
  val kept = linkedMapOf<String, String>()
  for ((pkg, apk) in facts.paths.sortedByKey()) {
    if (pkg in facts.disabled) continue
    if (pkg in ignored) {
      kept[pkg] = "kept: you asked not to suggest this app"
      continue
    }
    val why = Guard.keepReason(pkg, apk, facts.home, info.ime, keepAll, facts.uids[pkg])
    if (why.isNotEmpty()) {
      kept[pkg] = why
      continue
    }
    val row = usable[pkg]
    if (row != null) {
      remove +=
        Removal(
          pkg = pkg,
          action = DISABLE,
          phase = Community.PHASE_OF.getValue(row.category),
          reason = ListFiles.oneLine(row.note.ifEmpty { Community.title(row.category) }),
          source = "list: ${model.brand} ${model.id}",
        )
    } else {
      kept[pkg] = "kept: not in ${model.id}"
    }
  }
  val prev = state.plan
  val rebuilt =
    Plan(
      info = info,
      remove = remove,
      kept = kept,
      conflicts = emptyList(),
      alreadyOff = prev?.alreadyOff.orEmpty(),
      unanswered = emptyList(),
      userApps = facts.user,
    )
  viewModelScope.launch {
    val dir = withContext(Dispatchers.IO) { storage.savePlan(rebuilt) }
    val nonAppPhases = state.phases.filter { it >= 4 }.toSet()
    update {
      copy(
        plan = rebuilt,
        runDir = dir,
        phases = rebuilt.phases.toSet() + nonAppPhases,
        skippedPkgs =
          skippedPkgs.filterTo(mutableSetOf()) { p -> rebuilt.remove.any { it.pkg == p } },
        notice =
          NoticeMessage(
            "Loaded ${remove.size} suggestions from ${model.brand} (${model.id}).",
            isError = false,
          ),
      )
    }
  }
}

/** The plan after applying per-app ticks and hand-picked apps. */
fun TvFreedomViewModel.effectivePlan(): Plan? {
  val plan = state.plan ?: return null
  val keptRemoves = plan.remove.filter { it.pkg !in state.skippedPkgs }
  val existing = keptRemoves.map { it.pkg }.toSet()
  val manual =
    state.extraPickedPkgs
      .filter { it !in existing }
      .sorted()
      .map { pkg ->
        Removal(pkg, DISABLE, 3, "Chosen by hand", "manual")
      }
  return plan.copy(remove = keptRemoves + manual)
}

/** Count of ticked apps in the selected debloat phases (phases 1-3 + manual picks). */
fun TvFreedomViewModel.selectedRemoveCount(): Int {
  val plan = effectivePlan() ?: return 0
  return plan.remove.count { it.phase in state.phases }
}

/** Community models available for brand-list picking (active custom list or bundled models). */
fun TvFreedomViewModel.communityModels(): List<Community.Model> =
  storage
    .activeCommunity()
    ?.models
    .orEmpty()
    .sortedWith(compareBy({ it.brand.lowercase() }, { it.id.lowercase() }))

/** Refresh the current TV's plan while preserving any hand-set ticks and manual picks. */
fun TvFreedomViewModel.refreshPlan() {
  val keepSkipped = state.skippedPkgs
  val keepManual = state.extraPickedPkgs
  makePlan(preserveSkipped = keepSkipped, preserveManual = keepManual)
}

fun TvFreedomViewModel.loadCustomListUrl(url: String) =
  job("Loading debloat list") {
    val clean = url.trim()
    if (!clean.startsWith("https://")) return@job tell("Custom list URL must start with https://")
    val bytes = withContext(Dispatchers.IO) { platform.net.get(clean) }
    val text = bytes.decodeToString()
    val community = withContext(Dispatchers.IO) { storage.customLists.save(text) }
    settings.customListUrl = clean
    update {
      copy(
        customListModels = community.models.size,
        notice =
          NoticeMessage(
            "Loaded custom list (${community.models.size} models). Built-in safety guard stays active.",
            isError = false,
          ),
      )
    }
  }

fun TvFreedomViewModel.resetCustomListUrl() {
  viewModelScope.launch {
    withContext(Dispatchers.IO) { storage.customLists.clear() }
    settings.customListUrl = ""
    update {
      copy(
        customListModels = null,
        notice = NoticeMessage("Switched back to built-in debloat lists.", isError = false),
      )
    }
  }
}

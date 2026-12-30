package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.raghavsatyadev.appkit.theme.AppThemeMode
import io.github.raghavsatyadev.tvfreedom.core.Classifier
import io.github.raghavsatyadev.tvfreedom.core.Text
import io.github.raghavsatyadev.tvfreedom.flow.ChangeRestore
import io.github.raghavsatyadev.tvfreedom.flow.Extras
import io.github.raghavsatyadev.tvfreedom.flow.ExtrasChoice
import io.github.raghavsatyadev.tvfreedom.flow.HomeDraft
import io.github.raghavsatyadev.tvfreedom.flow.HomeSetup
import io.github.raghavsatyadev.tvfreedom.flow.PhaseRun
import io.github.raghavsatyadev.tvfreedom.flow.Rebloat
import io.github.raghavsatyadev.tvfreedom.flow.RunResult
import io.github.raghavsatyadev.tvfreedom.flow.Runner
import io.github.raghavsatyadev.tvfreedom.store.Settings
import io.github.raghavsatyadev.tvfreedom.tv.ConnectResult
import io.github.raghavsatyadev.tvfreedom.tv.LauncherConfig
import io.github.raghavsatyadev.tvfreedom.tv.Tv
import io.github.raghavsatyadev.tvfreedom.tv.TvLink
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class TvFreedomViewModel(internal val platform: AppPlatform) : ViewModel() {
  internal val storage = platform.storage
  val settings: Settings = storage.settings
  val brand = platform.brand
  internal val link: TvLink = platform.link
  internal var tv: Tv? = null

  var state by
    mutableStateOf(UiState(screen = if (settings.onboarded) Screen.CONNECT else Screen.SETUP))
    private set

  init {
    loadSavedTvs()
    loadDebloatPrefs()
    checkUpdates()
    observeForegroundReconnect()
  }

  /**
   * The Connect screen's address box. Kept here, so a failed connect or a list redraw keeps what
   * was typed.
   */
  var typedAddress by mutableStateOf(settings.lastAddress)

  /**
   * Edited raw A2UI JSON in the customizer, kept in the ViewModel so rotation preserves large JSON.
   */
  var customizerRawJson by mutableStateOf<String?>(null)

  /** Light or dark; the app root redraws in the new colours when it changes. */
  var themeMode by mutableStateOf(settings.themeMode)
    private set

  fun pickThemeMode(mode: AppThemeMode) {
    settings.themeMode = mode
    themeMode = mode
  }

  internal fun update(f: UiState.() -> UiState) {
    val prev = state
    val next = prev.f()
    // Most updates (log lines, progress) neither switch screen nor carry a pending card origin.
    state =
      if (next.screen == prev.screen && next.pendingOrigin == null) next
      else next.settleOrigins(prev, settings.onboarded)
  }

  internal fun log(line: String) = update { copy(log = (log + line).takeLast(400), status = line) }

  /** Log an error or warning the user must see once the step ends. */
  internal fun tell(line: String) {
    log(line)
    update { copy(notice = NoticeMessage(line, isError = true)) }
  }

  /** Show a non-error confirmation banner once a step succeeds. */
  internal fun tellOk(line: String) = update { copy(notice = NoticeMessage(line, isError = false)) }

  /** Gemini Nano (or Termux) is waiting for TVFreedom to be on screen again. */
  private var askOpen by mutableStateOf(false)

  internal suspend fun waitOpen() {
    if (platform.open.value > 0) return
    askOpen = true
    try {
      platform.open.first { it > 0 }
    } finally {
      askOpen = false
    }
  }

  /** The notification while a job runs: its headline, the latest line, and the steps done. */
  private fun progress() =
    Progress(
      state.headline.ifEmpty { "TVFreedom" },
      if (askOpen)
        "Open TVFreedom to go on: the AI on this phone only answers while TVFreedom is open."
      else state.status.ifEmpty { "Working" },
      state.runDone.size,
      state.runSteps.size,
      askOpen,
    )

  internal val rebloat by lazy { Rebloat(storage, runner, ::log) }
  internal val runner by lazy { Runner(storage, link, ::log) { update { copy(headline = it) } } }
  internal val changeRestore by lazy { ChangeRestore(storage, runner, ::log) }
  private val homeSetup by lazy { HomeSetup(storage, runner, ::log) }
  private val extras by lazy { Extras(storage, platform.net, runner, ::log) }
  private val phaseRun by lazy { PhaseRun(runner, homeSetup, extras, ::log) }

  /**
   * One job at a time: nothing starts while another step runs. [headline] names it on screen; empty
   * = silent.
   */
  internal fun job(headline: String = "", block: suspend () -> Unit) {
    if (state.busy) return
    update { copy(busy = true, headline = headline, status = "", notice = null) }
    // Named jobs talk to the TV for a while: keep TVFreedom alive and show their progress if the
    // user leaves the app.
    val long = headline.isNotEmpty()
    if (long) platform.startJob(progress())
    viewModelScope.launch {
      val watch =
        if (long) launch { snapshotFlow { progress() }.collect { platform.updateJob(it) } }
        else null
      try {
        block()
      } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
        val why = "Something went wrong: ${Text.why(e)}"
        log(why)
        if (state.screen == Screen.RUN && state.outcome == null)
          update {
            copy(
              outcome = Outcome(false, "Stopped", "$why. Check the TV; Restore can undo this run.")
            )
          }
        else update { copy(notice = NoticeMessage(why, isError = true)) }
      } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
      } catch (e: Exception) {
        val why = "Something went wrong: ${Text.why(e)}"
        log(why)
        if (state.screen == Screen.RUN && state.outcome == null)
          update {
            copy(
              outcome = Outcome(false, "Stopped", "$why. Check the TV; Restore can undo this run.")
            )
          }
        else update { copy(notice = NoticeMessage(why, isError = true)) }
      } finally {
        watch?.cancel()
        if (long) platform.stopJob()
        update { copy(busy = false, headline = "") }
      }
    }
  }

  fun go(screen: Screen) = update { copy(screen = screen, notice = null) }

  fun finishSetup() {
    cancelOnboardingWork()
    settings.onboarded = true
    go(if (tv?.connected == true && state.info != null) Screen.TV else Screen.CONNECT)
  }

  internal var onboardingScanJob: kotlinx.coroutines.Job? = null
  internal var onboardingConnectJob: kotlinx.coroutines.Job? = null

  private var checking: kotlinx.coroutines.Job? = null

  /**
   * Check the picked AI. Runs beside other work (a TV search must not hold it up), and only one at
   * a time.
   */
  fun checkAi() {
    if (checking?.isActive == true) return
    update { copy(aiStatus = "") }
    checking = viewModelScope.launch {
      val status = runCatching {
        platform.checkAi(settings.ai, settings, ::log)
      }.getOrElse { "check failed: ${Text.why(it)}" }
      update { copy(aiStatus = status) }
    }
  }

  fun pickAi(ai: Settings.Ai) {
    checking?.cancel() // a check still running is for the old choice
    settings.ai = ai
    update { copy(aiStatus = "", claudeKeyError = null) }
  }

  fun saveClaudeKey(raw: String) {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) {
      settings.claudeKey = ""
      update { copy(claudeKeySaving = false, claudeKeyError = null, aiStatus = "") }
      return
    }
    if (state.claudeKeySaving) return
    update { copy(claudeKeySaving = true, claudeKeyError = null) }
    viewModelScope.launch {
      val error = runCatching { platform.verifyClaudeKey(trimmed) }
        .getOrElse { "Could not reach Anthropic to verify this API key." }
      if (error != null) {
        update { copy(claudeKeySaving = false, claudeKeyError = error) }
      } else {
        settings.claudeKey = trimmed
        update { copy(claudeKeySaving = false, claudeKeyError = null, aiStatus = "Claude API key verified") }
      }
    }
  }

  private var probing: kotlinx.coroutines.Job? = null

  /**
   * Find the next Termux setup step. Quiet and separate from [job], so it never blocks or flashes
   * the screen.
   */
  fun probeTermux() {
    if (probing?.isActive == true) return
    probing = viewModelScope.launch {
      val step = runCatching { platform.termuxStep(::log) }.getOrDefault(TermuxStep.OPEN_TERMUX)
      update { copy(termuxStep = step) }
    }
  }

  internal var discoverJob: kotlinx.coroutines.Job? = null

  fun discover() {
    if (state.busy || state.scanning) return
    discoverJob = viewModelScope.launch {
      update { copy(scanning = true, notice = null) }
      try {
        search()
      } finally {
        update { copy(scanning = false) }
      }
    }
  }

  private suspend fun search() {
    // The last results stay on screen until the new ones arrive, so a rescan doesn't empty the
    // page.
    update { copy(log = emptyList()) }
    if (link.localIp() == null) {
      update { copy(candidates = emptyList()) }
      return tell("This phone is not on Wi-Fi. Join the TV's Wi-Fi, or type the TV's address.")
    }
    log("This takes a few seconds")
    val found = link.find()
    update { copy(candidates = found, searched = true) }
    log("found ${found.size}")
  }

  fun showPair(address: String = "") = update {
    copy(showPair = true, pairAddress = address.ifEmpty { pairAddress })
  }

  fun hidePair() = update { copy(showPair = false) }

  fun connect(address: String) {
    discoverJob?.cancel()
    job("Connecting") {
      typedAddress = address.trim()
      open(address)
    }
  }

  private suspend fun open(address: String) {
    val (host, port) =
      TvLink.parseAddress(address)
        ?: return tell("\"$address\" is not an address. Use ip:port, e.g. 192.168.1.20:5555.")
    // The current TV stays open until the new one connects (finishConnect closes it then).
    val t = link.tv(host, port)
    val fp = state.keyFingerprint.takeIf { it.isNotEmpty() }?.let { " (key $it)" }.orEmpty()
    log("If the TV asks \"Allow debugging?\"$fp, tick Always allow and press OK")
    when (val r = t.connect()) {
      ConnectResult.Ok -> Unit
      ConnectResult.PairingRequired -> {
        update { copy(showPair = true) }
        return tell(
          "This TV needs pairing first: on the TV open Wireless debugging > Pair device with pairing code."
        )
      }
      is ConnectResult.Failed -> {
        log("connect ${t.address}: ${r.why}")
        return tell(
          "Could not reach ${t.address}. Check the TV is on, on the same Wi-Fi, with debugging on."
        )
      }
    }
    finishConnect(t)
  }

  /** Pair, then find the TV's own debugging port and connect to it, so the user doesn't have to. */
  fun pair(address: String, code: String) {
    discoverJob?.cancel()
    job("Pairing") {
      val (host, port) =
        TvLink.parseAddress(address)
          ?: return@job tell("\"$address\" is not an address. Use the ip:port the TV shows.")
      update { copy(pairAddress = address) }
      val r = link.pair(host, port, code)
      if (r != "paired")
        return@job tell("Pairing failed. Check the code on the TV and try again. ($r)")
      update { copy(showPair = false, headline = "Finding the TV") }
      search()
      val same =
        state.candidates.firstOrNull { !it.pairing && it.address.substringBeforeLast(':') == host }
      if (same != null) {
        update { copy(headline = "Connecting") }
        open(same.address)
      } else {
        val msg =
          "Paired. Now pick the TV below, or type the address shown on its Wireless debugging screen."
        log(msg)
        tellOk(msg)
      }
    }
  }

  fun disconnect() {
    tv?.close()
    tv = null
    update {
      copy(info = null, savedTv = null, plan = null, notice = null, screen = Screen.CONNECT)
    }
  }

  internal fun classifier(): Classifier? =
    platform.classifier(settings.ai, settings, ::waitOpen, ::log)

  /** Backup, then plan. Changes nothing on the TV. */
  fun makePlan(
    preserveSkipped: Set<String> = emptySet(),
    preserveManual: Set<String> = emptySet(),
  ) =
    job("Making a plan") {
      val t = tv ?: return@job
      val info = state.info ?: return@job
      forgetScroll()
      update { copy(log = emptyList(), screen = Screen.PLAN, plan = null) }
      runner.backup(t, info)
      val ai = classifier()
      update {
        copy(headline = if (ai == null) "Making a plan" else "Asking the AI about the rest")
      }
      val (plan, dir, facts) =
        try {
          runner.planWithFacts(t, info, ai)
        } finally {
          ai?.close()
        }
      // Phases 4 and 5 come from the launcher and screensaver on the TV, not from the package
      // lists.
      val draft = runCatching {
        homeSetup.draft(
          tv = t,
          info = info,
          bundled = launcher().second,
          preferredStyle = settings.preferredLauncherStyle,
          brandColor = brand.color,
        )
      }
        .onFailure { log("could not read the home screen: ${Text.why(it)}") }
        .getOrNull()
      val extra = runCatching {
        extras.draft(t, info, plan)
      }.onFailure { log("could not read the extras: ${Text.why(it)}") }.getOrNull()
      // Every phase with something to do starts on; phase 4 also when the TV's logo or colour isn't
      // the company's.
      val home =
        listOfNotNull(
          4.takeIf { draft != null && (draft.launcherDue || brandDue(draft)) },
          5.takeIf { draft?.screensaverDue == true },
          6.takeIf { extra != null && ExtrasChoice().due(extra) },
        )
      // The screensaver's weather: if the TV has none yet, use this phone's town (Android asked
      // once, on the form).
      val config =
        draft?.config?.let { c ->
          if (c.latitude.isNotEmpty() || !platform.locationGranted()) c
          else
            platform.phonePlace()?.let { p ->
              c.copy(place = p.name, latitude = p.latitude, longitude = p.longitude)
            } ?: c
        }
      val validSkipped =
        preserveSkipped.filterTo(mutableSetOf()) { p -> plan.remove.any { it.pkg == p } }
      val validManual =
        preserveManual.filterTo(mutableSetOf()) { p -> p in facts.paths && p !in facts.disabled }
      update {
        copy(
          plan = plan,
          planFacts = facts,
          skippedPkgs = validSkipped,
          extraPickedPkgs = validManual,
          runDir = dir,
          phases =
            plan.phases.toSet() + home + (if (validManual.isNotEmpty()) setOf(3) else emptySet()),
          homeDraft = draft,
          homeConfig = config,
          extrasDraft = extra,
          extras = ExtrasChoice(),
          keepTvFavourites = draft?.installed != null,
        )
      }
    }

  /** The settings from the home-screen form, used if phase 4 or 5 runs. */
  fun saveHome(config: LauncherConfig, keepTvFavourites: Boolean, stopMiTvPlusBg: Boolean = false) =
    update {
      copy(
        homeConfig = config,
        keepTvFavourites = keepTvFavourites,
        stopMiTvPlusBg = stopMiTvPlusBg,
        screen = Screen.PLAN,
      )
    }

  fun togglePhase(p: Int) = update { copy(phases = if (p in phases) phases - p else phases + p) }

  /** Switching an extra on that has something to do includes phase 6 too. */
  fun setExtras(c: ExtrasChoice) = update {
    copy(
      extras = c,
      phases = if (extrasDraft?.let { c.due(it) && !extras.due(it) } == true) phases + 6 else phases,
    )
  }

  /** The switched-on phases that have something to do, in order. */
  fun chosenPhases(): List<Int> {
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
  fun apply() =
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

  fun rebootAndCheck() =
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

  /** The TV's home screen doesn't show the company's logo and colour yet. */
  private fun brandDue(draft: HomeDraft) =
    !draft.config.brandColor.equals(brand.color, ignoreCase = true) ||
      draft.config.logoBytes != brand.logoSize

  fun pickLogo(image: ByteArray) = job {
    val colors = withContext(Dispatchers.IO) { brand.import(image) }
    update { copy(brandColors = colors, brandStamp = brandStamp + 1) }
  }

  fun loadBrand() = viewModelScope.launch {
    val colors = withContext(Dispatchers.IO) { brand.suggestions() }
    update { copy(brandColors = colors) }
  }

  fun setBrandColor(c: String) {
    brand.color = c
    update { copy(brandStamp = brandStamp + 1) }
  }

  fun clearBrand() {
    brand.clear()
    update { copy(brandColors = emptyList(), brandStamp = brandStamp + 1) }
  }

  internal fun outcome(r: RunResult, ok: Boolean, headline: String, body: String) =
    Outcome(ok, headline, body, r.ramBefore, r.ramAfter, r.screen)

  /** The home screen APK for the TV, from the newest GitHub release, and its versionCode. */
  internal suspend fun launcher(): Pair<ByteArray, Long> = platform.launcherApk(::log)

  /** This phone's town for the weather, when Android allows it. */
  suspend fun phonePlace(): Place? = withContext(Dispatchers.IO) { platform.phonePlace() }

  /** A file the run left, such as the TV's screenshot. */
  fun readBytes(p: okio.Path): ByteArray? = storage.readBytes(p)

  override fun onCleared() {
    onboardingScanJob?.cancel()
    onboardingConnectJob?.cancel()
    tv?.close()
  }
}

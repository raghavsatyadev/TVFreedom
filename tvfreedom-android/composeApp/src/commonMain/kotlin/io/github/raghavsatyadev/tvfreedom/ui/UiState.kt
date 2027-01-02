package io.github.raghavsatyadev.tvfreedom.ui

import io.github.raghavsatyadev.tvfreedom.core.Facts
import io.github.raghavsatyadev.tvfreedom.core.Plan
import io.github.raghavsatyadev.tvfreedom.core.TvInfo
import io.github.raghavsatyadev.tvfreedom.design.Design
import io.github.raghavsatyadev.tvfreedom.design.Looks
import io.github.raghavsatyadev.tvfreedom.flow.ChangeGroup
import io.github.raghavsatyadev.tvfreedom.flow.ExtrasChoice
import io.github.raghavsatyadev.tvfreedom.flow.ExtrasDraft
import io.github.raghavsatyadev.tvfreedom.flow.HomeDraft
import io.github.raghavsatyadev.tvfreedom.store.RestoreOption
import io.github.raghavsatyadev.tvfreedom.store.SavedTv
import io.github.raghavsatyadev.tvfreedom.store.Take
import io.github.raghavsatyadev.tvfreedom.tv.Candidate
import io.github.raghavsatyadev.tvfreedom.tv.LauncherConfig
import kotlinx.serialization.Serializable
import okio.Path

@Serializable
enum class Screen {
  SETUP,
  CONNECT,
  TV,
  PLAN,
  RUN,
  RESTORE,
  SETTINGS,
  HOME,
  DESIGNS,
  DESIGN_PREVIEW,
  CUSTOMIZE_DESIGN,
  MONITOR,
  APPS,
  REMOTE,
  FILES,
  TWEAKS,
  SHELL,
  ACCESS,
  CHANGELOG,
}

/** Live progress while connecting or pairing inside first-run onboarding. */
sealed interface OnboardingConnectStage {
  data object Idle : OnboardingConnectStage

  data class CheckingReachability(val address: String) : OnboardingConnectStage

  data class WaitingApproval(val address: String) : OnboardingConnectStage

  data class NeedsPairing(val address: String, val message: String) : OnboardingConnectStage

  data class Pairing(val address: String) : OnboardingConnectStage

  data class FindingAfterPair(val host: String) : OnboardingConnectStage

  data class ReadingInfo(val address: String) : OnboardingConnectStage

  data class Connected(val name: String, val address: String, val android: String) :
    OnboardingConnectStage

  data class Failed(val address: String, val message: String, val isPairing: Boolean = false) :
    OnboardingConnectStage
}

/** A banner notice shown at the top of a screen, styled as an error or a confirmation. */
data class NoticeMessage(
  val text: String,
  val isError: Boolean = true,
)

/**
 * How a run ended, for the result screen: free RAM in MB before and after, and the TV's screen
 * after the restart.
 */
data class Outcome(
  val ok: Boolean,
  val headline: String,
  val body: String,
  val ramBefore: Int? = null,
  val ramAfter: Int? = null,
  val screen: Path? = null,
)

data class UiState(
  val screen: Screen = Screen.SETUP,
  val busy: Boolean = false,
  /** Plain name of the step running now; empty for quick steps, which show nothing. */
  val headline: String = "",
  /** The latest log line: the detail under the headline. */
  val status: String = "",
  /** What the user has to know from the last step (a failure or confirmation); null when idle. */
  val notice: NoticeMessage? = null,
  val log: List<String> = emptyList(),
  val searched: Boolean = false,
  val scanning: Boolean = false,
  val candidates: List<Candidate> = emptyList(),
  val savedTvs: List<SavedTv> = emptyList(),
  val savedTv: SavedTv? = null,
  val keyFingerprint: String = "",
  val showPair: Boolean = false,
  val pairAddress: String = "",
  val onboardingScanning: Boolean = false,
  val onboardingConnectStage: OnboardingConnectStage = OnboardingConnectStage.Idle,
  val info: TvInfo? = null,
  val plan: Plan? = null,
  val planFacts: Facts? = null,
  val skippedPkgs: Set<String> = emptySet(),
  val extraPickedPkgs: Set<String> = emptySet(),
  val ignoredApps: Set<String> = emptySet(),
  val customListModels: Int? = null,
  val runDir: Path? = null,
  val phases: Set<Int> = emptySet(),
  val outcome: Outcome? = null,
  val restoreOptions: List<RestoreOption> = emptyList(),
  val restoreChoice: RestoreOption? = null,
  val restorePreview: String = "",
  /** Restore's tab: 0 by run, 1 by change. */
  val restoreTab: Int = 0,
  /** The single changes still in effect on the TV (null until read), and the ones ticked. */
  val changes: List<ChangeGroup>? = null,
  val picked: Set<String> = emptySet(),
  val aiStatus: String = "",
  /** The next thing to do to use Claude in Termux; null while checking. */
  val termuxStep: TermuxStep? = null,
  /** What phases 4 and 5 (home screen, screensaver) would do on this TV; read with the plan. */
  val homeDraft: HomeDraft? = null,
  /** The launcher settings the user chose for phases 4 and 5. */
  val homeConfig: LauncherConfig? = null,
  /** Keep the favourites an older launcher on the TV saved (the user left the list as it was). */
  val keepTvFavourites: Boolean = false,
  /** Restrict Mi TV+ from running in the background during Phase 4 home setup (opt-in). */
  val stopMiTvPlusBg: Boolean = false,
  /**
   * Background colours that go with the company logo; bumps [brandStamp] when the logo or colour
   * changes.
   */
  val brandColors: List<String> = emptyList(),
  val brandStamp: Int = 0,
  /** While a debloat runs: the phase on now and the ones done, for the step list. */
  val runPhase: Int? = null,
  val runDone: List<Int> = emptyList(),
  /**
   * The steps of the debloat on the run screen, in everyday words; empty for a restore or a
   * restart.
   */
  val runSteps: List<PlainStep> = emptyList(),
  /**
   * What phase 6 (lockdown, settings, DNS, SmartTube) finds on this TV, and what the user switched
   * on.
   */
  val extrasDraft: ExtrasDraft? = null,
  val extras: ExtrasChoice = ExtrasChoice(),
  val designs: DesignsUi = DesignsUi(),
  val monitor: MonitorUi = MonitorUi(),
  val apps: AppsUi = AppsUi(),
  val remote: RemoteUi = RemoteUi(),
  val files: FilesUi = FilesUi(),
  val tweaks: TweaksUi = TweaksUi(),
  val shell: ShellUi = ShellUi(),
  val access: AccessUi = AccessUi(),
  val updates: UpdatesUi = UpdatesUi(),
  val claudeKeySaving: Boolean = false,
  val claudeKeyError: String? = null,
  /**
   * The card or row each open screen grew out of; a screen with none slides. See [settleOrigins].
   */
  val containerOrigins: Map<Screen, ContainerOrigin> = emptyMap(),
  /**
   * The card the next switch to its screen grows out of, set by [openFrom] before an open that may
   * be a job.
   */
  val pendingOrigin: Pair<Screen, ContainerOrigin>? = null,
)

/**
 * The designs screen: the looks to pick from (the AI's first, when it made one), drawn with this
 * TV's [apps] (favourites first) and [columns]; the one [picked]; the looks the TV took (oldest
 * first); and its picture.
 */
data class DesignsUi(
  val apps: List<String> = emptyList(),
  val appLabels: Map<String, String> = emptyMap(),
  val appIcons: Map<String, ByteArray> = emptyMap(),
  val wallpaperBytes: ByteArray? = null,
  val wallpaperSwatches: List<String> = emptyList(),
  val wallpaperLight: Boolean = false,
  val listView: Boolean = true,
  val columns: Int = 5,
  val ai: Design? = null,
  val presets: List<Design> = emptyList(),
  val picked: Design? = null,
  val draft: Design? = null,
  val takes: List<Take> = emptyList(),
  val shot: ByteArray? = null,
) {
  val choices: List<Design>
    get() = listOfNotNull(ai) + Looks.ALL

  val allDesigns: List<Design>
    get() = listOfNotNull(ai) + presets + Looks.ALL

  val wallpaperSeed: String
    get() = wallpaperSwatches.firstOrNull().orEmpty()
}

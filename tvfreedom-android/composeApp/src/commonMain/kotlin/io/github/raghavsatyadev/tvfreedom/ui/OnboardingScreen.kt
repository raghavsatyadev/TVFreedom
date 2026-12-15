@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.tooling.preview.Preview
import io.github.raghavsatyadev.appkit.onboarding.OnboardingAnswers
import io.github.raghavsatyadev.appkit.onboarding.OnboardingFlowLabels
import io.github.raghavsatyadev.appkit.onboarding.OnboardingFlowScaffold
import io.github.raghavsatyadev.appkit.onboarding.OnboardingMedia
import io.github.raghavsatyadev.appkit.onboarding.OnboardingOption
import io.github.raghavsatyadev.appkit.onboarding.OnboardingSetupItem
import io.github.raghavsatyadev.appkit.onboarding.OnboardingSetupStatus
import io.github.raghavsatyadev.appkit.onboarding.OnboardingStep
import io.github.raghavsatyadev.appkit.onboarding.OnboardingSummaryHighlight
import io.github.raghavsatyadev.appkit.onboarding.OnboardingVideoSource
import io.github.raghavsatyadev.appkit.onboarding.ShieldPulseGraphic
import io.github.raghavsatyadev.appkit.onboarding.rememberOnboardingFlowState
import io.github.raghavsatyadev.appkit.theme.AppThemeMode
import io.github.raghavsatyadev.appkit.theme.ui.ExpressiveThemeToggleButton
import io.github.raghavsatyadev.tvfreedom.store.Settings.OnboardingGoal
import io.github.raghavsatyadev.tvfreedom.tv.Candidate

private const val STEP_GOAL = "goal"
private const val STEP_DEV_MODE = "dev_mode"
private const val STEP_CONNECT_TV = "connect_tv"
private const val STEP_SAFE_PRESET = "safe_preset"
private const val STEP_LAUNCHER_CHOICE = "launcher_choice"
private const val STEP_CUSTOM_GUARD = "custom_guard"
private const val STEP_READY = "ready"

private val LauncherStyles = listOf(
    OnboardingOption(
        id = "tvfreedom_clean",
        title = "TVFreedom Minimal Grid",
        subtitle = "Favourites row first, clean app grid, zero sponsored banners.",
        icon = Icons.Home,
        badge = "Recommended",
    ),
    OnboardingOption(
        id = "tvfreedom_oled",
        title = "OLED Pure Black",
        subtitle = "True black background with vivid app tiles and clock screensaver.",
        icon = Icons.DarkMode,
    ),
    OnboardingOption(
        id = "tvfreedom_brand",
        title = "Custom Branded Home",
        subtitle = "Match your living room or signage with custom accent colours.",
        icon = Icons.Tune,
    ),
)

/** Thin stateful shell for TVFreedom's adaptive branching onboarding journey. */
@Composable
fun SetupScreen(vm: TvFreedomViewModel) {
    val s = vm.state
    var localNetGranted by remember { mutableStateOf(false) }
    val localNetPerm = rememberPermission(Permission.LOCAL_NETWORK) { localNetGranted = it }
    val hasLocalNet = localNetGranted || localNetPerm.granted

    var autoBackup by rememberSaveable { mutableStateOf(vm.settings.autoBackupBeforeDebloat) }
    var stopUpdates by rememberSaveable { mutableStateOf(vm.settings.stopUpdates) }
    var hideCritical by rememberSaveable { mutableStateOf(vm.settings.hideCriticalSystemPackages) }
    var remapReady by rememberSaveable { mutableStateOf(true) }

    val connectedName = s.savedTv?.displayName ?: s.info?.let { "${it.brand} ${it.model}".trim() }
    val connectedAddress = s.info?.host

    TvFreedomOnboardingContent(
        initialGoal = vm.settings.onboardingGoal,
        initialLauncherStyle = vm.settings.preferredLauncherStyle,
        themeMode = vm.themeMode,
        onThemeModeChange = vm::pickThemeMode,
        localNetworkGranted = hasLocalNet,
        onRequestLocalNetwork = { localNetPerm.ask() },
        busy = s.busy,
        busyHeadline = s.headline,
        notice = s.notice,
        candidates = s.candidates,
        typedAddress = vm.typedAddress,
        onTypedAddressChange = { vm.typedAddress = it },
        showPairForm = s.showPair,
        pairAddress = s.pairAddress,
        keyFingerprint = s.keyFingerprint,
        connectedTvName = connectedName,
        connectedTvAddress = connectedAddress,
        autoBackup = autoBackup,
        onToggleAutoBackup = { autoBackup = !autoBackup },
        stopUpdates = stopUpdates,
        onToggleStopUpdates = { stopUpdates = !stopUpdates },
        hideCritical = hideCritical,
        onToggleHideCritical = { hideCritical = !hideCritical },
        remapReady = remapReady,
        onToggleRemapReady = { remapReady = !remapReady },
        onScanTvs = vm::discover,
        onConnectAddress = vm::connect,
        onOpenPair = vm::showPair,
        onHidePair = vm::hidePair,
        onPair = vm::pair,
        onSkip = vm::finishSetup,
        onComplete = { goal, launcherStyle ->
            vm.completeOnboarding(
                goal = goal,
                autoBackup = autoBackup,
                stopUpdates = stopUpdates,
                hideCritical = hideCritical,
                launcherStyle = launcherStyle,
            )
        },
    )
}

/**
 * Stateless, previewable adaptive onboarding flow for TVFreedom.
 * Branches dynamically from Step 1's goal choice and lets the user enable TV debugging,
 * scan Wi-Fi, or pair with an Android 11+ code directly inside the flow.
 */
@Composable
fun TvFreedomOnboardingContent(
    initialGoal: OnboardingGoal = OnboardingGoal.SAFE_DEBLOAT,
    initialLauncherStyle: String = "tvfreedom_clean",
    themeMode: AppThemeMode = AppThemeMode.DARK,
    onThemeModeChange: (AppThemeMode) -> Unit = {},
    localNetworkGranted: Boolean = true,
    onRequestLocalNetwork: () -> Unit = {},
    busy: Boolean = false,
    busyHeadline: String = "",
    notice: String = "",
    candidates: List<Candidate> = emptyList(),
    typedAddress: String = "",
    onTypedAddressChange: (String) -> Unit = {},
    showPairForm: Boolean = false,
    pairAddress: String = "",
    keyFingerprint: String = "",
    connectedTvName: String? = null,
    connectedTvAddress: String? = null,
    autoBackup: Boolean = true,
    onToggleAutoBackup: () -> Unit = {},
    stopUpdates: Boolean = true,
    onToggleStopUpdates: () -> Unit = {},
    hideCritical: Boolean = true,
    onToggleHideCritical: () -> Unit = {},
    remapReady: Boolean = true,
    onToggleRemapReady: () -> Unit = {},
    onScanTvs: () -> Unit = {},
    onConnectAddress: (String) -> Unit = {},
    onOpenPair: (String) -> Unit = {},
    onHidePair: () -> Unit = {},
    onPair: (String, String) -> Unit = { _, _ -> },
    onSkip: (() -> Unit)? = null,
    onComplete: (OnboardingGoal, String) -> Unit = { _, _ -> },
) {
    var devModeChecked by rememberSaveable { mutableStateOf(false) }

    val flowState = rememberOnboardingFlowState(
        initialAnswers = OnboardingAnswers()
            .withOption(STEP_GOAL, initialGoal.id)
            .withOption(STEP_LAUNCHER_CHOICE, initialLauncherStyle),
        onComplete = { answers ->
            val goal = OnboardingGoal.fromId(answers.selectedOption(STEP_GOAL))
            val style = answers.selectedOption(STEP_LAUNCHER_CHOICE) ?: initialLauncherStyle
            onComplete(goal, style)
        },
    ) { answers ->
        val goal = OnboardingGoal.fromId(answers.selectedOption(STEP_GOAL))
        val launcherStyle = answers.selectedOption(STEP_LAUNCHER_CHOICE) ?: initialLauncherStyle
        val tvConnected = connectedTvName != null

        buildList {
            // Step 1: Adaptive goal picker
            add(
                OnboardingStep.ChoiceStep(
                    id = STEP_GOAL,
                    eyebrow = "Welcome to TVFreedom",
                    title = "What do you want to do with your TV?",
                    subtitle = "Your choice adapts the setup steps and focuses your home screen on one main action.",
                    media = OnboardingMedia.Graphic { TvCleanScreenGraphic(goal = goal, modifier = it) },
                    options = listOf(
                        OnboardingOption(
                            id = OnboardingGoal.SAFE_DEBLOAT.id,
                            title = "Remove Ads & Bloatware",
                            subtitle = "Safe preset for 520+ TV models with automatic backup first.",
                            icon = Icons.Clean,
                            badge = "Recommended",
                        ),
                        OnboardingOption(
                            id = OnboardingGoal.CLEAN_LAUNCHER.id,
                            title = "Switch to a Clean Ad-Free Launcher",
                            subtitle = "Replace ad-filled rows with a fast, distraction-free TV home.",
                            icon = Icons.Home,
                        ),
                        OnboardingOption(
                            id = OnboardingGoal.CUSTOM_CONTROL.id,
                            title = "Full Custom Package Control",
                            subtitle = "Review every package, toggle phases, and keep system guards on.",
                            icon = Icons.Tune,
                        ),
                    ),
                )
            )

            // Step 2: TV Developer Mode & local network prerequisites
            add(
                OnboardingStep.SetupStep(
                    id = STEP_DEV_MODE,
                    eyebrow = "Step 2 · TV preparation",
                    title = "Turn on TV debugging",
                    subtitle = "Enable Network or Wireless debugging on your TV so this phone can talk to it over Wi-Fi.",
                    media = OnboardingMedia.Video(
                        source = OnboardingVideoSource(
                            uri = "tvfreedom://guide/wireless-adb",
                            title = "Enable TV Wireless Debugging",
                            subtitle = "Settings → About → Build ×7 → Developer options → Network debugging",
                            durationLabel = "0:12",
                        ),
                        caption = "Keep this phone and your TV on the same Wi-Fi network",
                        fallbackGraphic = { TvDevModeRemoteGuide(it) },
                    ),
                    items = listOf(
                        OnboardingSetupItem(
                            id = "local_network",
                            title = "Allow local Wi-Fi discovery",
                            subtitle = "Lets TVFreedom find Android TVs on your home network.",
                            actionLabel = if (localNetworkGranted) "Allowed" else "Allow access",
                            status = if (localNetworkGranted) OnboardingSetupStatus.Completed else OnboardingSetupStatus.Pending,
                            icon = Icons.Wifi,
                            onAction = onRequestLocalNetwork,
                        ),
                        OnboardingSetupItem(
                            id = "tv_dev_mode",
                            title = "Developer options & debugging ON",
                            subtitle = "On TV: Settings → About → press OK on Build 7 times → enable Network/Wireless debugging.",
                            actionLabel = if (devModeChecked || tvConnected) "Done" else "Mark ready",
                            status = if (devModeChecked || tvConnected) OnboardingSetupStatus.Completed else OnboardingSetupStatus.Pending,
                            icon = Icons.Tv,
                            onAction = { devModeChecked = true },
                        ),
                    ),
                )
            )

            // Step 3: Live in-flow LAN scan, IP connect & Android 11+ wireless pairing
            add(
                OnboardingStep.WalkthroughStep(
                    id = STEP_CONNECT_TV,
                    eyebrow = "Step 3 · Wireless ADB",
                    title = if (tvConnected) "Your TV is linked" else "Connect your TV right here",
                    subtitle = if (tvConnected) {
                        "Connected to $connectedTvName. You can continue straight to your tailored setup."
                    } else {
                        "Scan Wi-Fi, enter your TV's IP:port, or pair with an Android 11+ code. You can also connect later."
                    },
                    media = OnboardingMedia.Graphic {
                        TvWirelessLinkGraphic(
                            connected = tvConnected,
                            connectedLabel = connectedTvName,
                            modifier = it,
                        )
                    },
                    interactiveDemo = { demoModifier ->
                        InFlowTvConnectPanel(
                            modifier = demoModifier,
                            busy = busy,
                            busyHeadline = busyHeadline,
                            notice = notice,
                            candidates = candidates,
                            typedAddress = typedAddress,
                            onTypedAddressChange = onTypedAddressChange,
                            showPairForm = showPairForm,
                            pairAddress = pairAddress,
                            keyFingerprint = keyFingerprint,
                            connectedTvName = connectedTvName,
                            connectedTvAddress = connectedTvAddress,
                            onScanTvs = onScanTvs,
                            onConnectAddress = onConnectAddress,
                            onOpenPair = onOpenPair,
                            onHidePair = onHidePair,
                            onPair = onPair,
                        )
                    },
                    primaryActionLabel = if (tvConnected) "Continue" else "Continue (connect later)",
                )
            )

            // Step 4: Branched configuration based on Step 1's goal
            when (goal) {
                OnboardingGoal.SAFE_DEBLOAT -> {
                    add(
                        OnboardingStep.SetupStep(
                            id = STEP_SAFE_PRESET,
                            eyebrow = "Safe preset setup",
                            title = "Your safe debloat guardrails",
                            subtitle = "We pre-select verified bloatware lists and back up your TV before touching a single app.",
                            media = OnboardingMedia.Graphic { ShieldPulseGraphic(it) },
                            items = listOf(
                                OnboardingSetupItem(
                                    id = "safe_list",
                                    title = "Verified safe bloatware preset",
                                    subtitle = "Covers 520+ Android TV & Google TV models. Keeps Wi-Fi, Play Store, and media apps safe.",
                                    actionLabel = "Active",
                                    status = OnboardingSetupStatus.Completed,
                                    icon = Icons.Clean,
                                    onAction = {},
                                ),
                                OnboardingSetupItem(
                                    id = "auto_backup",
                                    title = "Automatic backup before disable",
                                    subtitle = "Saves a full restore point on this phone before every change.",
                                    actionLabel = if (autoBackup) "Enabled" else "Enable",
                                    status = if (autoBackup) OnboardingSetupStatus.Completed else OnboardingSetupStatus.Skipped,
                                    icon = Icons.History,
                                    onAction = onToggleAutoBackup,
                                ),
                                OnboardingSetupItem(
                                    id = "stop_updates",
                                    title = "Pause firmware nag updates",
                                    subtitle = "Turns off OEM update nags where supported. Reversible anytime.",
                                    actionLabel = if (stopUpdates) "Enabled" else "Keep ON",
                                    status = if (stopUpdates) OnboardingSetupStatus.Completed else OnboardingSetupStatus.Skipped,
                                    icon = Icons.Shield,
                                    onAction = onToggleStopUpdates,
                                ),
                            ),
                        )
                    )
                }

                OnboardingGoal.CLEAN_LAUNCHER -> {
                    add(
                        OnboardingStep.ChoiceStep(
                            id = STEP_LAUNCHER_CHOICE,
                            eyebrow = "Clean launcher setup",
                            title = "Choose your clean TV look",
                            subtitle = "Safe Home Redirect keeps your TV's Wi-Fi intact even if the stock launcher tries to return.",
                            media = OnboardingMedia.Graphic {
                                TvCleanScreenGraphic(goal = OnboardingGoal.CLEAN_LAUNCHER, modifier = it)
                            },
                            options = LauncherStyles,
                        )
                    )
                    add(
                        OnboardingStep.SetupStep(
                            id = "launcher_remap",
                            eyebrow = "Home-button readiness",
                            title = "Keep the Home button clean",
                            subtitle = "TVFreedom checks Setup Wizard and configures safe Home-button redirect automatically.",
                            media = OnboardingMedia.Graphic { ShieldPulseGraphic(it) },
                            items = listOf(
                                OnboardingSetupItem(
                                    id = "home_remap",
                                    title = "Home-button redirect check",
                                    subtitle = "Detects stock launcher lock-in and prepares Safe Home Redirect if needed.",
                                    actionLabel = if (remapReady) "Ready" else "Enable",
                                    status = if (remapReady) OnboardingSetupStatus.Completed else OnboardingSetupStatus.Skipped,
                                    icon = Icons.Home,
                                    onAction = onToggleRemapReady,
                                ),
                                OnboardingSetupItem(
                                    id = "launcher_backup",
                                    title = "Auto-backup stock home screen",
                                    subtitle = "Restore puts your original TV home screen back in one tap.",
                                    actionLabel = if (autoBackup) "Enabled" else "Enable",
                                    status = if (autoBackup) OnboardingSetupStatus.Completed else OnboardingSetupStatus.Skipped,
                                    icon = Icons.History,
                                    onAction = onToggleAutoBackup,
                                ),
                            ),
                        )
                    )
                }

                OnboardingGoal.CUSTOM_CONTROL -> {
                    add(
                        OnboardingStep.SetupStep(
                            id = STEP_CUSTOM_GUARD,
                            eyebrow = "Custom package control",
                            title = "Set your safety guardrails",
                            subtitle = "Keep full package-level control while protecting critical TV boot and Wi-Fi services.",
                            media = OnboardingMedia.Graphic { ShieldPulseGraphic(it) },
                            items = listOf(
                                OnboardingSetupItem(
                                    id = "hide_critical",
                                    title = "Hide critical system packages",
                                    subtitle = "Prevents accidental disabling of Wi-Fi, Bluetooth, input, or boot services.",
                                    actionLabel = if (hideCritical) "Protected" else "Off",
                                    status = if (hideCritical) OnboardingSetupStatus.Completed else OnboardingSetupStatus.NeedsAttention("Expert mode"),
                                    icon = Icons.Shield,
                                    onAction = onToggleHideCritical,
                                ),
                                OnboardingSetupItem(
                                    id = "custom_backup",
                                    title = "Automatic backup before changes",
                                    subtitle = "Records every disabled or uninstalled package for one-tap restore.",
                                    actionLabel = if (autoBackup) "Enabled" else "Enable",
                                    status = if (autoBackup) OnboardingSetupStatus.Completed else OnboardingSetupStatus.Skipped,
                                    icon = Icons.History,
                                    onAction = onToggleAutoBackup,
                                ),
                            ),
                        )
                    )
                }
            }

            // Final ReadyStep
            val styleLabel = LauncherStyles.firstOrNull { it.id == launcherStyle }?.title ?: "TVFreedom Minimal Grid"
            add(
                OnboardingStep.ReadyStep(
                    id = STEP_READY,
                    eyebrow = "All set",
                    title = if (tvConnected) "Ready for $connectedTvName" else "Your TVFreedom setup is ready",
                    subtitle = "Your home screen is now focused on your #1 goal. All advanced tools stay tucked neatly away until you need them.",
                    media = OnboardingMedia.Graphic { TvCleanScreenGraphic(goal = goal, modifier = it) },
                    summaryItems = buildList {
                        add(OnboardingSummaryHighlight("Primary goal", goal.label, Icons.Clean))
                        add(
                            OnboardingSummaryHighlight(
                                "TV status",
                                if (tvConnected) "$connectedTvName (${connectedTvAddress.orEmpty()})" else "Ready to connect on Home",
                                Icons.Tv,
                            )
                        )
                        when (goal) {
                            OnboardingGoal.SAFE_DEBLOAT -> add(
                                OnboardingSummaryHighlight(
                                    "Safety preset",
                                    if (autoBackup) "Auto-backup ON · Safe list" else "Safe list active",
                                    Icons.Shield,
                                )
                            )
                            OnboardingGoal.CLEAN_LAUNCHER -> add(
                                OnboardingSummaryHighlight("Launcher look", styleLabel, Icons.Home)
                            )
                            OnboardingGoal.CUSTOM_CONTROL -> add(
                                OnboardingSummaryHighlight(
                                    "Guardrails",
                                    if (hideCritical) "Critical system apps hidden" else "All packages visible",
                                    Icons.Shield,
                                )
                            )
                        }
                    },
                    primaryActionLabel = if (tvConnected) "Open ${connectedTvName ?: "TV"}" else "Open TVFreedom",
                )
            )
        }
    }

    OnboardingFlowScaffold(
        state = flowState,
        labels = OnboardingFlowLabels(skip = "Skip"),
        onSkip = onSkip,
        topBarTrailing = { ExpressiveThemeToggleButton(themeMode, onThemeModeChange) },
    )
}

@Preview(name = "Onboarding dark", showBackground = true)
@Composable
private fun TvFreedomOnboardingDarkPreview() {
    TvFreedomTheme(darkTheme = true) {
        TvFreedomOnboardingContent(
            initialGoal = OnboardingGoal.SAFE_DEBLOAT,
            themeMode = AppThemeMode.DARK,
            connectedTvName = "Living Room TV",
            connectedTvAddress = "192.168.1.108:5555",
        )
    }
}

@Preview(name = "Onboarding light", showBackground = true)
@Composable
private fun TvFreedomOnboardingLightPreview() {
    TvFreedomTheme(darkTheme = false) {
        TvFreedomOnboardingContent(
            initialGoal = OnboardingGoal.CLEAN_LAUNCHER,
            themeMode = AppThemeMode.LIGHT,
        )
    }
}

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
import io.github.raghavsatyadev.appkit.onboarding.ShieldPulseGraphic
import io.github.raghavsatyadev.appkit.onboarding.rememberOnboardingFlowState
import io.github.raghavsatyadev.appkit.theme.AppThemeMode
import io.github.raghavsatyadev.appkit.theme.ui.ExpressiveThemeToggleButton
import io.github.raghavsatyadev.tvfreedom.tv.Candidate

private const val STEP_FEATURES = "features"
private const val STEP_DEV_MODE = "dev_mode"
private const val STEP_CONNECT_TV = "connect_tv"
private const val STEP_SAFE_PRESET = "safe_preset"
private const val STEP_LAUNCHER_CHOICE = "launcher_choice"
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

/** Thin stateful shell for TVFreedom's onboarding: every feature is introduced, nothing is switched off. */
@Composable
fun SetupScreen(vm: TvFreedomViewModel) {
    val s = vm.state
    var localNetGranted by remember { mutableStateOf(false) }
    val localNetPerm = rememberPermission(Permission.LOCAL_NETWORK) { localNetGranted = it }
    val hasLocalNet = localNetGranted || localNetPerm.granted

    var autoBackup by rememberSaveable { mutableStateOf(vm.settings.autoBackupBeforeDebloat) }
    var stopUpdates by rememberSaveable { mutableStateOf(vm.settings.stopUpdates) }
    var hideCritical by rememberSaveable { mutableStateOf(vm.settings.hideCriticalSystemPackages) }

    val connectedName = s.savedTv?.displayName ?: s.info?.let { "${it.brand} ${it.model}".trim() }
    val connectedAddress = s.info?.host

    TvFreedomOnboardingContent(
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
        onScanTvs = vm::discover,
        onConnectAddress = vm::connect,
        onOpenPair = vm::showPair,
        onHidePair = vm::hidePair,
        onPair = vm::pair,
        onSkip = vm::finishSetup,
        onComplete = { launcherStyle ->
            vm.completeOnboarding(
                autoBackup = autoBackup,
                stopUpdates = stopUpdates,
                hideCritical = hideCritical,
                launcherStyle = launcherStyle,
            )
        },
    )
}

/**
 * Stateless, previewable onboarding flow for TVFreedom. Step 1 shows what the app does, then the
 * user enables TV debugging, scans Wi-Fi or pairs with an Android 11+ code, sets the safety
 * options and picks a home screen look directly inside the flow.
 */
@Composable
fun TvFreedomOnboardingContent(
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
    onScanTvs: () -> Unit = {},
    onConnectAddress: (String) -> Unit = {},
    onOpenPair: (String) -> Unit = {},
    onHidePair: () -> Unit = {},
    onPair: (String, String) -> Unit = { _, _ -> },
    onSkip: (() -> Unit)? = null,
    onComplete: (String) -> Unit = {},
) {
    var devModeChecked by rememberSaveable { mutableStateOf(false) }

    val flowState = rememberOnboardingFlowState(
        initialAnswers = OnboardingAnswers()
            .withOption(STEP_LAUNCHER_CHOICE, initialLauncherStyle),
        onComplete = { answers ->
            onComplete(answers.selectedOption(STEP_LAUNCHER_CHOICE) ?: initialLauncherStyle)
        },
    ) { answers ->
        val launcherStyle = answers.selectedOption(STEP_LAUNCHER_CHOICE) ?: initialLauncherStyle
        val tvConnected = connectedTvName != null

        buildList {
            // Step 1: What the app does
            add(
                OnboardingStep.WalkthroughStep(
                    id = STEP_FEATURES,
                    eyebrow = "Welcome to TVFreedom",
                    title = "A clean TV without ads",
                    subtitle = "Everything below is included. Next, a short setup.",
                    media = OnboardingMedia.Graphic {
                        TvCleanScreenGraphic(scene = TvScene.SAFE_DEBLOAT, modifier = it)
                    },
                    highlights = listOf(
                        "Remove ads and bloatware with safe presets for 520+ TV models.",
                        "Swap the ad-filled home screen for a fast, clean launcher.",
                        "Review every package yourself and undo any change later.",
                    ),
                )
            )

            // Step 2: TV Developer Mode & local network prerequisites
            add(
                OnboardingStep.SetupStep(
                    id = STEP_DEV_MODE,
                    eyebrow = "Step 2 · TV preparation",
                    title = "Turn on TV debugging",
                    subtitle = "Enable Network or Wireless debugging on your TV and keep both on the same Wi-Fi.",
                    media = OnboardingMedia.Graphic { TvDevModeRemoteGuide(it) },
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
                        "Connected to $connectedTvName. You can continue with the setup."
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

            // Step 4: Safety options for every change the app makes
            add(
                OnboardingStep.SetupStep(
                    id = STEP_SAFE_PRESET,
                    eyebrow = "Step 4 · Safety",
                    title = "Set your safety guardrails",
                    subtitle = "These apply to every change on your TV. You can undo any of them later.",
                    media = OnboardingMedia.Graphic { ShieldPulseGraphic(it) },
                    items = listOf(
                        OnboardingSetupItem(
                            id = "auto_backup",
                            title = "Automatic backup before changes",
                            subtitle = "Saves a restore point on this phone, so one tap brings everything back.",
                            actionLabel = if (autoBackup) "Enabled" else "Enable",
                            status = if (autoBackup) OnboardingSetupStatus.Completed else OnboardingSetupStatus.Skipped,
                            icon = Icons.History,
                            onAction = onToggleAutoBackup,
                        ),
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
                            id = "stop_updates",
                            title = "Pause firmware nag updates",
                            subtitle = "Turns off OEM update nags where supported. Reversible anytime.",
                            actionLabel = if (stopUpdates) "Enabled" else "Keep ON",
                            status = if (stopUpdates) OnboardingSetupStatus.Completed else OnboardingSetupStatus.Skipped,
                            icon = Icons.Update,
                            onAction = onToggleStopUpdates,
                        ),
                    ),
                )
            )

            // Step 5: Look of the TV home screen (changeable later in Launcher designs)
            add(
                OnboardingStep.ChoiceStep(
                    id = STEP_LAUNCHER_CHOICE,
                    eyebrow = "Step 5 · TV home screen",
                    title = "Choose your clean TV look",
                    subtitle = "Used when you install the TVFreedom home screen. Change it anytime in Launcher designs.",
                    media = OnboardingMedia.Graphic {
                        TvCleanScreenGraphic(scene = TvScene.CLEAN_LAUNCHER, modifier = it)
                    },
                    options = LauncherStyles,
                )
            )

            // Final ReadyStep
            val styleLabel = LauncherStyles.firstOrNull { it.id == launcherStyle }?.title ?: "TVFreedom Minimal Grid"
            add(
                OnboardingStep.ReadyStep(
                    id = STEP_READY,
                    eyebrow = "All set",
                    title = if (tvConnected) "Ready for $connectedTvName" else "Your TVFreedom setup is ready",
                    subtitle = "Clean your TV from the home screen. Remote, files and every other tool are one tap below.",
                    media = OnboardingMedia.Graphic { TvCleanScreenGraphic(scene = TvScene.CLEAN_LAUNCHER, modifier = it) },
                    summaryItems = buildList {
                        add(
                            OnboardingSummaryHighlight(
                                "TV status",
                                if (tvConnected) "$connectedTvName (${connectedTvAddress.orEmpty()})" else "Ready to connect on Home",
                                Icons.Tv,
                            )
                        )
                        add(
                            OnboardingSummaryHighlight(
                                "Guardrails",
                                listOf(
                                    if (autoBackup) "Auto-backup on" else "Auto-backup off",
                                    if (hideCritical) "critical apps hidden" else "all packages visible",
                                ).joinToString(", "),
                                Icons.Shield,
                            )
                        )
                        add(OnboardingSummaryHighlight("Launcher look", styleLabel, Icons.Home))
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
            themeMode = AppThemeMode.LIGHT,
        )
    }
}

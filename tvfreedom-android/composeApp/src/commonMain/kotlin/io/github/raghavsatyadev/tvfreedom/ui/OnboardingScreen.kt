@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.onboarding.OnboardingAnswers
import io.github.raghavsatyadev.appkit.onboarding.OnboardingFeature
import io.github.raghavsatyadev.appkit.onboarding.OnboardingFlowLabels
import io.github.raghavsatyadev.appkit.onboarding.OnboardingFlowScaffold
import io.github.raghavsatyadev.appkit.onboarding.OnboardingIcons
import io.github.raghavsatyadev.appkit.onboarding.OnboardingStep
import io.github.raghavsatyadev.appkit.onboarding.OnboardingSummaryHighlight
import io.github.raghavsatyadev.appkit.onboarding.rememberOnboardingFlowState
import io.github.raghavsatyadev.appkit.theme.AppThemeMode
import io.github.raghavsatyadev.appkit.theme.ui.ExpressiveThemeToggleButton
import io.github.raghavsatyadev.tvfreedom.store.SavedTv
import io.github.raghavsatyadev.tvfreedom.tv.Candidate
import io.github.raghavsatyadev.tvfreedom.tv.TvLink

private const val STEP_FEATURES = "features"
private const val STEP_TV_DEBUGGING = "tv_debugging"
private const val STEP_LOCAL_NETWORK = "local_network"
private const val STEP_CONNECT_TV = "connect_tv"
private const val STEP_READY = "ready"

/** Thin stateful shell for TVFreedom's first-run setup and Re-run Setup Guide. */
@Composable
fun SetupScreen(vm: TvFreedomViewModel) {
    val s = vm.state
    var localNetGranted by remember { mutableStateOf(false) }
    var localNetDenied by rememberSaveable { mutableStateOf(false) }
    val localNetPerm = rememberPermission(Permission.LOCAL_NETWORK) { granted ->
        localNetGranted = granted
        if (!granted) localNetDenied = true
    }
    val hasLocalNet = localNetGranted || localNetPerm.granted
    val showLocalNetworkStep = rememberSaveable { !hasLocalNet }

    DisposableEffect(Unit) {
        onDispose { vm.cancelOnboardingWork() }
    }

    val connectedName = s.savedTv?.displayName ?: s.info?.let { "${it.brand} ${it.model}".trim() }
    val connectedAddress = s.info?.host ?: s.savedTv?.address
    val initialParsed = remember(vm.typedAddress) { TvLink.parseAddress(vm.typedAddress) }

    TvFreedomOnboardingContent(
        themeMode = vm.themeMode,
        onThemeModeChange = vm::pickThemeMode,
        showLocalNetworkStep = showLocalNetworkStep,
        localNetworkGranted = hasLocalNet,
        localNetworkDenied = localNetDenied,
        onRequestLocalNetwork = { localNetPerm.ask() },
        initialIp = initialParsed?.first.orEmpty(),
        initialPort = initialParsed?.second?.toString() ?: "5555",
        scanning = s.onboardingScanning,
        stage = s.onboardingConnectStage,
        candidates = s.candidates,
        savedTvs = s.savedTvs,
        keyFingerprint = s.keyFingerprint,
        connectedTvName = connectedName,
        connectedTvAddress = connectedAddress,
        connectedAndroidVersion = s.info?.android,
        onStepShown = { stepId ->
            if (stepId == STEP_CONNECT_TV && hasLocalNet && !s.searched && s.info == null) {
                vm.startOnboardingScan(userTriggered = false)
            }
        },
        onScanTvs = { vm.startOnboardingScan(userTriggered = true) },
        onConnectManual = vm::connectFromOnboarding,
        onConnectSaved = vm::connectSavedFromOnboarding,
        onPair = vm::pairFromOnboarding,
        onRetry = { host, port, pairHost, pairPort, pairCode ->
            val failed = s.onboardingConnectStage as? OnboardingConnectStage.Failed
            if (failed?.isPairing == true) {
                vm.pairFromOnboarding(pairHost, pairPort, pairCode)
            } else {
                vm.connectFromOnboarding(host, port)
            }
        },
        onDismissError = vm::resetOnboardingConnectError,
        onSkip = vm::finishSetup,
        onComplete = vm::finishSetup,
    )
}

/**
 * Stateless, previewable first-run flow for TVFreedom:
 * 1. What TVFreedom does (read-only features)
 * 2. Turn on TV developer options and network/wireless debugging (numbered steps)
 * 3. Optional local network permission on Android 37+ when not granted yet
 * 4. Connect to the TV inside the flow (live scan, manual IP/port validation, secret pairing, live progress)
 * 5. Ready summary with real TV status, read-only safety note, and next step.
 */
@Composable
fun TvFreedomOnboardingContent(
    themeMode: AppThemeMode = AppThemeMode.DARK,
    onThemeModeChange: (AppThemeMode) -> Unit = {},
    showLocalNetworkStep: Boolean = false,
    localNetworkGranted: Boolean = true,
    localNetworkDenied: Boolean = false,
    onRequestLocalNetwork: () -> Unit = {},
    initialIp: String = "",
    initialPort: String = "5555",
    scanning: Boolean = false,
    stage: OnboardingConnectStage = OnboardingConnectStage.Idle,
    candidates: List<Candidate> = emptyList(),
    savedTvs: List<SavedTv> = emptyList(),
    keyFingerprint: String = "",
    connectedTvName: String? = null,
    connectedTvAddress: String? = null,
    connectedAndroidVersion: String? = null,
    onStepShown: (String) -> Unit = {},
    onScanTvs: () -> Unit = {},
    onConnectManual: (host: String, port: String) -> Unit = { _, _ -> },
    onConnectSaved: (SavedTv) -> Unit = {},
    onPair: (host: String, port: String, code: String) -> Unit = { _, _, _ -> },
    onRetry: (host: String, port: String, pairHost: String, pairPort: String, pairCode: String) -> Unit = { _, _, _, _, _ -> },
    onDismissError: () -> Unit = {},
    onSkip: (() -> Unit)? = null,
    onComplete: () -> Unit = {},
) {
    val startAnswers = remember(initialIp, initialPort) {
        OnboardingAnswers()
            .withText("$STEP_CONNECT_TV.ip", initialIp)
            .withText("$STEP_CONNECT_TV.port", initialPort)
    }

    val flowState = rememberOnboardingFlowState(
        initialAnswers = startAnswers,
        onComplete = { onComplete() },
    ) {
        val tvConnected = connectedTvName != null
        buildList {
            add(
                OnboardingStep.WalkthroughStep(
                    id = STEP_FEATURES,
                    eyebrow = "Welcome to TVFreedom",
                    title = "A clean TV without ads",
                    subtitle = "Manage what runs on your TV from this phone over Wi-Fi.",
                    features = listOf(
                        OnboardingFeature(
                            title = "Remove ads and bloatware",
                            description = "Checks your TV against safe lists for 520+ models, or picks apps by hand.",
                            icon = OnboardingIcons.Sparkle,
                        ),
                        OnboardingFeature(
                            title = "Clean home screen and clock",
                            description = "Replaces ad-heavy TV menus with a fast launcher and a clock screensaver.",
                            icon = Icons.Home,
                        ),
                        OnboardingFeature(
                            title = "Built-in safety and backup",
                            description = "Essential TV apps stay locked. Every run saves a restore point so you can undo changes.",
                            icon = OnboardingIcons.Shield,
                        ),
                        OnboardingFeature(
                            title = "Remote, apps, and files",
                            description = "Send apps, files, and remote keys over Wi-Fi without a computer.",
                            icon = Icons.Remote,
                        ),
                    ),
                )
            )

            add(
                OnboardingStep.CustomStep(
                    id = STEP_TV_DEBUGGING,
                    eyebrow = "TV setup",
                    title = "Turn on TV debugging",
                    subtitle = "Enable Developer options on your TV and keep both devices on the same Wi-Fi.",
                ) {
                    val pickedBrand = answers.text(STEP_TV_DEBUGGING)?.toIntOrNull() ?: 0
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        BrandSetupGuideContent(
                            picked = pickedBrand,
                            onPick = { index -> updateAnswers { it.withText(STEP_TV_DEBUGGING, index.toString()) } },
                            fingerprint = keyFingerprint,
                        )
                        DebuggingModesCard()
                    }
                }
            )

            if (showLocalNetworkStep) {
                add(
                    OnboardingStep.PermissionStep(
                        id = STEP_LOCAL_NETWORK,
                        eyebrow = "Wi-Fi discovery",
                        title = "Allow local network access",
                        subtitle = "Lets TVFreedom find Android TVs on your Wi-Fi automatically.",
                        granted = localNetworkGranted,
                        actionLabel = "Allow local network",
                        onRequest = onRequestLocalNetwork,
                        reasons = listOf(
                            OnboardingFeature(
                                title = "Automatic TV discovery",
                                description = "Finds TVs on your home network without typing IP addresses.",
                                icon = Icons.Wifi,
                            ),
                        ),
                        required = false,
                        notNowLabel = "Not now",
                        deniedMessage = if (localNetworkDenied && !localNetworkGranted) {
                            "Wi-Fi discovery is off. You can still enter your TV's IP address on the next screen."
                        } else {
                            null
                        },
                    )
                )
            }

            add(
                OnboardingStep.CustomStep(
                    id = STEP_CONNECT_TV,
                    eyebrow = "Connect",
                    title = if (tvConnected) "Connected to $connectedTvName" else "Connect your TV",
                    subtitle = if (tvConnected) {
                        "Your TV is ready on ${connectedTvAddress.orEmpty()}."
                    } else {
                        "Pick a TV found on your Wi-Fi, or enter its IP address and port."
                    },
                    primaryActionLabel = if (tvConnected) "Continue" else "Connect later",
                ) {
                    OnboardingConnectPanel(
                        answers = answers,
                        onUpdateAnswers = ::updateAnswers,
                        localNetworkGranted = localNetworkGranted,
                        onRequestLocalNetwork = onRequestLocalNetwork,
                        scanning = scanning,
                        stage = stage,
                        candidates = candidates,
                        savedTvs = savedTvs,
                        keyFingerprint = keyFingerprint,
                        connectedTvName = connectedTvName,
                        connectedTvAddress = connectedTvAddress,
                        connectedAndroidVersion = connectedAndroidVersion,
                        onScanTvs = onScanTvs,
                        onConnectManual = onConnectManual,
                        onConnectSaved = onConnectSaved,
                        onPair = onPair,
                        onRetry = onRetry,
                        onDismissError = onDismissError,
                    )
                }
            )

            add(
                OnboardingStep.ReadyStep(
                    id = STEP_READY,
                    eyebrow = "All set",
                    title = if (tvConnected) "Ready for $connectedTvName" else "Your TVFreedom setup is ready",
                    subtitle = if (tvConnected) {
                        "Nothing changes on your TV until you review the list and type GO."
                    } else {
                        "You can connect your TV anytime from the home screen."
                    },
                    summaryItems = listOf(
                        OnboardingSummaryHighlight(
                            label = "TV status",
                            value = if (tvConnected) "$connectedTvName (${connectedTvAddress.orEmpty()})" else "Not connected yet",
                            icon = Icons.Tv,
                        ),
                        OnboardingSummaryHighlight(
                            label = "Safety",
                            value = "Backups save before changes, critical TV apps stay locked, and Restore undoes runs.",
                            icon = Icons.Shield,
                        ),
                        OnboardingSummaryHighlight(
                            label = "Next step",
                            value = if (tvConnected) {
                                "Open your TV to review the clean-up plan, apps, or home screen designs."
                            } else {
                                "Turn on debugging on your TV, then tap Scan Wi-Fi on the home screen."
                            },
                            icon = Icons.Next,
                        ),
                    ),
                    primaryActionLabel = if (tvConnected) "Open $connectedTvName" else "Open TVFreedom",
                )
            )
        }
    }

    val currentStepId = flowState.currentStep?.id
    LaunchedEffect(currentStepId) {
        if (currentStepId != null) onStepShown(currentStepId)
    }

    OnboardingFlowScaffold(
        state = flowState,
        labels = OnboardingFlowLabels(skip = "Skip"),
        onSkip = onSkip,
        topBarTrailing = { ExpressiveThemeToggleButton(mode = themeMode, onModeChange = onThemeModeChange) },
    )
}

@Composable
private fun DebuggingModesCard() {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = colors.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Two debugging options", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(
                text = "Network debugging (port 5555): Older Android TV, Xiaomi / Mi TV, NVIDIA Shield, and Fire TV. Enter the TV's IP and port 5555, then approve the prompt on the TV.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
            Text(
                text = "Wireless debugging (6-digit code): Google TV and Android TV 11+. Turn on Wireless debugging, then open Pair device with pairing code if this phone is not paired yet.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }
    }
}

@Preview(name = "Onboarding dark", showBackground = true)
@Composable
private fun TvFreedomOnboardingDarkPreview() {
    TvFreedomTheme(darkTheme = true) {
        TvFreedomOnboardingContent(
            themeMode = AppThemeMode.DARK,
            connectedTvName = "Living Room TV",
            connectedTvAddress = "192.168.1.108:5555",
            connectedAndroidVersion = "11",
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

package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.scene.NavigationBackHandler
import androidx.navigation3.scene.SinglePaneSceneStrategy
import androidx.navigation3.scene.rememberNavigationEventState
import androidx.navigation3.scene.rememberSceneState
import androidx.navigation3.ui.NavDisplay
import androidx.navigationevent.NavigationEvent
import androidx.navigationevent.NavigationEventTransitionState

/**
 * The screen back leads to from [screen], or null where back leaves the app.
 * Matches each page's back arrow, so the system back and the arrow agree.
 */
internal fun backTarget(screen: Screen, hasTv: Boolean, onboarded: Boolean): Screen? = when (screen) {
    Screen.CONNECT -> null
    Screen.SETUP -> Screen.SETTINGS.takeIf { onboarded }
    Screen.CHANGELOG -> Screen.SETTINGS
    Screen.TV -> Screen.CONNECT
    Screen.HOME -> Screen.PLAN
    Screen.DESIGN_PREVIEW, Screen.CUSTOMIZE_DESIGN -> Screen.DESIGNS
    else -> if (hasTv) Screen.TV else Screen.CONNECT
}

/** The back stack for [current]: its chain of back targets, oldest first. While a job runs it is just [current]. */
internal fun backStackFor(current: Screen, busy: Boolean, hasTv: Boolean, onboarded: Boolean): List<Screen> {
    if (busy) return listOf(current)
    val stack = ArrayDeque(listOf(current))
    var next = backTarget(current, hasTv, onboarded)
    while (next != null && next !in stack) {
        stack.addFirst(next)
        next = backTarget(next, hasTv, onboarded)
    }
    return stack
}

/** Shared pop transition so in-app back, hardware Back, and predictive edge swipes use the exact same curve. */
private fun tvFreedomPopTransition(): ContentTransform =
    (slideInHorizontally(tween(260, easing = FastOutSlowInEasing)) { -it / 10 } +
        fadeIn(tween(180))) togetherWith
        (slideOutHorizontally(tween(260, easing = FastOutSlowInEasing)) { it / 4 } +
            fadeOut(tween(200)))

/** Shows the view model's screen with Navigation 3 and full edge-aware predictive-back motion. */
@Composable
fun TvFreedomNav(vm: TvFreedomViewModel) {
    val s = vm.state
    val hasTv = s.info != null
    val onboarded = vm.settings.onboarded
    val desired = remember(s.screen, s.busy, hasTv, onboarded) {
        backStackFor(s.screen, s.busy, hasTv, onboarded)
    }
    val backStack = remember { mutableStateListOf<Screen>().apply { addAll(desired) } }
    if (backStack.size != desired.size || backStack.indices.any { backStack[it] != desired[it] }) {
        backStack.clear()
        backStack.addAll(desired)
    }
    val onBack: () -> Unit = {
        if (s.screen == Screen.TV) vm.disconnect()
        else backStack.getOrNull(backStack.size - 2)?.let(vm::go)
    }
    val decoratedEntries = rememberDecoratedNavEntries(
        backStack = backStack,
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator(),
        ),
        entryProvider = entryProvider {
            entry<Screen> { screen ->
                when (screen) {
                    Screen.SETUP -> SetupScreen(vm)
                    Screen.CONNECT -> ConnectScreen(vm)
                    Screen.TV -> TvScreen(vm)
                    Screen.PLAN -> PlanScreen(vm)
                    Screen.RUN -> RunScreen(vm)
                    Screen.RESTORE -> RestoreScreen(vm)
                    Screen.SETTINGS -> SettingsScreen(vm)
                    Screen.HOME -> HomeScreen(vm)
                    Screen.DESIGNS -> DesignsScreen(vm)
                    Screen.DESIGN_PREVIEW -> A2uiFullPreviewScreen(vm)
                    Screen.CUSTOMIZE_DESIGN -> A2uiCustomizerScreen(vm)
                    Screen.MONITOR -> MonitorScreen(vm)
                    Screen.APPS -> AppsScreen(vm)
                    Screen.REMOTE -> RemoteScreen(vm)
                    Screen.FILES -> FilesScreen(vm)
                    Screen.TWEAKS -> TweaksScreen(vm)
                    Screen.SHELL -> ShellScreen(vm)
                    Screen.ACCESS -> AccessScreen(vm)
                    Screen.CHANGELOG -> ChangelogScreen(vm)
                }
            }
        },
    )
    val sceneState = rememberSceneState(
        entries = decoratedEntries,
        sceneStrategies = listOf(SinglePaneSceneStrategy()),
        onBack = onBack,
    )
    val backEventState = rememberNavigationEventState(sceneState)
    val idleNavEventState = rememberNavigationEventState(sceneState)
    NavigationBackHandler(sceneState, backEventState, onBackCompleted = onBack)
    val isEdgeSwipe =
        (backEventState.transitionState as? NavigationEventTransitionState.InProgress)
            ?.latestEvent
            ?.swipeEdge
            ?.let { it != NavigationEvent.EDGE_NONE } == true
    NavDisplay(
        sceneState = sceneState,
        navigationEventState = if (isEdgeSwipe) backEventState else idleNavEventState,
        transitionSpec = {
            (slideInHorizontally(tween(260, easing = FastOutSlowInEasing)) { it / 4 } +
                fadeIn(tween(200))) togetherWith
                (slideOutHorizontally(tween(260, easing = FastOutSlowInEasing)) { -it / 10 } +
                    fadeOut(tween(180)))
        },
        popTransitionSpec = { tvFreedomPopTransition() },
        predictivePopTransitionSpec = { tvFreedomPopTransition() },
    )
}

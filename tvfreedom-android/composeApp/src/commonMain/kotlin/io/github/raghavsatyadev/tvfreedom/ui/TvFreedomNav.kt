package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.scene.NavigationBackHandler
import androidx.navigation3.scene.SinglePaneSceneStrategy
import androidx.navigation3.scene.rememberNavigationEventState
import androidx.navigation3.scene.rememberSceneState
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import androidx.navigation3.ui.NavDisplay
import io.github.raghavsatyadev.tvfreedom.design.Looks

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

/**
 * The full preview and the customizer grow out of the design thumbnail they were opened from and
 * shrink back into it,
 * for the back arrow, the Back key and the edge swipe alike. The scenes themselves hold still: all
 * the moving happens in the shared bounds (see [sharedContainer]).
 */
private fun containerTransition(): ContentTransform =
    EnterTransition.None togetherWith fadeOut(tween(400), targetAlpha = 1f)

/** The container of the design the preview was opened with, fixed for the life of the screen. */
private fun openedDesignKey(designs: DesignsUi): String =
    designContainerKey((designs.picked ?: designs.allDesigns.ifEmpty { Looks.ALL }.first()).name)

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
            entry<Screen>(
                metadata = { screen ->
                    if (screen == Screen.DESIGN_PREVIEW || screen == Screen.CUSTOMIZE_DESIGN) growsFromCard
                    else emptyMap()
                },
            ) { screen ->
                CompositionLocalProvider(LocalEntryVisibilityScope provides LocalNavAnimatedContentScope.current) {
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
                        Screen.DESIGN_PREVIEW -> {
                            val container = remember { openedDesignKey(vm.state.designs) }
                            Box(Modifier.sharedContainer(container, fullScreen = true)) { A2uiFullPreviewScreen(vm) }
                        }
                        Screen.CUSTOMIZE_DESIGN -> {
                            val container = remember { openedDesignKey(vm.state.designs) }
                            Box(Modifier.sharedContainer(container, fullScreen = true)) { A2uiCustomizerScreen(vm) }
                        }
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
            }
        },
    )
    val sceneState = rememberSceneState(
        entries = decoratedEntries,
        sceneStrategies = listOf(SinglePaneSceneStrategy()),
        onBack = onBack,
    )
    val backEventState = rememberNavigationEventState(sceneState)
    NavigationBackHandler(sceneState, backEventState, onBackCompleted = onBack)
    // One state object for every back (edge swipe, back key, in-app button):
    // swapping it mid-gesture stops the screen following the finger.
    // Predictive back keeps the shared bounds: the preview shrinks back into its thumbnail under the finger.
    SharedTransitionLayout {
        CompositionLocalProvider(LocalSharedTransitionScope provides this) {
            NavDisplay(
                sceneState = sceneState,
                navigationEventState = backEventState,
                transitionSpec = {
                    if (targetState.grows()) containerTransition()
                    else
                        (slideInHorizontally(tween(260, easing = FastOutSlowInEasing)) { it / 4 } +
                            fadeIn(tween(200))) togetherWith
                            (slideOutHorizontally(tween(260, easing = FastOutSlowInEasing)) { -it / 10 } +
                                fadeOut(tween(180)))
                },
                popTransitionSpec = { if (initialState.grows()) containerTransition() else tvFreedomPopTransition() },
                predictivePopTransitionSpec = {
                    if (initialState.grows()) containerTransition() else tvFreedomPopTransition()
                },
            )
        }
    }
}

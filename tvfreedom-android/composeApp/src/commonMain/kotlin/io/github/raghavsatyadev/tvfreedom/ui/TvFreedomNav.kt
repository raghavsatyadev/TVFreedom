package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SharedTransitionLayout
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
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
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

/**
 * The screen back leads to from [screen], or null where back leaves the app.
 * Matches each page's back arrow, so the system back and the arrow agree. The changelog goes back to
 * the hub when it grew out of the hub's update card ([origins]), else to Settings.
 */
internal fun backTarget(
    screen: Screen,
    hasTv: Boolean,
    onboarded: Boolean,
    origins: Map<Screen, ContainerOrigin> = emptyMap(),
): Screen? = when (screen) {
    Screen.CONNECT -> null
    Screen.SETUP -> Screen.SETTINGS.takeIf { onboarded }
    Screen.CHANGELOG -> if (hasTv && Screen.CHANGELOG in origins) Screen.TV else Screen.SETTINGS
    Screen.TV -> Screen.CONNECT
    Screen.HOME -> Screen.PLAN
    Screen.DESIGN_PREVIEW, Screen.CUSTOMIZE_DESIGN -> Screen.DESIGNS
    else -> if (hasTv) Screen.TV else Screen.CONNECT
}

/** The back stack for [current]: its chain of back targets, oldest first. While a job runs it is just [current]. */
internal fun backStackFor(
    current: Screen,
    busy: Boolean,
    hasTv: Boolean,
    onboarded: Boolean,
    origins: Map<Screen, ContainerOrigin> = emptyMap(),
): List<Screen> {
    if (busy) return listOf(current)
    val stack = ArrayDeque(listOf(current))
    var next = backTarget(current, hasTv, onboarded, origins)
    while (next != null && next !in stack) {
        stack.addFirst(next)
        next = backTarget(next, hasTv, onboarded, origins)
    }
    return stack
}

private const val SLIDE_DURATION = 350
private const val SLIDE_FADE_IN = 220
private const val SLIDE_FADE_IN_DELAY = 50
private const val SLIDE_FADE_OUT = 150
private const val HOLD_FADE_DURATION = 80

/**
 * Screen-to-screen motion runs on fixed-length M3 emphasized tweens, not springs: the predictive edge
 * swipe seeks the pop transition under the finger, and only a duration-based spec scrubs cleanly.
 */
private val SlideSpec = tween<IntOffset>(SLIDE_DURATION, easing = Emphasized)
private val SlideFadeIn = fadeIn(tween(SLIDE_FADE_IN, delayMillis = SLIDE_FADE_IN_DELAY))
private val SlideFadeOut = fadeOut(tween(SLIDE_FADE_OUT))
// A fresh ContentTransform each time: NavDisplay may set its z-index.
private fun noMotion(): ContentTransform = EnterTransition.None togetherWith ExitTransition.None

/** Forward: the new screen slides in a quarter from the end while the old one drifts back and fades. */
private fun tvFreedomPushTransition(animate: Boolean): ContentTransform =
    if (!animate) noMotion()
    else (slideInHorizontally(SlideSpec) { it / 4 } + SlideFadeIn) togetherWith
        (slideOutHorizontally(SlideSpec) { -it / 10 } + SlideFadeOut)

/**
 * The push in reverse, shared by in-app back, hardware Back and the predictive edge swipe so all three
 * move on the exact same tweens (the swipe scrubs it under the finger).
 */
private fun tvFreedomPopTransition(animate: Boolean): ContentTransform =
    if (!animate) noMotion()
    else (slideInHorizontally(SlideSpec) { -it / 10 } + SlideFadeIn) togetherWith
        (slideOutHorizontally(SlideSpec) { it / 4 } + SlideFadeOut)

/**
 * A screen opened from a card grows out of it and shrinks back into it, for the back arrow, the Back
 * key and the edge swipe alike. The scenes hold still and all the moving happens in the shared bounds
 * (see [sharedContainer]): the new scene is in from the first frame (0.99 alpha keeps it in the seekable
 * transition) and the old one stays put, fading only in the last frames once the bounds have landed.
 */
private fun containerTransition(animate: Boolean): ContentTransform =
    if (!animate) noMotion()
    else fadeIn(tween(CONTAINER_DURATION), initialAlpha = 0.99f) togetherWith
        fadeOut(tween(HOLD_FADE_DURATION, delayMillis = CONTAINER_DURATION - HOLD_FADE_DURATION))

/** Shows the view model's screen with Navigation 3 and full edge-aware predictive-back motion. */
@Composable
fun TvFreedomNav(vm: TvFreedomViewModel) {
    val s = vm.state
    val hasTv = s.info != null
    val onboarded = vm.settings.onboarded
    val animate = animationsEnabled()
    val desired = remember(s.screen, s.busy, hasTv, onboarded, s.containerOrigins) {
        backStackFor(s.screen, s.busy, hasTv, onboarded, s.containerOrigins)
    }
    val backStack = remember { mutableStateListOf<Screen>().apply { addAll(desired) } }
    androidx.compose.runtime.SideEffect {
        if (backStack.size != desired.size || backStack.indices.any { backStack[it] != desired[it] }) {
            backStack.clear()
            backStack.addAll(desired)
        }
    }
    val onBack: () -> Unit = {
        if (s.screen == Screen.TV) vm.disconnect()
        else backStack.getOrNull(backStack.size - 2)?.let(vm::go)
    }
    // The scene state is built inside SharedTransitionLayout and handed its scope, so Nav3 keeps the
    // shared bounds in step with the scene change: a screen opened from a card or row grows from (and
    // shrinks back into) it for push, pop and the predictive edge swipe alike.
    SharedTransitionLayout {
        val decoratedEntries = rememberDecoratedNavEntries(
            backStack = backStack,
            entryDecorators = listOf(
                rememberSaveableStateHolderNavEntryDecorator(),
                rememberViewModelStoreNavEntryDecorator(),
            ),
            entryProvider = entryProvider {
                entry<Screen>(
                    // Origins only change on a forward open of their own screen (see settleOrigins), so
                    // this and the entry's pinned origin below always agree.
                    metadata = { screen -> if (vm.state.originOf(screen) != null) growsFromCard else emptyMap() },
                ) { screen ->
                    // Pinned for the life of the entry: it shrinks back into the card it grew out of.
                    val origin = remember { vm.state.originOf(screen) }
                    CompositionLocalProvider(LocalEntryVisibilityScope provides LocalNavAnimatedContentScope.current) {
                        val container = origin?.let {
                            Modifier.sharedContainer(it.key, fullScreen = true, cardCorner = it.cornerDp.dp)
                        } ?: Modifier
                        Box(container) { NavScreen(screen, vm) }
                    }
                }
            },
        )
        val sceneState = rememberSceneState(
            entries = decoratedEntries,
            sceneStrategies = listOf(SinglePaneSceneStrategy()),
            sharedTransitionScope = this,
            onBack = onBack,
        )
        val backEventState = rememberNavigationEventState(sceneState)
        NavigationBackHandler(sceneState, backEventState, onBackCompleted = onBack)
        // One state object for every back (edge swipe, back key, in-app button):
        // swapping it mid-gesture stops the screen following the finger.
        CompositionLocalProvider(LocalSharedTransitionScope provides this) {
            NavDisplay(
                sceneState = sceneState,
                navigationEventState = backEventState,
                transitionSpec = {
                    if (targetState.grows()) containerTransition(animate) else tvFreedomPushTransition(animate)
                },
                popTransitionSpec = {
                    if (initialState.grows()) containerTransition(animate) else tvFreedomPopTransition(animate)
                },
                predictivePopTransitionSpec = {
                    if (initialState.grows()) containerTransition(animate) else tvFreedomPopTransition(animate)
                },
            )
        }
    }
}

/** The page for [screen]. */
@Composable
private fun NavScreen(screen: Screen, vm: TvFreedomViewModel) {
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

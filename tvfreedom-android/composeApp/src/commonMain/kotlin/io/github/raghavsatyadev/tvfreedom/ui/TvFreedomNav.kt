@file:OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class)

package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import io.github.raghavsatyadev.appkit.motion.animationsEnabled
import io.github.raghavsatyadev.appkit.nav.AppNavTransitions
import io.github.raghavsatyadev.appkit.nav.CONTAINER_DURATION
import io.github.raghavsatyadev.appkit.nav.LocalSharedTransitionScope
import io.github.raghavsatyadev.appkit.nav.ProvideNavVisibility
import io.github.raghavsatyadev.appkit.nav.sharedContainer

/** Optional callback for screens reachable from multiple parents (Settings, Changelog) to pop one step. */
@Suppress("CompositionLocalAllowlist")
internal val LocalNavBack = staticCompositionLocalOf<(() -> Unit)?> { null }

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

/** The logical back chain for [current], oldest first (used by [settleOrigins] to prune stale card origins). */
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

private fun String?.toScreenOrNull(): Screen? =
    this?.let { route -> Screen.entries.firstOrNull { it.name == route } }

private fun NavHostController.hasInBackStack(target: Screen): Boolean =
    runCatching { getBackStackEntry(target.name) }.isSuccess

/**
 * Pure Android `androidx.navigation:navigation-compose:2.10.2` host with native `SeekableTransitionState`
 * predictive back, zero-hack `SharedTransitionLayout` container morphs (`containerPopEnter = EnterTransition.None`),
 * automatic system back-to-home at root (`currentBackStack.size == 1`), and conditional busy-lock back guard.
 */
@Composable
fun TvFreedomNav(vm: TvFreedomViewModel) {
    val s = vm.state
    val animate = animationsEnabled()
    val startScreen = remember { s.screen }
    val navController = rememberNavController()
    var syncedScreen by remember { mutableStateOf(startScreen) }

    // 1. VM -> NavHostController (forward opens, explicit back actions, first-run completion, disconnect).
    LaunchedEffect(s.screen) {
        if (s.screen == syncedScreen) return@LaunchedEffect
        syncedScreen = s.screen
        val currentRoute = navController.currentDestination?.route
        if (currentRoute == s.screen.name) return@LaunchedEffect

        if (navController.hasInBackStack(s.screen)) {
            navController.popBackStack(s.screen.name, inclusive = false)
            return@LaunchedEffect
        }

        when {
            s.screen == Screen.CONNECT -> {
                navController.navigate(Screen.CONNECT.name) {
                    popUpTo(0) { inclusive = true }
                    launchSingleTop = true
                }
            }
            s.screen == Screen.TV && !navController.hasInBackStack(Screen.CONNECT) -> {
                navController.navigate(Screen.CONNECT.name) {
                    popUpTo(0) { inclusive = true }
                }
                navController.navigate(Screen.TV.name) { launchSingleTop = true }
            }
            s.screen == Screen.RUN && navController.hasInBackStack(Screen.TV) -> {
                navController.navigate(Screen.RUN.name) {
                    popUpTo(Screen.TV.name) { inclusive = false }
                    launchSingleTop = true
                }
            }
            s.screen == Screen.CUSTOMIZE_DESIGN && currentRoute == Screen.DESIGN_PREVIEW.name &&
                navController.hasInBackStack(Screen.DESIGNS) -> {
                navController.navigate(Screen.CUSTOMIZE_DESIGN.name) {
                    popUpTo(Screen.DESIGNS.name) { inclusive = false }
                    launchSingleTop = true
                }
            }
            else -> {
                navController.navigate(s.screen.name) { launchSingleTop = true }
            }
        }
    }

    // 2. NavHostController -> VM when system Back or predictive-back swipe commits a pop.
    val currentEntry by navController.currentBackStackEntryAsState()
    val navScreen = currentEntry?.destination?.route.toScreenOrNull()
    LaunchedEffect(navScreen) {
        if (navScreen != null && navScreen != s.screen && s.screen == syncedScreen) {
            val prevScreen = s.screen
            syncedScreen = navScreen
            if (prevScreen == Screen.CUSTOMIZE_DESIGN) {
                vm.customizerRawJson = null
            }
            if (prevScreen == Screen.TV && navScreen == Screen.CONNECT) {
                vm.disconnect()
            } else {
                vm.go(navScreen)
            }
        }
    }

    val popBack: () -> Unit = remember(navController) {
        {
            if (!vm.state.busy && navController.previousBackStackEntry != null) {
                navController.popBackStack()
            }
        }
    }

    fun grows(route: String?): Boolean =
        route.toScreenOrNull()?.let { vm.state.originOf(it) != null } == true

    SharedTransitionLayout {
        CompositionLocalProvider(
            LocalSharedTransitionScope provides this,
            LocalNavBack provides popBack,
        ) {
            NavHost(
                navController = navController,
                startDestination = startScreen.name,
                modifier = Modifier.fillMaxSize(),
                enterTransition = {
                    if (grows(targetState.destination.route)) AppNavTransitions.containerEnter(animate)
                    else AppNavTransitions.pushEnter(animate)
                },
                exitTransition = {
                    if (grows(targetState.destination.route)) AppNavTransitions.containerExit(CONTAINER_DURATION, animate)
                    else AppNavTransitions.pushExit(animate)
                },
                popEnterTransition = {
                    if (grows(initialState.destination.route)) AppNavTransitions.containerPopEnter
                    else AppNavTransitions.popEnter(animate)
                },
                popExitTransition = {
                    if (grows(initialState.destination.route)) AppNavTransitions.containerPopExit(CONTAINER_DURATION, animate)
                    else AppNavTransitions.popExit(animate)
                },
                predictivePopEnterTransition = {
                    if (grows(initialState.destination.route)) AppNavTransitions.containerPopEnter
                    else AppNavTransitions.predictivePopEnter(animate)
                },
                predictivePopExitTransition = {
                    if (grows(initialState.destination.route)) AppNavTransitions.containerPopExit(CONTAINER_DURATION, animate)
                    else AppNavTransitions.predictivePopExit(animate)
                },
            ) {
                Screen.entries.forEach { screen ->
                    composable(route = screen.name) {
                        val origin = remember { vm.state.originOf(screen) }
                        ProvideNavVisibility(this) {
                            val container = origin?.let {
                                Modifier.sharedContainer(
                                    key = it.key,
                                    fullScreen = true,
                                    cardCorner = it.cornerDp.dp,
                                    backdrop = MaterialTheme.colorScheme.surface,
                                )
                            } ?: Modifier
                            Box(container.fillMaxSize()) {
                                NavScreen(screen, vm)
                            }
                        }
                    }
                }
            }

            // Conditional busy-lock composed after NavHost so active ADB jobs block accidental back exits
            // without clearing or rebuilding the navigation back stack.
            NavigationBackHandler(
                state = rememberNavigationEventState(NavigationEventInfo.None),
                isBackEnabled = s.busy,
                onBackCompleted = {},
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

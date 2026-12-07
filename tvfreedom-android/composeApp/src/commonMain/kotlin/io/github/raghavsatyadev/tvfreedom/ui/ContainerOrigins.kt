package io.github.raghavsatyadev.tvfreedom.ui

import io.github.raghavsatyadev.tvfreedom.design.Looks

/**
 * Opens [target] growing out of the card or row [origin] (null: no card, the screen slides in).
 * [open] may run as a job that switches screen later; the origin waits in [UiState.pendingOrigin]
 * until then, and is dropped if the open never reaches [target].
 */
fun TvFreedomViewModel.openFrom(target: Screen, origin: ContainerOrigin?, open: TvFreedomViewModel.() -> Unit) {
    update { copy(pendingOrigin = origin?.let { target to it }) }
    open()
    if (!state.busy && state.pendingOrigin != null) update { copy(pendingOrigin = null) }
}

/** The container of the design the preview was opened with, fixed for the life of the screen. */
private fun openedDesignKey(designs: DesignsUi): String =
    designContainerKey((designs.picked ?: designs.allDesigns.ifEmpty { Looks.ALL }.first()).name)

/** The card [screen] grows out of, or null where it slides in. Read once per entry, at its first frame. */
internal fun UiState.originOf(screen: Screen): ContainerOrigin? = when (screen) {
    // The design thumbnails are 16 dp cards (the list view's 10 dp ones land close enough).
    Screen.DESIGN_PREVIEW, Screen.CUSTOMIZE_DESIGN -> ContainerOrigin(openedDesignKey(designs), 16f)
    else -> containerOrigins[screen]
}

/**
 * Keeps [UiState.containerOrigins] in step with a state change from [prev]. Only a forward open
 * touches the target's origin: set from the pending card, else removed, so a screen opened another
 * way (the Settings gear, a manual connect) slides. A back step keeps every origin still on the back
 * stack plus the screen being left, which is still shrinking into its card. Origins of screens left
 * earlier (and, on disconnect, the old TV's hub cards) are dropped.
 */
internal fun UiState.settleOrigins(prev: UiState, onboarded: Boolean): UiState {
    val pending = pendingOrigin
    if (screen == prev.screen) {
        // A job that never reached its screen leaves no card waiting.
        return if (pending != null && prev.busy && !busy) copy(pendingOrigin = null) else this
    }
    val kept = backStackFor(screen, busy = false, hasTv = info != null, onboarded, containerOrigins)
        .toSet() + prev.screen
    val isBack = screen in backStackFor(prev.screen, busy = false, hasTv = prev.info != null, onboarded, prev.containerOrigins)
    val origins = containerOrigins.filterKeys { it in kept }.let {
        when {
            pending != null && pending.first == screen -> it + (screen to pending.second)
            isBack -> it
            else -> it - screen
        }
    }
    return copy(containerOrigins = origins, pendingOrigin = null)
}

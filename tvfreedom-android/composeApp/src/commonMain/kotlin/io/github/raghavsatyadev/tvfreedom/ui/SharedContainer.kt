package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigation3.scene.Scene

/** The [SharedTransitionScope] around the nav host, or null outside it (previews). */
// The design card and the preview screen sit several layers below the nav host; a parameter would
// have to pass through every screen in between.
@Suppress("CompositionLocalAllowlist")
internal val LocalSharedTransitionScope = staticCompositionLocalOf<SharedTransitionScope?> { null }

/** The visibility scope of the nav entry this content is in, or null outside the nav host. */
@Suppress("CompositionLocalAllowlist")
internal val LocalEntryVisibilityScope = staticCompositionLocalOf<AnimatedVisibilityScope?> { null }

private const val GROWS = "tvfreedom.containerTransform"

/** Entry metadata: a screen that grows out of the card that opened it. */
internal val growsFromCard: Map<String, Any> = mapOf(GROWS to true)

/** True for a single-pane scene whose screen grows out of a card (its own shared bounds do the moving). */
internal fun Scene<*>.grows(): Boolean = entries.size == 1 && entries.single().metadata[GROWS] == true

/** The container of design [name]: its thumbnail on the designs list, its full preview and its customizer. */
internal fun designContainerKey(name: String): String = "design-$name"

private const val DURATION = 400
private val Emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)

/**
 * A container transform: the design thumbnail and the preview screen mark their containers with the
 * same [key], and the screen grows out of the thumbnail. Back plays the same motion in reverse, for
 * the back arrow, the Back key and the edge swipe alike (NavDisplay seeks it under the finger).
 *
 * Each side keeps its own final layout, clipped by the moving bounds, so content never reflows
 * mid-flight. The [fullScreen] side rounds its corners from [cardCorner] to square as it opens.
 * Does nothing outside the nav host or with animations off.
 */
@Composable
internal fun Modifier.sharedContainer(
    key: String,
    fullScreen: Boolean = false,
    cardCorner: Dp = 16.dp,
): Modifier {
    val transition = LocalSharedTransitionScope.current ?: return this
    val visibility = LocalEntryVisibilityScope.current ?: return this
    if (!animationsEnabled()) return this
    // The screen stays opaque while it shrinks and fades only at the end, where the card fades
    // back in; on open the card fades out fast and the screen fades in.
    val enter = if (fullScreen) fadeIn(tween(150)) else fadeIn(tween(90, delayMillis = 240))
    val exit = if (fullScreen) fadeOut(tween(90, delayMillis = 240)) else fadeOut(tween(90))
    val corner by
        visibility.transition.animateDp(
            transitionSpec = { tween(DURATION, easing = Emphasized) },
            label = "container corner",
        ) {
            if (fullScreen && it == EnterExitState.Visible) 0.dp else cardCorner
        }
    val shape = RoundedCornerShape(corner)
    val backdrop = MaterialTheme.colorScheme.surface
    return with(transition) {
        this@sharedContainer.sharedBounds(
            sharedContentState = rememberSharedContentState(key = key),
            animatedVisibilityScope = visibility,
            enter = enter,
            exit = exit,
            boundsTransform = BoundsTransform { _, _ -> tween(DURATION, easing = Emphasized) },
            resizeMode =
                SharedTransitionScope.ResizeMode.scaleToBounds(ContentScale.FillWidth, Alignment.TopCenter),
            clipInOverlayDuringTransition = OverlayClip(shape),
        )
            .skipToLookaheadSize()
            // A screen shrinking into its card stays an opaque, crisply rounded surface the whole
            // way, so the list behind never shows through and nothing inside draws past its corners.
            .then(if (fullScreen) Modifier.clip(shape).background(backdrop) else Modifier)
    }
}

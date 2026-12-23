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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigation3.scene.Scene
import io.github.raghavsatyadev.appkit.nav3.rememberSeekableSharedContentState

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

/** Length of every container transform, in ms; the nav host's hold fade ends exactly with it. */
internal const val CONTAINER_DURATION = 400

/** M3 emphasized easing, shared by the container transform and the screen slide. */
internal val Emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)

/**
 * The card or row a screen was opened from: its shared container [key] and its corner radius, so the
 * screen grows out of that exact card and shrinks back into it.
 */
data class ContainerOrigin(val key: String, val cornerDp: Float)

// One key per source composable: the hub shows the Monitor, Remote, Apps and Files targets twice
// (a card or quick button plus a tool row), and two live containers may never share a key.
internal const val HUB_VITALS_KEY = "hub-vitals"
internal const val HUB_UPDATE_KEY = "hub-update"
internal const val HUB_QUICK_REMOTE_KEY = "hub-quick-remote"
internal const val HUB_QUICK_APPS_KEY = "hub-quick-apps"
internal const val HUB_QUICK_FILES_KEY = "hub-quick-files"

/** The hub's tool row that opens [screen]. */
internal fun hubRowKey(screen: Screen): String = "hub-row-${screen.name}"

/** A saved TV's row on the connect screen, which the TV hub grows out of. */
internal fun savedTvContainerKey(id: String): String = "saved-tv-$id"

/** Corner radii of the source shapes: extraLarge card, large card, 52 dp pill, segmented row (average). */
internal const val VITALS_CORNER = 28f
internal const val UPDATE_CORNER = 16f
internal const val PILL_CORNER = 26f
internal const val ROW_CORNER = 12f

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
            transitionSpec = { tween(CONTAINER_DURATION, easing = Emphasized) },
            label = "container corner",
        ) {
            if (fullScreen && it == EnterExitState.Visible) 0.dp else cardCorner
        }
    // Not `shape`: inside graphicsLayer that name is GraphicsLayerScope.shape and would shadow it.
    val containerShape = RoundedCornerShape(corner)
    val backdrop = MaterialTheme.colorScheme.surface
    return with(transition) {
        val content = rememberSeekableSharedContentState(key = key)
        this@sharedContainer.sharedBounds(
            sharedContentState = content,
            animatedVisibilityScope = visibility,
            enter = enter,
            exit = exit,
            boundsTransform = BoundsTransform { _, _ -> tween(CONTAINER_DURATION, easing = Emphasized) },
            resizeMode =
                SharedTransitionScope.ResizeMode.scaleToBounds(ContentScale.FillWidth, Alignment.TopCenter),
            clipInOverlayDuringTransition = OverlayClip(containerShape),
        )
            .skipToLookaheadSize()
            // A screen shrinking into its card stays an opaque, crisply rounded surface the whole
            // way, so the list behind never shows through and nothing inside draws past its corners.
            // Clips only while matched and rounded: a grown screen that slides away under a plain push
            // (Settings over the hub) keeps its square corners. Read in the layer phase, not composition.
            .then(
                if (fullScreen) {
                    Modifier.graphicsLayer {
                        val shouldClip = content.isMatchFound && corner > 0.dp
                        shape = containerShape
                        clip = shouldClip
                    }.background(backdrop)
                } else {
                    Modifier
                },
            )
    }
}

/**
 * The source side of a container transform: always tags this card or row with [origin]. The shared
 * bounds must already be placed before an open's first frame, or the screen starts full size instead
 * of growing out of the card; an unmatched source is skipped by sharedBounds, and every key is unique.
 */
@Composable
internal fun Modifier.containerSource(origin: ContainerOrigin): Modifier =
    sharedContainer(origin.key, cardCorner = origin.cornerDp.dp)

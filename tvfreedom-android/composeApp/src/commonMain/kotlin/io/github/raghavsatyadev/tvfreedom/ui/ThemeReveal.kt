package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import kotlin.math.hypot
import kotlin.math.max
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** The [ThemeReveal] of the enclosing [ThemeRevealHost], or null outside one (previews). */
@Suppress("CompositionLocalAllowlist")
val LocalThemeReveal = staticCompositionLocalOf<ThemeReveal?> { null }

/**
 * Changes the theme behind a still of the old frame, then uncovers the new theme with a circle
 * that grows from where the user tapped. Every frame is recorded into [layer], so a still is ready
 * the moment a change starts.
 */
@Stable
class ThemeReveal
internal constructor(
    private val scope: CoroutineScope,
    private val layer: GraphicsLayer,
    private val themeKey: () -> Any,
) {
    private var still by mutableStateOf<ImageBitmap?>(null)
    private var origin by mutableStateOf(Offset.Zero)
    private val progress = Animatable(0f)
    private var job: Job? = null

    /** Where the host sits in its window: triggers report window positions, so a control in a
     * sheet or popup still marks the right spot. */
    internal var hostOffset = Offset.Zero

    /** The theme now on screen, to compare with the one a change will show. */
    val currentKey: Any
        get() = themeKey()

    /**
     * Takes a still of the screen, runs [change], and once the new theme is on screen uncovers it
     * from [center] (window coordinates). A change that never reaches the screen drops the still
     * after a short wait.
     */
    fun start(center: Offset, change: () -> Unit) {
        job?.cancel()
        job = scope.launch {
            val before = themeKey()
            val image = runCatching { layer.toImageBitmap() }.getOrNull()
            if (image == null) {
                change()
                return@launch
            }
            origin = center - hostOffset
            progress.snapTo(0f)
            still = image
            try {
                change()
                val shown = withTimeoutOrNull(THEME_WAIT_MILLIS) {
                    snapshotFlow { themeKey() }.first { it != before }
                }
                if (shown != null) {
                    progress.animateTo(1f, tween(REVEAL_DURATION_MILLIS, easing = RevealEasing))
                }
            } finally {
                still = null
            }
        }
    }

    internal fun DrawScope.drawStill() {
        val image = still ?: return
        // The circle reaches the farthest corner when the reveal ends.
        val farthest = max(
            max(hypot(origin.x, origin.y), hypot(size.width - origin.x, origin.y)),
            max(
                hypot(origin.x, size.height - origin.y),
                hypot(size.width - origin.x, size.height - origin.y),
            ),
        )
        val hole = Path().apply { addOval(Rect(origin, farthest * progress.value)) }
        clipPath(hole, ClipOp.Difference) { drawImage(image) }
    }

    private companion object {
        const val THEME_WAIT_MILLIS = 1_000L

        /** A timed curve with a soft start, so the eye can follow the circle. */
        const val REVEAL_DURATION_MILLIS = 520
        val RevealEasing = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)
    }
}

/**
 * Draws [content] and, during a theme change, the still of the old frame on top. Put it at the
 * app root, inside the theme; [themeKey] is whatever changes when the colours do (dark or light).
 */
@Composable
fun ThemeRevealHost(themeKey: Any, content: @Composable () -> Unit) {
    val scope = rememberCoroutineScope()
    val layer = rememberGraphicsLayer()
    val key by rememberUpdatedState(themeKey)
    val reveal = remember(scope, layer) { ThemeReveal(scope, layer) { key } }
    CompositionLocalProvider(LocalThemeReveal provides reveal) {
        Box(
            modifier = Modifier.onGloballyPositioned { reveal.hostOffset = it.positionInWindow() }.drawWithContent {
                layer.record { this@drawWithContent.drawContent() }
                drawLayer(layer)
                with(reveal) { drawStill() }
            }
        ) {
            content()
        }
    }
}

/**
 * Starts a theme change from the control it is attached to. Put [modifier] on the theme button or
 * row; call [run] with the theme key the change will show and the change itself.
 */
@Stable
class ThemeRevealTrigger internal constructor(
    private val reveal: ThemeReveal?,
    private val animate: Boolean,
) {
    private var center = Offset.Zero
    private var topLeft = Offset.Zero
    private var press: Offset? = null

    /** Marks the control: the circle starts where it was pressed, or at its centre for keys. */
    val modifier: Modifier =
        Modifier.onGloballyPositioned {
            topLeft = it.positionInWindow()
            center = it.boundsInWindow().center
        }
        .pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    if (event.type == PointerEventType.Press) {
                        press = topLeft + event.changes.first().position
                    }
                }
            }
        }

    /**
     * Runs [change] behind a circle from this control. Switches at once outside a host, with
     * animations off (reduced motion, animator scale 0), or when [targetKey] matches the theme on
     * screen (dark to "follow device" on a dark device): there is nothing to reveal then.
     */
    fun run(targetKey: Any, change: () -> Unit) {
        val from = press ?: center
        press = null
        if (reveal == null || !animate || reveal.currentKey == targetKey) change()
        else reveal.start(from, change)
    }
}

/** A [ThemeRevealTrigger] for the nearest [ThemeRevealHost]. */
@Composable
fun rememberThemeRevealTrigger(): ThemeRevealTrigger {
    val reveal = LocalThemeReveal.current
    val scale = rememberCoroutineScope().coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f
    val animate = scale > 0f
    return remember(reveal, animate) { ThemeRevealTrigger(reveal, animate) }
}

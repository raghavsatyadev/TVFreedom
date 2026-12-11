package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.EaseOutSine
import androidx.compose.animation.core.keyframes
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
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.withSaveLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.dp
import kotlin.math.hypot
import kotlin.math.max
import kotlinx.coroutines.CompletableDeferred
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
 * centred on the toggle that was tapped. The circle's edge is a 36dp blurred band, and nothing
 * under it is scaled or faded. The host records into [layer] only when a change asks for a still:
 * on desktop a recorded layer is a fixed picture, so recording every frame would freeze child
 * redraws (tickers, streams) until some input redrew the whole window.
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
    private val layerPaint = Paint()
    private var job: Job? = null
    private var generation = 0L

    /** Set while a change waits for the host to record the next frame into [layer]. Read in draw,
     * so setting it redraws the host. */
    internal var captureRequest by mutableStateOf<CompletableDeferred<Unit>?>(null)

    /** Where the host sits in its window: triggers report window positions, so a control in a
     * sheet or popup still marks the right spot. */
    internal var hostOffset = Offset.Zero

    /** The theme now on screen, to compare with the one a change will show. */
    val currentKey: Any
        get() = themeKey()

    /**
     * Takes a still of the screen, runs [change], and once the new theme is on screen uncovers it
     * from [center] (window coordinates). A change that never reaches the screen drops the still
     * after a short wait. Called again mid-reveal, it drops the running reveal and captures a fresh
     * frame, so a half-masked frame is never baked into the next reveal.
     */
    fun start(center: Offset, change: () -> Unit) {
        val gen = ++generation
        job?.cancel()
        still = null
        captureRequest = null
        job = scope.launch {
            try {
                val before = themeKey()
                val request = CompletableDeferred<Unit>()
                captureRequest = request
                val recorded = withTimeoutOrNull(CAPTURE_WAIT_MILLIS) { request.await() } != null
                captureRequest = null
                val image = if (recorded) runCatching { layer.toImageBitmap() }.getOrNull() else null
                if (image == null) {
                    change()
                    return@launch
                }
                origin = center - hostOffset
                progress.snapTo(0f)
                still = image
                change()
                val shown = withTimeoutOrNull(THEME_WAIT_MILLIS) {
                    snapshotFlow { themeKey() }.first { it != before }
                }
                if (shown != null) {
                    progress.animateTo(1f, RevealSpec)
                }
            } finally {
                // A cancelled job must never clear the state of the reveal that replaced it.
                if (generation == gen) {
                    captureRequest = null
                    still = null
                }
            }
        }
    }

    internal fun DrawScope.drawStill() {
        val image = still ?: return
        val featherPx = REVEAL_FEATHER_DP.toPx()
        // The circle, soft band included, has cleared the farthest corner when the reveal ends.
        val farthest = max(
            max(hypot(origin.x, origin.y), hypot(size.width - origin.x, origin.y)),
            max(
                hypot(origin.x, size.height - origin.y),
                hypot(size.width - origin.x, size.height - origin.y),
            ),
        )
        val totalRadius = farthest + featherPx
        val r = totalRadius * progress.value
        drawContext.canvas.withSaveLayer(Rect(Offset.Zero, size), layerPaint) {
            drawImage(image)
            if (r > 0f) {
                val brush = if (r <= featherPx) {
                    val centerAlpha = (r / featherPx).coerceIn(0f, 1f)
                    Brush.radialGradient(
                        colorStops = arrayOf(
                            0f to Color.Black.copy(alpha = centerAlpha),
                            1f to Color.Transparent,
                        ),
                        center = origin,
                        radius = r,
                    )
                } else {
                    val innerStop = ((r - featherPx) / r).coerceIn(0f, 1f)
                    Brush.radialGradient(
                        colorStops = arrayOf(
                            0f to Color.Black,
                            innerStop to Color.Black,
                            1f to Color.Transparent,
                        ),
                        center = origin,
                        radius = r,
                    )
                }
                drawCircle(
                    brush = brush,
                    radius = r,
                    center = origin,
                    blendMode = BlendMode.DstOut,
                )
            }
        }
    }

    private companion object {
        const val THEME_WAIT_MILLIS = 1_000L
        const val CAPTURE_WAIT_MILLIS = 250L

        /** Width of the blurred band at the circle's edge. */
        val REVEAL_FEATHER_DP = 36.dp

        /** Grow to 10%, ease back to 8%, sweep to the corner: three sine legs, no overshoot. */
        val RevealSpec = keyframes<Float> {
            durationMillis = 1000
            0.10f at 300 using EaseOutSine
            0.08f at 550 using EaseInOutSine
            1f at 1000 using EaseInOutSine
        }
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
                val request = reveal.captureRequest
                if (request != null) {
                    layer.record { this@drawWithContent.drawContent() }
                    drawLayer(layer)
                    request.complete(Unit)
                } else {
                    drawContent()
                }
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

    /** Marks the control: the circle is centred on it. A press position is only a fallback. */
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
     * Runs [change] behind a circle centred on this control. Switches at once, with no reveal,
     * outside a host, with animations off (reduced motion, animator scale 0), or when [targetKey]
     * matches the theme on screen (dark to "follow device" on a dark device).
     */
    fun run(targetKey: Any, change: () -> Unit) {
        val from = if (center != Offset.Zero) center else press ?: Offset.Zero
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

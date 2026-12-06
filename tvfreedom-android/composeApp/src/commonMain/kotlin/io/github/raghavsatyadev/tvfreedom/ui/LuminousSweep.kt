package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

@Composable
internal fun animationsEnabled(): Boolean {
    val scale = rememberCoroutineScope().coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f
    return scale > 0f
}

/** Shifts [this] color's hue ±10–20° toward a warmer/brighter neighbor instead of a chalky tint. */
internal fun Color.hueShiftedLuminance(hueDeltaDegrees: Float = 15f, lightnessLift: Float = 0.10f): Color {
    val maxC = max(red, max(green, blue))
    val minC = min(red, min(green, blue))
    val delta = maxC - minC
    var h = when {
        delta == 0f -> 0f
        maxC == red -> 60f * (((green - blue) / delta) % 6f)
        maxC == green -> 60f * (((blue - red) / delta) + 2f)
        else -> 60f * (((red - green) / delta) + 4f)
    }
    if (h < 0f) h += 360f
    val s = if (maxC == 0f) 0f else (delta / maxC)
    val nh = (h + hueDeltaDegrees + 360f) % 360f
    val ns = (s * 0.88f).coerceIn(0f, 1f)
    val nv = (maxC + lightnessLift).coerceIn(0f, 1f)
    val c = nv * ns
    val x = c * (1f - abs((nh / 60f) % 2f - 1f))
    val m = nv - c
    val (nr, ng, nb) = when {
        nh < 60f -> Triple(c, x, 0f)
        nh < 120f -> Triple(x, c, 0f)
        nh < 180f -> Triple(0f, c, x)
        nh < 240f -> Triple(0f, x, c)
        nh < 300f -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    return Color(
        red = (nr + m).coerceIn(0f, 1f),
        green = (ng + m).coerceIn(0f, 1f),
        blue = (nb + m).coerceIn(0f, 1f),
        alpha = alpha,
    )
}

/**
 * Calm luminous sweep for AI sorting/designing states (no blocking modal spinner; static tinted
 * fallback when animations are disabled or AI is idle/unavailable).
 */
internal fun Modifier.luminousAiSweep(
    active: Boolean,
    seedColor: Color,
    cornerRadius: Dp = 24.dp,
    strokeWidth: Dp = 1.75.dp,
): Modifier = composed {
    val animate = active && animationsEnabled()
    val warm = remember(seedColor) { seedColor.hueShiftedLuminance(16f, 0.12f) }
    val cool = remember(seedColor) { seedColor.hueShiftedLuminance(-14f, 0.05f) }
    val phase = if (animate) {
        val t = rememberInfiniteTransition(label = "tv_ai_sweep")
        val v by t.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(tween(3400, easing = LinearEasing), RepeatMode.Restart),
            label = "tv_ai_phase",
        )
        v
    } else {
        0.5f
    }

    drawWithCache {
        val corner = CornerRadius(cornerRadius.toPx(), cornerRadius.toPx())
        val stroke = Stroke(width = strokeWidth.toPx())
        val washAlpha = if (active) 0.13f else 0.04f
        val borderAlpha = if (active) 0.80f else 0.20f

        onDrawWithContent {
            val dx = cos(phase) * size.width * 0.45f
            val dy = sin(phase) * size.height * 0.45f
            val center = Offset(size.width * 0.5f, size.height * 0.5f)
            val start = Offset(center.x - dx, center.y - dy)
            val end = Offset(center.x + dx, center.y + dy)

            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(seedColor.copy(alpha = washAlpha), warm.copy(alpha = washAlpha * 0.7f), Color.Transparent),
                    start = start,
                    end = end,
                ),
                cornerRadius = corner,
            )
            drawContent()
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(warm.copy(alpha = borderAlpha), seedColor.copy(alpha = borderAlpha * 0.6f), cool.copy(alpha = borderAlpha * 0.3f)),
                    start = start,
                    end = end,
                ),
                cornerRadius = corner,
                style = stroke,
            )
        }
    }
}

/**
 * Subtle low-chroma hue-shifted dusk wash driven by the focused app/category accent color.
 */
internal fun Modifier.focusedDuskWash(accentColor: Color, isLight: Boolean): Modifier = composed {
    val target by animateColorAsState(
        targetValue = accentColor,
        animationSpec = tween(durationMillis = if (animationsEnabled()) 420 else 0),
        label = "tv_focus_wash",
    )
    val warm = remember(target) { target.hueShiftedLuminance(14f, 0.08f) }
    val alphaTop = if (isLight) 0.07f else 0.12f
    val alphaMid = if (isLight) 0.04f else 0.06f

    drawWithCache {
        onDrawBehind {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        warm.copy(alpha = alphaTop),
                        target.copy(alpha = alphaMid),
                        Color.Transparent,
                    ),
                    center = Offset(size.width * 0.25f, size.height * 0.2f),
                    radius = max(size.width, size.height) * 0.85f,
                ),
            )
        }
    }
}

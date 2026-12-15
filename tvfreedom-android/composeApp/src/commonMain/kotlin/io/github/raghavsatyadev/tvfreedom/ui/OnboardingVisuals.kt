package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.onboarding.DeviceLinkGraphic
import io.github.raghavsatyadev.tvfreedom.store.Settings
import kotlin.math.PI
import kotlin.math.sin

@Composable
private fun rememberMotionPhase(durationMillis: Int, label: String): Float {
    if (!animationsEnabled()) return 0.45f
    val transition = rememberInfiniteTransition(label = label)
    val value by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMillis, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "${label}_phase",
    )
    return value
}

/**
 * Animated Android TV visual that adapts to the selected [goal]:
 * - [Settings.OnboardingGoal.SAFE_DEBLOAT]: ad banners fade out as a clean sweep reveals crisp app tiles.
 * - [Settings.OnboardingGoal.CLEAN_LAUNCHER]: minimalist ad-free home screen with animated focus ring.
 * - [Settings.OnboardingGoal.CUSTOM_CONTROL]: package grid with a live security scan beam.
 */
@Composable
fun TvCleanScreenGraphic(
    goal: Settings.OnboardingGoal,
    modifier: Modifier = Modifier,
) {
    val phase = rememberMotionPhase(durationMillis = 3200, label = "tvClean")
    val colors = MaterialTheme.colorScheme
    val bezel = colors.onSurface.copy(alpha = 0.85f)
    val screenBg = colors.surfaceContainerHighest
    val primary = colors.primary
    val tertiary = colors.tertiary
    val error = colors.error
    val tileColor = colors.primaryContainer

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val tvW = (w * 0.72f).coerceAtMost(h * 1.48f)
        val tvH = tvW * 0.56f
        val left = (w - tvW) / 2f
        val top = (h - tvH) / 2f - h * 0.04f

        // Soft ambient glow behind the TV
        val pulse = 0.5f + 0.5f * sin(phase * 2f * PI.toFloat())
        drawRoundRect(
            color = primary.copy(alpha = 0.12f + 0.06f * pulse),
            topLeft = Offset(left - 10f, top - 10f),
            size = Size(tvW + 20f, tvH + 20f),
            cornerRadius = CornerRadius(24f, 24f),
        )

        // TV outer frame + inner screen
        drawRoundRect(
            color = screenBg,
            topLeft = Offset(left, top),
            size = Size(tvW, tvH),
            cornerRadius = CornerRadius(16f, 16f),
        )
        drawRoundRect(
            color = bezel,
            topLeft = Offset(left, top),
            size = Size(tvW, tvH),
            cornerRadius = CornerRadius(16f, 16f),
            style = Stroke(width = 4f),
        )

        // TV stand neck & base
        val standW = tvW * 0.28f
        drawLine(
            color = bezel,
            start = Offset(w / 2f, top + tvH),
            end = Offset(w / 2f, top + tvH + tvH * 0.12f),
            strokeWidth = 5f,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = bezel,
            start = Offset(w / 2f - standW / 2f, top + tvH + tvH * 0.13f),
            end = Offset(w / 2f + standW / 2f, top + tvH + tvH * 0.13f),
            strokeWidth = 5f,
            cap = StrokeCap.Round,
        )

        val pad = tvW * 0.07f
        val innerW = tvW - pad * 2f
        val innerH = tvH - pad * 2f
        val innerLeft = left + pad
        val innerTop = top + pad

        when (goal) {
            Settings.OnboardingGoal.SAFE_DEBLOAT -> {
                // Top ad banner dissolves as sweep passes across the screen
                val sweepX = innerLeft + innerW * phase
                val adAlpha = (1f - phase * 1.4f).coerceIn(0.08f, 0.72f)
                drawRoundRect(
                    color = error.copy(alpha = adAlpha),
                    topLeft = Offset(innerLeft, innerTop),
                    size = Size(innerW, innerH * 0.30f),
                    cornerRadius = CornerRadius(8f, 8f),
                )
                // Clean app row below
                drawTileGrid(
                    left = innerLeft,
                    top = innerTop + innerH * 0.42f,
                    width = innerW,
                    height = innerH * 0.54f,
                    cols = 4,
                    rows = 1,
                    tileColor = tileColor,
                    accentColor = primary,
                    highlightIndex = (phase * 4f).toInt().coerceIn(0, 3),
                )
                // Vertical cleaning sweep beam
                drawLine(
                    color = primary.copy(alpha = 0.85f),
                    start = Offset(sweepX, innerTop),
                    end = Offset(sweepX, innerTop + innerH),
                    strokeWidth = 3f,
                    cap = StrokeCap.Round,
                )
            }
            Settings.OnboardingGoal.CLEAN_LAUNCHER -> {
                // Minimal clock pill top-right + clean 2x4 favourite grid
                drawRoundRect(
                    color = primary.copy(alpha = 0.28f),
                    topLeft = Offset(innerLeft + innerW * 0.70f, innerTop),
                    size = Size(innerW * 0.30f, innerH * 0.14f),
                    cornerRadius = CornerRadius(8f, 8f),
                )
                drawRoundRect(
                    color = colors.onSurfaceVariant.copy(alpha = 0.35f),
                    topLeft = Offset(innerLeft, innerTop + innerH * 0.03f),
                    size = Size(innerW * 0.34f, innerH * 0.09f),
                    cornerRadius = CornerRadius(6f, 6f),
                )
                drawTileGrid(
                    left = innerLeft,
                    top = innerTop + innerH * 0.24f,
                    width = innerW,
                    height = innerH * 0.74f,
                    cols = 4,
                    rows = 2,
                    tileColor = tileColor,
                    accentColor = primary,
                    highlightIndex = (phase * 8f).toInt().coerceIn(0, 7),
                )
            }
            Settings.OnboardingGoal.CUSTOM_CONTROL -> {
                // Package grid with horizontal scan beam + guard pill
                drawTileGrid(
                    left = innerLeft,
                    top = innerTop,
                    width = innerW,
                    height = innerH,
                    cols = 4,
                    rows = 2,
                    tileColor = tileColor,
                    accentColor = tertiary,
                    highlightIndex = (phase * 8f).toInt().coerceIn(0, 7),
                )
                val beamY = innerTop + innerH * phase
                drawLine(
                    color = tertiary.copy(alpha = 0.85f),
                    start = Offset(innerLeft, beamY),
                    end = Offset(innerLeft + innerW, beamY),
                    strokeWidth = 3f,
                    cap = StrokeCap.Round,
                )
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawTileGrid(
    left: Float,
    top: Float,
    width: Float,
    height: Float,
    cols: Int,
    rows: Int,
    tileColor: Color,
    accentColor: Color,
    highlightIndex: Int,
) {
    val gap = 8f
    val tileW = (width - gap * (cols - 1)) / cols
    val tileH = (height - gap * (rows - 1)) / rows
    var idx = 0
    for (r in 0 until rows) {
        for (c in 0 until cols) {
            val x = left + c * (tileW + gap)
            val y = top + r * (tileH + gap)
            val focused = idx == highlightIndex
            drawRoundRect(
                color = if (focused) accentColor.copy(alpha = 0.38f) else tileColor.copy(alpha = 0.85f),
                topLeft = Offset(x, y),
                size = Size(tileW, tileH),
                cornerRadius = CornerRadius(8f, 8f),
            )
            if (focused) {
                drawRoundRect(
                    color = accentColor,
                    topLeft = Offset(x, y),
                    size = Size(tileW, tileH),
                    cornerRadius = CornerRadius(8f, 8f),
                    style = Stroke(width = 2.5f),
                )
            }
            idx++
        }
    }
}

/**
 * Phone ↔ Wi-Fi ↔ Android TV connection diagram powered by AppKit's [DeviceLinkGraphic],
 * enhanced with a live connection status pill.
 */
@Composable
fun TvWirelessLinkGraphic(
    connected: Boolean,
    connectedLabel: String? = null,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        DeviceLinkGraphic(
            modifier = Modifier.fillMaxSize().padding(bottom = 26.dp),
            accentColor = if (connected) colors.primary else colors.secondary,
            secondaryColor = if (connected) colors.tertiary else colors.outline,
        )
        Surface(
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp),
            shape = CircleShape,
            color = if (connected) colors.primaryContainer else colors.surfaceContainerHigh,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = if (connected) Icons.Done else Icons.Wifi,
                    contentDescription = null,
                    tint = if (connected) colors.onPrimaryContainer else colors.onSurfaceVariant,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = if (connected && !connectedLabel.isNullOrBlank()) {
                        "Connected · $connectedLabel"
                    } else if (connected) {
                        "TV connected over Wi-Fi"
                    } else {
                        "Phone ↔ Wi-Fi ↔ Android TV"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (connected) colors.onPrimaryContainer else colors.onSurfaceVariant,
                )
            }
        }
    }
}

private val DevModeSteps = listOf(
    "Settings",
    "About",
    "Build ×7",
    "Debugging ON",
)

/**
 * Animated storyboard graphic illustrating the TV Settings → About → Build ×7 → Network Debugging
 * flow, used as the fallback visual inside `OnboardingMedia.Video`.
 */
@Composable
fun TvDevModeRemoteGuide(modifier: Modifier = Modifier) {
    val phase = rememberMotionPhase(durationMillis = 4800, label = "devModeGuide")
    val activeStep = (phase * DevModeSteps.size).toInt().coerceIn(0, DevModeSteps.lastIndex)
    val colors = MaterialTheme.colorScheme

    Column(
        modifier = modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(colors.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Remote,
                    contentDescription = null,
                    tint = colors.onPrimaryContainer,
                    modifier = Modifier.size(16.dp),
                )
            }
            Text(
                text = "TV Remote Walkthrough",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            DevModeSteps.forEachIndexed { index, label ->
                val isCurrent = index == activeStep
                val isPassed = index < activeStep
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    color = when {
                        isCurrent -> colors.primary
                        isPassed -> colors.primaryContainer
                        else -> colors.surfaceContainerHighest
                    },
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = "${index + 1}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = when {
                                isCurrent -> colors.onPrimary
                                isPassed -> colors.onPrimaryContainer
                                else -> colors.onSurfaceVariant
                            },
                        )
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            color = when {
                                isCurrent -> colors.onPrimary
                                isPassed -> colors.onPrimaryContainer
                                else -> colors.onSurfaceVariant
                            },
                        )
                    }
                }
            }
        }
    }
}

@Preview(name = "TV clean graphic dark", showBackground = true)
@Composable
private fun TvCleanScreenGraphicDarkPreview() {
    TvFreedomTheme(darkTheme = true) {
        Box(Modifier.fillMaxWidth().height(190.dp)) {
            TvCleanScreenGraphic(goal = Settings.OnboardingGoal.SAFE_DEBLOAT)
        }
    }
}

@Preview(name = "TV wireless link light", showBackground = true)
@Composable
private fun TvWirelessLinkLightPreview() {
    TvFreedomTheme(darkTheme = false) {
        Box(Modifier.fillMaxWidth().height(190.dp)) {
            TvWirelessLinkGraphic(connected = true, connectedLabel = "Living Room TV")
        }
    }
}

@Preview(name = "TV dev mode guide dark", showBackground = true)
@Composable
private fun TvDevModeRemoteGuideDarkPreview() {
    TvFreedomTheme(darkTheme = true) {
        Box(Modifier.fillMaxWidth().height(150.dp)) {
            TvDevModeRemoteGuide()
        }
    }
}

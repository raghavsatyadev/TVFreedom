package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.motion.AppMotion
import io.github.raghavsatyadev.appkit.motion.animationsEnabled
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val BlipAngles = floatArrayOf(-38f, 44f, 148f, 224f)

/**
 * Centerpiece LAN radar sweep orb for the TVFreedom home hero card. Shows concentric Wi-Fi sonar
 * rings, a luminous rotating radar beam while scanning, pulsing TV blips for discovered devices,
 * and spring press physics on the central orb.
 */
@Composable
internal fun TvRadarSweepOrb(
    scanning: Boolean,
    candidateCount: Int,
    onScan: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val motionOn = animationsEnabled()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed && !scanning) 0.93f else 1f,
        animationSpec = AppMotion.spatial(fast = true),
        label = "radarPressScale",
    )

    val infinite = rememberInfiniteTransition(label = "tvRadar")
    val sweepDeg by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (scanning) 2400 else 7200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "radarSweep",
    )
    val sonarPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "sonarPhase",
    )
    val blipPulse by infinite.animateFloat(
        initialValue = 0.65f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "blipPulse",
    )

    val coreBg by animateColorAsState(
        targetValue = when {
            scanning -> scheme.primary
            candidateCount > 0 -> scheme.primaryContainer
            else -> scheme.surfaceContainerHighest
        },
        animationSpec = AppMotion.effects(),
        label = "radarCoreBg",
    )
    val coreFg by animateColorAsState(
        targetValue = when {
            scanning -> scheme.onPrimary
            candidateCount > 0 -> scheme.onPrimaryContainer
            else -> scheme.primary
        },
        animationSpec = AppMotion.effects(),
        label = "radarCoreFg",
    )

    val statusText = when {
        scanning -> "Scanning Wi-Fi..."
        candidateCount == 1 -> "1 TV on Wi-Fi"
        candidateCount > 1 -> "$candidateCount TVs on Wi-Fi"
        else -> "Tap orb to scan"
    }

    val activeSweep = if (motionOn) sweepDeg else 35f
    val activeSonar = if (motionOn && scanning) sonarPhase else 0f
    val activeBlip = if (motionOn) blipPulse else 0.9f

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier.size(220.dp),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val r = size.minDimension / 2f
                val center = Offset(size.width / 2f, size.height / 2f)

                // Soft radial backdrop glow
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            scheme.primary.copy(alpha = if (scanning) 0.22f else 0.10f),
                            Color.Transparent,
                        ),
                        center = center,
                        radius = r,
                    ),
                    radius = r,
                    center = center,
                )

                // Concentric radar rings
                val ringColor = if (scanning) scheme.primary else scheme.outlineVariant
                for (fraction in floatArrayOf(0.48f, 0.72f, 0.96f)) {
                    drawCircle(
                        color = ringColor.copy(alpha = if (scanning) 0.30f else 0.45f),
                        radius = r * fraction,
                        center = center,
                        style = Stroke(width = 1.4.dp.toPx()),
                    )
                }

                // Expanding sonar wave while scanning
                if (scanning && activeSonar > 0f) {
                    val sonarR = r * (0.36f + activeSonar * 0.62f)
                    drawCircle(
                        color = scheme.primary.copy(alpha = (1f - activeSonar) * 0.48f),
                        radius = sonarR,
                        center = center,
                        style = Stroke(width = 2.dp.toPx()),
                    )
                }

                // Rotating luminous radar sweep beam
                if (scanning || candidateCount > 0) {
                    rotate(degrees = activeSweep, pivot = center) {
                        drawCircle(
                            brush = Brush.sweepGradient(
                                0.00f to Color.Transparent,
                                0.74f to Color.Transparent,
                                0.95f to scheme.primary.copy(alpha = if (scanning) 0.34f else 0.14f),
                                1.00f to scheme.tertiary.copy(alpha = if (scanning) 0.50f else 0.20f),
                                center = center,
                            ),
                            radius = r * 0.96f,
                            center = center,
                        )
                    }
                }

                // Discovered TV blips on the outer ring
                val blips = candidateCount.coerceIn(0, BlipAngles.size)
                for (i in 0 until blips) {
                    val rad = BlipAngles[i] * PI.toFloat() / 180f
                    val dist = r * 0.72f
                    val pt = Offset(center.x + cos(rad) * dist, center.y + sin(rad) * dist)
                    drawCircle(
                        color = scheme.tertiary.copy(alpha = 0.28f * activeBlip),
                        radius = 12.dp.toPx() * activeBlip,
                        center = pt,
                    )
                    drawCircle(
                        color = scheme.tertiary,
                        radius = 5.5.dp.toPx(),
                        center = pt,
                    )
                }
            }

            // Central interactive orb
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .graphicsLayer {
                        scaleX = pressScale
                        scaleY = pressScale
                    }
                    .clip(CircleShape)
                    .background(coreBg, CircleShape)
                    .border(
                        width = 1.5.dp,
                        color = scheme.primary.copy(alpha = if (scanning) 0.8f else 0.35f),
                        shape = CircleShape,
                    )
                    .semantics { contentDescription = statusText }
                    .clickable(
                        enabled = !scanning,
                        interactionSource = interaction,
                        indication = ripple(bounded = true),
                        role = Role.Button,
                        onClick = onScan,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Tv,
                    contentDescription = null,
                    tint = coreFg,
                    modifier = Modifier.size(34.dp),
                )
            }
        }

        Surface(
            shape = CircleShape,
            color = if (scanning) scheme.primaryContainer else scheme.surfaceContainerHighest,
        ) {
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (scanning) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            )
        }
    }
}

@Preview
@Composable
private fun TvRadarSweepOrbScanningDarkPreview() {
    TvFreedomTheme(darkTheme = true) {
        Surface {
            TvRadarSweepOrb(scanning = true, candidateCount = 2, onScan = {}, modifier = Modifier.padding(16.dp))
        }
    }
}

@Preview
@Composable
private fun TvRadarSweepOrbIdleLightPreview() {
    TvFreedomTheme(darkTheme = false) {
        Surface {
            TvRadarSweepOrb(scanning = false, candidateCount = 1, onScan = {}, modifier = Modifier.padding(16.dp))
        }
    }
}

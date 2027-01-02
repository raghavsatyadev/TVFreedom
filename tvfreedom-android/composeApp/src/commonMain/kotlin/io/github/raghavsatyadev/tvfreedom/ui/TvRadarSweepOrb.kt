package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.energy.EnergyCometPill
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergyVolumetricOrb
import io.github.raghavsatyadev.appkit.energy.isDarkEnergy
import io.github.raghavsatyadev.appkit.energy.rememberContinuousEnergyTime
import io.github.raghavsatyadev.appkit.motion.animationsEnabled
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val BlipAngles = floatArrayOf(-38f, 44f, 148f, 224f)

/**
 * Centerpiece LAN radar sweep orb for the TVFreedom home hero card. Shows concentric Wi-Fi sonar
 * rings, a luminous rotating radar beam while scanning (0 idle frames when still), pulsing TV blips
 * for discovered devices, and a volumetric central orb.
 */
@Composable
internal fun TvRadarSweepOrb(
    scanning: Boolean,
    candidateCount: Int,
    onScan: () -> Unit,
    modifier: Modifier = Modifier,
    hasSavedTvs: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val motionOn = animationsEnabled()
    val emeraldDot = if (isDarkEnergy) EnergyHue.Emerald.core else EnergyHue.Emerald.ink
    val activeHue = when {
        scanning -> EnergyHue.Cobalt
        candidateCount > 0 || hasSavedTvs -> EnergyHue.Emerald
        else -> EnergyHue.Violet
    }

    // Still by default: 0 frames when idle; continuous 60fps clock only while scanning.
    val time = rememberContinuousEnergyTime(active = scanning && motionOn, periodSeconds = 0f, maxFps = 60, initial = 0f)
    val t = time.floatValue
    val activeSweep = if (scanning && motionOn) (t * 150f) % 360f else 35f
    val activeSonar = if (scanning && motionOn) (t * 0.55f) % 1f else 0f
    val activeBlip = if (scanning && motionOn) 0.72f + 0.28f * ((sin(t * 5.2f) + 1f) * 0.5f) else 0.9f

    val statusText = when {
        scanning -> "Scanning Wi-Fi…"
        candidateCount == 1 -> "1 TV on Wi-Fi · Tap to rescan"
        candidateCount > 1 -> "$candidateCount TVs on Wi-Fi · Tap to rescan"
        else -> "Tap orb to scan"
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            modifier = Modifier.size(220.dp),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val r = size.minDimension / 2f
                val center = Offset(size.width / 2f, size.height / 2f)

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            activeHue.core.copy(alpha = if (scanning) 0.22f else 0.10f),
                            Color.Transparent,
                        ),
                        center = center,
                        radius = r,
                    ),
                    radius = r,
                    center = center,
                )

                val ringColor = if (scanning) activeHue.mid else scheme.outlineVariant
                for (fraction in floatArrayOf(0.48f, 0.72f, 0.96f)) {
                    drawCircle(
                        color = ringColor.copy(alpha = if (scanning) 0.34f else 0.42f),
                        radius = r * fraction,
                        center = center,
                        style = Stroke(width = 1.4.dp.toPx()),
                    )
                }

                if (scanning && activeSonar > 0f) {
                    val sonarR = r * (0.36f + activeSonar * 0.62f)
                    drawCircle(
                        color = activeHue.high.copy(alpha = (1f - activeSonar) * 0.52f),
                        radius = sonarR,
                        center = center,
                        style = Stroke(width = 2.dp.toPx()),
                    )
                }

                if (scanning || candidateCount > 0) {
                    rotate(degrees = activeSweep, pivot = center) {
                        drawCircle(
                            brush = Brush.sweepGradient(
                                0.00f to Color.Transparent,
                                0.74f to Color.Transparent,
                                0.95f to activeHue.core.copy(alpha = if (scanning) 0.36f else 0.14f),
                                1.00f to activeHue.high.copy(alpha = if (scanning) 0.54f else 0.22f),
                                center = center,
                            ),
                            radius = r * 0.96f,
                            center = center,
                        )
                    }
                }

                val blips = candidateCount.coerceIn(0, BlipAngles.size)
                for (i in 0 until blips) {
                    val rad = BlipAngles[i] * PI.toFloat() / 180f
                    val dist = r * 0.72f
                    val pt = Offset(center.x + cos(rad) * dist, center.y + sin(rad) * dist)
                    drawCircle(
                        color = EnergyHue.Emerald.high.copy(alpha = 0.32f * activeBlip),
                        radius = 12.dp.toPx() * activeBlip,
                        center = pt,
                    )
                    drawCircle(
                        color = emeraldDot,
                        radius = 5.5.dp.toPx(),
                        center = pt,
                    )
                }
            }

            EnergyVolumetricOrb(
                onClick = onScan,
                enabled = !scanning,
                active = scanning || candidateCount > 0 || hasSavedTvs,
                hue = activeHue,
                size = 78.dp,
                continuous = scanning,
                contentDescription = if (scanning) "Scanning Wi-Fi for TVs" else "Rescan Wi-Fi for TVs",
            ) {
                Icon(
                    imageVector = Icons.Tv,
                    contentDescription = null,
                    modifier = Modifier.size(34.dp),
                )
            }
        }

        EnergyCometPill(
            text = statusText,
            active = scanning,
            hue = activeHue,
            onClick = if (!scanning) onScan else null,
        )
    }
}

@Preview
@Composable
private fun TvRadarSweepOrbScanningDarkPreview() {
    TvFreedomTheme(darkTheme = true) {
        TvRadarSweepOrb(scanning = true, candidateCount = 2, onScan = {}, modifier = Modifier.padding(16.dp))
    }
}

@Preview
@Composable
private fun TvRadarSweepOrbIdleLightPreview() {
    TvFreedomTheme(darkTheme = false) {
        TvRadarSweepOrb(scanning = false, candidateCount = 1, onScan = {}, modifier = Modifier.padding(16.dp))
    }
}

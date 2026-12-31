package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.GlassPanel
import io.github.raghavsatyadev.appkit.energy.fill
import io.github.raghavsatyadev.appkit.energy.isDarkEnergy
import io.github.raghavsatyadev.tvfreedom.tv.MonitorParse
import io.github.raghavsatyadev.tvfreedom.tv.NetPoint
import io.github.raghavsatyadev.tvfreedom.tv.TvVitals
import kotlin.math.roundToInt

/** Critically damped data ring using hue-shifting energy gradients and tabular figures. */
@Composable
fun VitalRing(
    fraction: Float,
    label: String,
    valueText: String,
    subText: String = "",
    color: Color = MaterialTheme.colorScheme.primary,
    hue: EnergyHue? = null,
    size: Dp = 88.dp,
    modifier: Modifier = Modifier,
) {
    val clamped = fraction.coerceIn(0f, 1f)
    val animated by animateFloatAsState(
        targetValue = clamped,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "vital-ring-$label",
    )
    val activeHue = when {
        clamped >= 0.88f -> EnergyHue.Coral
        hue != null -> hue
        else -> null
    }
    val trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.30f)
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(size), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(size)) {
                val stroke = 8.5.dp.toPx()
                val pad = stroke / 2f
                val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
                drawArc(
                    color = trackColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(pad, pad),
                    size = arcSize,
                    style = Stroke(stroke, cap = StrokeCap.Round),
                )
                if (activeHue != null) {
                    drawArc(
                        brush = Brush.linearGradient(activeHue.fill()),
                        startAngle = -90f,
                        sweepAngle = animated * 360f,
                        useCenter = false,
                        topLeft = Offset(pad, pad),
                        size = arcSize,
                        style = Stroke(stroke, cap = StrokeCap.Round),
                    )
                } else {
                    drawArc(
                        color = color,
                        startAngle = -90f,
                        sweepAngle = animated * 360f,
                        useCenter = false,
                        topLeft = Offset(pad, pad),
                        size = arcSize,
                        style = Stroke(stroke, cap = StrokeCap.Round),
                    )
                }
            }
            Text(
                valueText,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
            )
        }
        Text(label, style = MaterialTheme.typography.labelLarge)
        if (subText.isNotEmpty()) {
            Text(
                subText,
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** 1-minute rolling network speed chart (download = Cobalt, upload = Emerald). */
@Composable
fun NetworkChartCard(points: List<NetPoint>, rxKbps: Float, txKbps: Float) {
    val c = MaterialTheme.colorScheme
    val downColor = if (isDarkEnergy) EnergyHue.Cobalt.darkInk else EnergyHue.Cobalt.ink
    val upColor = if (isDarkEnergy) EnergyHue.Emerald.darkInk else EnergyHue.Emerald.ink
    GlassPanel(modifier = Modifier.fillMaxWidth(), hue = EnergyHue.Cobalt, glow = { 0.30f }) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Network (last minute)", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Down ${MonitorParse.formatRate(rxKbps)}", style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"), color = downColor)
                    Text("Up ${MonitorParse.formatRate(txKbps)}", style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"), color = upColor)
                }
            }
            val samples = if (points.size >= 2) points else listOf(NetPoint(0f, 0f), NetPoint(rxKbps, txKbps))
            val maxVal = samples.maxOf { maxOf(it.rxKbps, it.txKbps) }.coerceAtLeast(32f)
            Canvas(Modifier.fillMaxWidth().height(110.dp)) {
                val w = size.width
                val h = size.height
                val gridColor = c.outlineVariant.copy(alpha = 0.35f)
                listOf(0.25f, 0.5f, 0.75f, 1f).forEach { y ->
                    drawLine(gridColor, Offset(0f, h * y), Offset(w, h * y), strokeWidth = 1.dp.toPx())
                }
                fun drawSeries(values: List<Float>, strokeColor: Color, fillAlpha: Float) {
                    val linePath = Path()
                    val fillPath = Path()
                    values.forEachIndexed { i, v ->
                        val x = if (values.size <= 1) w else w * i / (values.size - 1).toFloat()
                        val y = h - (v / maxVal).coerceIn(0f, 1f) * (h - 6.dp.toPx()) - 3.dp.toPx()
                        if (i == 0) {
                            linePath.moveTo(x, y)
                            fillPath.moveTo(x, h)
                            fillPath.lineTo(x, y)
                        } else {
                            linePath.lineTo(x, y)
                            fillPath.lineTo(x, y)
                        }
                    }
                    fillPath.lineTo(w, h)
                    fillPath.close()
                    drawPath(fillPath, color = strokeColor.copy(alpha = fillAlpha))
                    drawPath(linePath, color = strokeColor, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round))
                }
                drawSeries(samples.map { it.rxKbps }, EnergyHue.Cobalt.core, 0.22f)
                drawSeries(samples.map { it.txKbps }, EnergyHue.Emerald.core, 0.14f)
            }
        }
    }
}

/** Compact at-a-glance vitals card for TvScreen; shows cached values immediately and updates live. */
@Composable
fun TvVitalsSummaryCard(
    vitals: TvVitals?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val c = MaterialTheme.colorScheme
    GlassPanel(
        onClick = if (enabled) onClick else null,
        modifier = modifier.fillMaxWidth(),
        hue = EnergyHue.Cobalt,
        glow = { 0.28f },
    ) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("TV vitals", style = MaterialTheme.typography.titleMedium)
                Text("Monitor", style = MaterialTheme.typography.labelLarge, color = c.primary)
            }
            if (vitals == null) {
                Text("Reading CPU, memory and storage…", style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
            } else {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    VitalRing(
                        fraction = vitals.cpuPct / 100f,
                        label = "CPU",
                        valueText = "${vitals.cpuPct}%",
                        hue = EnergyHue.Violet,
                        size = 74.dp,
                    )
                    VitalRing(
                        fraction = vitals.ramPct,
                        label = "Memory",
                        valueText = "${(vitals.ramPct * 100).roundToInt()}%",
                        subText = if (vitals.ramTotalMb > 0) "${vitals.ramUsedMb}/${vitals.ramTotalMb} MB" else "",
                        hue = EnergyHue.Cobalt,
                        size = 74.dp,
                    )
                    VitalRing(
                        fraction = vitals.storagePct,
                        label = "Storage",
                        valueText = "${(vitals.storagePct * 100).roundToInt()}%",
                        subText = if (vitals.storageTotalMb > 0) "${MonitorParse.oneDecimal(vitals.storageFreeMb / 1024.0)} GB free" else "",
                        hue = EnergyHue.Emerald,
                        size = 74.dp,
                    )
                }
            }
        }
    }
}

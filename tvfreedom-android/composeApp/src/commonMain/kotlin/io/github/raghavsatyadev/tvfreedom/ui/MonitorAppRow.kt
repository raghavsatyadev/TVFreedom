package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.energy.EnergyGhostButton
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.tvfreedom.tv.AppMonitorRow
import io.github.raghavsatyadev.tvfreedom.tv.AppProc
import io.github.raghavsatyadev.tvfreedom.tv.MonitorParse
import io.github.raghavsatyadev.tvfreedom.tv.NetConn
import kotlin.math.roundToInt

/** Expandable per-app telemetry row inside the Monitor "By app" tab. */
@Composable
internal fun AppMonitorItem(
  row: AppMonitorRow,
  index: Int,
  total: Int,
  expanded: Boolean,
  protected: Boolean,
  onToggle: () -> Unit,
  onOpen: () -> Unit,
  onStop: () -> Unit,
) {
  val summary = buildList {
    if (row.cpuPct > 0f) add("CPU ${MonitorParse.oneDecimal(row.cpuPct.toDouble())}%")
    if (row.rssMb > 0f) add("RAM ${row.rssMb.roundToInt()} MB")
    if (row.totalBytes > 0L) add("Net ${MonitorParse.formatBytes(row.totalBytes)}")
    if (row.connections.isNotEmpty()) add("${row.connections.size} conn")
  }
    .joinToString(" · ")
    .ifEmpty { "Idle" }

  TvGlassRow(
    index = index,
    count = total,
    onClick = onToggle,
    supportingContent = {
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(summary, style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"))
        Text(
          row.pkg,
          fontFamily = FontFamily.Monospace,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        AnimatedVisibility(expanded) {
          Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (row.totalBytes > 0L) {
              Text(
                "Data: Down ${MonitorParse.formatBytes(row.rxBytes)} · Up ${MonitorParse.formatBytes(row.txBytes)}",
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
              )
            }
            if (row.processes.isNotEmpty()) {
              Text(
                "Processes (${row.processes.size}):",
                style = MaterialTheme.typography.labelMedium,
              )
              row.processes.take(5).forEach { p ->
                Text(
                  "PID ${p.pid} · ${p.rssKb / 1024} MB · ${MonitorParse.oneDecimal(p.cpuPct.toDouble())}% · ${p.name}",
                  fontFamily = FontFamily.Monospace,
                  style = MaterialTheme.typography.labelSmall,
                )
              }
            }
            if (row.connections.isNotEmpty()) {
              Text(
                "Connections (${row.connections.size}):",
                style = MaterialTheme.typography.labelMedium,
              )
              row.connections.take(8).forEach { cn ->
                Text(
                  "${cn.proto} ${cn.remote} (${cn.state})",
                  fontFamily = FontFamily.Monospace,
                  style = MaterialTheme.typography.labelSmall,
                )
              }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              EnergyGhostButton(onClick = onOpen) {
                Icon(Icons.Play, null, Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Open")
              }
              if (!protected) {
                EnergyGhostButton(onClick = onStop, hue = EnergyHue.Coral) {
                  Icon(Icons.Stop, null, Modifier.size(16.dp))
                  Spacer(Modifier.width(6.dp))
                  Text("Force stop")
                }
              }
            }
          }
        }
      }
    },
  ) {
    Text(appName(row.pkg))
  }
}

private val SampleMonitorRow =
  AppMonitorRow(
    pkg = "com.netflix.ninja",
    uid = 10042,
    cpuPct = 11.4f,
    rssMb = 245f,
    rxBytes = 840_000_000L,
    txBytes = 12_000_000L,
    processes = listOf(AppProc(2104, 10042, 11.4f, 250_880, "com.netflix.ninja")),
    connections = listOf(NetConn("TCP", "52.84.12.40:443", "ESTABLISHED", 10042)),
  )

@Preview(name = "Monitor app row dark", showBackground = true)
@Composable
private fun AppMonitorItemDarkPreview() {
  TvFreedomTheme(darkTheme = true) {
    AppMonitorItem(
      row = SampleMonitorRow,
      index = 0,
      total = 1,
      expanded = true,
      protected = false,
      onToggle = {},
      onOpen = {},
      onStop = {},
    )
  }
}

@Preview(name = "Monitor app row light", showBackground = true)
@Composable
private fun AppMonitorItemLightPreview() {
  TvFreedomTheme(darkTheme = false) {
    AppMonitorItem(
      row = SampleMonitorRow,
      index = 0,
      total = 1,
      expanded = true,
      protected = false,
      onToggle = {},
      onOpen = {},
      onStop = {},
    )
  }
}

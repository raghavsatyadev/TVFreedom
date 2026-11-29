@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.tvfreedom.core.Guard
import io.github.raghavsatyadev.tvfreedom.tv.AppMonitorRow
import io.github.raghavsatyadev.tvfreedom.tv.MonitorParse
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/** Stateful shell for Advanced Monitor with live 2-second vitals polling. */
@Composable
fun MonitorScreen(vm: TvFreedomViewModel) {
    val s = vm.state
    val keep = remember { vm.storage.keep() }

    LaunchedEffect(s.monitor.tab) {
        if (s.monitor.tab == 0) {
            while (true) {
                vm.sampleMonitorOnce()
                delay(2_000)
            }
        }
    }

    MonitorContent(
        state = s,
        keep = keep,
        onBack = { vm.go(Screen.TV) },
        onRefresh = { if (s.monitor.tab == 0) vm.refreshMonitorFacts() else vm.refreshPerAppMonitor() },
        onTab = vm::setMonitorTab,
        onSort = vm::setMonitorSort,
        onOpenApp = vm::openAppFromMonitor,
        onStopApp = vm::stopAppFromMonitor,
    )
}

/** Stateless, previewable Advanced Monitor screen (This TV + By App telemetry). */
@Composable
fun MonitorContent(
    state: UiState,
    keep: Set<String> = emptySet(),
    onBack: () -> Unit = {},
    onRefresh: () -> Unit = {},
    onTab: (Int) -> Unit = {},
    onSort: (MonitorSort) -> Unit = {},
    onOpenApp: (String) -> Unit = {},
    onStopApp: (String) -> Unit = {},
) {
    val m = state.monitor
    val info = state.info
    var query by rememberSaveable { mutableStateOf("") }
    var expandedPkg by rememberSaveable { mutableStateOf<String?>(null) }

    Page(
        title = "Monitor",
        state = state,
        subtitle = state.savedTv?.displayName ?: info?.model,
        onBack = onBack,
        actions = {
            IconButton(onClick = onRefresh, enabled = !state.busy) { Icon(Icons.Refresh, "Refresh") }
        },
    ) {
        item(key = "tabs") {
            PrimaryTabRow(selectedTabIndex = m.tab) {
                Tab(selected = m.tab == 0, onClick = { onTab(0) }, text = { Text("This TV") })
                Tab(selected = m.tab == 1, onClick = { onTab(1) }, text = { Text("By app") })
            }
        }

        if (m.tab == 0) {
            item(key = "rings") {
                val v = m.vitals
                val c = MaterialTheme.colorScheme
                Card(
                    shape = MaterialTheme.shapes.extraLarge,
                    colors = CardDefaults.cardColors(containerColor = c.surfaceContainerHigh),
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 20.dp, horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        VitalRing(
                            fraction = (v?.cpuPct ?: 0) / 100f,
                            label = "CPU",
                            valueText = "${v?.cpuPct ?: 0}%",
                            color = c.primary,
                        )
                        VitalRing(
                            fraction = v?.ramPct ?: 0f,
                            label = "Memory",
                            valueText = "${((v?.ramPct ?: 0f) * 100).roundToInt()}%",
                            subText = v?.takeIf { it.ramTotalMb > 0 }?.let { "${it.ramUsedMb}/${it.ramTotalMb} MB" }.orEmpty(),
                            color = c.secondary,
                        )
                        VitalRing(
                            fraction = v?.storagePct ?: 0f,
                            label = "Storage",
                            valueText = "${((v?.storagePct ?: 0f) * 100).roundToInt()}%",
                            subText = v?.takeIf { it.storageTotalMb > 0 }?.let {
                                "${MonitorParse.oneDecimal(it.storageFreeMb / 1024.0)} GB free"
                            }.orEmpty(),
                            color = c.tertiary,
                        )
                    }
                }
            }
            item(key = "net") {
                NetworkChartCard(m.netHistory, m.vitals?.rxKbps ?: 0f, m.vitals?.txKbps ?: 0f)
            }
            if (m.facts.bluetooth.isNotEmpty() || m.facts.usb.isNotEmpty()) {
                item(key = "dev:label") { GroupLabel("Paired & plugged in") }
                val rows = buildList {
                    m.facts.bluetooth.forEach { d ->
                        add(d.name to (if (d.connected) "Bluetooth · Connected" else "Bluetooth · Paired (${d.address})"))
                    }
                    m.facts.usb.forEach { u -> add(u to "USB device") }
                }
                rows.forEachIndexed { i, (title, sub) ->
                    item(key = "dev:$i:$title") {
                        SegmentedListItem(
                            onClick = {},
                            shapes = seg(i, rows.size),
                            colors = segColors(),
                            supportingContent = { Text(sub) },
                        ) { Text(title) }
                    }
                }
            }
            item(key = "facts:label") { GroupLabel("TV facts") }
            val factRows = listOfNotNull(
                info?.let { "Model" to "${it.brand} ${it.model} (${it.device})".trim() },
                info?.let { "Android" to "Android ${it.android} (API ${it.sdk})" },
                m.facts.securityPatch.takeIf { it.isNotEmpty() }?.let { "Security patch" to it },
                m.facts.soc.takeIf { it.isNotEmpty() }?.let { "Chipset" to "$it · ${m.facts.abi}".trim(' ', '·') },
                m.facts.resolution.takeIf { it.isNotEmpty() }?.let { "Display" to "$it · ${m.facts.density} dpi".trim() },
                m.facts.wifiSsid.takeIf { it.isNotEmpty() }?.let { "Wi-Fi" to it },
                m.facts.ipAddress.takeIf { it.isNotEmpty() }?.let { "IP address" to it },
                m.vitals?.uptimeSec?.takeIf { it > 0L }?.let { "Uptime" to MonitorParse.formatUptime(it) },
            )
            factRows.forEachIndexed { i, (k, v) ->
                item(key = "fact:$k") {
                    SegmentedListItem(
                        onClick = {},
                        shapes = seg(i, factRows.size),
                        colors = segColors(),
                        supportingContent = { Text(v, style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum")) },
                    ) { Text(k, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
        } else {
            item(key = "app:search") {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Search apps") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.extraLarge,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            item(key = "app:sort") {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MonitorSort.entries.forEach { sort ->
                        FilterChip(
                            selected = m.sort == sort,
                            onClick = { onSort(sort) },
                            label = { Text(sort.label) },
                        )
                    }
                }
            }
            if (m.loadingApps && m.apps.isEmpty()) {
                item(key = "app:loading") {
                    Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        LoadingIndicator()
                        Text("Reading running apps, sockets and traffic…", style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            val filtered = m.apps
                .filter { q ->
                    val sQ = query.trim().lowercase()
                    sQ.isEmpty() || sQ in q.pkg.lowercase() || sQ in appName(q.pkg).lowercase()
                }
                .let { list ->
                    when (m.sort) {
                        MonitorSort.CPU -> list.sortedByDescending { it.cpuPct }
                        MonitorSort.RAM -> list.sortedByDescending { it.rssMb }
                        MonitorSort.NET -> list.sortedByDescending { it.totalBytes }
                        MonitorSort.CONNS -> list.sortedByDescending { it.connections.size }
                    }
                }
            filtered.forEachIndexed { i, row ->
                item(key = "mon:${row.pkg}") {
                    AppMonitorItem(
                        row = row,
                        index = i,
                        total = filtered.size,
                        expanded = expandedPkg == row.pkg,
                        protected = Guard.keepReason(row.pkg, keep = keep).isNotEmpty(),
                        onToggle = { expandedPkg = if (expandedPkg == row.pkg) null else row.pkg },
                        onOpen = { onOpenApp(row.pkg) },
                        onStop = { onStopApp(row.pkg) },
                    )
                }
            }
        }
    }
}

@Composable
private fun AppMonitorItem(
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
    }.joinToString(" · ").ifEmpty { "Idle" }

    Column {
        SegmentedListItem(
            onClick = onToggle,
            shapes = seg(index, total),
            colors = segColors(),
            supportingContent = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(summary, style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"))
                    Text(row.pkg, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    AnimatedVisibility(expanded) {
                        Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (row.totalBytes > 0L) {
                                Text(
                                    "Data: Down ${MonitorParse.formatBytes(row.rxBytes)} · Up ${MonitorParse.formatBytes(row.txBytes)}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                )
                            }
                            if (row.processes.isNotEmpty()) {
                                Text("Processes (${row.processes.size}):", style = MaterialTheme.typography.labelMedium)
                                row.processes.take(5).forEach { p ->
                                    Text(
                                        "PID ${p.pid} · ${p.rssKb / 1024} MB · ${MonitorParse.oneDecimal(p.cpuPct.toDouble())}% · ${p.name}",
                                        fontFamily = FontFamily.Monospace,
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                }
                            }
                            if (row.connections.isNotEmpty()) {
                                Text("Connections (${row.connections.size}):", style = MaterialTheme.typography.labelMedium)
                                row.connections.take(8).forEach { cn ->
                                    Text(
                                        "${cn.proto} ${cn.remote} (${cn.state})",
                                        fontFamily = FontFamily.Monospace,
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = onOpen, shapes = ButtonDefaults.shapes()) {
                                    Icon(Icons.Play, null, Modifier.padding(end = 4.dp))
                                    Text("Open")
                                }
                                if (!protected) {
                                    TextButton(onClick = onStop, shapes = ButtonDefaults.shapes()) {
                                        Icon(Icons.Stop, null, Modifier.padding(end = 4.dp))
                                        Text("Force stop")
                                    }
                                }
                            }
                        }
                    }
                }
            },
        ) { Text(appName(row.pkg)) }
    }
}

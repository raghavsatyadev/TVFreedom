package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.energy.AuroraShape
import io.github.raghavsatyadev.appkit.energy.EnergyChip
import io.github.raghavsatyadev.appkit.energy.EnergyGhostButton
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergyIconButton
import io.github.raghavsatyadev.appkit.energy.EnergyOpenRing
import io.github.raghavsatyadev.appkit.energy.EnergySegmentedRow
import io.github.raghavsatyadev.appkit.energy.EnergyTextField
import io.github.raghavsatyadev.appkit.energy.GlassPanel
import io.github.raghavsatyadev.appkit.energy.aurora
import io.github.raghavsatyadev.appkit.energy.isDarkEnergy
import io.github.raghavsatyadev.tvfreedom.core.Guard
import io.github.raghavsatyadev.tvfreedom.tv.AppMonitorRow
import io.github.raghavsatyadev.tvfreedom.tv.AppProc
import io.github.raghavsatyadev.tvfreedom.tv.ConnectedDevice
import io.github.raghavsatyadev.tvfreedom.tv.MonitorParse
import io.github.raghavsatyadev.tvfreedom.tv.NetConn
import io.github.raghavsatyadev.tvfreedom.tv.NetPoint
import io.github.raghavsatyadev.tvfreedom.tv.TvFacts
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
        onRunAudit = vm::runDriftAndBenchmark,
        onFixDrift = vm::fixDetectedDrift,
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
    onRunAudit: () -> Unit = {},
    onFixDrift: () -> Unit = {},
) {
    val m = state.monitor
    val info = state.info
    var query by rememberSaveable { mutableStateOf("") }
    var expandedPkg by rememberSaveable { mutableStateOf<String?>(null) }
    val coralInk = if (isDarkEnergy) EnergyHue.Coral.darkInk else EnergyHue.Coral.ink

    Page(
        title = "Monitor",
        state = state,
        subtitle = state.savedTv?.displayName ?: info?.model,
        onBack = onBack,
        stageHue = EnergyHue.Cobalt,
        actions = {
            EnergyIconButton(onClick = onRefresh, enabled = !state.busy) { Icon(Icons.Refresh, "Refresh") }
        },
    ) {
        item(key = "tabs") {
            EnergySegmentedRow(
                options = listOf("This TV", "By app"),
                selectedIndex = m.tab.coerceIn(0, 1),
                onSelect = onTab,
                hue = EnergyHue.Cobalt,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (m.tab == 0) {
            item(key = "rings") {
                val v = m.vitals
                val auroraTime = remember { mutableFloatStateOf(0f) }
                GlassPanel(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aurora(hue = { EnergyHue.Cobalt }, shape = AuroraShape.ARC, time = auroraTime),
                    hue = EnergyHue.Cobalt,
                    glow = { 0.35f },
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 20.dp, horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        VitalRing(
                            fraction = (v?.cpuPct ?: 0) / 100f,
                            label = "CPU",
                            valueText = "${v?.cpuPct ?: 0}%",
                            hue = EnergyHue.Violet,
                        )
                        VitalRing(
                            fraction = v?.ramPct ?: 0f,
                            label = "Memory",
                            valueText = "${((v?.ramPct ?: 0f) * 100).roundToInt()}%",
                            subText = v?.takeIf { it.ramTotalMb > 0 }?.let { "${it.ramUsedMb}/${it.ramTotalMb} MB" }.orEmpty(),
                            hue = EnergyHue.Cobalt,
                        )
                        VitalRing(
                            fraction = v?.storagePct ?: 0f,
                            label = "Storage",
                            valueText = "${((v?.storagePct ?: 0f) * 100).roundToInt()}%",
                            subText = v?.takeIf { it.storageTotalMb > 0 }?.let {
                                "${MonitorParse.oneDecimal(it.storageFreeMb / 1024.0)} GB free"
                            }.orEmpty(),
                            hue = EnergyHue.Emerald,
                        )
                    }
                }
            }
            item(key = "net") {
                NetworkChartCard(m.netHistory, m.vitals?.rxKbps ?: 0f, m.vitals?.txKbps ?: 0f)
            }
            if (m.facts.bluetooth.isNotEmpty() || m.facts.usb.isNotEmpty()) {
                item(key = "dev:label") { GroupLabel("Paired & plugged in", hue = EnergyHue.Cobalt) }
                val rows = buildList {
                    m.facts.bluetooth.forEach { d ->
                        add(d.name to (if (d.connected) "Bluetooth · Connected" else "Bluetooth · Paired (${d.address})"))
                    }
                    m.facts.usb.forEach { u -> add(u to "USB device") }
                }
                rows.forEachIndexed { i, (title, sub) ->
                    item(key = "dev:$i:$title") {
                        TvGlassRow(
                            index = i,
                            count = rows.size,
                            supportingContent = { Text(sub) },
                        ) { Text(title) }
                    }
                }
            }
            item(key = "facts:label") { GroupLabel("TV facts", hue = EnergyHue.Cobalt) }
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
                    TvGlassRow(
                        index = i,
                        count = factRows.size,
                        supportingContent = { Text(v, style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum")) },
                    ) { Text(k, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
            item(key = "audit:label") { GroupLabel("Health, OTA drift & benchmark", hue = EnergyHue.Emerald) }
            item(key = "audit:card") {
                GlassPanel(
                    modifier = Modifier.fillMaxWidth(),
                    hue = if (m.drift?.hasDrift == true) EnergyHue.Gold else EnergyHue.Emerald,
                    glow = { 0.30f },
                ) {
                    Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            "Check whether a TV update re-enabled bloat, measure launcher RAM and jank, and inspect firmware settings.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SecondAction("Run health check", Icons.Refresh, enabled = !state.busy, onClick = onRunAudit)
                            if (m.drift?.hasDrift == true) {
                                SecondAction("Fix drift", Icons.Done, enabled = !state.busy, onClick = onFixDrift)
                            }
                        }
                        m.benchmark?.let { b ->
                            val jank = b.jankPercent?.let { "${it.roundToInt()}% jank (${b.jankyFrames}/${b.totalFrames})" } ?: "no frames yet"
                            Text(
                                "Launcher RAM: ${b.launcherPssMb?.let { "$it MB" } ?: "—"} · $jank",
                                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                            )
                            b.warnings.forEach { w ->
                                Text("• $w", style = MaterialTheme.typography.bodySmall, color = coralInk)
                            }
                        }
                        m.drift?.let { d ->
                            val status = if (d.hasDrift) {
                                buildList {
                                    if (d.firmwareChanged) add("firmware updated")
                                    if (d.reEnabledPackages.isNotEmpty()) add("${d.reEnabledPackages.size} bloat app(s) re-enabled")
                                    if (d.homeDrifted) add("Home changed")
                                    if (d.screensaverDrifted) add("screensaver changed")
                                    if (!d.mediaListenerActive) add("Now Playing listener off")
                                }.joinToString(" · ")
                            } else "No drift detected."
                            Text("OTA drift: $status", style = MaterialTheme.typography.bodySmall)
                        }
                        m.firmware?.warnings?.forEach { w ->
                            Text("• $w", style = MaterialTheme.typography.bodySmall, color = coralInk)
                        }
                    }
                }
            }
        } else {
            item(key = "app:search") {
                EnergyTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = "Search apps",
                    singleLine = true,
                    hue = EnergyHue.Cobalt,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            item(key = "app:sort") {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MonitorSort.entries.forEach { sort ->
                        EnergyChip(
                            selected = m.sort == sort,
                            onClick = { onSort(sort) },
                            hue = EnergyHue.Cobalt,
                            label = { Text(sort.label) },
                        )
                    }
                }
            }
            if (m.loadingApps && m.apps.isEmpty()) {
                item(key = "app:loading") {
                    Column(
                        Modifier.fillMaxWidth().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        EnergyOpenRing(hue = EnergyHue.Cobalt)
                        Text(
                            "Reading running apps, sockets and traffic…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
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
                        MonitorSort.CPU -> list.sortedWith(compareByDescending<AppMonitorRow> { it.cpuPct }.thenByDescending { it.rssMb })
                        MonitorSort.RAM -> list.sortedWith(compareByDescending<AppMonitorRow> { it.rssMb }.thenByDescending { it.cpuPct })
                        MonitorSort.NET -> list.sortedWith(compareByDescending<AppMonitorRow> { it.totalBytes }.thenByDescending { it.rssMb })
                        MonitorSort.CONNS -> list.sortedWith(compareByDescending<AppMonitorRow> { it.connections.size }.thenByDescending { it.rssMb })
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
    ) { Text(appName(row.pkg)) }
}

@Preview(name = "Monitor dark", showBackground = true)
@Composable
fun MonitorPreview() {
    MonitorPreviewSample(darkTheme = true)
}

@Preview(name = "Monitor light", showBackground = true)
@Composable
private fun MonitorLightPreview() {
    MonitorPreviewSample(darkTheme = false)
}

@Composable
private fun MonitorPreviewSample(darkTheme: Boolean) {
    val pts = listOf(120f, 340f, 280f, 510f, 430f, 690f, 420f).map { NetPoint(it, it * 0.12f) }
    val facts = TvFacts(
        resolution = "1920x1080",
        density = "320",
        soc = "mt9611",
        abi = "armeabi-v7a",
        securityPatch = "2025-11-05",
        wifiSsid = "HomeWiFi-5G",
        ipAddress = "192.168.1.108",
        bluetooth = listOf(ConnectedDevice("Xiaomi RC", "AA:BB:CC:11:22:33", true)),
        usb = listOf("SanDisk Ultra 64GB"),
    )
    val apps = listOf(
        AppMonitorRow(
            pkg = "com.netflix.ninja",
            uid = 10042,
            cpuPct = 11.4f,
            rssMb = 245f,
            rxBytes = 840_000_000L,
            txBytes = 12_000_000L,
            processes = listOf(AppProc(2104, 10042, 11.4f, 250_880, "com.netflix.ninja")),
            connections = listOf(NetConn("TCP", "52.84.12.40:443", "ESTABLISHED", 10042)),
        ),
    )
    TvFreedomTheme(darkTheme = darkTheme) {
        MonitorContent(
            state = UiState(
                info = PREVIEW_INFO,
                monitor = MonitorUi(vitals = PREVIEW_VITALS, facts = facts, netHistory = pts, apps = apps),
            ),
        )
    }
}

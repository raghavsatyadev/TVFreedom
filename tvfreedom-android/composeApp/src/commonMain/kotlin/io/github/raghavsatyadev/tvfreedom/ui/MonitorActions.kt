package io.github.raghavsatyadev.tvfreedom.ui

import androidx.lifecycle.viewModelScope
import io.github.raghavsatyadev.tvfreedom.core.Guard
import io.github.raghavsatyadev.tvfreedom.tv.AppMonitorRow
import io.github.raghavsatyadev.tvfreedom.tv.BenchmarkSnapshot
import io.github.raghavsatyadev.tvfreedom.tv.CpuSnap
import io.github.raghavsatyadev.tvfreedom.tv.DriftAudit
import io.github.raghavsatyadev.tvfreedom.tv.DriftReport
import io.github.raghavsatyadev.tvfreedom.tv.ExtraOps
import io.github.raghavsatyadev.tvfreedom.tv.FirmwareAudit
import io.github.raghavsatyadev.tvfreedom.tv.MonitorOps
import io.github.raghavsatyadev.tvfreedom.tv.NetPoint
import io.github.raghavsatyadev.tvfreedom.tv.NetSnap
import io.github.raghavsatyadev.tvfreedom.tv.TvFacts
import io.github.raghavsatyadev.tvfreedom.tv.TvVitals
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class MonitorSort(val label: String) {
  CPU("CPU"),
  RAM("Memory"),
  NET("Network"),
  CONNS("Connections"),
}

data class MonitorUi(
  val tab: Int = 0,
  val vitals: TvVitals? = null,
  val facts: TvFacts = TvFacts(),
  val netHistory: List<NetPoint> = emptyList(),
  val apps: List<AppMonitorRow> = emptyList(),
  val sort: MonitorSort = MonitorSort.RAM,
  val loadingApps: Boolean = false,
  val drift: DriftReport? = null,
  val benchmark: BenchmarkSnapshot? = null,
  val firmware: FirmwareAudit? = null,
)

private var lastCpuSnap: CpuSnap? = null
private var lastNetSnap: NetSnap? = null

internal fun TvFreedomViewModel.setMonitor(f: MonitorUi.() -> MonitorUi) = update {
  copy(monitor = monitor.f())
}

fun TvFreedomViewModel.openMonitor() {
  lastCpuSnap = null
  lastNetSnap = null
  update { copy(screen = Screen.MONITOR, notice = null) }
  refreshMonitorFacts()
  viewModelScope.launch {
    sampleMonitorOnce()
    kotlinx.coroutines.delay(500)
    sampleMonitorOnce()
  }
}

fun TvFreedomViewModel.setMonitorTab(tab: Int) {
  setMonitor { copy(tab = tab) }
  if (tab == 1 && state.monitor.apps.isEmpty()) refreshPerAppMonitor()
}

fun TvFreedomViewModel.setMonitorSort(sort: MonitorSort) = setMonitor { copy(sort = sort) }

fun TvFreedomViewModel.refreshMonitorFacts() {
  viewModelScope.launch {
    val t = ensureConnected() ?: return@launch
    val facts =
      runCatching { withContext(Dispatchers.IO) { MonitorOps(t).readFacts() } }.getOrNull()
        ?: return@launch
    setMonitor { copy(facts = facts) }
  }
}

/** Sample live vitals once; updates TvVitals, 1-minute network chart, and SavedTv cache. */
suspend fun TvFreedomViewModel.sampleMonitorOnce() {
  val t = tv?.takeIf { it.connected } ?: return
  val sampledSaved = state.savedTv
  val result =
    runCatching {
      withContext(Dispatchers.IO) { MonitorOps(t).sampleVitals(lastCpuSnap, lastNetSnap) }
    }
      .getOrNull() ?: return
  // The user may have switched TVs during the sample: then these numbers belong to the old TV.
  if (tv !== t) return
  val (vitals, cpuSnap, netSnap) = result
  lastCpuSnap = cpuSnap
  lastNetSnap = netSnap
  setMonitor {
    copy(
      vitals = vitals,
      netHistory = (netHistory + NetPoint(vitals.rxKbps, vitals.txKbps)).takeLast(30),
    )
  }
  sampledSaved?.let { saved ->
    if (vitals.ramTotalMb > 0 || vitals.storageTotalMb > 0L) {
      val updated =
        withContext(Dispatchers.IO) {
          storage.savedTvs.updateCache(
            id = saved.id,
            ramUsedMb = vitals.ramUsedMb.takeIf { it > 0 },
            ramTotalMb = vitals.ramTotalMb.takeIf { it > 0 },
            storageUsedMb = vitals.storageUsedMb.takeIf { it > 0L },
            storageTotalMb = vitals.storageTotalMb.takeIf { it > 0L },
          )
        }
      update {
        copy(savedTvs = updated, savedTv = updated.firstOrNull { it.id == saved.id } ?: savedTv)
      }
    }
  }
}

/**
 * Seed TvVitals immediately from cached SavedTv numbers on connect, then sample fresh live values.
 */
fun TvFreedomViewModel.refreshTvVitalsQuietly() {
  state.savedTv?.let { saved ->
    if (
      state.monitor.vitals == null &&
        (saved.cachedRamTotalMb != null || saved.cachedStorageTotalMb != null)
    ) {
      setMonitor {
        copy(
          vitals =
            TvVitals(
              ramUsedMb = saved.cachedRamUsedMb ?: 0,
              ramTotalMb = saved.cachedRamTotalMb ?: 0,
              storageUsedMb = saved.cachedStorageUsedMb ?: 0L,
              storageTotalMb = saved.cachedStorageTotalMb ?: 0L,
            )
        )
      }
    }
  }
  viewModelScope.launch {
    sampleMonitorOnce()
    kotlinx.coroutines.delay(500)
    sampleMonitorOnce()
  }
}

fun TvFreedomViewModel.refreshPerAppMonitor() {
  if (state.monitor.loadingApps) return
  setMonitor { copy(loadingApps = true) }
  viewModelScope.launch {
    try {
      val t = ensureConnected() ?: return@launch
      val rows = runCatching {
        withContext(Dispatchers.IO) { MonitorOps(t).readPerApp() }
      }.getOrDefault(emptyList())
      setMonitor { copy(apps = rows) }
    } finally {
      setMonitor { copy(loadingApps = false) }
    }
  }
}

fun TvFreedomViewModel.stopAppFromMonitor(pkg: String) =
  job("Stopping ${appName(pkg)}") {
    val why = Guard.keepReason(pkg, keep = storage.keep())
    if (why.isNotEmpty())
      return@job tell("${appName(pkg)} is protected ($why) and cannot be stopped.")
    val t = ensureConnected() ?: return@job tell("Lost connection to the TV.")
    withContext(Dispatchers.IO) { ExtraOps(t).forceStop(pkg) }
    refreshPerAppMonitor()
  }

fun TvFreedomViewModel.openAppFromMonitor(pkg: String) =
  job("Opening ${appName(pkg)}") {
    val t = ensureConnected() ?: return@job tell("Lost connection to the TV.")
    withContext(Dispatchers.IO) { ExtraOps(t).open(pkg) }
  }

fun TvFreedomViewModel.runDriftAndBenchmark() =
  job("Checking TV health and drift") {
    val t = ensureConnected() ?: return@job tell("Lost connection to the TV.")
    val drift = withContext(Dispatchers.IO) { DriftAudit.checkDrift(t) }
    val bench = withContext(Dispatchers.IO) { DriftAudit.runBenchmark(t) }
    val fw = withContext(Dispatchers.IO) { DriftAudit.auditFirmware(t) }
    setMonitor { copy(drift = drift, benchmark = bench, firmware = fw) }
    update {
      copy(
        notice =
          if (drift.hasDrift) {
            NoticeMessage("Found TV drift after update. Tap Fix drift to re-apply.", isError = true)
          } else {
            NoticeMessage("TV health check complete: no drift found.", isError = false)
          }
      )
    }
  }

fun TvFreedomViewModel.fixDetectedDrift() =
  job("Re-applying TVFreedom settings") {
    val report = state.monitor.drift ?: return@job
    val t = ensureConnected() ?: return@job tell("Lost connection to the TV.")
    withContext(Dispatchers.IO) { DriftAudit.reapplyDrift(t, report) { log(it) } }
    val refreshed = withContext(Dispatchers.IO) { DriftAudit.checkDrift(t) }
    setMonitor { copy(drift = refreshed) }
    update {
      copy(
        notice =
          if (refreshed.hasDrift) {
            NoticeMessage("Some items still need attention.", isError = true)
          } else {
            NoticeMessage("All drifted items restored.", isError = false)
          }
      )
    }
  }

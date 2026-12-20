package io.github.raghavsatyadev.tvfreedom.ui

import androidx.lifecycle.viewModelScope
import io.github.raghavsatyadev.tvfreedom.core.TvInfo
import io.github.raghavsatyadev.tvfreedom.store.SavedTv
import io.github.raghavsatyadev.tvfreedom.tv.ConnectResult
import io.github.raghavsatyadev.tvfreedom.tv.Tv
import io.github.raghavsatyadev.tvfreedom.tv.TvLink
import io.github.raghavsatyadev.tvfreedom.tv.TvOps
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

// Multi-TV management, quiet background discovery, and ON_RESUME auto-reconnect helpers.

/**
 * Watch foreground transitions (`platform.open`): when returning from the background while a TV is open,
 * keep showing its cached state and quietly reconnect a stale ADB socket for up to 10 s.
 */
fun TvFreedomViewModel.observeForegroundReconnect() {
    viewModelScope.launch {
        var wasBg = false
        platform.open.collect { count ->
            if (count == 0) {
                wasBg = true
            } else if (wasBg) {
                wasBg = false
                if (state.info != null && !state.busy) {
                    quietReconnectWindow()
                }
            }
        }
    }
}

private suspend fun TvFreedomViewModel.quietReconnectWindow() {
    val deadline = TimeSource.Monotonic.markNow() + 10.seconds
    val cur = tv
    if (cur != null && cur.connected && runCatching { cur.sh("echo ok") }.getOrNull()?.trim() == "ok") {
        return
    }
    val info = state.info ?: return
    val saved = state.savedTv
    val host = cur?.host ?: saved?.host ?: TvLink.parseAddress(info.host)?.first ?: return
    val port = cur?.port ?: saved?.port ?: TvLink.parseAddress(info.host)?.second ?: 5555
    var triedMdns = false
    while (deadline.hasNotPassedNow() && state.info != null) {
        tryConnectAddress(host, port, timeoutS = 3, expectSerial = info.serial)?.let { ok ->
            cur?.close()
            tv = ok
            return
        }
        if (!triedMdns && info.serial.isNotEmpty()) {
            triedMdns = true
            relocateBySerial(info.serial, wide = false)?.let { moved ->
                cur?.close()
                tv = moved
                val updated = withContext(Dispatchers.IO) {
                    storage.savedTvs.upsert(info.copy(host = moved.address), moved.host, moved.port)
                }
                update { copy(info = info.copy(host = moved.address), savedTv = updated, savedTvs = storage.savedTvs.all()) }
                return
            }
        }
        delay(1_200)
    }
}

fun TvFreedomViewModel.loadSavedTvs() {
    viewModelScope.launch {
        val list = withContext(Dispatchers.IO) { storage.savedTvs.all() }
        val fp = withContext(Dispatchers.IO) { runCatching { link.keyFingerprint() }.getOrDefault("") }
        update { copy(savedTvs = list, keyFingerprint = fp) }
    }
}

/** Quiet rescan while on ConnectScreen: refreshes candidates every 10 s without blocking the UI. */
suspend fun TvFreedomViewModel.quietDiscover() {
    if (state.busy || state.scanning || state.screen != Screen.CONNECT) return
    if (link.localIp() == null) return
    val found = runCatching { withContext(Dispatchers.IO) { link.find() } }.getOrNull() ?: return
    if (state.screen == Screen.CONNECT) {
        update { copy(candidates = found, searched = true) }
    }
}

/** Connect to a remembered TV: tries last ip:port, then relocates by serial over mDNS/LAN if its port or IP moved. */
fun TvFreedomViewModel.connectSaved(saved: SavedTv) {
    discoverJob?.cancel()
    job("Connecting to ${saved.displayName}") {
    typedAddress = saved.address
    val direct = tryConnectAddress(saved.host, saved.port, expectSerial = saved.serial)
    if (direct != null) {
        finishConnect(direct)
        return@job
    }
    if (saved.serial.isNotEmpty() && link.localIp() != null) {
        update { copy(headline = "Finding ${saved.displayName}") }
        val relocated = relocateBySerial(saved.serial, wide = saved.port == 5555)
        if (relocated != null) {
            finishConnect(relocated)
            return@job
        }
    }
    tell("Could not reach ${saved.displayName} (${saved.address}). Check it is on the same Wi-Fi with debugging on.")
    }
}

fun TvFreedomViewModel.renameSavedTv(id: String, name: String) {
    viewModelScope.launch {
        val next = withContext(Dispatchers.IO) { storage.savedTvs.rename(id, name) }
        val cur = state.savedTv?.takeIf { it.id == id }?.let { next.firstOrNull { t -> t.id == id } }
        update { copy(savedTvs = next, savedTv = cur ?: savedTv) }
    }
}

fun TvFreedomViewModel.forgetSavedTv(id: String) {
    viewModelScope.launch {
        val next = withContext(Dispatchers.IO) { storage.savedTvs.forget(id) }
        val disconnectActive = state.savedTv?.id == id
        if (disconnectActive) {
            tv?.close()
            tv = null
            update { copy(savedTvs = next, savedTv = null, info = null, plan = null, screen = Screen.CONNECT) }
        } else {
            update { copy(savedTvs = next) }
        }
    }
}

/**
 * Ensure the active TV socket is alive before running an interactive screen action.
 * Quietly reconnects for up to ~10 s (including mDNS relocation by serial if wireless debugging moved port).
 */
internal suspend fun TvFreedomViewModel.ensureConnected(): Tv? {
    val cur = tv
    if (cur != null && cur.connected) {
        if (runCatching { cur.sh("echo ok") }.getOrNull()?.trim() == "ok") return cur
    }
    val info = state.info ?: return null
    val saved = state.savedTv
    val host = cur?.host ?: saved?.host ?: TvLink.parseAddress(info.host)?.first ?: return null
    val port = cur?.port ?: saved?.port ?: TvLink.parseAddress(info.host)?.second ?: 5555
    repeat(3) { attempt ->
        tryConnectAddress(host, port, timeoutS = 5, expectSerial = info.serial)?.let { reconnected ->
            cur?.close()
            tv = reconnected
            return reconnected
        }
        if (attempt == 1 && info.serial.isNotEmpty()) {
            relocateBySerial(info.serial, wide = false)?.let { moved ->
                cur?.close()
                tv = moved
                val updated = withContext(Dispatchers.IO) { storage.savedTvs.upsert(info.copy(host = moved.address), moved.host, moved.port) }
                update { copy(info = info.copy(host = moved.address), savedTv = updated, savedTvs = storage.savedTvs.all()) }
                return moved
            }
        }
        delay(1500)
    }
    return null
}

/**
 * Connect to [host]:[port]. When [expectSerial] is known, the TV must report the same ro.serialno,
 * otherwise another TV now on that address would get every later command.
 */
private suspend fun TvFreedomViewModel.tryConnectAddress(host: String, port: Int, timeoutS: Long = 15, expectSerial: String = ""): Tv? {
    val candidate = link.tv(host, port)
    val ok = candidate.connect(timeoutS) == ConnectResult.Ok &&
        (expectSerial.isEmpty() || runCatching { TvOps(candidate, candidate.address).getprop("ro.serialno") }.getOrNull() == expectSerial)
    if (ok) return candidate
    candidate.close()
    return null
}

internal suspend fun TvFreedomViewModel.relocateBySerial(serial: String, wide: Boolean): Tv? {
    val found = if (wide) link.find() else link.mdns()
    for (c in found.filter { !it.pairing }) {
        val (h, p) = TvLink.parseAddress(c.address) ?: continue
        val t = link.tv(h, p)
        if (t.connect(8) == ConnectResult.Ok && runCatching { TvOps(t, c.address).getprop("ro.serialno") }.getOrNull() == serial) {
            return t
        }
        t.close()
    }
    return null
}

internal suspend fun TvFreedomViewModel.finishConnect(t: Tv): TvInfo? {
    val ops = TvOps(t, t.address)
    if (!ops.isTv()) {
        t.close()
        tell("${t.address} is not a TV.")
        return null
    }
    ops.key("KEYCODE_WAKEUP")
    val info = ops.identify()
    tv?.close()
    tv = t
    settings.lastAddress = t.address
    typedAddress = t.address
    val saved = withContext(Dispatchers.IO) { storage.savedTvs.upsert(info, t.host, t.port) }
    val allSaved = withContext(Dispatchers.IO) { storage.savedTvs.all() }
    log("TV: ${info.brand} ${info.model} (${info.device}), Android ${info.android}")
    update {
        copy(
            info = info,
            savedTv = saved,
            savedTvs = allSaved,
            plan = null,
            monitor = MonitorUi(),
            apps = AppsUi(),
            files = FilesUi(),
            tweaks = TweaksUi(),
            shell = ShellUi(),
            access = AccessUi(),
            showPair = false,
            screen = if (screen == Screen.SETUP) Screen.SETUP else Screen.TV,
        )
    }
    refreshTvVitalsQuietly()
    return info
}

package io.github.raghavsatyadev.tvfreedom.ui

import androidx.lifecycle.viewModelScope
import io.github.raghavsatyadev.tvfreedom.tv.AppOps
import io.github.raghavsatyadev.tvfreedom.tv.HomeOps
import io.github.raghavsatyadev.tvfreedom.tv.RemoteMode
import io.github.raghavsatyadev.tvfreedom.tv.RemoteSession
import io.github.raghavsatyadev.tvfreedom.tv.STREAMING_CATALOG
import io.github.raghavsatyadev.tvfreedom.tv.StreamingService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class RemoteUi(
    val mode: RemoteMode = RemoteMode.DPAD,
    val fixedVolume: Boolean = false,
    val haptics: Boolean = true,
    val uhidError: String = "",
    val shortcuts: List<StreamingService> = emptyList(),
    val installedApps: List<Pair<String, String>> = emptyList(),
    val appIcons: Map<String, ByteArray> = emptyMap(),
    val ready: Boolean = false,
)

private var activeRemote: RemoteSession? = null

/** Mouse and gamepad packets carry absolute button state: one consumer runs them in arrival order. */
private var remoteEvents: Channel<suspend () -> Unit>? = null

internal fun TvFreedomViewModel.setRemote(f: RemoteUi.() -> RemoteUi) = update { copy(remote = remote.f()) }

fun TvFreedomViewModel.openRemote() {
    update { copy(screen = Screen.REMOTE, notice = "", remote = RemoteUi(haptics = settings.remoteHaptics)) }
    remoteEvents?.close()
    val events = Channel<suspend () -> Unit>(Channel.UNLIMITED)
    remoteEvents = events
    viewModelScope.launch(Dispatchers.IO) { for (event in events) runCatching { event() } }
    viewModelScope.launch {
        val t = ensureConnected() ?: return@launch tell("Lost connection to the TV.")
        if (remoteEvents !== events) return@launch // closed while the connection was being made
        val session = RemoteSession(t)
        activeRemote?.close()
        activeRemote = session
        val dex = withContext(Dispatchers.IO) { storage.helperDex() }
        withContext(Dispatchers.IO) { session.start(dex) }
        val fixedVol = withContext(Dispatchers.IO) { RemoteSession.isFixedVolume(t) }
        val tvPkgs = runCatching { withContext(Dispatchers.IO) { HomeOps(t).tvApps() } }.getOrDefault(emptyList())
        val appLabels = buildMap<String, String> {
            putAll(state.designs.appLabels)
            state.apps.apps.forEach { if (it.label.isNotBlank()) put(it.pkg, it.label) }
        }
        val knownIcons = buildMap<String, ByteArray> {
            putAll(state.designs.appIcons)
            state.apps.apps.forEach { a -> a.iconPng?.let { put(a.pkg, it) } }
        }
        val installedList = tvPkgs.map { pkg ->
            val name = STREAMING_CATALOG.firstOrNull { it.pkg == pkg }?.name ?: appLabels[pkg] ?: appName(pkg)
            pkg to name
        }.sortedBy { it.second.lowercase() }

        val savedShort = settings.remoteShortcuts.split(',').map { it.trim() }.filter { it.isNotEmpty() }
        val shortcuts = if (savedShort.isNotEmpty()) {
            savedShort.take(3).map { pkg ->
                val name = STREAMING_CATALOG.firstOrNull { it.pkg == pkg }?.name ?: appLabels[pkg] ?: appName(pkg)
                StreamingService(name, pkg)
            }
        } else {
            val onTv = STREAMING_CATALOG.filter { it.pkg in tvPkgs }.take(3)
            onTv.ifEmpty { STREAMING_CATALOG.take(3) }
        }
        setRemote {
            copy(
                fixedVolume = fixedVol,
                shortcuts = shortcuts,
                installedApps = installedList,
                appIcons = knownIcons,
                ready = true,
            )
        }
        // Fetch any missing app labels and icons from the TV in the background for the launcher grid.
        if (dex != null && tvPkgs.any { it !in knownIcons }) {
            viewModelScope.launch {
                val meta = withContext(Dispatchers.IO) {
                    runCatching { AppOps(t).readLabelsAndIcons(dex) }.getOrDefault(emptyMap())
                }
                if (meta.isNotEmpty() && remoteEvents === events) {
                    val updatedIcons = knownIcons.toMutableMap()
                    val updatedLabels = appLabels.toMutableMap()
                    meta.forEach { (pkg, pair) ->
                        if (pair.first.isNotBlank()) updatedLabels[pkg] = pair.first
                        pair.second?.let { updatedIcons[pkg] = it }
                    }
                    val updatedList = tvPkgs.map { pkg ->
                        val name = STREAMING_CATALOG.firstOrNull { it.pkg == pkg }?.name
                            ?: updatedLabels[pkg]
                            ?: appName(pkg)
                        pkg to name
                    }.sortedBy { it.second.lowercase() }
                    setRemote { copy(installedApps = updatedList, appIcons = updatedIcons) }
                }
            }
        }
    }
}

fun TvFreedomViewModel.closeRemote() {
    remoteEvents?.close()
    remoteEvents = null
    val session = activeRemote ?: return
    activeRemote = null
    viewModelScope.launch(Dispatchers.IO) { session.close() }
}

fun TvFreedomViewModel.setRemoteMode(mode: RemoteMode) {
    setRemote { copy(mode = mode, uhidError = "") }
    viewModelScope.launch(Dispatchers.IO) {
        val session = activeRemote ?: return@launch
        when (mode) {
            RemoteMode.DPAD, RemoteMode.TOUCHPAD -> session.closeHid()
            RemoteMode.POINTER -> {
                val err = session.initMouse()
                if (err != null) setRemote { copy(uhidError = err) }
            }
            RemoteMode.GAMEPAD -> {
                val err = session.initGamepad()
                if (err != null) setRemote { copy(uhidError = err) }
            }
        }
    }
}

fun TvFreedomViewModel.remoteKey(code: Int) {
    viewModelScope.launch(Dispatchers.IO) {
        val session = activeRemote
        if (session != null) session.key(code)
        else tv?.let { runCatching { it.sh("input keyevent $code") } }
    }
}

fun TvFreedomViewModel.remoteText(text: String) {
    if (text.isEmpty()) return
    viewModelScope.launch(Dispatchers.IO) {
        activeRemote?.text(text)
    }
}

fun TvFreedomViewModel.remoteMouse(buttons: Int, dx: Int, dy: Int, wheel: Int = 0) {
    remoteEvents?.trySend { activeRemote?.sendMouse(buttons, dx, dy, wheel) }
}

fun TvFreedomViewModel.remoteGamepad(buttonMask: Int, hat: Int, lx: Int, ly: Int) {
    remoteEvents?.trySend { activeRemote?.sendGamepad(buttonMask, hat, lx, ly) }
}

fun TvFreedomViewModel.toggleRemoteHaptics() {
    val next = !state.remote.haptics
    settings.remoteHaptics = next
    setRemote { copy(haptics = next) }
}

fun TvFreedomViewModel.setRemoteShortcuts(pkgs: List<String>) {
    val limited = pkgs.distinct().take(3)
    settings.remoteShortcuts = limited.joinToString(",")
    val appLabels = state.remote.installedApps.toMap()
    val services = limited.map { pkg ->
        val name = STREAMING_CATALOG.firstOrNull { it.pkg == pkg }?.name ?: appLabels[pkg] ?: appName(pkg)
        StreamingService(name, pkg)
    }
    setRemote { copy(shortcuts = services) }
}

fun TvFreedomViewModel.remoteLaunchApp(pkg: String) {
    viewModelScope.launch {
        val t = ensureConnected() ?: return@launch tell("Lost connection to the TV.")
        runCatching { withContext(Dispatchers.IO) { AppOps(t).openApp(pkg) } }
            .onFailure { tell("Could not open ${appName(pkg)}: ${it.message}") }
    }
}

fun TvFreedomViewModel.remoteScreenOff() {
    viewModelScope.launch {
        val t = ensureConnected() ?: return@launch tell("Lost connection to the TV.")
        val sdk = state.info?.sdk?.toIntOrNull() ?: withContext(Dispatchers.IO) { HomeOps(t).sdk() }
        val session = activeRemote
        val msg = withContext(Dispatchers.IO) {
            session?.screenOffKeepAudio(sdk) ?: RemoteSession.screenOffKeepAudio(t, sdk)
        }
        update { copy(notice = msg) }
    }
}

fun TvFreedomViewModel.remoteScreenOn() {
    viewModelScope.launch(Dispatchers.IO) {
        activeRemote?.screenOn() ?: tv?.let { runCatching { it.sh("input keyevent 224") } }
    }
}

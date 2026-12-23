package io.github.raghavsatyadev.tvfreedom.ui

import androidx.lifecycle.viewModelScope
import io.github.raghavsatyadev.tvfreedom.core.DISABLE
import io.github.raghavsatyadev.tvfreedom.core.Removal
import io.github.raghavsatyadev.tvfreedom.store.ApkSigCheck
import io.github.raghavsatyadev.tvfreedom.store.stampNow
import io.github.raghavsatyadev.tvfreedom.tv.AltLauncher
import io.github.raghavsatyadev.tvfreedom.tv.AppOps
import io.github.raghavsatyadev.tvfreedom.tv.HomeOps
import io.github.raghavsatyadev.tvfreedom.tv.TweaksOps
import io.github.raghavsatyadev.tvfreedom.tv.TweaksState
import io.github.raghavsatyadev.tvfreedom.tv.TvOps
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class PendingLauncherDownload(
    val launcher: AltLauncher,
    val tag: String,
    val bytes: ByteArray,
    val sig: ApkSigCheck,
)

data class TweaksUi(
    val state: TweaksState = TweaksState(),
    val loading: Boolean = false,
    val screenshotPng: ByteArray? = null,
    val pendingDownload: PendingLauncherDownload? = null,
    val askAccessibility: AltLauncher? = null,
)

internal fun TvFreedomViewModel.setTweaks(f: TweaksUi.() -> TweaksUi) = update { copy(tweaks = tweaks.f()) }

fun TvFreedomViewModel.openTweaks() {
    update { copy(screen = Screen.TWEAKS, notice = "") }
    refreshTweaks()
}

fun TvFreedomViewModel.refreshTweaks() {
    setTweaks { copy(loading = true) }
    viewModelScope.launch {
        try {
            val t = ensureConnected() ?: return@launch tell("Lost connection to the TV.")
            val st = withContext(Dispatchers.IO) { TweaksOps(t).readState() }
            setTweaks { copy(state = st) }
        } catch (e: Exception) {
            tell("Could not read tweaks: ${e.message}")
        } finally {
            setTweaks { copy(loading = false) }
        }
    }
}

private suspend fun TvFreedomViewModel.cleanupFailedTweak(t: io.github.raghavsatyadev.tvfreedom.tv.Tv, dir: okio.Path) {
    val lines = storage.undoLines(dir)
    if (lines.isEmpty()) {
        storage.clearRun(dir)
        return
    }
    val res = io.github.raghavsatyadev.tvfreedom.tv.Undo.run(t, lines)
    res.messages.forEach(::log)
    if (res.failed.isEmpty()) storage.clearRun(dir)
    else storage.writeUndoLines(dir, res.failed)
}

fun TvFreedomViewModel.applyLivePrivateDns(enable: Boolean, host: String) = job(if (enable) "Setting Private DNS" else "Turning off Private DNS") {
    val t = ensureConnected() ?: return@job tell("Lost connection to the TV.")
    val info = state.info
    val (ok, msg) = withContext(Dispatchers.IO) {
        val dir = info?.let { storage.writeExtraRun(it, emptyList()) }
        val res = TweaksOps(t).setPrivateDns(enable, host) { line -> dir?.let { storage.addUndo(it, line) } }
        if (!res.first && dir != null) cleanupFailedTweak(t, dir)
        res
    }
    val st = withContext(Dispatchers.IO) { TweaksOps(t).readState() }
    setTweaks { copy(state = st) }
    if (ok) update { copy(notice = msg) } else tell(msg)
}

fun TvFreedomViewModel.applyLiveAnimations(scale: String) = job("Updating animation speed") {
    val t = ensureConnected() ?: return@job tell("Lost connection to the TV.")
    val info = state.info
    val (ok, msg) = withContext(Dispatchers.IO) {
        val dir = info?.let { storage.writeExtraRun(it, emptyList()) }
        val res = TweaksOps(t).setAnimations(scale) { line -> dir?.let { storage.addUndo(it, line) } }
        if (!res.first && dir != null) cleanupFailedTweak(t, dir)
        res
    }
    val st = withContext(Dispatchers.IO) { TweaksOps(t).readState() }
    setTweaks { copy(state = st) }
    if (ok) update { copy(notice = msg) } else tell(msg)
}

fun TvFreedomViewModel.clearTvCaches() = job("Clearing app caches") {
    val t = ensureConnected() ?: return@job tell("Lost connection to the TV.")
    val freedMb = withContext(Dispatchers.IO) { TweaksOps(t).clearCaches() }
    val st = withContext(Dispatchers.IO) { TweaksOps(t).readState() }
    setTweaks { copy(state = st) }
    update {
        copy(notice = if (freedMb > 0L) "Cleared app caches and freed ~$freedMb MB." else "App caches trimmed.")
    }
}

fun TvFreedomViewModel.captureTvScreenshot() = job("Taking TV screenshot") {
    val t = ensureConnected() ?: return@job tell("Lost connection to the TV.")
    val png = withContext(Dispatchers.IO) { HomeOps(t).screenshot() }
        ?: return@job tell("Could not capture a screenshot from this TV.")
    setTweaks { copy(screenshotPng = png) }
}

fun TvFreedomViewModel.saveCapturedScreenshot() = job("Saving screenshot") {
    val png = state.tweaks.screenshotPng ?: return@job
    val tmpDir = withContext(Dispatchers.IO) { storage.tempDir("shots") }
    val name = "tv-screenshot-${stampNow()}.png"
    val local = tmpDir / name
    try {
        withContext(Dispatchers.IO) { storage.writePng(local, png) }
        val saved = withContext(Dispatchers.IO) { platform.saveToPhone(local, name, "image/png", pictures = true) }
        update { copy(notice = "Saved screenshot to $saved.") }
    } finally {
        withContext(Dispatchers.IO) { storage.deletePath(local) }
    }
}

/** Download a 3rd-party launcher from its official GitHub release, inspect its signer, and ask confirmation before installing. */
fun TvFreedomViewModel.downloadAltLauncher(launcher: AltLauncher) = job("Downloading ${launcher.name}") {
    val t = ensureConnected() ?: return@job tell("Lost connection to the TV.")
    if (launcher.pkg == HomeOps.LAUNCHER) {
        val (bytes, _) = withContext(Dispatchers.IO) { launcher() }
        val out = withContext(Dispatchers.IO) { AppOps(t).installBytes(bytes) }
        if ("Success" !in out) return@job tell("Could not install ${launcher.name}: $out")
        refreshTweaks()
        update { copy(notice = "Installed ${launcher.name}. Tap Make home screen to use it.") }
        return@job
    }
    val abi = withContext(Dispatchers.IO) { TvOps(t, t.address).getprop("ro.product.cpu.abi") }
    val (url, tag) = withContext(Dispatchers.IO) {
        TweaksOps.resolveGitHubApkUrl(platform.net, launcher.githubRepo, launcher.assetHint, abi)
    }
    update { copy(headline = "Downloading ${launcher.name} ($tag)") }
    val bytes = withContext(Dispatchers.IO) { platform.net.get(url) }
    val sig = withContext(Dispatchers.IO) { platform.verifyApkSignature(bytes, launcher.pkg, emptySet()) }
    if (sig.pkg != launcher.pkg) {
        return@job tell("Refused to install: downloaded APK package (${sig.pkg}) does not match ${launcher.pkg}.")
    }
    setTweaks { copy(pendingDownload = PendingLauncherDownload(launcher, tag, bytes, sig)) }
}

fun TvFreedomViewModel.cancelLauncherDownload() = setTweaks { copy(pendingDownload = null) }

fun TvFreedomViewModel.confirmLauncherDownload() = job("Installing launcher on TV") {
    val dl = state.tweaks.pendingDownload ?: return@job
    setTweaks { copy(pendingDownload = null) }
    val t = ensureConnected() ?: return@job tell("Lost connection to the TV.")
    val out = withContext(Dispatchers.IO) { AppOps(t).installBytes(dl.bytes) }
    if ("Success" !in out) return@job tell("Install failed: $out")
    val st = withContext(Dispatchers.IO) { TweaksOps(t).readState() }
    setTweaks { copy(state = st) }
    update { copy(notice = "Installed ${dl.launcher.name} ${dl.sig.versionName}. Tap Make home screen to switch.") }
}

fun TvFreedomViewModel.activateAltLauncher(launcher: AltLauncher, disableStock: Boolean) = job("Switching home screen") {
    val t = ensureConnected() ?: return@job tell("Lost connection to the TV.")
    val info = state.info ?: return@job
    val stock = state.tweaks.state.stockHomePkg
    val recordStock = disableStock && stock.isNotEmpty() && stock != launcher.pkg
    val runDir = if (recordStock) {
        withContext(Dispatchers.IO) {
            storage.writeHomeRun(info, 4, listOf(Removal(stock, DISABLE, 4, "Replaced by ${launcher.name}", "tweaks")), emptyMap())
        }
    } else null
    val res = withContext(Dispatchers.IO) { TweaksOps(t).switchHome(launcher.pkg, stock, disableStock) }
    val ok = res.ok
    val msg = res.message
    if (runDir != null) {
        withContext(Dispatchers.IO) {
            if (ok) storage.markVerified(runDir, true)
            else if (!res.stockLeftDisabled) storage.clearRun(runDir)
        }
    }
    val st = withContext(Dispatchers.IO) { TweaksOps(t).readState() }
    setTweaks {
        copy(
            state = st,
            askAccessibility = if (ok && launcher.accessibilityService != null) launcher else null,
        )
    }
    if (ok) update { copy(notice = msg) } else tell(msg)
}

fun TvFreedomViewModel.restoreStockHomeScreen() = job("Restoring TV's home screen") {
    val t = ensureConnected() ?: return@job tell("Lost connection to the TV.")
    val stock = state.tweaks.state.stockHomePkg
    val (ok, msg) = withContext(Dispatchers.IO) { TweaksOps(t).restoreStockHome(stock) }
    val st = withContext(Dispatchers.IO) { TweaksOps(t).readState() }
    setTweaks { copy(state = st) }
    if (ok) update { copy(notice = msg) } else tell(msg)
}

fun TvFreedomViewModel.dismissAccessibilityAsk() = setTweaks { copy(askAccessibility = null) }

fun TvFreedomViewModel.confirmLauncherAccessibility() = job("Enabling launcher accessibility") {
    val launcher = state.tweaks.askAccessibility ?: return@job
    setTweaks { copy(askAccessibility = null) }
    val svc = launcher.accessibilityService ?: return@job
    val t = ensureConnected() ?: return@job tell("Lost connection to the TV.")
    val msg = withContext(Dispatchers.IO) { TweaksOps(t).enableAccessibility(svc) }
    update { copy(notice = msg) }
}

fun TvFreedomViewModel.fixBrokenChromecast() = job("Checking Chromecast") {
    val t = ensureConnected() ?: return@job tell("Lost connection to the TV.")
    val (ok, msg) = withContext(Dispatchers.IO) { TweaksOps(t).fixChromecast() }
    if (ok) update { copy(notice = msg) } else tell(msg)
}

fun TvFreedomViewModel.toggleSafeRedirect(enable: Boolean) = job(if (enable) "Enabling Safe Redirect" else "Disabling Safe Redirect") {
    val t = ensureConnected() ?: return@job tell("Lost connection to the TV.")
    val info = state.info
    val brand = info?.brand.orEmpty()
    val (ok, msg) = withContext(Dispatchers.IO) {
        if (enable) {
            val dir = info?.let { storage.writeExtraRun(it, emptyList()) }
            val res = io.github.raghavsatyadev.tvfreedom.tv.SafeRedirectOps.enableSafeRedirect(t, brand) { line ->
                dir?.let { storage.addUndo(it, line) }
            }
            if (!res.first && dir != null) cleanupFailedTweak(t, dir)
            else if (dir != null && storage.undoLines(dir).isEmpty()) storage.clearRun(dir)
            res
        } else {
            val savedAlarm = info?.let { i ->
                storage.allRuns(i).flatMap { storage.undoLines(it) }
                    .firstOrNull { it.startsWith("setting global alarm_manager_constants ") }
                    ?.substringAfter("setting global alarm_manager_constants ")
            }
            io.github.raghavsatyadev.tvfreedom.tv.SafeRedirectOps.disableSafeRedirect(t, savedAlarm)
        }
    }
    val st = withContext(Dispatchers.IO) { TweaksOps(t).readState() }
    setTweaks { copy(state = st) }
    if (ok) update { copy(notice = msg) } else tell(msg)
}

fun TvFreedomViewModel.fixTvNtpClock() = job("Configuring NTP clock sync") {
    val t = ensureConnected() ?: return@job tell("Lost connection to the TV.")
    val info = state.info
    val (ok, msg) = withContext(Dispatchers.IO) {
        val dir = info?.let { storage.writeExtraRun(it, emptyList()) }
        val res = TweaksOps(t).fixNtpClock { line -> dir?.let { storage.addUndo(it, line) } }
        if (!res.first && dir != null) cleanupFailedTweak(t, dir)
        res
    }
    if (ok) update { copy(notice = msg) } else tell(msg)
}

fun TvFreedomViewModel.resetTvOverscan() = job("Resetting HDMI overscan") {
    val t = ensureConnected() ?: return@job tell("Lost connection to the TV.")
    val info = state.info
    val (ok, msg) = withContext(Dispatchers.IO) {
        val dir = info?.let { storage.writeExtraRun(it, emptyList()) }
        val res = TweaksOps(t).resetOverscan { line -> dir?.let { storage.addUndo(it, line) } }
        if (dir != null && (!res.first || storage.undoLines(dir).isEmpty())) storage.clearRun(dir)
        res
    }
    if (ok) update { copy(notice = msg) } else tell(msg)
}

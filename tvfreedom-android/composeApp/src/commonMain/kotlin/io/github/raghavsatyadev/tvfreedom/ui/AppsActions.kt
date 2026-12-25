package io.github.raghavsatyadev.tvfreedom.ui

import androidx.lifecycle.viewModelScope
import io.github.raghavsatyadev.tvfreedom.core.DISABLE
import io.github.raghavsatyadev.tvfreedom.core.ListEntry
import io.github.raghavsatyadev.tvfreedom.core.Removal
import io.github.raghavsatyadev.tvfreedom.store.ApkInspectResult
import io.github.raghavsatyadev.tvfreedom.store.ApkMeta
import io.github.raghavsatyadev.tvfreedom.tv.AppOps
import io.github.raghavsatyadev.tvfreedom.tv.ExtraOps
import io.github.raghavsatyadev.tvfreedom.tv.InstalledVersion
import io.github.raghavsatyadev.tvfreedom.tv.Parse
import io.github.raghavsatyadev.tvfreedom.tv.TvApp
import io.github.raghavsatyadev.tvfreedom.tv.TvOps
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class AppFilter(val label: String) { ALL("All"), USER("Your apps"), RUNNING("Running"), DISABLED("Off"), SYSTEM("System") }

data class PendingInstall(
    val meta: ApkMeta,
    val installed: InstalledVersion?,
) {
    val isUpdate: Boolean get() = installed != null && meta.versionCode >= installed.versionCode
    val isDowngrade: Boolean get() = installed != null && meta.versionCode < installed.versionCode
}

/** Confirmed TV app enable/disable transition used to trigger a truthful post-ack flight. */
data class AppToggleEvent(
    val id: Long,
    val pkg: String,
    val label: String,
    val disabled: Boolean,
)

data class AppsUi(
    val apps: List<TvApp> = emptyList(),
    val filter: AppFilter = AppFilter.ALL,
    val loading: Boolean = false,
    val lastSeenMs: Long = 0L,
    val pendingInstall: PendingInstall? = null,
    val installProgress: Float? = null,
    val lastToggleEvent: AppToggleEvent? = null,
)

private var nextAppToggleEventId = 0L

internal fun TvFreedomViewModel.setApps(f: AppsUi.() -> AppsUi) = update { copy(apps = apps.f()) }

fun TvFreedomViewModel.openApps() {
    update { copy(screen = Screen.APPS, notice = "") }
    val savedId = state.savedTv?.id
    if (state.apps.apps.isEmpty() && savedId != null) {
        viewModelScope.launch {
            val cached = withContext(Dispatchers.IO) { storage.tvCache.loadApps(savedId) }
            if (cached != null && state.apps.apps.isEmpty()) {
                setApps { copy(apps = cached.apps, lastSeenMs = cached.savedAtMs) }
            }
            refreshApps()
        }
    } else if (state.apps.apps.isEmpty()) {
        refreshApps()
    }
}

fun TvFreedomViewModel.setAppFilter(filter: AppFilter) = setApps { copy(filter = filter) }

fun TvFreedomViewModel.refreshApps() {
    if (state.apps.loading) return
    setApps { copy(loading = true) }
    viewModelScope.launch {
        try {
            val t = ensureConnected() ?: return@launch tell("Lost connection to the TV.")
            val keep = withContext(Dispatchers.IO) { storage.keep() }
            val dex = withContext(Dispatchers.IO) { storage.helperDex() }
            val list = withContext(Dispatchers.IO) { AppOps(t).loadApps(keep, dex) }
            val nowMs = kotlin.time.Clock.System.now().toEpochMilliseconds()
            setApps { copy(apps = list, lastSeenMs = nowMs) }
            state.savedTv?.let { saved ->
                withContext(Dispatchers.IO) { storage.tvCache.saveApps(saved.id, list, nowMs) }
                val updated = withContext(Dispatchers.IO) {
                    storage.savedTvs.updateCache(
                        id = saved.id,
                        appsCount = list.size,
                        disabledCount = list.count { it.isDisabled },
                    )
                }
                update { copy(savedTvs = updated, savedTv = updated.firstOrNull { it.id == saved.id } ?: savedTv) }
            }
        } catch (e: Exception) {
            tell("Could not load apps: ${e.message}")
        } finally {
            setApps { copy(loading = false) }
        }
    }
}

fun TvFreedomViewModel.openTvApp(app: TvApp) = job("Opening ${app.label}") {
    val t = ensureConnected() ?: return@job tell("Lost connection to the TV.")
    withContext(Dispatchers.IO) { AppOps(t).openApp(app.pkg) }
}

fun TvFreedomViewModel.openTvStore(pkg: String? = null) = job("Opening TV store") {
    val t = ensureConnected() ?: return@job tell("Lost connection to the TV.")
    withContext(Dispatchers.IO) { AppOps(t).openStore(pkg) }
}

fun TvFreedomViewModel.stopTvApp(app: TvApp) = job("Stopping ${app.label}") {
    if (app.isProtected) return@job tell("${app.label} is protected (${app.guardReason}) and cannot be stopped.")
    val t = ensureConnected() ?: return@job tell("Lost connection to the TV.")
    val out = withContext(Dispatchers.IO) { ExtraOps(t).forceStop(app.pkg).trim() }
    if (out.contains("Exception", ignoreCase = true) || out.contains("Error", ignoreCase = true)) {
        return@job tell("Could not stop ${app.label}: $out")
    }
    setApps { copy(apps = apps.map { if (it.pkg == app.pkg) it.copy(isRunning = false) else it }) }
}

fun TvFreedomViewModel.toggleTvAppEnabled(app: TvApp) = job(if (app.isDisabled) "Turning on ${app.label}" else "Turning off ${app.label}") {
    if (!app.isDisabled && app.isProtected) return@job tell("${app.label} is protected (${app.guardReason}) and cannot be turned off.")
    val t = ensureConnected() ?: return@job tell("Lost connection to the TV.")
    val info = state.info ?: return@job
    val ops = TvOps(t, t.address)
    if (app.isDisabled) {
        val out = withContext(Dispatchers.IO) { ops.enable(app.pkg) }
        if (!Parse.isEnableOk(out)) return@job tell("Could not turn on ${app.label}: ${out.ifEmpty { "refused by TV" }}")
        val event = AppToggleEvent(++nextAppToggleEventId, app.pkg, app.label, disabled = false)
        setApps {
            copy(
                apps = apps.map { if (it.pkg == app.pkg) it.copy(isDisabled = false) else it },
                lastToggleEvent = event,
            )
        }
    } else {
        // Record in TVFreedom run history before changing the TV so Restore can undo it.
        val out = withContext(Dispatchers.IO) {
            val dir = storage.writeHomeRun(info, 3, listOf(Removal(app.pkg, DISABLE, 3, "Turned off in Apps", "apps")), emptyMap())
            val res = ops.apply(ListEntry(DISABLE, app.pkg, "Turned off in Apps"))
            if (Parse.isApplyOk(DISABLE, res)) storage.markVerified(dir, true) else storage.clearRun(dir)
            res
        }
        if (!Parse.isApplyOk(DISABLE, out)) return@job tell("Could not turn off ${app.label}: ${out.ifEmpty { "refused by TV" }}")
        val event = AppToggleEvent(++nextAppToggleEventId, app.pkg, app.label, disabled = true)
        setApps {
            copy(
                apps = apps.map { if (it.pkg == app.pkg) it.copy(isDisabled = true, isRunning = false) else it },
                lastToggleEvent = event,
            )
        }
    }
}

fun TvFreedomViewModel.uninstallTvApp(app: TvApp) = job("Uninstalling ${app.label}") {
    if (!app.isUser) return@job tell("Only apps you installed can be uninstalled. Built-in apps can only be turned off.")
    if (app.isProtected) return@job tell("${app.label} is protected (${app.guardReason}) and cannot be uninstalled.")
    val t = ensureConnected() ?: return@job tell("Lost connection to the TV.")
    val currentHome = withContext(Dispatchers.IO) { TvOps(t, t.address).homeActivity().substringBefore('/') }
    if (app.pkg == currentHome) return@job tell("${app.label} is the active home screen and cannot be uninstalled.")
    val out = withContext(Dispatchers.IO) { ExtraOps(t).uninstall(app.pkg) }
    if ("Success" !in out) return@job tell("Could not uninstall ${app.label}: $out")
    setApps { copy(apps = apps.filterNot { it.pkg == app.pkg }) }
    update { copy(notice = "Uninstalled ${app.label}.") }
}

/** Called when user picks an APK, split APKs, or .apks/.xapk/.apkm bundle from the phone. */
fun TvFreedomViewModel.onApkPicked(result: ApkInspectResult) {
    when (result) {
        is ApkInspectResult.Failed -> tell(result.why)
        is ApkInspectResult.Ok -> {
            viewModelScope.launch {
                val t = ensureConnected()
                val existing = if (t != null) {
                    runCatching { withContext(Dispatchers.IO) { AppOps(t).installedVersion(result.meta.pkg) } }.getOrNull()
                } else null
                setApps { copy(pendingInstall = PendingInstall(result.meta, existing)) }
            }
        }
    }
}

fun TvFreedomViewModel.cancelPendingInstall() {
    val pending = state.apps.pendingInstall ?: return
    setApps { copy(pendingInstall = null, installProgress = null) }
    viewModelScope.launch(Dispatchers.IO) { storage.deletePath(pending.meta.stagingDir) }
}

fun TvFreedomViewModel.confirmPendingInstall() = job("Installing on TV") {
    val pending = state.apps.pendingInstall ?: return@job
    val t = ensureConnected() ?: return@job tell("Lost connection to the TV.")
    setApps { copy(installProgress = 0f) }
    try {
        val out = withContext(Dispatchers.IO) {
            AppOps(t).installSplits(pending.meta.splits, allowDowngrade = pending.isDowngrade) { sent, total ->
                val frac = (sent.toFloat() / total.coerceAtLeast(1L)).coerceIn(0f, 1f)
                setApps { copy(installProgress = frac) }
            }
        }
        if ("Success" !in out) {
            tell("Install failed: $out")
        } else {
            setApps { copy(pendingInstall = null, installProgress = null) }
            withContext(Dispatchers.IO) { storage.deletePath(pending.meta.stagingDir) }
            update { copy(notice = "Installed ${pending.meta.label} (${pending.meta.versionName.ifEmpty { "ok" }}).") }
            refreshApps()
        }
    } finally {
        setApps { copy(installProgress = null) }
    }
}

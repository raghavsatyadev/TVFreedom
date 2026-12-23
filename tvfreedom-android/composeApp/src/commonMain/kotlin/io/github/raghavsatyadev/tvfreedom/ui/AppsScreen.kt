@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.tvfreedom.store.formatAge
import io.github.raghavsatyadev.tvfreedom.tv.MonitorParse
import io.github.raghavsatyadev.tvfreedom.tv.TvApp
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.window.DialogProperties

/** Stateful shell for App manager + APK / split / bundle sideloader + TV app store launcher. */
@Composable
fun AppsScreen(vm: TvFreedomViewModel) {
    val pickApk = rememberApkPicker(vm::onApkPicked)
    var hideCritical by rememberSaveable { mutableStateOf(vm.settings.hideCriticalSystemPackages) }
    AppsContent(
        state = vm.state,
        hideCritical = hideCritical,
        onToggleHideCritical = {
            hideCritical = it
            vm.settings.hideCriticalSystemPackages = it
        },
        onBack = { vm.go(Screen.TV) },
        onPickApk = pickApk,
        onOpenStore = { vm.openTvStore() },
        onRefresh = vm::refreshApps,
        onFilter = vm::setAppFilter,
        onOpenApp = vm::openTvApp,
        onStopApp = vm::stopTvApp,
        onToggleEnable = vm::toggleTvAppEnabled,
        onUninstall = vm::uninstallTvApp,
        onConfirmInstall = vm::confirmPendingInstall,
        onCancelInstall = vm::cancelPendingInstall,
    )
}

/** Stateless, previewable Apps & Sideloader screen. */
@Composable
fun AppsContent(
    state: UiState,
    hideCritical: Boolean = true,
    onToggleHideCritical: (Boolean) -> Unit = {},
    onBack: () -> Unit = {},
    onPickApk: () -> Unit = {},
    onOpenStore: () -> Unit = {},
    onRefresh: () -> Unit = {},
    onFilter: (AppFilter) -> Unit = {},
    onOpenApp: (TvApp) -> Unit = {},
    onStopApp: (TvApp) -> Unit = {},
    onToggleEnable: (TvApp) -> Unit = {},
    onUninstall: (TvApp) -> Unit = {},
    onConfirmInstall: () -> Unit = {},
    onCancelInstall: () -> Unit = {},
) {
    val a = state.apps
    var query by rememberSaveable { mutableStateOf("") }
    var expandedPkg by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmToggle by remember { mutableStateOf<TvApp?>(null) }
    var confirmUninstall by remember { mutableStateOf<TvApp?>(null) }

    val filtered = remember(a.apps, a.filter, query, hideCritical) {
        val q = query.trim().lowercase()
        a.apps.filter { app ->
            if (hideCritical && app.isProtected) return@filter false
            val matchesFilter = when (a.filter) {
                AppFilter.ALL -> true
                AppFilter.USER -> app.isUser
                AppFilter.RUNNING -> app.isRunning
                AppFilter.DISABLED -> app.isDisabled
                AppFilter.SYSTEM -> !app.isUser
            }
            matchesFilter && (q.isEmpty() || q in app.label.lowercase() || q in app.pkg.lowercase())
        }
    }

    val age = formatAge(a.lastSeenMs)
    val sub = when {
        a.apps.isNotEmpty() && age.isNotEmpty() -> "${io.github.raghavsatyadev.tvfreedom.core.Text.count(a.apps.size, "app")} · last seen $age"
        a.apps.isNotEmpty() -> "${io.github.raghavsatyadev.tvfreedom.core.Text.count(a.apps.size, "app")} on TV"
        else -> state.savedTv?.displayName
    }

    Page(
        title = "Apps",
        state = state,
        subtitle = sub,
        onBack = onBack,
        actions = {
            IconButton(onClick = onOpenStore, enabled = !state.busy) { Icon(Icons.Store, "Open TV Store") }
            IconButton(onClick = onRefresh, enabled = !state.busy && !a.loading) { Icon(Icons.Refresh, "Refresh apps") }
        },
        fab = Fab("Install APK", Icons.Add, onPickApk),
    ) {
        item(key = "quick") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondAction("Install APK / Bundle", Icons.Upload, enabled = !state.busy, modifier = Modifier.weight(1f), onClick = onPickApk)
                SecondAction("TV Store", Icons.Store, enabled = !state.busy, onClick = onOpenStore)
            }
        }
        item(key = "search") {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Search apps") },
                singleLine = true,
                shape = MaterialTheme.shapes.extraLarge,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item(key = "filters") {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AppFilter.entries.forEach { f ->
                    FilterChip(
                        selected = a.filter == f,
                        onClick = { onFilter(f) },
                        label = { Text(f.label) },
                    )
                }
                FilterChip(
                    selected = hideCritical,
                    onClick = { onToggleHideCritical(!hideCritical) },
                    label = { Text("Hide critical") },
                    leadingIcon = { Icon(Icons.Shield, null, Modifier.size(16.dp)) },
                )
            }
        }
        if (a.loading && a.apps.isEmpty()) {
            item(key = "loading") {
                Column(Modifier.fillMaxWidth().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LoadingIndicator()
                    Text("Reading app names and icons from TV…", style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        filtered.forEachIndexed { i, app ->
            item(key = "app:${app.pkg}") {
                TvAppRow(
                    app = app,
                    index = i,
                    total = filtered.size,
                    expanded = expandedPkg == app.pkg,
                    busy = state.busy,
                    onToggleExpand = { expandedPkg = if (expandedPkg == app.pkg) null else app.pkg },
                    onOpen = { onOpenApp(app) },
                    onStop = { onStopApp(app) },
                    onToggleEnable = { confirmToggle = app },
                    onUninstall = { confirmUninstall = app },
                )
            }
        }
    }

    confirmToggle?.let { app ->
        AlertDialog(
            modifier = Modifier.padding(horizontal = 16.dp).widthIn(max = 520.dp).fillMaxWidth(),
            properties = DialogProperties(usePlatformDefaultWidth = false),
            onDismissRequest = { confirmToggle = null },
            icon = { Icon(if (app.isDisabled) Icons.Done else Icons.Block, null) },
            title = { Text(if (app.isDisabled) "Turn on ${app.label}?" else "Turn off ${app.label}?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (app.isDisabled) "${app.pkg} will be turned back on."
                        else "${app.pkg} will be disabled (never uninstalled). You can undo this in Restore anytime."
                    )
                    if (!app.isDisabled && app.breakageWarning != null) {
                        Text(app.breakageWarning, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { confirmToggle = null; onToggleEnable(app) },
                    shapes = ButtonDefaults.shapes(),
                ) { Text(if (app.isDisabled) "Turn on" else "Turn off") }
            },
            dismissButton = {
                TextButton(onClick = { confirmToggle = null }, shapes = ButtonDefaults.shapes()) { Text("Cancel") }
            },
        )
    }

    confirmUninstall?.let { app ->
        AlertDialog(
            modifier = Modifier.padding(horizontal = 16.dp).widthIn(max = 520.dp).fillMaxWidth(),
            properties = DialogProperties(usePlatformDefaultWidth = false),
            onDismissRequest = { confirmUninstall = null },
            icon = { Icon(Icons.Delete, null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Uninstall ${app.label}?") },
            text = { Text("Removes ${app.pkg} and its data from this TV. You can reinstall it later from the store or an APK.") },
            confirmButton = {
                Button(
                    onClick = { confirmUninstall = null; onUninstall(app) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                    shapes = ButtonDefaults.shapes(),
                ) { Text("Uninstall") }
            },
            dismissButton = {
                TextButton(onClick = { confirmUninstall = null }, shapes = ButtonDefaults.shapes()) { Text("Cancel") }
            },
        )
    }

    a.pendingInstall?.let { pending ->
        InstallInspectDialog(
            pending = pending,
            progress = a.installProgress,
            busy = state.busy,
            onInstall = onConfirmInstall,
            onDismiss = onCancelInstall,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TvAppRow(
    app: TvApp,
    index: Int,
    total: Int,
    expanded: Boolean,
    busy: Boolean,
    onToggleExpand: () -> Unit,
    onOpen: () -> Unit,
    onStop: () -> Unit,
    onToggleEnable: () -> Unit,
    onUninstall: () -> Unit,
) {
    val bmp = remember(app.iconPng) { app.iconPng?.let { decodeImage(it, 96) } }
    val status = listOfNotNull(
        "Running".takeIf { app.isRunning },
        "Off".takeIf { app.isDisabled },
        "Your app".takeIf { app.isUser },
        "Protected".takeIf { app.isProtected },
    ).joinToString(" · ")

    SegmentedListItem(
        onClick = onToggleExpand,
        shapes = seg(index, total),
        colors = segColors(),
        leadingContent = {
            if (bmp != null) {
                Image(bmp, null, Modifier.size(36.dp).clip(RoundedCornerShape(8.dp)))
            } else {
                Icon(Icons.Apps, null, Modifier.size(28.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        supportingContent = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    val badgeKind = when {
                        app.isProtected -> PackageSafetyKind.BLOCKED
                        app.breakageWarning != null -> PackageSafetyKind.CAUTION
                        else -> PackageSafetyKind.SAFE
                    }
                    val badgeLabel = when {
                        app.isProtected -> "Blocked"
                        app.breakageWarning != null -> "Caution"
                        else -> "Safe"
                    }
                    PackageSafetyBadge(kind = badgeKind, label = badgeLabel)
                    Text(app.pkg, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.labelSmall)
                }
                if (status.isNotEmpty()) Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                if (app.breakageWarning != null && expanded) {
                    Text(app.breakageWarning, color = LocalPackageBadgeTones.current.caution.accent, style = MaterialTheme.typography.bodySmall)
                }
                AnimatedVisibility(expanded) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(top = 6.dp),
                    ) {
                        if (!app.isDisabled) {
                            TextButton(onClick = onOpen, enabled = !busy, shapes = ButtonDefaults.shapes()) {
                                Icon(Icons.Play, null, Modifier.padding(end = 4.dp))
                                Text("Open")
                            }
                            if (!app.isProtected && app.isRunning) {
                                TextButton(onClick = onStop, enabled = !busy, shapes = ButtonDefaults.shapes()) {
                                    Icon(Icons.Stop, null, Modifier.padding(end = 4.dp))
                                    Text("Force stop")
                                }
                            }
                        }
                        if (!app.isProtected) {
                            TextButton(onClick = onToggleEnable, enabled = !busy, shapes = ButtonDefaults.shapes()) {
                                Text(if (app.isDisabled) "Turn on" else "Turn off")
                            }
                        }
                        if (app.isUser && !app.isProtected) {
                            TextButton(
                                onClick = onUninstall,
                                enabled = !busy,
                                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                shapes = ButtonDefaults.shapes(),
                            ) {
                                Icon(Icons.Delete, null, Modifier.padding(end = 4.dp))
                                Text("Uninstall")
                            }
                        }
                    }
                }
            }
        },
    ) { Text(app.label) }
}

@Composable
private fun InstallInspectDialog(
    pending: PendingInstall,
    progress: Float?,
    busy: Boolean,
    onInstall: () -> Unit,
    onDismiss: () -> Unit,
) {
    val m = pending.meta
    val old = pending.installed
    val summary = when {
        old == null -> "New app (${m.versionName.ifEmpty { "v${m.versionCode}" }})."
        pending.isDowngrade -> "Older version than on the TV (${old.versionName.ifEmpty { old.versionCode }} → ${m.versionName.ifEmpty { m.versionCode }})."
        else -> "Updates the TV's copy from ${old.versionName.ifEmpty { old.versionCode }} to ${m.versionName.ifEmpty { m.versionCode }}. Its settings stay."
    }
    AlertDialog(
        modifier = Modifier.padding(horizontal = 16.dp).widthIn(max = 520.dp).fillMaxWidth(),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        onDismissRequest = { if (!busy) onDismiss() },
        icon = { Icon(Icons.Upload, null) },
        title = { Text("Install ${m.label}?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(summary, color = if (pending.isDowngrade) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                Text(m.pkg, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                val splitInfo = if (m.splits.size > 1) "${m.splits.size} split APKs · " else ""
                Text("$splitInfo${MonitorParse.formatBytes(m.totalBytes)} (${m.sourceName})",
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (progress != null) {
                    LinearWavyProgressIndicator(
                        progress = { progress },
                        amplitude = { 1f },
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = onInstall, enabled = !busy, shapes = ButtonDefaults.shapes()) {
                Text(if (pending.isUpdate) "Update" else "Install")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy, shapes = ButtonDefaults.shapes()) { Text("Cancel") }
        },
    )
}

@Preview(showBackground = true)
@Composable
fun AppsPreview() {
    val list = listOf(
        TvApp("org.smarttube.stable", "SmartTube", isUser = true, isDisabled = false, isRunning = true, guardReason = "", breakageWarning = null),
        TvApp("com.netflix.ninja", "Netflix", isUser = false, isDisabled = false, isRunning = false, guardReason = "", breakageWarning = null),
        TvApp("com.google.android.katniss", "Google Assistant", isUser = false, isDisabled = false, isRunning = true, guardReason = "voice", breakageWarning = "Stops voice search from the remote."),
    )
    TvFreedomTheme {
        AppsContent(state = UiState(info = PREVIEW_INFO, apps = AppsUi(apps = list)))
    }
}

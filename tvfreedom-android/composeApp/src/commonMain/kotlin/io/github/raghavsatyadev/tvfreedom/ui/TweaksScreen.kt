@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Switch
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.tooling.preview.Preview
import io.github.raghavsatyadev.tvfreedom.tv.AltLauncher
import io.github.raghavsatyadev.tvfreedom.tv.HomeOps
import io.github.raghavsatyadev.tvfreedom.tv.MonitorParse
import io.github.raghavsatyadev.tvfreedom.tv.Parse
import io.github.raghavsatyadev.tvfreedom.tv.TweaksOps
import io.github.raghavsatyadev.tvfreedom.tv.TweaksState
import io.github.raghavsatyadev.tvfreedom.tv.hostname
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.window.DialogProperties

/** Thin stateful shell for Standalone Tweaks, Screenshot, and 3rd-party Home Screen switcher. */
@Composable
fun TweaksScreen(vm: TvFreedomViewModel) {
    TweaksContent(
        state = vm.state,
        onBack = { vm.go(Screen.TV) },
        onRefresh = vm::refreshTweaks,
        onRestoreStockHome = vm::restoreStockHomeScreen,
        onOpenDesigns = vm::openDesigns,
        onOpenTvStore = vm::openTvStore,
        onDownloadLauncher = vm::downloadAltLauncher,
        onConfirmDownload = vm::confirmLauncherDownload,
        onCancelDownload = vm::cancelLauncherDownload,
        onSwitchHome = vm::activateAltLauncher,
        onConfirmAccessibility = vm::confirmLauncherAccessibility,
        onDismissAccessibility = vm::dismissAccessibilityAsk,
        onPrivateDns = vm::applyLivePrivateDns,
        onAnimations = vm::applyLiveAnimations,
        onClearCaches = vm::clearTvCaches,
        onTakeScreenshot = vm::captureTvScreenshot,
        onSaveScreenshot = vm::saveCapturedScreenshot,
        onFixChromecast = vm::fixBrokenChromecast,
        onSafeRedirect = vm::toggleSafeRedirect,
        onFixNtp = vm::fixTvNtpClock,
        onResetOverscan = vm::resetTvOverscan,
    )
}

/** Stateless, previewable Tweaks screen (Home screens, Private DNS, animations, cache trim, screenshot). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TweaksContent(
    state: UiState,
    onBack: () -> Unit = {},
    onRefresh: () -> Unit = {},
    onRestoreStockHome: () -> Unit = {},
    onOpenDesigns: () -> Unit = {},
    onOpenTvStore: (String) -> Unit = {},
    onDownloadLauncher: (AltLauncher) -> Unit = {},
    onConfirmDownload: () -> Unit = {},
    onCancelDownload: () -> Unit = {},
    onSwitchHome: (AltLauncher, Boolean) -> Unit = { _, _ -> },
    onConfirmAccessibility: () -> Unit = {},
    onDismissAccessibility: () -> Unit = {},
    onPrivateDns: (Boolean, String) -> Unit = { _, _ -> },
    onAnimations: (String) -> Unit = {},
    onClearCaches: () -> Unit = {},
    onTakeScreenshot: () -> Unit = {},
    onSaveScreenshot: () -> Unit = {},
    onFixChromecast: () -> Unit = {},
    onSafeRedirect: (Boolean) -> Unit = {},
    onFixNtp: () -> Unit = {},
    onResetOverscan: () -> Unit = {},
) {
    val s = state
    val tw = s.tweaks
    val st = tw.state
    var dnsHost by remember(st.dnsHost) { mutableStateOf(st.dnsHost) }
    var showLaunchers by rememberSaveable { mutableStateOf(false) }
    var confirmSwitch by remember { mutableStateOf<AltLauncher?>(null) }
    var disableStock by remember { mutableStateOf(true) }
    var warnDownload by remember { mutableStateOf<AltLauncher?>(null) }

    val dnsBad = dnsHost.isNotBlank() && runCatching { Parse.hostname(dnsHost) }.isFailure
    val currentHomeLabel = TweaksOps.ALT_LAUNCHERS.firstOrNull { it.pkg == st.currentHomePkg }?.name
        ?: st.currentHomePkg.ifEmpty { "Unknown" }

    Page(
        title = "Tweaks",
        state = s,
        subtitle = s.savedTv?.displayName ?: s.info?.model,
        onBack = onBack,
        actions = {
            IconButton(onClick = onRefresh, enabled = !s.busy) { Icon(Icons.Refresh, "Refresh") }
        },
    ) {
        item(key = "home:label") { GroupLabel("Home screen") }
        item(key = "home:card") {
            Card(
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
            ) {
                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Current: $currentHomeLabel", style = MaterialTheme.typography.titleMedium)
                    if (st.currentHomePkg.isNotEmpty()) {
                        Text(st.currentHomePkg, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SecondAction(
                            if (showLaunchers) "Hide launchers" else "Change home screen",
                            Icons.Home,
                            enabled = !s.busy,
                        ) { showLaunchers = !showLaunchers }
                        if (st.stockHomePkg.isNotEmpty() && st.currentHomePkg != st.stockHomePkg) {
                            TextButton(onClick = onRestoreStockHome, enabled = !s.busy, shapes = ButtonDefaults.shapes()) {
                                Text("Back to TV's own home")
                            }
                        }
                        if (st.currentHomePkg == HomeOps.LAUNCHER) {
                            TextButton(onClick = onOpenDesigns, enabled = !s.busy, shapes = ButtonDefaults.shapes()) {
                                Text("Designs")
                            }
                        }
                    }
                }
            }
        }

        if (showLaunchers) {
            TweaksOps.ALT_LAUNCHERS.forEachIndexed { i, launcher ->
                val installed = launcher.pkg in st.installedLaunchers
                val active = st.currentHomePkg == launcher.pkg
                item(key = "launcher:${launcher.id}") {
                    SegmentedListItem(
                        onClick = {
                            if (installed && !active) {
                                disableStock = st.stockHomePkg.isNotEmpty()
                                confirmSwitch = launcher
                            } else if (!installed) {
                                warnDownload = launcher
                            }
                        },
                        shapes = seg(i, TweaksOps.ALT_LAUNCHERS.size),
                        colors = segColors(),
                        enabled = !s.busy,
                        leadingContent = { Icon(Icons.Home, null) },
                        supportingContent = {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(launcher.summary)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (active) {
                                        Text("Active home screen", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
                                    } else if (installed) {
                                        TextButton(
                                            onClick = { disableStock = st.stockHomePkg.isNotEmpty(); confirmSwitch = launcher },
                                            enabled = !s.busy,
                                            shapes = ButtonDefaults.shapes(),
                                        ) { Text("Make home screen") }
                                    } else {
                                        if (launcher.playStoreAvailable) {
                                            TextButton(onClick = { onOpenTvStore(launcher.pkg) }, enabled = !s.busy, shapes = ButtonDefaults.shapes()) {
                                                Text("TV store")
                                            }
                                        }
                                        TextButton(onClick = { warnDownload = launcher }, enabled = !s.busy, shapes = ButtonDefaults.shapes()) {
                                            Text("Get from GitHub")
                                        }
                                    }
                                }
                            }
                        },
                    ) { Text(launcher.name) }
                }
            }
        }

        item(key = "dns:label") { GroupLabel("Ad-blocking Private DNS") }
        item(key = "dns:card") {
            val dnsSupported = st.sdk == 0 || st.sdk >= 28
            Card(
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
            ) {
                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Private DNS", style = MaterialTheme.typography.titleMedium)
                            Text(
                                if (!dnsSupported) "Needs Android 9 or newer."
                                else if (st.dnsEnabled) "Active: ${st.dnsHost}"
                                else "Blocks ad & tracker domains across the whole TV.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = st.dnsEnabled,
                            onCheckedChange = { on -> onPrivateDns(on, dnsHost) },
                            enabled = !s.busy && dnsSupported && (!dnsBad || st.dnsEnabled),
                        )
                    }
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TweaksOps.DNS_PRESETS.forEach { (label, host) ->
                            FilterChip(selected = dnsHost == host, onClick = { dnsHost = host }, label = { Text(label) })
                        }
                    }
                    OutlinedTextField(
                        value = dnsHost,
                        onValueChange = { dnsHost = it.trim() },
                        label = { Text("DNS hostname") },
                        singleLine = true,
                        isError = dnsBad,
                        supportingText = { Text(if (dnsBad) "Not a valid hostname" else "TVFreedom checks DNS resolution and reverts if unreachable.") },
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (dnsHost != st.dnsHost && !dnsBad && dnsSupported) {
                        SecondAction("Apply DNS", Icons.Done, enabled = !s.busy) { onPrivateDns(true, dnsHost) }
                    }
                }
            }
        }

        item(key = "perf:label") { GroupLabel("Speed & cleanup") }
        item(key = "perf:anim") {
            SegmentedListItem(
                checked = st.fastAnimations,
                onCheckedChange = { fast -> onAnimations(if (fast) "0.5" else "1.0") },
                shapes = seg(0, 6),
                colors = segColors(),
                enabled = !s.busy,
                leadingContent = { Icon(Icons.Speed, null) },
                supportingContent = { Text("Current scale: ${st.animScale}x (0.5x makes menus feel snappier)") },
                trailingContent = { Switch(st.fastAnimations, null) },
            ) { Text("Faster animations") }
        }
        item(key = "perf:redirect") {
            SegmentedListItem(
                checked = st.safeRedirectEnabled,
                onCheckedChange = onSafeRedirect,
                shapes = seg(1, 6),
                colors = segColors(),
                enabled = !s.busy,
                leadingContent = { Icon(Icons.Tv, null) },
                supportingContent = { Text("Redirects Home without disabling stock launcher (Fire OS, TCL, fragile Google TV 14). Keeps held Volume working.") },
                trailingContent = { Switch(st.safeRedirectEnabled, null) },
            ) { Text("Safe Home Redirect mode") }
        }
        item(key = "perf:cast") {
            SegmentedListItem(
                onClick = onFixChromecast,
                shapes = seg(2, 6),
                colors = segColors(),
                enabled = !s.busy,
                leadingContent = { Icon(Icons.Tv, null) },
                supportingContent = { Text("Re-enables and wakes Chromecast (mediashell) if casting stopped.") },
            ) { Text("Fix broken Chromecast") }
        }
        item(key = "perf:ntp") {
            SegmentedListItem(
                onClick = onFixNtp,
                shapes = seg(3, 6),
                colors = segColors(),
                enabled = !s.busy,
                leadingContent = { Icon(Icons.Refresh, null) },
                supportingContent = { Text("Sets time.google.com + 10s timeout for budget TVs that lose clock on boot.") },
            ) { Text("Fix TV clock (NTP)") }
        }
        item(key = "perf:overscan") {
            SegmentedListItem(
                onClick = onResetOverscan,
                shapes = seg(4, 6),
                colors = segColors(),
                enabled = !s.busy,
                leadingContent = { Icon(Icons.Tv, null) },
                supportingContent = { Text("Resets HDMI overscan if edges of the screen are cut off.") },
            ) { Text("Reset HDMI overscan") }
        }
        item(key = "perf:cache") {
            SegmentedListItem(
                onClick = onClearCaches,
                shapes = seg(5, 6),
                colors = segColors(),
                enabled = !s.busy,
                leadingContent = { Icon(Icons.Clean, null) },
                trailingContent = { Icon(Icons.Next, null) },
                supportingContent = {
                    val free = if (st.freeStorageMb > 0L) " · ${MonitorParse.oneDecimal(st.freeStorageMb / 1024.0)} GB free" else ""
                    Text("Safely trims app caches without removing sign-ins$free")
                },
            ) { Text("Clear app caches") }
        }

        item(key = "shot:label") { GroupLabel("TV screenshot") }
        item(key = "shot:card") {
            Card(
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
            ) {
                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    val bmp = remember(tw.screenshotPng) { tw.screenshotPng?.let { decodeImage(it, 1280) } }
                    if (bmp != null) {
                        Image(
                            bitmap = bmp,
                            contentDescription = "TV screenshot",
                            contentScale = ContentScale.FillWidth,
                            modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp).clip(RoundedCornerShape(16.dp)),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SecondAction(if (bmp == null) "Take screenshot" else "Retake", Icons.Camera, enabled = !s.busy, onClick = onTakeScreenshot)
                        if (bmp != null) {
                            SecondAction("Save to phone", Icons.Download, enabled = !s.busy, onClick = onSaveScreenshot)
                        }
                    }
                }
            }
        }
    }

    warnDownload?.let { launcher ->
        AlertDialog(
            modifier = Modifier.padding(horizontal = 16.dp).widthIn(max = 520.dp).fillMaxWidth(),
            properties = DialogProperties(usePlatformDefaultWidth = false),
            onDismissRequest = { warnDownload = null },
            icon = { Icon(Icons.Download, null) },
            title = { Text("Download ${launcher.name}?") },
            text = {
                Text("TVFreedom will fetch the latest release APK from github.com/${launcher.githubRepo} and show its package and signing fingerprint before installing.")
            },
            confirmButton = {
                Button(onClick = { warnDownload = null; onDownloadLauncher(launcher) }, shapes = ButtonDefaults.shapes()) {
                    Text("Download")
                }
            },
            dismissButton = {
                TextButton(onClick = { warnDownload = null }, shapes = ButtonDefaults.shapes()) { Text("Cancel") }
            },
        )
    }

    tw.pendingDownload?.let { dl ->
        AlertDialog(
            modifier = Modifier.padding(horizontal = 16.dp).widthIn(max = 520.dp).fillMaxWidth(),
            properties = DialogProperties(usePlatformDefaultWidth = false),
            onDismissRequest = onCancelDownload,
            icon = { Icon(Icons.Shield, null) },
            title = { Text("Install ${dl.launcher.name}?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Release ${dl.tag} (${dl.sig.versionName.ifEmpty { "v${dl.sig.versionCode}" }})")
                    Text(dl.sig.pkg, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
                    Text("Signer SHA-256:", style = MaterialTheme.typography.labelMedium)
                    Text(dl.sig.certSha256, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = {
                Button(onClick = onConfirmDownload, enabled = !s.busy, shapes = ButtonDefaults.shapes()) { Text("Install on TV") }
            },
            dismissButton = {
                TextButton(onClick = onCancelDownload, enabled = !s.busy, shapes = ButtonDefaults.shapes()) { Text("Cancel") }
            },
        )
    }

    confirmSwitch?.let { launcher ->
        AlertDialog(
            modifier = Modifier.padding(horizontal = 16.dp).widthIn(max = 520.dp).fillMaxWidth(),
            properties = DialogProperties(usePlatformDefaultWidth = false),
            onDismissRequest = { confirmSwitch = null },
            icon = { Icon(Icons.Home, null) },
            title = { Text("Make ${launcher.name} the home screen?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Only the TV's built-in launcher (${st.stockHomePkg.ifEmpty { "stock" }}) is ever turned off, and only after verifying Home opens ${launcher.name}. You can switch back anytime.")
                    if (st.stockHomePkg.isNotEmpty()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = disableStock, onCheckedChange = { disableStock = it })
                            Text("Turn off TV's built-in launcher (recommended on Google TV / Fire TV)", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { confirmSwitch = null; onSwitchHome(launcher, disableStock) }, shapes = ButtonDefaults.shapes()) {
                    Text("Switch home")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmSwitch = null }, shapes = ButtonDefaults.shapes()) { Text("Cancel") }
            },
        )
    }

    tw.askAccessibility?.let { launcher ->
        AlertDialog(
            modifier = Modifier.padding(horizontal = 16.dp).widthIn(max = 520.dp).fillMaxWidth(),
            properties = DialogProperties(usePlatformDefaultWidth = false),
            onDismissRequest = onDismissAccessibility,
            icon = { Icon(Icons.Shield, null) },
            title = { Text("Enable ${launcher.name}'s Home button helper?") },
            text = {
                Text("${launcher.name} includes an optional accessibility service so pressing Home always opens it even when the stock launcher stays enabled. Turn it on?")
            },
            confirmButton = {
                Button(onClick = onConfirmAccessibility, shapes = ButtonDefaults.shapes()) { Text("Yes, turn on") }
            },
            dismissButton = {
                TextButton(onClick = onDismissAccessibility, shapes = ButtonDefaults.shapes()) { Text("No thanks") }
            },
        )
    }
}

@Preview(showBackground = true)
@Composable
fun TweaksPreview() {
    TvFreedomTheme {
        TweaksContent(
            state = UiState(
                info = PREVIEW_INFO,
                tweaks = TweaksUi(
                    state = TweaksState(
                        sdk = 30,
                        currentHomePkg = "com.google.android.tvlauncher",
                        stockHomePkg = "com.google.android.tvlauncher",
                        dnsEnabled = true,
                        dnsHost = "dns.adguard-dns.com",
                        fastAnimations = true,
                        animScale = "0.5",
                        freeStorageMb = 8900,
                    )
                ),
            )
        )
    }
}

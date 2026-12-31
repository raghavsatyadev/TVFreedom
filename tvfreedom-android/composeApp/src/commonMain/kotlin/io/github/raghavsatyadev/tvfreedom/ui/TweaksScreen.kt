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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import io.github.raghavsatyadev.appkit.energy.EnergyBadge
import io.github.raghavsatyadev.appkit.energy.EnergyButton
import io.github.raghavsatyadev.appkit.energy.EnergyCheckbox
import io.github.raghavsatyadev.appkit.energy.EnergyChip
import io.github.raghavsatyadev.appkit.energy.EnergyDialog
import io.github.raghavsatyadev.appkit.energy.EnergyGhostButton
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergyIconButton
import io.github.raghavsatyadev.appkit.energy.EnergySwitch
import io.github.raghavsatyadev.appkit.energy.EnergyTextField
import io.github.raghavsatyadev.appkit.energy.GlassPanel
import io.github.raghavsatyadev.tvfreedom.tv.AltLauncher
import io.github.raghavsatyadev.tvfreedom.tv.HomeOps
import io.github.raghavsatyadev.tvfreedom.tv.MonitorParse
import io.github.raghavsatyadev.tvfreedom.tv.Parse
import io.github.raghavsatyadev.tvfreedom.tv.TweaksOps
import io.github.raghavsatyadev.tvfreedom.tv.TweaksState
import io.github.raghavsatyadev.tvfreedom.tv.hostname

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
            EnergyIconButton(onClick = onRefresh, enabled = !s.busy) { Icon(Icons.Refresh, "Refresh") }
        },
    ) {
        item(key = "home:label") { GroupLabel("Home screen") }
        item(key = "home:card") {
            GlassPanel(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Current: $currentHomeLabel", style = MaterialTheme.typography.titleMedium)
                    if (st.currentHomePkg.isNotEmpty()) {
                        Text(
                            st.currentHomePkg,
                            fontFamily = FontFamily.Monospace,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SecondAction(
                            if (showLaunchers) "Hide launchers" else "Change home screen",
                            Icons.Home,
                            enabled = !s.busy,
                        ) { showLaunchers = !showLaunchers }
                        if (st.stockHomePkg.isNotEmpty() && st.currentHomePkg != st.stockHomePkg) {
                            EnergyGhostButton(onClick = onRestoreStockHome, enabled = !s.busy) {
                                Text("Back to TV's own home")
                            }
                        }
                        if (st.currentHomePkg == HomeOps.LAUNCHER) {
                            EnergyGhostButton(onClick = onOpenDesigns, enabled = !s.busy) {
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
                    TvGlassRow(
                        index = i,
                        count = TweaksOps.ALT_LAUNCHERS.size,
                        onClick = {
                            if (installed && !active) {
                                disableStock = st.stockHomePkg.isNotEmpty()
                                confirmSwitch = launcher
                            } else if (!installed) {
                                warnDownload = launcher
                            }
                        },
                        enabled = !s.busy,
                        hue = if (active) EnergyHue.Emerald else null,
                        glow = 0.30f,
                        leadingContent = { Icon(Icons.Home, null) },
                        supportingContent = {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(launcher.summary)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (active) {
                                        EnergyBadge(hue = EnergyHue.Emerald) { Text("Active home screen") }
                                    } else if (installed) {
                                        EnergyGhostButton(
                                            onClick = { disableStock = st.stockHomePkg.isNotEmpty(); confirmSwitch = launcher },
                                            enabled = !s.busy,
                                        ) { Text("Make home screen") }
                                    } else {
                                        if (launcher.playStoreAvailable) {
                                            EnergyGhostButton(onClick = { onOpenTvStore(launcher.pkg) }, enabled = !s.busy) {
                                                Text("TV store")
                                            }
                                        }
                                        EnergyGhostButton(onClick = { warnDownload = launcher }, enabled = !s.busy) {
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

        item(key = "dns:label") { GroupLabel("Ad-blocking Private DNS", hue = EnergyHue.Cobalt) }
        item(key = "dns:card") {
            val dnsSupported = st.sdk == 0 || st.sdk >= 28
            GlassPanel(
                modifier = Modifier.fillMaxWidth(),
                hue = if (st.dnsEnabled) EnergyHue.Cobalt else null,
                glow = { if (st.dnsEnabled) 0.30f else 0f },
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
                        EnergySwitch(
                            checked = st.dnsEnabled,
                            onCheckedChange = { on -> onPrivateDns(on, dnsHost) },
                            enabled = !s.busy && dnsSupported && (!dnsBad || st.dnsEnabled),
                            hue = EnergyHue.Cobalt,
                        )
                    }
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TweaksOps.DNS_PRESETS.forEach { (label, host) ->
                            EnergyChip(
                                selected = dnsHost == host,
                                onClick = { dnsHost = host },
                                hue = EnergyHue.Cobalt,
                                label = { Text(label) },
                            )
                        }
                    }
                    EnergyTextField(
                        value = dnsHost,
                        onValueChange = { dnsHost = it.trim() },
                        label = "DNS hostname",
                        singleLine = true,
                        isError = dnsBad,
                        hue = if (dnsBad) EnergyHue.Coral else EnergyHue.Cobalt,
                        supportingText = if (dnsBad) "Not a valid hostname" else "TVFreedom checks DNS resolution and reverts if unreachable.",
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
            TvToggleRow(
                index = 0,
                count = 6,
                checked = st.fastAnimations,
                onCheckedChange = { fast -> onAnimations(if (fast) "0.5" else "1.0") },
                enabled = !s.busy,
                leadingContent = { Icon(Icons.Speed, null) },
                supportingContent = { Text("Current scale: ${st.animScale}x (0.5x makes menus feel snappier)") },
            ) { Text("Faster animations") }
        }
        item(key = "perf:redirect") {
            TvToggleRow(
                index = 1,
                count = 6,
                checked = st.safeRedirectEnabled,
                onCheckedChange = onSafeRedirect,
                enabled = !s.busy,
                leadingContent = { Icon(Icons.Tv, null) },
                supportingContent = { Text("Redirects Home without disabling stock launcher (Fire OS, TCL, fragile Google TV 14). Keeps held Volume working.") },
            ) { Text("Safe Home Redirect mode") }
        }
        item(key = "perf:cast") {
            TvGlassRow(
                index = 2,
                count = 6,
                onClick = onFixChromecast,
                enabled = !s.busy,
                leadingContent = { Icon(Icons.Tv, null) },
                supportingContent = { Text("Re-enables and wakes Chromecast (mediashell) if casting stopped.") },
            ) { Text("Fix broken Chromecast") }
        }
        item(key = "perf:ntp") {
            TvGlassRow(
                index = 3,
                count = 6,
                onClick = onFixNtp,
                enabled = !s.busy,
                leadingContent = { Icon(Icons.Refresh, null) },
                supportingContent = { Text("Sets time.google.com + 10s timeout for budget TVs that lose clock on boot.") },
            ) { Text("Fix TV clock (NTP)") }
        }
        item(key = "perf:overscan") {
            TvGlassRow(
                index = 4,
                count = 6,
                onClick = onResetOverscan,
                enabled = !s.busy,
                leadingContent = { Icon(Icons.Tv, null) },
                supportingContent = { Text("Resets HDMI overscan if edges of the screen are cut off.") },
            ) { Text("Reset HDMI overscan") }
        }
        item(key = "perf:cache") {
            TvGlassRow(
                index = 5,
                count = 6,
                onClick = onClearCaches,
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
            GlassPanel(modifier = Modifier.fillMaxWidth()) {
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
        EnergyDialog(
            modifier = Modifier.padding(horizontal = 16.dp).widthIn(max = 520.dp).fillMaxWidth(),
            properties = DialogProperties(usePlatformDefaultWidth = false),
            onDismissRequest = { warnDownload = null },
            icon = { Icon(Icons.Download, null) },
            title = { Text("Download ${launcher.name}?") },
            text = {
                Text("TVFreedom will fetch the latest release APK from github.com/${launcher.githubRepo} and show its package and signing fingerprint before installing.")
            },
            confirmButton = {
                EnergyButton(onClick = { warnDownload = null; onDownloadLauncher(launcher) }) {
                    Text("Download")
                }
            },
            dismissButton = {
                EnergyGhostButton(onClick = { warnDownload = null }) { Text("Cancel") }
            },
        )
    }

    tw.pendingDownload?.let { dl ->
        EnergyDialog(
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
                    Text(
                        dl.sig.certSha256,
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                EnergyButton(onClick = onConfirmDownload, enabled = !s.busy) { Text("Install on TV") }
            },
            dismissButton = {
                EnergyGhostButton(onClick = onCancelDownload, enabled = !s.busy) { Text("Cancel") }
            },
        )
    }

    confirmSwitch?.let { launcher ->
        EnergyDialog(
            modifier = Modifier.padding(horizontal = 16.dp).widthIn(max = 520.dp).fillMaxWidth(),
            properties = DialogProperties(usePlatformDefaultWidth = false),
            onDismissRequest = { confirmSwitch = null },
            icon = { Icon(Icons.Home, null) },
            title = { Text("Make ${launcher.name} the home screen?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Only the TV's built-in launcher (${st.stockHomePkg.ifEmpty { "stock" }}) is ever turned off, and only after verifying Home opens ${launcher.name}. You can switch back anytime.")
                    if (st.stockHomePkg.isNotEmpty()) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            EnergyCheckbox(checked = disableStock, onCheckedChange = { disableStock = it })
                            Text("Turn off TV's built-in launcher (recommended on Google TV / Fire TV)", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            },
            confirmButton = {
                EnergyButton(onClick = { confirmSwitch = null; onSwitchHome(launcher, disableStock) }) {
                    Text("Switch home")
                }
            },
            dismissButton = {
                EnergyGhostButton(onClick = { confirmSwitch = null }) { Text("Cancel") }
            },
        )
    }

    tw.askAccessibility?.let { launcher ->
        EnergyDialog(
            modifier = Modifier.padding(horizontal = 16.dp).widthIn(max = 520.dp).fillMaxWidth(),
            properties = DialogProperties(usePlatformDefaultWidth = false),
            onDismissRequest = onDismissAccessibility,
            icon = { Icon(Icons.Shield, null) },
            title = { Text("Enable ${launcher.name}'s Home button helper?") },
            text = {
                Text("${launcher.name} includes an optional accessibility service so pressing Home always opens it even when the stock launcher stays enabled. Turn it on?")
            },
            confirmButton = {
                EnergyButton(onClick = onConfirmAccessibility) { Text("Yes, turn on") }
            },
            dismissButton = {
                EnergyGhostButton(onClick = onDismissAccessibility) { Text("No thanks") }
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
                    ),
                ),
            ),
        )
    }
}

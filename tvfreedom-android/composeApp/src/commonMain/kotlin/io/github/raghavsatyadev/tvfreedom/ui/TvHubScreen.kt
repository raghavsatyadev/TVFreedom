@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

/** Thin stateful shell for the connected TV hub. */
@Composable
fun TvScreen(vm: TvFreedomViewModel) {
    val s = vm.state
    val info = s.info ?: return ConnectScreen(vm)
    val saved = s.savedTv
    var renaming by remember { mutableStateOf(false) }
    val title = saved?.displayName ?: "${info.brand} ${info.model}".trim()
    val openUrl = rememberOpenUrl()

    TvHubContent(
        title = title,
        subtitle = "Android ${info.android} · ${info.host}",
        state = s,
        canRename = saved != null,
        onRenameClick = { renaming = true },
        onDisconnect = vm::disconnect,
        onSettings = { vm.go(Screen.SETTINGS) },
        onOpenChangelog = vm::openChangelog,
        onOpenMonitor = vm::openMonitor,
        onDebloat = { vm.makePlan() },
        onOpenRemote = vm::openRemote,
        onOpenApps = vm::openApps,
        onOpenFiles = { vm.openFiles() },
        onOpenTweaks = vm::openTweaks,
        onOpenDesigns = vm::openDesigns,
        onOpenRestore = vm::openRestore,
        onOpenShell = vm::openShell,
        onOpenAccess = vm::openAccess,
        onRestart = vm::rebootAndCheck,
        onDeviceReport = { openUrl(vm.githubIssueUrl(deviceReport = true)) },
    )

    if (renaming && saved != null) {
        RenameTvDialog(
            current = saved.displayName,
            onSave = { name -> vm.renameSavedTv(saved.id, name); renaming = false },
            onDismiss = { renaming = false },
        )
    }
}

/** Stateless, previewable TV Hub screen showing vitals, quick actions, and every TV management tool. */
@Composable
fun TvHubContent(
    title: String,
    subtitle: String,
    state: UiState,
    canRename: Boolean = true,
    onRenameClick: () -> Unit = {},
    onDisconnect: () -> Unit = {},
    onSettings: () -> Unit = {},
    onOpenChangelog: () -> Unit = {},
    onOpenMonitor: () -> Unit = {},
    onDebloat: () -> Unit = {},
    onOpenRemote: () -> Unit = {},
    onOpenApps: () -> Unit = {},
    onOpenFiles: () -> Unit = {},
    onOpenTweaks: () -> Unit = {},
    onOpenDesigns: () -> Unit = {},
    onOpenRestore: () -> Unit = {},
    onOpenShell: () -> Unit = {},
    onOpenAccess: () -> Unit = {},
    onRestart: () -> Unit = {},
    onDeviceReport: () -> Unit = {},
) {
    Page(
        title = title,
        state = state,
        subtitle = subtitle,
        onBack = onDisconnect,
        actions = {
            if (canRename) IconButton(onClick = onRenameClick, enabled = !state.busy) { Icon(Icons.Edit, "Rename TV") }
            IconButton(onClick = onDisconnect, enabled = !state.busy) { Icon(Icons.Swap, "Other TV") }
            IconButton(onClick = onSettings) { Icon(Icons.Settings, "Settings") }
        },
    ) {
        state.updates.latestNew?.let { newer ->
            item(key = "update:pill") {
                Card(
                    onClick = onOpenChangelog,
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                ) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(Modifier.weight(1f)) {
                            Text("Update available: ${newer.tag}", style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onTertiaryContainer)
                            Text("Tap to see what changed", style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer)
                        }
                        Icon(Icons.Update, null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
                    }
                }
            }
        }
        item(key = "hero") {
            TvVitalsSummaryCard(vitals = state.monitor.vitals, onClick = onOpenMonitor)
        }
        item(key = "main") { MainAction("Debloat this TV", Icons.Clean, enabled = !state.busy, onClick = onDebloat) }
        item(key = "quick") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondAction("Remote", Icons.Remote, enabled = !state.busy, modifier = Modifier.weight(1f), onClick = onOpenRemote)
                SecondAction("Install", Icons.Upload, enabled = !state.busy, modifier = Modifier.weight(1f), onClick = onOpenApps)
                SecondAction("Send", Icons.Folder, enabled = !state.busy, modifier = Modifier.weight(1f), onClick = onOpenFiles)
            }
        }
        item(key = "note") {
            Text(
                "Nothing changes on the TV until you confirm.",
                Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        item(key = "tools:label") { GroupLabel("Manage TV") }
        val manageCount = 5
        item(key = "tool:remote") {
            SegmentedListItem(
                onClick = onOpenRemote,
                shapes = seg(0, manageCount),
                colors = segColors(),
                enabled = !state.busy,
                leadingContent = { Icon(Icons.Remote, null) },
                trailingContent = { Icon(Icons.Next, null) },
                supportingContent = { Text("D-pad, touchpad, pointer, game controller and keyboard") },
            ) { Text("Remote") }
        }
        item(key = "tool:apps") {
            SegmentedListItem(
                onClick = onOpenApps,
                shapes = seg(1, manageCount),
                colors = segColors(),
                enabled = !state.busy,
                leadingContent = { Icon(Icons.Apps, null) },
                trailingContent = { Icon(Icons.Next, null) },
                supportingContent = { Text("Browse, open, stop, uninstall or install APKs & bundles") },
            ) { Text("Apps & install") }
        }
        item(key = "tool:files") {
            SegmentedListItem(
                onClick = onOpenFiles,
                shapes = seg(2, manageCount),
                colors = segColors(),
                enabled = !state.busy,
                leadingContent = { Icon(Icons.Folder, null) },
                trailingContent = { Icon(Icons.Next, null) },
                supportingContent = { Text("Send files, save to phone, play media or delete") },
            ) { Text("Files") }
        }
        item(key = "tool:tweaks") {
            SegmentedListItem(
                onClick = onOpenTweaks,
                shapes = seg(3, manageCount),
                colors = segColors(),
                enabled = !state.busy,
                leadingContent = { Icon(Icons.Tune, null) },
                trailingContent = { Icon(Icons.Next, null) },
                supportingContent = { Text("Home screens, Private DNS, speed, caches and screenshot") },
            ) { Text("Tweaks & home screen") }
        }
        item(key = "tool:monitor") {
            SegmentedListItem(
                onClick = onOpenMonitor,
                shapes = seg(4, manageCount),
                colors = segColors(),
                enabled = !state.busy,
                leadingContent = { Icon(Icons.Speed, null) },
                trailingContent = { Icon(Icons.Next, null) },
                supportingContent = { Text("Live CPU, memory, storage, network and per-app usage") },
            ) { Text("Advanced monitor") }
        }

        item(key = "more:label") { GroupLabel("History, looks & advanced") }
        val advCount = 5
        item(key = "adv:designs") {
            SegmentedListItem(
                onClick = onOpenDesigns,
                shapes = seg(0, advCount),
                colors = segColors(),
                enabled = !state.busy,
                leadingContent = { Icon(Icons.Home, null) },
                trailingContent = { Icon(Icons.Next, null) },
                supportingContent = { Text("Pick a look for TVFreedom Home") },
            ) { Text("Designs") }
        }
        item(key = "adv:restore") {
            SegmentedListItem(
                onClick = onOpenRestore,
                shapes = seg(1, advCount),
                colors = segColors(),
                enabled = !state.busy,
                leadingContent = { Icon(Icons.History, null) },
                trailingContent = { Icon(Icons.Next, null) },
                supportingContent = { Text("Undo any change or turn back to factory") },
            ) { Text("Restore") }
        }
        item(key = "adv:shell") {
            SegmentedListItem(
                onClick = onOpenShell,
                shapes = seg(2, advCount),
                colors = segColors(),
                enabled = !state.busy,
                leadingContent = { Icon(Icons.Terminal, null) },
                trailingContent = { Icon(Icons.Next, null) },
                supportingContent = { Text("Run adb shell commands on the TV") },
            ) { Text("ADB shell") }
        }
        item(key = "adv:access") {
            SegmentedListItem(
                onClick = onOpenAccess,
                shapes = seg(3, advCount),
                colors = segColors(),
                enabled = !state.busy,
                leadingContent = { Icon(Icons.Key, null) },
                trailingContent = { Icon(Icons.Next, null) },
                supportingContent = { Text("See and revoke computers allowed over ADB") },
            ) { Text("Who has access") }
        }
        item(key = "adv:restart") {
            SegmentedListItem(
                onClick = onRestart,
                shapes = seg(4, advCount),
                colors = segColors(),
                enabled = !state.busy,
                leadingContent = { Icon(Icons.Power, null) },
                supportingContent = { Text("Restart the TV and check its home screen") },
            ) { Text("Restart and check") }
        }

        item(key = "report") {
            TextButton(
                onClick = onDeviceReport,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Bug, null, Modifier.padding(end = 8.dp))
                Text("Help add this TV to debloat lists")
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun TvHubPreview() {
    TvFreedomTheme {
        TvHubContent(
            title = "Living Room TV",
            subtitle = "Android 11 · 192.168.1.108:5555",
            state = UiState(info = PREVIEW_INFO, monitor = MonitorUi(vitals = PREVIEW_VITALS)),
        )
    }
}

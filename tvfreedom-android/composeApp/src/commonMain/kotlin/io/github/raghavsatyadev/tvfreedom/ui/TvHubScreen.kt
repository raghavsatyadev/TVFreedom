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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

/** Thin stateful shell for the connected TV hub. */
@Composable
fun TvScreen(vm: TvFreedomViewModel) {
    val s = vm.state
    // While the hub shrinks back into its saved-TV row after a disconnect, it keeps drawing this TV.
    val leaving = s.screen != Screen.TV
    val lastInfo = held(s.info)
    val lastSaved = held(s.savedTv)
    val info = (if (leaving) lastInfo else s.info) ?: return ConnectScreen(vm)
    val saved = if (leaving) lastSaved else s.savedTv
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
        onOpen = { screen, origin -> vm.openFrom(screen, origin) { openHubTool(screen) } },
        onDebloat = { vm.makePlan() },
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

private class Held<T : Any> {
    var value: T? = null
}

/** The last non-null [value] this entry saw (no recomposition of its own: a plain holder). */
@Composable
private fun <T : Any> held(value: T?): T? {
    val holder = remember { Held<T>() }
    if (value != null) holder.value = value
    return holder.value
}

/** Opens the hub tool [screen] the way its own button always has. */
private fun TvFreedomViewModel.openHubTool(screen: Screen) {
    when (screen) {
        Screen.MONITOR -> openMonitor()
        Screen.CHANGELOG -> openChangelog()
        Screen.REMOTE -> openRemote()
        Screen.APPS -> openApps()
        Screen.FILES -> openFiles()
        Screen.TWEAKS -> openTweaks()
        Screen.DESIGNS -> openDesigns()
        Screen.RESTORE -> openRestore()
        Screen.SHELL -> openShell()
        Screen.ACCESS -> openAccess()
        else -> go(screen)
    }
}

/** A tool row on the hub: the screen it opens and how it reads. */
private class HubTool(val screen: Screen, val title: String, val detail: String, val icon: ImageVector)

private val ManageTools = listOf(
    HubTool(Screen.REMOTE, "Remote", "D-pad, touchpad, pointer, game controller and keyboard", Icons.Remote),
    HubTool(Screen.APPS, "Apps & install", "Browse, open, stop, uninstall or install APKs & bundles", Icons.Apps),
    HubTool(Screen.FILES, "Files", "Send files, save to phone, play media or delete", Icons.Folder),
    HubTool(Screen.TWEAKS, "Tweaks & home screen", "Home screens, Private DNS, speed, caches and screenshot", Icons.Tune),
    HubTool(Screen.MONITOR, "Advanced monitor", "Live CPU, memory, storage, network and per-app usage", Icons.Speed),
)

private val AdvancedTools = listOf(
    HubTool(Screen.DESIGNS, "Designs", "Pick a look for TVFreedom Home", Icons.Home),
    HubTool(Screen.RESTORE, "Restore", "Undo any change or turn back to factory", Icons.History),
    HubTool(Screen.SHELL, "ADB shell", "Run adb shell commands on the TV", Icons.Terminal),
    HubTool(Screen.ACCESS, "Who has access", "See and revoke computers allowed over ADB", Icons.Key),
)

private val VitalsOrigin = ContainerOrigin(HUB_VITALS_KEY, VITALS_CORNER)
private val UpdateOrigin = ContainerOrigin(HUB_UPDATE_KEY, UPDATE_CORNER)
private val QuickRemoteOrigin = ContainerOrigin(HUB_QUICK_REMOTE_KEY, PILL_CORNER)
private val QuickAppsOrigin = ContainerOrigin(HUB_QUICK_APPS_KEY, PILL_CORNER)
private val QuickFilesOrigin = ContainerOrigin(HUB_QUICK_FILES_KEY, PILL_CORNER)

/**
 * Stateless, previewable TV Hub screen showing vitals, quick actions, and every TV management tool.
 * Every card, quick button and tool row opens its screen through [onOpen] with its own container
 * origin, so the screen grows out of exactly what was tapped (two sources never share a key).
 */
@Composable
fun TvHubContent(
    title: String,
    subtitle: String,
    state: UiState,
    canRename: Boolean = true,
    onRenameClick: () -> Unit = {},
    onDisconnect: () -> Unit = {},
    onSettings: () -> Unit = {},
    onOpen: (Screen, ContainerOrigin) -> Unit = { _, _ -> },
    onDebloat: () -> Unit = {},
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
                    onClick = { onOpen(Screen.CHANGELOG, UpdateOrigin) },
                    enabled = !state.busy,
                    modifier = Modifier.containerSource(UpdateOrigin),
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
            TvVitalsSummaryCard(
                vitals = state.monitor.vitals,
                onClick = { onOpen(Screen.MONITOR, VitalsOrigin) },
                enabled = !state.busy,
                modifier = Modifier.containerSource(VitalsOrigin),
            )
        }
        item(key = "main") { MainAction("Debloat this TV", Icons.Clean, enabled = !state.busy, onClick = onDebloat) }
        item(key = "quick") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondAction("Remote", Icons.Remote, enabled = !state.busy,
                    modifier = Modifier.weight(1f).containerSource(QuickRemoteOrigin),
                    onClick = { onOpen(Screen.REMOTE, QuickRemoteOrigin) })
                SecondAction("Install", Icons.Upload, enabled = !state.busy,
                    modifier = Modifier.weight(1f).containerSource(QuickAppsOrigin),
                    onClick = { onOpen(Screen.APPS, QuickAppsOrigin) })
                SecondAction("Send", Icons.Folder, enabled = !state.busy,
                    modifier = Modifier.weight(1f).containerSource(QuickFilesOrigin),
                    onClick = { onOpen(Screen.FILES, QuickFilesOrigin) })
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
        ManageTools.forEachIndexed { i, tool ->
            item(key = "tool:${tool.screen.name.lowercase()}") { HubToolRow(tool, i, ManageTools.size, state, onOpen) }
        }

        item(key = "more:label") { GroupLabel("History, looks & advanced") }
        val advCount = AdvancedTools.size + 1
        AdvancedTools.forEachIndexed { i, tool ->
            item(key = "adv:${tool.screen.name.lowercase()}") { HubToolRow(tool, i, advCount, state, onOpen) }
        }
        item(key = "adv:restart") {
            SegmentedListItem(
                onClick = onRestart,
                shapes = seg(advCount - 1, advCount),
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

/** A hub tool row; the screen it opens grows out of this row. */
@Composable
private fun HubToolRow(tool: HubTool, index: Int, count: Int, state: UiState, onOpen: (Screen, ContainerOrigin) -> Unit) {
    val origin = ContainerOrigin(hubRowKey(tool.screen), ROW_CORNER)
    SegmentedListItem(
        onClick = { onOpen(tool.screen, origin) },
        shapes = seg(index, count),
        modifier = Modifier.containerSource(origin),
        colors = segColors(),
        enabled = !state.busy,
        leadingContent = { Icon(tool.icon, null) },
        trailingContent = { Icon(Icons.Next, null) },
        supportingContent = { Text(tool.detail) },
    ) { Text(tool.title) }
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

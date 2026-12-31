@file:OptIn(ExperimentalMaterial3Api::class)

package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.components.OverflowMenu
import io.github.raghavsatyadev.appkit.components.OverflowMenuItem
import io.github.raghavsatyadev.appkit.energy.AuroraShape
import io.github.raghavsatyadev.appkit.energy.EnergyBadge
import io.github.raghavsatyadev.appkit.energy.EnergyGhostButton
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergySheet
import io.github.raghavsatyadev.appkit.energy.EnergyThemeToggleButton
import io.github.raghavsatyadev.appkit.energy.GlassPanel
import io.github.raghavsatyadev.appkit.energy.aurora
import io.github.raghavsatyadev.appkit.energy.isDarkEnergy
import io.github.raghavsatyadev.appkit.theme.AppThemeMode

/** Thin stateful shell for the connected TV hero home screen. */
@Composable
fun TvScreen(vm: TvFreedomViewModel) {
    val s = vm.state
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
        themeMode = vm.themeMode,
        onThemeModeChange = vm::pickThemeMode,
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

@Composable
private fun <T : Any> held(value: T?): T? {
    val holder = remember { Held<T>() }
    if (value != null) holder.value = value
    return holder.value
}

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

private class HubTool(val screen: Screen, val title: String, val detail: String, val icon: ImageVector)

private val ManageTools = listOf(
    HubTool(Screen.REMOTE, "Remote", "D-pad, touchpad, pointer, game controller and keyboard", Icons.Remote),
    HubTool(Screen.APPS, "Apps & install", "Browse, open, stop, uninstall or install APKs & bundles", Icons.Apps),
    HubTool(Screen.FILES, "Files", "Send files, save to phone, play media or delete", Icons.Folder),
    HubTool(Screen.TWEAKS, "Tweaks & home screen", "Home screens, Private DNS, speed, caches and screenshot", Icons.Tune),
    HubTool(Screen.MONITOR, "Live monitor", "Live CPU, memory, storage, network and per-app usage", Icons.Speed),
)

private val AdvancedTools = listOf(
    HubTool(Screen.DESIGNS, "Launcher designs", "Pick a clean look for TVFreedom Home", Icons.Home),
    HubTool(Screen.RESTORE, "Backup & restore", "Undo any change or return to factory state", Icons.History),
    HubTool(Screen.SHELL, "ADB shell", "Run adb shell commands on the TV", Icons.Terminal),
    HubTool(Screen.ACCESS, "Who has access", "See and revoke computers allowed over ADB", Icons.Key),
)

private val VitalsOrigin = ContainerOrigin(HUB_VITALS_KEY, VITALS_CORNER)
private val UpdateOrigin = ContainerOrigin(HUB_UPDATE_KEY, UPDATE_CORNER)
private val DesignsRowOrigin = ContainerOrigin(hubRowKey(Screen.DESIGNS), ROW_CORNER)

/**
 * Focused, de-convoluted Home screen for a connected TV.
 */
@Composable
fun TvHubContent(
    title: String,
    subtitle: String,
    state: UiState,
    themeMode: AppThemeMode = AppThemeMode.DARK,
    onThemeModeChange: (AppThemeMode) -> Unit = {},
    canRename: Boolean = true,
    onRenameClick: () -> Unit = {},
    onDisconnect: () -> Unit = {},
    onSettings: () -> Unit = {},
    onOpen: (Screen, ContainerOrigin?) -> Unit = { _, _ -> },
    onDebloat: () -> Unit = {},
    onRestart: () -> Unit = {},
    onDeviceReport: () -> Unit = {},
) {
    var showToolsSheet by remember { mutableStateOf(false) }

    Page(
        title = title,
        state = state,
        subtitle = subtitle,
        onBack = onDisconnect,
        stageHue = EnergyHue.Emerald,
        actions = {
            EnergyThemeToggleButton(
                mode = themeMode,
                onModeChange = onThemeModeChange,
                toLightLabel = "Switch to light theme",
                toDarkLabel = "Switch to dark theme",
            )
            OverflowMenu(
                listOf(
                    OverflowMenuItem("Switch TV", rememberVectorPainter(Icons.Swap), enabled = !state.busy, onClick = onDisconnect),
                    OverflowMenuItem("Settings", rememberVectorPainter(Icons.Settings), onClick = onSettings),
                ),
            )
        },
    ) {
        state.updates.latestNew?.let { newer ->
            item(key = "update:pill") {
                val goldInk = if (isDarkEnergy) EnergyHue.Gold.darkInk else EnergyHue.Gold.ink
                GlassPanel(
                    onClick = if (!state.busy) ({ onOpen(Screen.CHANGELOG, UpdateOrigin) }) else null,
                    modifier = Modifier.fillMaxWidth().containerSource(UpdateOrigin),
                    shape = MaterialTheme.shapes.large,
                    hue = EnergyHue.Gold,
                    glow = { 0.45f },
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Update available: ${newer.tag}", style = MaterialTheme.typography.labelLarge, color = goldInk)
                            Text("Tap to see what changed", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.Update, null, tint = goldInk)
                    }
                }
            }
        }

        item(key = "hero:status") {
            ConnectedHeroStatusCard(
                state = state,
                onOpenVitals = { onOpen(Screen.MONITOR, VitalsOrigin) },
            )
        }

        item(key = "hero:primary") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MainAction(
                    text = "Clean TV now",
                    icon = Icons.Clean,
                    enabled = !state.busy,
                    onClick = onDebloat,
                )
                Text(
                    text = "Automatic backup runs first. Nothing changes on your TV until you confirm.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }

        item(key = "tools:sheet_trigger") {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                TvGlassRow(
                    index = 0,
                    count = 2,
                    onClick = { onOpen(Screen.DESIGNS, DesignsRowOrigin) },
                    modifier = Modifier.containerSource(DesignsRowOrigin),
                    enabled = !state.busy,
                    leadingContent = { Icon(Icons.Home, null) },
                    trailingContent = { Icon(Icons.Next, null) },
                    supportingContent = { Text("Replace the ad-filled home screen with a clean one") },
                ) { Text("Clean launcher") }
                TvGlassRow(
                    index = 1,
                    count = 2,
                    onClick = { showToolsSheet = true },
                    enabled = !state.busy,
                    leadingContent = { Icon(Icons.Apps, null) },
                    trailingContent = { Icon(Icons.Next, null) },
                    supportingContent = { Text("Remote, Apps, Files, Tweaks, Designs, Restore & ADB Shell") },
                ) { Text("All TV tools & recovery") }
            }
        }
    }

    if (showToolsSheet) {
        TvToolsSheet(
            state = state,
            canRename = canRename,
            onDismiss = { showToolsSheet = false },
            onOpen = { screen ->
                showToolsSheet = false
                onOpen(screen, null)
            },
            onRestart = {
                showToolsSheet = false
                onRestart()
            },
            onRenameClick = {
                showToolsSheet = false
                onRenameClick()
            },
            onDeviceReport = {
                showToolsSheet = false
                onDeviceReport()
            },
        )
    }
}

@Composable
private fun ConnectedHeroStatusCard(
    state: UiState,
    onOpenVitals: () -> Unit,
) {
    val auroraTime = remember { mutableFloatStateOf(0f) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        GlassPanel(
            modifier = Modifier
                .fillMaxWidth()
                .aurora(hue = { EnergyHue.Emerald }, shape = AuroraShape.ARC, time = auroraTime),
            hue = EnergyHue.Emerald,
            glow = { 0.42f },
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                EnergyBadge(hue = EnergyHue.Emerald) {
                    Icon(Icons.Done, null, modifier = Modifier.size(14.dp))
                    Text("TV Connected")
                }
                Text(
                    text = "Remove ads and bloatware, set a clean home screen, or pick packages yourself.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        TvVitalsSummaryCard(
            vitals = state.monitor.vitals,
            onClick = onOpenVitals,
            enabled = !state.busy,
            modifier = Modifier.containerSource(VitalsOrigin),
        )
    }
}

@Composable
private fun TvToolsSheet(
    state: UiState,
    canRename: Boolean,
    onDismiss: () -> Unit,
    onOpen: (Screen) -> Unit,
    onRestart: () -> Unit,
    onRenameClick: () -> Unit,
    onDeviceReport: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    EnergySheet(onDismissRequest = onDismiss, sheetState = sheetState, hue = EnergyHue.Violet) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "TV Tools & Recovery",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 4.dp),
            )

            GroupLabel("Manage TV")
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                ManageTools.forEachIndexed { i, tool ->
                    HubToolRow(tool, i, ManageTools.size, state, onOpen)
                }
            }

            GroupLabel("Recovery, looks & advanced")
            val advCount = AdvancedTools.size + 1 + if (canRename) 1 else 0
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                AdvancedTools.forEachIndexed { i, tool ->
                    HubToolRow(tool, i, advCount, state, onOpen)
                }
                TvGlassRow(
                    index = AdvancedTools.size,
                    count = advCount,
                    onClick = onRestart,
                    enabled = !state.busy,
                    hue = EnergyHue.Coral,
                    glow = 0.25f,
                    leadingContent = { Icon(Icons.Power, null) },
                    supportingContent = { Text("Restart the TV and check its home screen") },
                ) { Text("Restart and check") }
                if (canRename) {
                    TvGlassRow(
                        index = advCount - 1,
                        count = advCount,
                        onClick = onRenameClick,
                        enabled = !state.busy,
                        leadingContent = { Icon(Icons.Edit, null) },
                        supportingContent = { Text("Give this TV a custom name on your phone") },
                    ) { Text("Rename TV") }
                }
            }

            EnergyGhostButton(
                onClick = onDeviceReport,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Bug, null, Modifier.padding(end = 8.dp))
                Text("Help add this TV to debloat lists")
            }
        }
    }
}

@Composable
private fun HubToolRow(
    tool: HubTool,
    index: Int,
    count: Int,
    state: UiState,
    onOpen: (Screen) -> Unit,
) {
    TvGlassRow(
        index = index,
        count = count,
        onClick = { onOpen(tool.screen) },
        enabled = !state.busy,
        leadingContent = { Icon(tool.icon, null) },
        trailingContent = { Icon(Icons.Next, null) },
        supportingContent = { Text(tool.detail) },
    ) { Text(tool.title) }
}

@Preview(name = "TV hub hero dark", showBackground = true)
@Composable
fun TvHubPreview() {
    TvFreedomTheme(darkTheme = true) {
        TvHubContent(
            title = "Living Room TV",
            subtitle = "Android 11 · 192.168.1.108:5555",
            state = UiState(info = PREVIEW_INFO, monitor = MonitorUi(vitals = PREVIEW_VITALS)),
            themeMode = AppThemeMode.DARK,
        )
    }
}

@Preview(name = "TV hub light", showBackground = true)
@Composable
private fun TvHubLauncherLightPreview() {
    TvFreedomTheme(darkTheme = false) {
        TvHubContent(
            title = "Bedroom TV",
            subtitle = "Android 12 · 192.168.1.112:5555",
            state = UiState(info = PREVIEW_INFO, monitor = MonitorUi(vitals = PREVIEW_VITALS)),
            themeMode = AppThemeMode.LIGHT,
        )
    }
}

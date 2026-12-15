@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.theme.AppThemeMode
import io.github.raghavsatyadev.appkit.theme.ui.ExpressiveThemeToggleButton
import io.github.raghavsatyadev.tvfreedom.store.Settings.OnboardingGoal

/** Thin stateful shell for the connected TV hero home screen. */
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
        goal = vm.onboardingGoal,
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

/** A tool row inside the secondary TV Tools sheet. */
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

/**
 * Focused, de-convoluted Home screen for a connected TV:
 * 1. Connected TV status hero card + live vitals summary
 * 2. ONE clear primary action tailored to the user's chosen [goal]
 * 3. A single clean drawer trigger ("All TV tools & recovery") for every secondary tool.
 */
@Composable
fun TvHubContent(
    title: String,
    subtitle: String,
    state: UiState,
    goal: OnboardingGoal = OnboardingGoal.SAFE_DEBLOAT,
    themeMode: AppThemeMode = AppThemeMode.DARK,
    onThemeModeChange: (AppThemeMode) -> Unit = {},
    canRename: Boolean = true,
    onRenameClick: () -> Unit = {},
    onDisconnect: () -> Unit = {},
    onSettings: () -> Unit = {},
    onOpen: (Screen, ContainerOrigin) -> Unit = { _, _ -> },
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
        actions = {
            ExpressiveThemeToggleButton(themeMode, onThemeModeChange)
            IconButton(onClick = onDisconnect, enabled = !state.busy) { Icon(Icons.Swap, "Switch TV") }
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

        // 1. Connected TV Status Hero Card + Live Vitals
        item(key = "hero:status") {
            ConnectedHeroStatusCard(
                goal = goal,
                state = state,
                onOpenVitals = { onOpen(Screen.MONITOR, VitalsOrigin) },
            )
        }

        // 2. ONE clear primary action for the user's chosen goal
        item(key = "hero:primary") {
            val primaryIcon = when (goal) {
                OnboardingGoal.SAFE_DEBLOAT -> Icons.Clean
                OnboardingGoal.CLEAN_LAUNCHER -> Icons.Home
                OnboardingGoal.CUSTOM_CONTROL -> Icons.Tune
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MainAction(
                    text = goal.heroCta,
                    icon = primaryIcon,
                    enabled = !state.busy,
                    onClick = {
                        when (goal) {
                            OnboardingGoal.CLEAN_LAUNCHER -> onOpen(
                                Screen.DESIGNS,
                                ContainerOrigin(hubRowKey(Screen.DESIGNS), ROW_CORNER),
                            )
                            OnboardingGoal.SAFE_DEBLOAT,
                            OnboardingGoal.CUSTOM_CONTROL -> onDebloat()
                        }
                    },
                )
                Text(
                    text = "Automatic backup runs first. Nothing changes on your TV until you confirm.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }

        // 3. Clean secondary access sheet for all other TV tools & recovery
        item(key = "tools:sheet_trigger") {
            SegmentedListItem(
                onClick = { showToolsSheet = true },
                shapes = seg(0, 1),
                colors = segColors(),
                enabled = !state.busy,
                leadingContent = { Icon(Icons.Apps, null) },
                trailingContent = { Icon(Icons.Next, null) },
                supportingContent = { Text("Remote, Apps, Files, Tweaks, Designs, Restore & ADB Shell") },
            ) { Text("All TV tools & recovery") }
        }
    }

    if (showToolsSheet) {
        TvToolsSheet(
            state = state,
            canRename = canRename,
            onDismiss = { showToolsSheet = false },
            onOpen = { screen, origin ->
                showToolsSheet = false
                onOpen(screen, origin)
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
    goal: OnboardingGoal,
    state: UiState,
    onOpenVitals: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Card(
            shape = MaterialTheme.shapes.extraLarge,
            colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerHigh),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(shape = CircleShape, color = colors.primaryContainer) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Done, null, tint = colors.onPrimaryContainer, modifier = Modifier.size(14.dp))
                            Text(
                                text = "TV Connected",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.onPrimaryContainer,
                            )
                        }
                    }
                    Text(
                        text = goal.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.primary,
                        fontWeight = FontWeight.Medium,
                    )
                }
                Text(
                    text = goal.heroSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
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
    onOpen: (Screen, ContainerOrigin) -> Unit,
    onRestart: () -> Unit,
    onRenameClick: () -> Unit,
    onDeviceReport: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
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
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                ManageTools.forEachIndexed { i, tool ->
                    HubToolRow(tool, i, ManageTools.size, state, onOpen)
                }
            }

            GroupLabel("Recovery, looks & advanced")
            val advCount = AdvancedTools.size + 1 + if (canRename) 1 else 0
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                AdvancedTools.forEachIndexed { i, tool ->
                    HubToolRow(tool, i, advCount, state, onOpen)
                }
                SegmentedListItem(
                    onClick = onRestart,
                    shapes = seg(AdvancedTools.size, advCount),
                    colors = segColors(),
                    enabled = !state.busy,
                    leadingContent = { Icon(Icons.Power, null) },
                    supportingContent = { Text("Restart the TV and check its home screen") },
                ) { Text("Restart and check") }
                if (canRename) {
                    SegmentedListItem(
                        onClick = onRenameClick,
                        shapes = seg(advCount - 1, advCount),
                        colors = segColors(),
                        enabled = !state.busy,
                        leadingContent = { Icon(Icons.Edit, null) },
                        supportingContent = { Text("Give this TV a custom name on your phone") },
                    ) { Text("Rename TV") }
                }
            }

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

/** A tool row inside the Tools sheet. */
@Composable
private fun HubToolRow(
    tool: HubTool,
    index: Int,
    count: Int,
    state: UiState,
    onOpen: (Screen, ContainerOrigin) -> Unit,
) {
    val origin = ContainerOrigin(hubRowKey(tool.screen), ROW_CORNER)
    SegmentedListItem(
        onClick = { onOpen(tool.screen, origin) },
        shapes = seg(index, count),
        colors = segColors(),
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
            goal = OnboardingGoal.SAFE_DEBLOAT,
            themeMode = AppThemeMode.DARK,
        )
    }
}

@Preview(name = "TV hub launcher goal light", showBackground = true)
@Composable
private fun TvHubLauncherLightPreview() {
    TvFreedomTheme(darkTheme = false) {
        TvHubContent(
            title = "Bedroom TV",
            subtitle = "Android 12 · 192.168.1.112:5555",
            state = UiState(info = PREVIEW_INFO, monitor = MonitorUi(vitals = PREVIEW_VITALS)),
            goal = OnboardingGoal.CLEAN_LAUNCHER,
            themeMode = AppThemeMode.LIGHT,
        )
    }
}

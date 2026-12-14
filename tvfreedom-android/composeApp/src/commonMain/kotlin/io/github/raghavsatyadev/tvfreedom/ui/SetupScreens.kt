@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.diagnostics.DiagnosticsManager
import io.github.raghavsatyadev.appkit.diagnostics.ui.DiagnosticsSettingsSection
import io.github.raghavsatyadev.tvfreedom.store.Settings
import io.github.raghavsatyadev.appkit.theme.ui.ExpressiveThemeSwitchRow

/** First run: the TV settings by brand and the phone permission if it is still missing. The AI is optional and lives in Settings. */
@Composable
fun SetupScreen(vm: TvFreedomViewModel) {
    val firstRun = !vm.settings.onboarded
    Page("Set up your TV", vm.state, onBack = if (firstRun) null else ({ vm.go(Screen.SETTINGS) }),
        fab = if (firstRun) Fab("Find my TV", Icons.Search, vm::finishSetup) else Fab("Done", Icons.Done, vm::finishSetup)) {
        item(key = "perm") { LocalNetworkPermission() }
        item(key = "brand_label") { GroupLabel("Pick your TV brand") }
        item(key = "brand_guide") { BrandSetupGuide(vm.state.keyFingerprint) }
    }
}

/** Shown only while Android 17's local network permission is missing; once granted there is nothing to say. */
@Composable
private fun LocalNetworkPermission() {
    var granted by remember { mutableStateOf(false) }
    val permission = rememberPermission(Permission.LOCAL_NETWORK) { granted = it }
    if (granted || permission.granted) return
    Card(shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
        Column(Modifier.padding(20.dp)) {
            Text("TVFreedom needs to reach devices on your Wi-Fi to talk to the TV.", style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onTertiaryContainer)
            Box(Modifier.padding(top = 12.dp)) {
                SecondAction("Allow local network access", Icons.Link) { permission.ask() }
            }
        }
    }
}

/** Which AI plans the packages the guard and the lists leave open, and how user apps are removed. */
fun LazyListScope.aiSettings(vm: TvFreedomViewModel) {
    item(key = "ai:label") { GroupLabel("AI (optional)") }
    item(key = "ai:about") {
        Text("Not needed: the lists cover 130+ TV models. An AI can plan apps the lists don't know. You confirm every change.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp))
    }
    item(key = "ai:pick") { AiPicker(vm) }
    item(key = "ai:uninstall") { UninstallSwitch(vm.settings) }
    item(key = "updates") { UpdatesSwitch(vm.settings) }
}

@Composable
private fun UpdatesSwitch(s: Settings) {
    var stop by remember { mutableStateOf(s.stopUpdates) }
    SegmentedListItem(onClick = { stop = !stop; s.stopUpdates = stop }, shapes = seg(0, 1), colors = segColors(),
        supportingContent = { Text("Turns off the TV's update service where this TV's list names it. Restore turns it back on.") },
        trailingContent = { Switch(stop, null) }) { Text("Stop firmware updates") }
}

@Composable
private fun AiPicker(vm: TvFreedomViewModel) {
    val s = vm.settings
    var ai by remember { mutableStateOf(s.ai) }
    var key by remember { mutableStateOf(s.claudeKey) }
    var model by remember { mutableStateOf(s.claudeModel) }
    Column {
        RadioGroup(Settings.Ai.entries, ai, { it.label }, { it.hint }) { ai = it; vm.pickAi(it) }
        if (ai == Settings.Ai.TERMUX) {
            TermuxSetup(vm)
            TermuxModelPicker(s)
        }
        if (ai == Settings.Ai.CLAUDE) {
            OutlinedTextField(key, { key = it; s.claudeKey = it }, Modifier.fillMaxWidth().padding(top = 12.dp),
                label = { Text("Claude API key") }, singleLine = true, shape = MaterialTheme.shapes.large,
                visualTransformation = PasswordVisualTransformation())
            OutlinedTextField(model, { model = it; s.claudeModel = it }, Modifier.fillMaxWidth().padding(top = 8.dp),
                label = { Text("Model") }, singleLine = true, shape = MaterialTheme.shapes.large)
        }
        Column(Modifier.padding(top = 12.dp)) {
            if (ai == Settings.Ai.NANO) NanoStatus(vm)
            if (ai == Settings.Ai.CLAUDE && key.isNotBlank()) AiStatusLine("Claude API key saved", ready = true)
        }
    }
}

/** Gemini Nano is checked as soon as it's picked (a one-time download if the phone needs it); a button only on failure. */
@Composable
private fun NanoStatus(vm: TvFreedomViewModel) {
    val status = vm.state.aiStatus
    LaunchedEffect(Unit) { if (status.isEmpty()) vm.checkAi() }
    when {
        status.isEmpty() -> AiStatusLine("Checking Gemini Nano…")
        status == AI_READY -> AiStatusLine("Gemini Nano is ready", ready = true)
        else -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AiStatusLine(status.replaceFirstChar { it.uppercase() })
            SecondAction("Try again", Icons.Refresh, onClick = vm::checkAi)
        }
    }
}

@Composable
private fun TermuxModelPicker(s: Settings) {
    var model by remember { mutableStateOf(s.termuxModel) }
    Column(Modifier.padding(top = 12.dp)) {
        GroupLabel("Claude model")
        Box(Modifier.padding(top = 8.dp)) {
            RadioGroup(Settings.TermuxModel.entries, model, { it.label }, { it.hint }) { model = it; s.termuxModel = it }
        }
    }
}

@Composable
private fun UninstallSwitch(s: Settings) {
    var uninstall by remember { mutableStateOf(s.uninstallUserApps) }
    SegmentedListItem(onClick = { uninstall = !uninstall; s.uninstallUserApps = uninstall }, shapes = seg(0, 1), colors = segColors(),
        supportingContent = { Text("Instead of turning them off. Restoring may need the Play Store.") },
        trailingContent = { Switch(uninstall, null) }) { Text("Uninstall user apps") }
}

@Composable
fun SettingsScreen(vm: TvFreedomViewModel) {
    val ignored = vm.state.ignoredApps.sorted()
    Page("Settings", vm.state, onBack = { vm.go(if (vm.state.info != null) Screen.TV else Screen.CONNECT) }) {
        item(key = "theme:label") { GroupLabel("Theme") }
        item(key = "theme:switch") { ExpressiveThemeSwitchRow(vm.themeMode, vm::pickThemeMode) }
        aiSettings(vm)
        item(key = "lists:label") { GroupLabel("Debloat lists") }
        item(key = "lists:custom") { CustomListCard(vm) }
        if (ignored.isNotEmpty()) {
            item(key = "ignored:label") { GroupLabel("Stopped suggesting (${ignored.size})") }
            ignored.forEachIndexed { i, pkg ->
                item(key = "ignored:$pkg") {
                    SegmentedListItem(
                        onClick = { vm.unignorePlanApp(pkg) },
                        shapes = seg(i, ignored.size),
                        colors = segColors(),
                        supportingContent = { Text("$pkg · tap to suggest again") },
                        trailingContent = { Icon(Icons.Close, "Suggest again") },
                    ) { Text(appName(pkg)) }
                }
            }
        }
        item(key = "brand:label") { GroupLabel("Company branding") }
        item(key = "brand:card") { BrandCard(vm) }
        item(key = "updates:label") { GroupLabel("Updates & feedback") }
        // Google Play builds have no update check, so the group is one row shorter there.
        val auto = if (vm.platform.selfUpdate) 1 else 0
        if (vm.platform.selfUpdate) item(key = "updates:auto") {
            var autoUp by remember { mutableStateOf(vm.settings.checkUpdates) }
            SegmentedListItem(
                onClick = { autoUp = !autoUp; vm.settings.checkUpdates = autoUp },
                shapes = seg(0, 4),
                colors = segColors(),
                leadingContent = { Icon(Icons.Update, null) },
                supportingContent = { Text("Checks GitHub Releases every 30 min") },
                trailingContent = { Switch(autoUp, null) },
            ) { Text("Check for updates") }
        }
        item(key = "updates:changelog") {
            val newer = vm.state.updates.latestNew
            SegmentedListItem(
                onClick = vm::openChangelog,
                shapes = seg(auto, auto + 3),
                colors = segColors(),
                leadingContent = { Icon(Icons.Info, null) },
                trailingContent = { Icon(Icons.Next, null) },
                supportingContent = { Text(if (newer != null) "Update available: ${newer.tag}" else "Version ${vm.platform.appVersionName} · see release notes") },
            ) { Text("What's new") }
        }
        item(key = "help:setup") {
            SegmentedListItem(
                onClick = { vm.go(Screen.SETUP) },
                shapes = seg(auto + 1, auto + 3),
                colors = segColors(),
                leadingContent = { Icon(Icons.Tv, null) },
                trailingContent = { Icon(Icons.Next, null) },
                supportingContent = { Text("Developer options and network debugging by brand") },
            ) { Text("TV setup steps") }
        }
        item(key = "help:report") {
            val openUrl = rememberOpenUrl()
            SegmentedListItem(
                onClick = { openUrl(vm.githubIssueUrl(deviceReport = false)) },
                shapes = seg(auto + 2, auto + 3),
                colors = segColors(),
                leadingContent = { Icon(Icons.Bug, null) },
                trailingContent = { Icon(Icons.Next, null) },
                supportingContent = { Text("Pre-fills a GitHub issue with your TV model (no personal info)") },
            ) { Text("Report a problem") }
        }
        if (DiagnosticsManager.currentConfig() != null) {
            item(key = "diagnostics") { DiagnosticsSettingsSection() }
        }
    }
}

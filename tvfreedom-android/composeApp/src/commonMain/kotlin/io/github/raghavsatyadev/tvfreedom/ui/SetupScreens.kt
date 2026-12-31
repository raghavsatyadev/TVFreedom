package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.components.EcosystemApps
import io.github.raghavsatyadev.appkit.components.RelatedAppsSection
import io.github.raghavsatyadev.appkit.diagnostics.DiagnosticsManager
import io.github.raghavsatyadev.appkit.diagnostics.ui.DiagnosticsSettingsSection
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergyTextField
import io.github.raghavsatyadev.appkit.energy.EnergyThemeSwitchRow
import io.github.raghavsatyadev.appkit.energy.GlassPanel
import io.github.raghavsatyadev.tvfreedom.store.Settings

/** Which AI plans the packages the guard and the lists leave open, and how user apps are removed. */
fun LazyListScope.aiSettings(vm: TvFreedomViewModel) {
    item(key = "ai:label") { GroupLabel("AI (optional)") }
    item(key = "ai:about") {
        Text(
            "Not needed: the built-in lists cover hundreds of TV models. An AI can plan apps the lists don't know. You confirm every change.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
    item(key = "ai:pick") { AiPicker(vm) }
    item(key = "ai:uninstall") { UninstallSwitch(vm.settings) }
    item(key = "updates") { UpdatesSwitch(vm.settings) }
}

@Composable
private fun UpdatesSwitch(s: Settings) {
    var stop by remember { mutableStateOf(s.stopUpdates) }
    TvToggleRow(
        index = 0,
        count = 1,
        checked = stop,
        onCheckedChange = { stop = it; s.stopUpdates = it },
        supportingContent = { Text("Turns off the TV's update service where this TV's list names it. Restore turns it back on.") },
    ) { Text("Stop firmware updates") }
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
            val saving = vm.state.claudeKeySaving
            val keyError = vm.state.claudeKeyError
            val isSaved = s.claudeKey.isNotBlank() && key.trim() == s.claudeKey
            EnergyTextField(
                value = key,
                onValueChange = { key = it },
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                label = "Claude API key",
                singleLine = true,
                enabled = !saving,
                isError = keyError != null,
                supportingText = keyError,
                visualTransformation = PasswordVisualTransformation(),
            )
            Box(Modifier.padding(top = 8.dp)) {
                SecondAction(
                    if (saving) "Verifying…" else "Verify & save key",
                    Icons.Key,
                    onClick = { if (!saving && key.isNotBlank()) vm.saveClaudeKey(key) },
                )
            }
            EnergyTextField(
                value = model,
                onValueChange = { model = it; s.claudeModel = it },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                label = "Model",
                singleLine = true,
            )
            if (isSaved && keyError == null) {
                Box(Modifier.padding(top = 8.dp)) { AiStatusLine("Claude API key verified & saved", ready = true) }
            }
        }
        Column(Modifier.padding(top = 12.dp)) {
            if (ai == Settings.Ai.NANO) NanoStatus(vm)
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
    TvToggleRow(
        index = 0,
        count = 1,
        checked = uninstall,
        onCheckedChange = { uninstall = it; s.uninstallUserApps = it },
        supportingContent = { Text("Instead of turning them off. Restoring may need the Play Store.") },
    ) { Text("Uninstall user apps") }
}

@Composable
fun SettingsScreen(vm: TvFreedomViewModel) {
    val ignored = vm.state.ignoredApps.sorted()
    Page("Settings", vm.state, onBack = { vm.go(if (vm.state.info != null) Screen.TV else Screen.CONNECT) }) {
        item(key = "appearance:label") { GroupLabel("Appearance") }
        item(key = "appearance:switch") {
            GlassPanel(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large) {
                EnergyThemeSwitchRow(
                    mode = vm.themeMode,
                    onModeChange = vm::pickThemeMode,
                    title = "Theme",
                    lightLabel = "Light",
                    darkLabel = "Dark",
                )
            }
        }
        item(key = "setup:label") { GroupLabel("Re-run Setup Guide") }
        item(key = "help:setup") {
            TvGlassRow(
                index = 0,
                count = 1,
                onClick = { vm.go(Screen.SETUP) },
                leadingContent = { Icon(Icons.Tv, null) },
                trailingContent = { Icon(Icons.Next, null) },
                supportingContent = { Text("What TVFreedom does, TV debugging & Wi-Fi connect") },
            ) { Text("Re-run Setup Guide") }
        }
        if (DiagnosticsManager.currentConfig() != null) {
            item(key = "diagnostics") { DiagnosticsSettingsSection() }
        }
        aiSettings(vm)
        item(key = "lists:label") { GroupLabel("Debloat lists") }
        item(key = "lists:custom") { CustomListCard(vm) }
        if (ignored.isNotEmpty()) {
            item(key = "ignored:label") { GroupLabel("Stopped suggesting (${ignored.size})") }
            ignored.forEachIndexed { i, pkg ->
                item(key = "ignored:$pkg") {
                    TvGlassRow(
                        index = i,
                        count = ignored.size,
                        onClick = { vm.unignorePlanApp(pkg) },
                        supportingContent = { Text("$pkg · tap to suggest again") },
                        trailingContent = { Icon(Icons.Close, "Suggest again") },
                    ) { Text(appName(pkg)) }
                }
            }
        }
        item(key = "brand:label") { GroupLabel("Company branding") }
        item(key = "brand:card") { BrandCard(vm) }
        item(key = "updates:label") { GroupLabel("Updates & feedback") }
        val auto = if (vm.platform.selfUpdate) 1 else 0
        if (vm.platform.selfUpdate) item(key = "updates:auto") {
            var autoUp by remember { mutableStateOf(vm.settings.checkUpdates) }
            TvToggleRow(
                index = 0,
                count = 3,
                checked = autoUp,
                onCheckedChange = { autoUp = it; vm.settings.checkUpdates = it },
                leadingContent = { Icon(Icons.Update, null) },
                supportingContent = { Text("Checks GitHub Releases every 30 min") },
            ) { Text("Check for updates") }
        }
        item(key = "updates:changelog") {
            val newer = vm.state.updates.latestNew
            TvGlassRow(
                index = auto,
                count = auto + 2,
                onClick = vm::openChangelog,
                hue = if (newer != null) EnergyHue.Gold else null,
                leadingContent = { Icon(Icons.Info, null) },
                trailingContent = { Icon(Icons.Next, null) },
                supportingContent = {
                    Text(
                        if (newer != null) "Update available: ${newer.tag}"
                        else "Version ${vm.platform.appVersionName} · see release notes",
                    )
                },
            ) { Text("What's new") }
        }
        item(key = "help:report") {
            val openUrl = rememberOpenUrl()
            TvGlassRow(
                index = auto + 1,
                count = auto + 2,
                onClick = { openUrl(vm.githubIssueUrl(deviceReport = false)) },
                leadingContent = { Icon(Icons.Bug, null) },
                trailingContent = { Icon(Icons.Next, null) },
                supportingContent = { Text("Pre-fills a GitHub issue with your TV model (no personal info)") },
            ) { Text("Report a problem") }
        }
        item(key = "related-apps") {
            val apps = buildList {
                add(EcosystemApps.MediaServerSetupKit)
                add(EcosystemApps.WardenPlus)
                if (vm.platform.selfUpdate) add(EcosystemApps.ReleaseDeck)
            }
            RelatedAppsSection(apps = apps)
        }
    }
}

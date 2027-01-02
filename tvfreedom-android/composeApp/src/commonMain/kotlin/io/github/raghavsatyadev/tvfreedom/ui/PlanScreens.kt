package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.energy.EnergyCheckbox
import io.github.raghavsatyadev.appkit.energy.EnergyGhostButton
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergyIconButton
import io.github.raghavsatyadev.appkit.energy.EnergySwitch
import io.github.raghavsatyadev.appkit.energy.isDarkEnergy
import io.github.raghavsatyadev.tvfreedom.core.Breakage
import io.github.raghavsatyadev.tvfreedom.core.DISABLE
import io.github.raghavsatyadev.tvfreedom.core.Plan
import io.github.raghavsatyadev.tvfreedom.core.Removal
import io.github.raghavsatyadev.tvfreedom.core.UNINSTALL

/** The plan: how many things go, in groups with per-app ticks and breakage warnings, and one main button. */
@Composable
fun PlanScreen(vm: TvFreedomViewModel) {
    val s = vm.state
    val plan = s.plan
    var confirm by remember { mutableStateOf(false) }
    var manage by rememberSaveable { mutableStateOf(false) }
    var showKept by rememberSaveable { mutableStateOf(!vm.settings.hideCriticalSystemPackages) }
    var showLog by rememberSaveable { mutableStateOf(false) }
    var showBrandPicker by remember { mutableStateOf(false) }
    var showManualPicker by remember { mutableStateOf(false) }
    val chosen = vm.chosenPhases()
    val count = vm.selectedRemoveCount()
    SystemBack(enabled = manage && !s.busy) { manage = false }
    Page(
        title = if (manage) "Manage" else "Plan",
        state = s,
        subtitle = plan?.let { "${it.info.brand} ${it.info.model}".trim() },
        onBack = { if (manage) manage = false else vm.go(Screen.TV) },
        actions = {
            if (!manage && plan != null) {
                EnergyIconButton(onClick = vm::refreshPlan, enabled = !s.busy) {
                    Icon(Icons.Refresh, "Refresh plan")
                }
            }
        },
        bottomBar = plan?.takeIf { it.remove.isNotEmpty() || s.extraPickedPkgs.isNotEmpty() || s.homeDraft != null || s.extrasDraft != null }?.let {
            { MainAction("Clean", Icons.Clean, enabled = !s.busy && chosen.isNotEmpty()) { confirm = true } }
        },
    ) {
        if (plan == null) {
            if (!s.busy) details(s.log, showLog) { showLog = !showLog }
            return@Page
        }
        if (manage) {
            planDetails(vm, plan, showKept, { showKept = !showKept }, showLog, { showLog = !showLog })
            return@Page
        }
        item(key = "count") { Headline(plan, count, s.skippedPkgs) }
        plan.phases.forEach { group(vm, plan, it) }
        if (s.extraPickedPkgs.isNotEmpty()) manualGroup(vm)
        moreRows(vm)
        item(key = "pickers:label") { GroupLabel("Choose apps") }
        item(key = "pickers:brand") {
            TvGlassRow(
                index = 0,
                count = 2,
                onClick = { showBrandPicker = true },
                enabled = !s.busy && s.planFacts != null,
                leadingContent = { Icon(Icons.Tv, null) },
                trailingContent = { Icon(Icons.Next, null) },
                supportingContent = { Text("Try another model's list for this brand") },
            ) { Text("Pick from a brand's lists") }
        }
        item(key = "pickers:manual") {
            TvGlassRow(
                index = 1,
                count = 2,
                onClick = { showManualPicker = true },
                enabled = !s.busy && s.planFacts != null,
                leadingContent = { Icon(Icons.Apps, null) },
                trailingContent = { Icon(Icons.Next, null) },
                supportingContent = {
                    Text(
                        if (s.extraPickedPkgs.isEmpty()) "Choose any non-protected app on this TV"
                        else "${s.extraPickedPkgs.size} chosen by hand",
                    )
                },
            ) { Text("Pick apps by hand") }
        }
        item(key = "manage") {
            EnergyGhostButton(onClick = { manage = true }, modifier = Modifier.fillMaxWidth()) {
                Text("Manage details & extras")
            }
        }
    }
    if (confirm && plan != null) TypedConfirm(
        title = "Clean ${plan.info.model}?",
        body = "Keep this app open until it's done. Restore undoes it.",
        word = "GO",
        onConfirm = { confirm = false; vm.apply() },
        onDismiss = { confirm = false },
    )
    if (showBrandPicker) {
        BrandListPickerDialog(
            models = vm.communityModels(),
            initialBrand = s.info?.brand.orEmpty(),
            onPick = { m -> showBrandPicker = false; vm.applyCommunityModel(m) },
            onDismiss = { showBrandPicker = false },
        )
    }
    if (showManualPicker) {
        ManualAppPickerDialog(vm = vm, onDismiss = { showManualPicker = false })
    }
}

@Composable
private fun Headline(plan: Plan, count: Int, skipped: Set<String>) {
    val theirs = plan.remove.count { it.pkg in plan.userApps && it.pkg !in skipped }
    val coralInk = if (isDarkEnergy) EnergyHue.Coral.darkInk else EnergyHue.Coral.ink
    Column(
        Modifier.fillMaxWidth().padding(vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text("$count", style = MaterialTheme.typography.displayLarge.copy(fontFeatureSettings = "tnum"))
        Text(
            if (count == 1) "thing to switch off" else "things to switch off",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (theirs > 0) Text(
            "$theirs of them installed by someone",
            style = MaterialTheme.typography.bodyMedium,
            color = coralInk,
        )
    }
}

/** One group: its name, ticked count, a switch; tap to expand and untick individual apps or mute them. */
private fun LazyListScope.group(vm: TvFreedomViewModel, plan: Plan, phase: Int) {
    val rows = plan.remove.filter { it.phase == phase }
    item(key = "group:$phase") {
        var open by rememberSaveable { mutableStateOf(false) }
        val on = phase in vm.state.phases
        val skipped = vm.state.skippedPkgs
        val ticked = rows.count { it.pkg !in skipped }
        val goldInk = if (isDarkEnergy) EnergyHue.Gold.darkInk else EnergyHue.Gold.ink
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            TvGlassRow(
                index = 0,
                count = if (open) rows.size + 1 else 1,
                onClick = { open = !open },
                enabled = !vm.state.busy,
                hue = if (on) EnergyHue.Violet else null,
                glow = 0.25f,
                supportingContent = { Text(if (ticked == rows.size) "${rows.size}" else "$ticked of ${rows.size}") },
                trailingContent = {
                    val phaseLabel = groupTitle(phase)
                    EnergySwitch(
                        checked = on,
                        onCheckedChange = { vm.togglePhase(phase) },
                        enabled = !vm.state.busy,
                        modifier = Modifier.semantics { contentDescription = "Enable $phaseLabel" },
                    )
                },
            ) { Text(groupTitle(phase)) }
            if (open) rows.forEachIndexed { i, r ->
                val checked = r.pkg !in skipped
                val warn = Breakage.warning(r.pkg)
                TvGlassRow(
                    index = i + 1,
                    count = rows.size + 1,
                    onClick = { if (on && !vm.state.busy) vm.togglePlanApp(r.pkg) },
                    enabled = on,
                    leadingContent = {
                        EnergyCheckbox(checked = checked && on, onCheckedChange = { vm.togglePlanApp(r.pkg) }, enabled = on && !vm.state.busy)
                    },
                    trailingContent = {
                        EnergyIconButton(onClick = { vm.ignorePlanApp(r.pkg) }, enabled = !vm.state.busy) {
                            Icon(Icons.Block, "Stop suggesting")
                        }
                    },
                    supportingContent = {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                PackageSafetyBadge(
                                    kind = if (warn != null) PackageSafetyKind.CAUTION else PackageSafetyKind.SAFE,
                                    label = if (warn != null) "Caution" else "Safe",
                                )
                                Text(r.pkg, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
                            }
                            if (r.action == UNINSTALL || r.pkg in plan.userApps) {
                                Text(
                                    listOfNotNull(
                                        "Removed".takeIf { r.action == UNINSTALL },
                                        "Someone installed it".takeIf { r.pkg in plan.userApps },
                                    ).joinToString(" · "),
                                )
                            }
                            if (warn != null) {
                                Text(warn, color = goldInk, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    },
                ) { Text(appName(r.pkg), style = MaterialTheme.typography.bodyMedium) }
            }
        }
    }
}

private fun LazyListScope.manualGroup(vm: TvFreedomViewModel) {
    val picked = vm.state.extraPickedPkgs.sorted()
    item(key = "manual:label") { GroupLabel("Chosen by hand") }
    picked.forEachIndexed { i, pkg ->
        item(key = "manual:$pkg") {
            val warn = Breakage.warning(pkg)
            val goldInk = if (isDarkEnergy) EnergyHue.Gold.darkInk else EnergyHue.Gold.ink
            TvGlassRow(
                index = i,
                count = picked.size,
                onClick = { vm.toggleManualApp(pkg) },
                enabled = !vm.state.busy,
                trailingContent = { EnergyIconButton(onClick = { vm.toggleManualApp(pkg) }) { Icon(Icons.Close, "Remove") } },
                supportingContent = {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            PackageSafetyBadge(
                                kind = if (warn != null) PackageSafetyKind.CAUTION else PackageSafetyKind.SAFE,
                                label = if (warn != null) "Caution" else "Safe",
                            )
                            Text(pkg, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
                        }
                        if (warn != null) Text(warn, color = goldInk, style = MaterialTheme.typography.bodySmall)
                    }
                },
            ) { Text(appName(pkg), style = MaterialTheme.typography.bodyMedium) }
        }
    }
}

/** The home screen, screensaver and extras: not apps to switch off, so each gets its own row. */
private fun LazyListScope.moreRows(vm: TvFreedomViewModel) {
    val s = vm.state
    val rows = listOfNotNull(4.takeIf { s.homeDraft != null }, 5.takeIf { s.homeDraft != null }, 6.takeIf { s.extrasDraft != null })
    if (rows.isEmpty()) return
    item(key = "more:label") { GroupLabel("Also") }
    rows.forEachIndexed { i, p ->
        item(key = "more:$p") {
            val on = p in s.phases
            TvToggleRow(
                index = i,
                count = rows.size,
                checked = on,
                onCheckedChange = { vm.togglePhase(p) },
                enabled = !s.busy,
                leadingContent = { Icon(when (p) { 4 -> Icons.Home; 5 -> Icons.Clock; else -> Icons.Settings }, null) },
            ) { Text(groupTitle(p)) }
        }
    }
}

/** A run in progress (apply, restore, restart) and how it ended. */
@Composable
fun RunScreen(vm: TvFreedomViewModel) {
    RunContent(
        state = vm.state,
        readBytes = vm::readBytes,
        onDone = { vm.go(Screen.TV) },
        onRestore = vm::openRestore,
    )
}

/** Stateless, previewable Run / Outcome screen. */
@Composable
fun RunContent(
    state: UiState,
    readBytes: (okio.Path) -> ByteArray? = { null },
    onDone: () -> Unit = {},
    onRestore: () -> Unit = {},
) {
    var showLog by rememberSaveable { mutableStateOf(false) }
    val outcome = state.outcome
    val stageHue = when {
        state.busy -> EnergyHue.Cobalt
        outcome?.ok == true -> EnergyHue.Emerald
        outcome?.ok == false -> EnergyHue.Coral
        else -> EnergyHue.Violet
    }
    Page(
        title = if (state.busy) "Working" else outcome?.headline ?: "Done",
        state = state,
        onBack = onDone.takeIf { !state.busy },
        stageHue = stageHue,
    ) {
        if (state.busy) item(key = "keep_open") {
            Text(
                "Keep this app open.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (state.runSteps.isNotEmpty()) {
            val failed = state.runPhase.takeIf { !state.busy && outcome?.ok == false }
            stepList(state.runSteps, now = state.runPhase.takeIf { state.busy }, done = state.runDone, failed = failed)
        }
        if (outcome != null && !state.busy) {
            item(key = "outcome") { OutcomeView(outcome.ok, outcome.headline, outcome.body) }
            outcome.ramAfter?.let { after -> item(key = "ram") { RamCard(outcome.ramBefore, after) } }
            outcome.screen?.let { file -> item(key = "shot") { TvScreenshot(remember(file) { readBytes(file) }) } }
            item(key = "done") { MainAction("Done", Icons.Done, hue = if (outcome.ok) EnergyHue.Emerald else EnergyHue.Violet, onClick = onDone) }
            if (!outcome.ok) item(key = "restore") { SecondAction("Restore", Icons.History, modifier = Modifier.fillMaxWidth(), onClick = onRestore) }
        }
        details(state.log, showLog) { showLog = !showLog }
    }
}

@Composable
private fun PlanSummaryPreviewContent() {
    val samplePlan = Plan(
        info = PREVIEW_INFO,
        remove = listOf(
            Removal("com.mitv.tvhome.mitvplus", DISABLE, 1, "ad service", "community"),
            Removal("com.xiaomi.mipicks", DISABLE, 2, "bloat store", "community"),
        ),
        kept = mapOf("com.netflix.ninja" to "streaming"),
        conflicts = emptyList(),
        alreadyOff = emptyList(),
        unanswered = emptyList(),
    )
    Page(
        title = "Plan",
        state = UiState(info = PREVIEW_INFO, plan = samplePlan, phases = setOf(1, 2)),
        subtitle = "${PREVIEW_INFO.brand} ${PREVIEW_INFO.model}",
        onBack = {},
        bottomBar = { MainAction("Clean", Icons.Clean, onClick = {}) },
    ) {
        item(key = "count") { Headline(samplePlan, count = 2, skipped = emptySet()) }
        stepList(plainSteps(samplePlan, draft = null, phases = listOf(1, 2), hasLogo = false))
    }
}

@Preview(name = "Plan dark", showBackground = true)
@Composable
private fun PlanDarkPreview() {
    TvFreedomTheme(darkTheme = true) { PlanSummaryPreviewContent() }
}

@Preview(name = "Plan light", showBackground = true)
@Composable
private fun PlanLightPreview() {
    TvFreedomTheme(darkTheme = false) { PlanSummaryPreviewContent() }
}

@Preview(name = "Run outcome dark", showBackground = true)
@Composable
private fun RunOutcomeDarkPreview() {
    TvFreedomTheme(darkTheme = true) {
        RunContent(
            state = UiState(
                info = PREVIEW_INFO,
                outcome = Outcome(true, "TV cleaned", "Turned off 18 ad & bloat apps.", ramBefore = 620, ramAfter = 940),
            ),
        )
    }
}

@Preview(name = "Run outcome light", showBackground = true)
@Composable
private fun RunOutcomeLightPreview() {
    TvFreedomTheme(darkTheme = false) {
        RunContent(
            state = UiState(
                info = PREVIEW_INFO,
                outcome = Outcome(true, "TV cleaned", "Turned off 18 ad & bloat apps.", ramBefore = 620, ramAfter = 940),
            ),
        )
    }
}

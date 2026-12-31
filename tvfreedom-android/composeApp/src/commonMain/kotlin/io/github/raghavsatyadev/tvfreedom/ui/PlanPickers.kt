package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import io.github.raghavsatyadev.appkit.energy.EnergyCheckbox
import io.github.raghavsatyadev.appkit.energy.EnergyChip
import io.github.raghavsatyadev.appkit.energy.EnergyDialog
import io.github.raghavsatyadev.appkit.energy.EnergyGhostButton
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergyTextField
import io.github.raghavsatyadev.appkit.energy.isDarkEnergy
import io.github.raghavsatyadev.tvfreedom.core.Breakage
import io.github.raghavsatyadev.tvfreedom.core.Community
import io.github.raghavsatyadev.tvfreedom.core.Guard

/** Dialog to pick another model's community list (by brand or search) when the TV has no exact match. */
@Composable
fun BrandListPickerDialog(
    models: List<Community.Model>,
    initialBrand: String,
    onPick: (Community.Model) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by rememberSaveable(initialBrand) { mutableStateOf(initialBrand) }
    val filtered = remember(models, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) models
        else models.filter {
            q in it.brand.lowercase() || q in it.id.lowercase() ||
                it.models.any { m -> q in m.lowercase() }
        }
    }
    EnergyDialog(
        modifier = Modifier.padding(horizontal = 16.dp).widthIn(max = 520.dp).fillMaxWidth(),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Tv, null) },
        title = { Text("Pick a model's list") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                EnergyTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = "Search brand or model",
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (filtered.isEmpty()) {
                    Text(
                        "No matching lists. Try only the brand name or the model number.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    LazyColumn(Modifier.heightIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        itemsIndexed(filtered, key = { _, m -> "${m.brand}:${m.id}" }) { i, m ->
                            val count = Community.usable(m.rows).size
                            TvGlassRow(
                                index = i,
                                count = filtered.size,
                                onClick = { onPick(m) },
                                supportingContent = {
                                    Text("${io.github.raghavsatyadev.tvfreedom.core.Text.count(count, "app")} · ${m.models.take(3).joinToString(", ").ifEmpty { m.id }}")
                                },
                            ) { Text("${m.brand} — ${m.id}") }
                        }
                    }
                }
            }
        },
        confirmButton = {
            EnergyGhostButton(onClick = onDismiss) { Text("Close") }
        },
    )
}

/** Dialog to choose non-protected enabled apps by hand. Protected packages stay locked with their guard reason. */
@Composable
fun ManualAppPickerDialog(
    vm: TvFreedomViewModel,
    onDismiss: () -> Unit,
) {
    val s = vm.state
    val facts = s.planFacts ?: return
    val info = s.info ?: return
    val keep = remember { vm.storage.keep() }
    val inPlan = remember(s.plan) { s.plan?.remove?.map { it.pkg }?.toSet().orEmpty() }
    var query by rememberSaveable { mutableStateOf("") }
    var hideCritical by remember { mutableStateOf(vm.settings.hideCriticalSystemPackages) }

    val guardReasons = remember(facts, inPlan, keep, info.ime) {
        facts.paths.keys
            .filter { it !in facts.disabled && it !in inPlan }
            .associateWith { pkg ->
                Guard.keepReason(pkg, facts.paths[pkg].orEmpty(), facts.home, info.ime, keep, facts.uids[pkg])
            }
    }

    val candidates = remember(guardReasons, query, hideCritical) {
        val q = query.trim().lowercase()
        guardReasons.entries
            .asSequence()
            .filter { (_, why) -> !hideCritical || why.isEmpty() }
            .map { it.key }
            .filter { q.isEmpty() || q in it.lowercase() || q in appName(it).lowercase() }
            .sortedBy { appName(it).lowercase() }
            .toList()
    }
    val coralInk = if (isDarkEnergy) EnergyHue.Coral.darkInk else EnergyHue.Coral.ink
    val goldInk = if (isDarkEnergy) EnergyHue.Gold.darkInk else EnergyHue.Gold.ink

    EnergyDialog(
        modifier = Modifier.padding(horizontal = 16.dp).widthIn(max = 520.dp).fillMaxWidth(),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Apps, null) },
        title = { Text("Pick apps by hand") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                EnergyTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = "Search apps on TV",
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                EnergyChip(
                    selected = hideCritical,
                    onClick = {
                        hideCritical = !hideCritical
                        vm.settings.hideCriticalSystemPackages = hideCritical
                    },
                    label = { Text("Hide critical system packages") },
                    leadingIcon = { Icon(Icons.Shield, null, Modifier.size(16.dp)) },
                )
                LazyColumn(Modifier.heightIn(max = 340.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    itemsIndexed(candidates, key = { _, pkg -> pkg }) { i, pkg ->
                        val guardWhy = guardReasons[pkg].orEmpty()
                        val protected = guardWhy.isNotEmpty()
                        val checked = pkg in s.extraPickedPkgs
                        val warn = Breakage.warning(pkg)
                        TvGlassRow(
                            index = i,
                            count = candidates.size,
                            onClick = if (!protected) ({ vm.toggleManualApp(pkg) }) else null,
                            enabled = !protected,
                            trailingContent = {
                                if (protected) Icon(Icons.Shield, "Protected", tint = coralInk)
                                else EnergyCheckbox(checked = checked, onCheckedChange = { vm.toggleManualApp(pkg) })
                            },
                            supportingContent = {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        val badgeKind = when {
                                            protected -> PackageSafetyKind.BLOCKED
                                            warn != null -> PackageSafetyKind.CAUTION
                                            else -> PackageSafetyKind.SAFE
                                        }
                                        val badgeLabel = when {
                                            protected -> "Blocked"
                                            warn != null -> "Caution"
                                            else -> "Safe"
                                        }
                                        PackageSafetyBadge(kind = badgeKind, label = badgeLabel)
                                        Text(pkg, style = MaterialTheme.typography.bodySmall)
                                    }
                                    if (protected) Text("Protected: $guardWhy", color = coralInk, style = MaterialTheme.typography.bodySmall)
                                    else if (warn != null) Text(warn, color = goldInk, style = MaterialTheme.typography.bodySmall)
                                }
                            },
                        ) { Text(appName(pkg), style = MaterialTheme.typography.bodyMedium) }
                    }
                }
            }
        },
        confirmButton = {
            EnergyGhostButton(onClick = onDismiss) { Text("Done (${s.extraPickedPkgs.size})") }
        },
    )
}

/** Inline custom debloat list settings card for SettingsScreen. */
@Composable
fun CustomListCard(vm: TvFreedomViewModel) {
    val s = vm.state
    var url by rememberSaveable(vm.settings.customListUrl) { mutableStateOf(vm.settings.customListUrl) }
    val bad = url.isNotBlank() && !url.trim().startsWith("https://")
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            if (s.customListModels != null) "Using custom list (${s.customListModels} models). Built-in safety guard always stays on."
            else "Using built-in lists. Paste an HTTPS URL to a .lst or cleanyourtv/tellyscope-devices JSON list to replace them.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        EnergyTextField(
            value = url,
            onValueChange = { url = it },
            label = "Custom debloat list URL",
            placeholder = "https://example.com/community.lst",
            singleLine = true,
            isError = bad,
            supportingText = if (bad) "URL must start with https://" else null,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            SecondAction("Load list", Icons.Download, enabled = !s.busy && url.isNotBlank() && !bad) {
                vm.loadCustomListUrl(url)
            }
            if (s.customListModels != null) {
                EnergyGhostButton(onClick = vm::resetCustomListUrl, enabled = !s.busy) {
                    Text("Use built-in")
                }
            }
        }
    }
}

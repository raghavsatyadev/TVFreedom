package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.GlassPanel
import io.github.raghavsatyadev.tvfreedom.store.RestoreOption

/** Undo a run, a repo phase list, or everything back to a backup. A typed RESTORE confirms. */
@Composable
fun RestoreScreen(vm: TvFreedomViewModel) {
    val s = vm.state
    var confirm by remember { mutableStateOf(false) }
    val choice = s.restoreChoice
    val nothing = choice == null || s.restorePreview.isEmpty()
    val byChange = s.restoreTab == 1
    val n = s.picked.size
    Page(
        title = "Restore",
        state = s,
        onBack = { vm.go(Screen.TV) },
        stageHue = EnergyHue.Gold,
        bottomBar = when {
            byChange -> s.changes?.takeIf { it.isNotEmpty() }?.let {
                {
                    MainAction(
                        if (n == 0) "Pick what to undo" else "Undo $n change${if (n == 1) "" else "s"}",
                        Icons.History,
                        enabled = !s.busy && n > 0,
                        hue = EnergyHue.Gold,
                    ) { confirm = true }
                }
            }
            else -> choice?.let {
                {
                    MainAction(
                        if (nothing) "Nothing to undo" else "Restore",
                        Icons.History,
                        enabled = !s.busy && !nothing,
                        hue = EnergyHue.Gold,
                    ) { confirm = true }
                }
            }
        },
    ) {
        item(key = "tabs") { RestoreTabs(s.restoreTab, enabled = !s.busy, onPick = vm::restoreTab) }
        if (byChange) return@Page changeTab(s, vm::pickChange)
        if (s.restoreOptions.isEmpty()) item {
            Text(
                "No runs, lists or backups for this TV yet.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        val groups = s.restoreOptions.groupBy { it.kind }
        listOf(
            RestoreOption.Kind.LIST to "Undo a run or a list",
            RestoreOption.Kind.BACKUP to "Go back to a backup",
            RestoreOption.Kind.FACTORY to "Full rebloat",
        ).forEach { (kind, label) ->
            val options = groups[kind].orEmpty()
            if (options.isEmpty()) return@forEach
            item(key = "label:$kind") { GroupLabel(label) }
            item(key = "opts:$kind") { RadioGroup(options, choice, { it.label }, enabled = !s.busy, onPick = vm::previewRestore) }
        }
        if (choice != null && s.restorePreview.isNotEmpty()) item {
            GlassPanel(modifier = Modifier.fillMaxWidth(), hue = EnergyHue.Gold, glow = { 0.35f }) {
                Column(Modifier.padding(20.dp)) {
                    Text("This will", style = MaterialTheme.typography.titleMedium)
                    Text(
                        s.restorePreview,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
        }
    }
    if (confirm && byChange) TypedConfirm(
        title = "Undo $n change${if (n == 1) "" else "s"}?",
        body = "The ticked changes on ${s.info?.model} are put back, then the TV gets 30 s to save.",
        word = "RESTORE",
        onConfirm = { confirm = false; vm.undoChanges() },
        onDismiss = { confirm = false },
    )
    else if (confirm && choice != null) TypedConfirm(
        title = "Restore?",
        body = if (choice.kind == RestoreOption.Kind.FACTORY) "Every app on ${s.info?.model} comes back, TVFreedom's changes " +
            "are undone and its home screen is uninstalled. Then the TV restarts."
        else "${choice.label} on ${s.info?.model}. The apps are turned back on or reinstalled, then the TV gets 30 s to save.",
        word = "RESTORE",
        onConfirm = { confirm = false; vm.restore() },
        onDismiss = { confirm = false },
    )
}

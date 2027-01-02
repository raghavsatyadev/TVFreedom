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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.GlassPanel
import io.github.raghavsatyadev.tvfreedom.store.RestoreOption

/** Undo a run, a repo phase list, or everything back to a backup. A typed RESTORE confirms. */
@Composable
fun RestoreScreen(vm: TvFreedomViewModel) {
    RestoreContent(
        state = vm.state,
        onBack = { vm.go(Screen.TV) },
        onTab = vm::restoreTab,
        onPickChange = vm::pickChange,
        onPreviewRestore = vm::previewRestore,
        onUndoChanges = vm::undoChanges,
        onRestore = vm::restore,
    )
}

/** Stateless, previewable Restore screen. */
@Composable
fun RestoreContent(
    state: UiState,
    onBack: () -> Unit = {},
    onTab: (Int) -> Unit = {},
    onPickChange: (String) -> Unit = {},
    onPreviewRestore: (RestoreOption) -> Unit = {},
    onUndoChanges: () -> Unit = {},
    onRestore: () -> Unit = {},
) {
    var confirm by remember { mutableStateOf(false) }
    val choice = state.restoreChoice
    val nothing = choice == null || state.restorePreview.isEmpty()
    val byChange = state.restoreTab == 1
    val n = state.picked.size
    Page(
        title = "Restore",
        state = state,
        onBack = onBack,
        stageHue = EnergyHue.Gold,
        bottomBar = when {
            byChange -> state.changes?.takeIf { it.isNotEmpty() }?.let {
                {
                    MainAction(
                        if (n == 0) "Pick what to undo" else "Undo $n change${if (n == 1) "" else "s"}",
                        Icons.History,
                        enabled = !state.busy && n > 0,
                        hue = EnergyHue.Gold,
                    ) { confirm = true }
                }
            }
            else -> choice?.let {
                {
                    MainAction(
                        if (nothing) "Nothing to undo" else "Restore",
                        Icons.History,
                        enabled = !state.busy && !nothing,
                        hue = EnergyHue.Gold,
                    ) { confirm = true }
                }
            }
        },
    ) {
        item(key = "tabs") { RestoreTabs(state.restoreTab, enabled = !state.busy, onPick = onTab) }
        if (byChange) return@Page changeTab(state, onPickChange)
        if (state.restoreOptions.isEmpty()) item {
            Text(
                "No runs, lists or backups for this TV yet.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        val groups = state.restoreOptions.groupBy { it.kind }
        listOf(
            RestoreOption.Kind.LIST to "Undo a run or a list",
            RestoreOption.Kind.BACKUP to "Go back to a backup",
            RestoreOption.Kind.FACTORY to "Full rebloat",
        ).forEach { (kind, label) ->
            val options = groups[kind].orEmpty()
            if (options.isEmpty()) return@forEach
            item(key = "label:$kind") { GroupLabel(label) }
            item(key = "opts:$kind") { RadioGroup(options, choice, { it.label }, enabled = !state.busy, onPick = onPreviewRestore) }
        }
        if (choice != null && state.restorePreview.isNotEmpty()) item {
            GlassPanel(modifier = Modifier.fillMaxWidth(), hue = EnergyHue.Gold, glow = { 0.35f }) {
                Column(Modifier.padding(20.dp)) {
                    Text("This will", style = MaterialTheme.typography.titleMedium)
                    Text(
                        state.restorePreview,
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
        body = "The ticked changes on ${state.info?.model} are put back, then the TV gets 30 s to save.",
        word = "RESTORE",
        onConfirm = { confirm = false; onUndoChanges() },
        onDismiss = { confirm = false },
    )
    else if (confirm && choice != null) TypedConfirm(
        title = "Restore?",
        body = if (choice.kind == RestoreOption.Kind.FACTORY) "Every app on ${state.info?.model} comes back, TVFreedom's changes " +
            "are undone and its home screen is uninstalled. Then the TV restarts."
        else "${choice.label} on ${state.info?.model}. The apps are turned back on or reinstalled, then the TV gets 30 s to save.",
        word = "RESTORE",
        onConfirm = { confirm = false; onRestore() },
        onDismiss = { confirm = false },
    )
}

@Composable
private fun RestorePreviewSample(darkTheme: Boolean) {
    val opts = listOf(
        RestoreOption("Clean-up today: everything it applied", RestoreOption.Kind.LIST, "disable com.mitv.tvhome.mitvplus"),
        RestoreOption("Everything back to how the TV came", RestoreOption.Kind.FACTORY),
    )
    TvFreedomTheme(darkTheme = darkTheme) {
        RestoreContent(
            state = UiState(
                info = PREVIEW_INFO,
                restoreOptions = opts,
                restoreChoice = opts.first(),
                restorePreview = "Turns 14 apps back on and restores the previous TV home screen.",
            ),
        )
    }
}

@Preview(name = "Restore dark", showBackground = true)
@Composable
private fun RestoreDarkPreview() {
    RestorePreviewSample(darkTheme = true)
}

@Preview(name = "Restore light", showBackground = true)
@Composable
private fun RestoreLightPreview() {
    RestorePreviewSample(darkTheme = false)
}

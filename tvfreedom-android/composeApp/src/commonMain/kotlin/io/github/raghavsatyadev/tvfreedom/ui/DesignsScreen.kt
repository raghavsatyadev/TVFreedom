@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.tvfreedom.design.A2uiPrompt
import io.github.raghavsatyadev.tvfreedom.design.Design

/** Pick a dynamic A2UI template, ask AI to generate a custom A2UI layout, customize any detail, and send to TV. */
@Composable
fun DesignsScreen(vm: TvFreedomViewModel) {
    val s = vm.state
    DesignsContent(
        state = s,
        aiReady = vm.aiWritesDesigns(),
        onBack = { vm.go(Screen.TV) },
        onPick = vm::pickDesign,
        onCustomize = vm::openCustomizer,
        onDeletePreset = vm::deleteCustomPreset,
        onAskAi = vm::writeDesign,
        onOpenSettings = { vm.go(Screen.SETTINGS) },
        onSend = vm::sendDesign,
        onUndo = vm::undoDesign,
    )
}

@Composable
fun DesignsContent(
    state: UiState,
    aiReady: Boolean,
    onBack: () -> Unit,
    onPick: (Design) -> Unit,
    onCustomize: (Design) -> Unit,
    onDeletePreset: (String) -> Unit,
    onAskAi: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onSend: () -> Unit,
    onUndo: () -> Unit,
) {
    val d = state.designs
    Page("A2UI Designs", state, subtitle = "Dynamic, lightweight TV launchers you can customize", onBack = onBack) {
        if (d.shot != null) item { TvScreenshot(d.shot) }

        item { GroupLabel("Generate with AI (A2UI)") }
        item {
            AskField(
                aiReady = aiReady,
                busy = state.busy,
                onAsk = onAskAi,
                onOpenSettings = onOpenSettings,
            )
        }

        if (d.ai != null) {
            item { GroupLabel("Latest AI A2UI design") }
            item(key = "ai-${d.ai.name}") {
                LookCard(
                    design = d.ai,
                    d = d,
                    picked = d.ai == d.picked,
                    enabled = !state.busy,
                    deletable = false,
                    onClick = { onPick(d.ai) },
                    onCustomize = { onCustomize(d.ai) },
                    onDelete = {},
                )
            }
        }

        if (d.presets.isNotEmpty()) {
            item { GroupLabel("Your saved custom launchers") }
            d.presets.forEach { preset ->
                item(key = "preset-${preset.name}") {
                    LookCard(
                        design = preset,
                        d = d,
                        picked = preset == d.picked,
                        enabled = !state.busy,
                        deletable = true,
                        onClick = { onPick(preset) },
                        onCustomize = { onCustomize(preset) },
                        onDelete = { onDeletePreset(preset.name) },
                    )
                }
            }
        }

        item { GroupLabel("A2UI templates") }
        d.choices.filterNot { it === d.ai }.forEach { design ->
            item(key = "look-${design.name}") {
                LookCard(
                    design = design,
                    d = d,
                    picked = design == d.picked,
                    enabled = !state.busy,
                    deletable = false,
                    onClick = { onPick(design) },
                    onCustomize = { onCustomize(design) },
                    onDelete = {},
                )
            }
        }

        item {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                MainAction(
                    text = d.picked?.let { "Send \"${it.name}\" to TV" } ?: "Pick a look",
                    icon = Icons.Tv,
                    enabled = !state.busy && d.picked != null,
                    onClick = onSend,
                )
                d.picked?.let { picked ->
                    SecondAction(
                        text = "Customize \"${picked.name}\" in A2UI Studio",
                        icon = Icons.Tune,
                        enabled = !state.busy,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { onCustomize(picked) },
                    )
                }
            }
        }

        if (d.takes.size > 1) {
            item {
                SecondAction(
                    text = "Undo: back to \"${d.takes[d.takes.size - 2].name}\"",
                    icon = Icons.Back,
                    enabled = !state.busy,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onUndo,
                )
            }
        }
    }
}

@Composable
private fun LookCard(
    design: Design,
    d: DesignsUi,
    picked: Boolean,
    enabled: Boolean,
    deletable: Boolean,
    onClick: () -> Unit,
    onCustomize: () -> Unit,
    onDelete: () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    Card(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
        border = if (picked) BorderStroke(2.5.dp, c.primary) else null,
        colors = CardDefaults.cardColors(containerColor = if (picked) c.primaryContainer else c.surfaceContainerHigh),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            A2uiPreview(design.a2ui, d.apps, d.columns)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(design.name, style = MaterialTheme.typography.titleMedium)
                        if (design.badge.isNotEmpty()) {
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = if (picked) c.primary else c.secondaryContainer,
                            ) {
                                Text(
                                    design.badge,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (picked) c.onPrimary else c.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                    Text(design.about, style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                }
                if (deletable) {
                    IconButton(onClick = onDelete, enabled = enabled) {
                        Icon(Icons.Delete, "Delete preset", tint = c.error)
                    }
                }
                FilledTonalButton(
                    onClick = onCustomize,
                    enabled = enabled,
                    shapes = ButtonDefaults.shapes(),
                ) {
                    Icon(Icons.Tune, null, Modifier.padding(end = 4.dp))
                    Text("Edit")
                }
            }
        }
    }
}

@Composable
private fun AskField(aiReady: Boolean, busy: Boolean, onAsk: (String) -> Unit, onOpenSettings: () -> Unit) {
    var text by remember { mutableStateOf("") }
    if (!aiReady) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                "AI A2UI launchers need Claude (in Termux or with an API key). You can still customize every A2UI template below.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(onClick = onOpenSettings) {
                Icon(Icons.Settings, null, Modifier.padding(end = 8.dp))
                Text("Pick Claude in Settings")
            }
        }
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier.fillMaxWidth(),
            enabled = !busy,
            minLines = 2,
            label = { Text("Describe your TV home screen") },
            placeholder = { Text("Split screen OLED with big clock left, frosted apps right") },
            supportingText = { Text("Generates an editable A2UI layout. Customize any part before sending to TV.") },
            shape = MaterialTheme.shapes.extraLarge,
            trailingIcon = {
                FilledIconButton(
                    onClick = { onAsk(text) },
                    enabled = !busy && text.isNotBlank(),
                    modifier = Modifier.padding(end = 4.dp),
                ) { Icon(Icons.Next, "Generate A2UI") }
            },
        )
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            A2uiPrompt.SUGGESTIONS.forEach { idea ->
                AssistChip(
                    onClick = { text = idea },
                    enabled = !busy,
                    label = { Text(idea, maxLines = 1) },
                )
            }
        }
    }
}

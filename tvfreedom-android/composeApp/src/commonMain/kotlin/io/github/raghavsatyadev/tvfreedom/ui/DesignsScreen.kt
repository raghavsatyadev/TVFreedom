@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.tvfreedom.design.A2uiPrompt
import io.github.raghavsatyadev.tvfreedom.design.Design
import io.github.raghavsatyadev.tvfreedom.design.Looks

/** Pick a dynamic A2UI template, browse in ListView with real TV apps, zoom/rotate full screen, ask AI, and send to TV. */
@Composable
fun DesignsScreen(vm: TvFreedomViewModel) {
    val s = vm.state
    DesignsContent(
        state = s,
        aiReady = vm.aiWritesDesigns(),
        onBack = { vm.go(Screen.TV) },
        onPick = vm::pickDesign,
        onPreview = vm::openFullPreview,
        onCustomize = vm::openCustomizer,
        onToggleListView = vm::setDesignsListView,
        onPickWallpaper = vm::pickWallpaper,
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
    onPreview: (Design) -> Unit = {},
    onCustomize: (Design) -> Unit,
    onToggleListView: (Boolean) -> Unit = {},
    onPickWallpaper: (ByteArray) -> Unit = {},
    onDeletePreset: (String) -> Unit,
    onAskAi: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onSend: () -> Unit,
    onUndo: () -> Unit,
) {
    val d = state.designs
    val templates = d.choices.filterNot { it === d.ai }
    var category by remember { mutableStateOf("All") }
    val categories = remember(templates) { listOf("All", "Spatial", "List", "Light", "OLED", "Cinema", "Live", "Festive") }
    val shownTemplates = remember(templates, category) {
        when (category) {
            "All" -> templates
            "Light" -> templates.filter { it.badge == "Light" || it.a2ui.theme.themeMode == "light" }
            "OLED" -> templates.filter { it.badge == "OLED" || it.a2ui.theme.trueBlack }
            "List" -> templates.filter { it.a2ui.firstOf("AppGrid")?.str("mode") == "list" }
            "Live" -> templates.filter { it.badge == "Live" || it.a2ui.theme.backdrop in setOf("aurora", "aurora_live", "sunset", "ocean", "forest") }
            else -> templates.filter { it.badge.equals(category, ignoreCase = true) }
        }
    }
    val appHint = if (d.apps.isNotEmpty()) "Previewed with your ${d.apps.size} TV apps" else "Dynamic, lightweight TV launchers"

    Page("A2UI Designs", state, subtitle = appHint, onBack = onBack) {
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
                LookEntry(
                    design = d.ai,
                    d = d,
                    listView = d.listView,
                    picked = d.ai == d.picked,
                    enabled = !state.busy,
                    deletable = false,
                    onClick = { onPick(d.ai) },
                    onPreview = { onPreview(d.ai) },
                    onCustomize = { onCustomize(d.ai) },
                    onDelete = {},
                    modifier = Modifier.animateItem(),
                )
            }
        }

        if (d.presets.isNotEmpty()) {
            item { GroupLabel("Your saved custom launchers") }
            d.presets.forEach { preset ->
                item(key = "preset-${preset.name}") {
                    LookEntry(
                        design = preset,
                        d = d,
                        listView = d.listView,
                        picked = preset == d.picked,
                        enabled = !state.busy,
                        deletable = true,
                        onClick = { onPick(preset) },
                        onPreview = { onPreview(preset) },
                        onCustomize = { onCustomize(preset) },
                        onDelete = { onDeletePreset(preset.name) },
                    )
                }
            }
        }

        item {
            Row(
                Modifier.fillMaxWidth().padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    "A2UI templates (${shownTemplates.size})",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                FilterChip(
                    selected = d.listView,
                    onClick = { onToggleListView(true) },
                    label = { Text("List") },
                    leadingIcon = { Icon(Icons.ListView, null, Modifier.size(16.dp)) },
                )
                FilterChip(
                    selected = !d.listView,
                    onClick = { onToggleListView(false) },
                    label = { Text("Cards") },
                    leadingIcon = { Icon(Icons.GridView, null, Modifier.size(16.dp)) },
                )
            }
        }

        item {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                categories.forEach { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text(cat) },
                    )
                }
            }
        }

        d.picked?.let { picked ->
            item {
                val pickWp = rememberImagePicker(onPickWallpaper)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(
                        onClick = { onPreview(picked) },
                        enabled = !state.busy,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Fullscreen, null, Modifier.padding(end = 6.dp).size(18.dp))
                        Text("Zoom & Landscape", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    FilledTonalButton(
                        onClick = pickWp,
                        enabled = !state.busy,
                        shapes = ButtonDefaults.shapes(),
                    ) {
                        Icon(Icons.Image, null, Modifier.padding(end = 6.dp).size(18.dp))
                        Text("Wallpaper", maxLines = 1)
                    }
                }
            }
        }

        shownTemplates.forEach { design ->
            item(key = "look-${design.name}") {
                LookEntry(
                    design = design,
                    d = d,
                    listView = d.listView,
                    picked = design == d.picked,
                    enabled = !state.busy,
                    deletable = false,
                    onClick = { onPick(design) },
                    onPreview = { onPreview(design) },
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
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SecondAction(
                            text = "Zoom & Rotate",
                            icon = Icons.Rotate,
                            enabled = !state.busy,
                            modifier = Modifier.weight(1f),
                            onClick = { onPreview(picked) },
                        )
                        SecondAction(
                            text = "A2UI Studio",
                            icon = Icons.Tune,
                            enabled = !state.busy,
                            modifier = Modifier.weight(1f),
                            onClick = { onCustomize(picked) },
                        )
                    }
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
private fun LookEntry(
    design: Design,
    d: DesignsUi,
    listView: Boolean,
    picked: Boolean,
    enabled: Boolean,
    deletable: Boolean,
    onClick: () -> Unit,
    onPreview: () -> Unit,
    onCustomize: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (listView) {
        LookListRow(design, d, picked, enabled, deletable, onClick, onPreview, onCustomize, onDelete, modifier)
    } else {
        LookCard(design, d, picked, enabled, deletable, onClick, onPreview, onCustomize, onDelete, modifier)
    }
}

@Composable
private fun LookListRow(
    design: Design,
    d: DesignsUi,
    picked: Boolean,
    enabled: Boolean,
    deletable: Boolean,
    onClick: () -> Unit,
    onPreview: () -> Unit,
    onCustomize: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = MaterialTheme.colorScheme
    Card(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.fillMaxWidth(),
        border = if (picked) BorderStroke(2.dp, c.primary) else null,
        colors = CardDefaults.cardColors(containerColor = if (picked) c.primaryContainer else c.surfaceContainerHigh),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(Modifier.width(126.dp).clickable(enabled = enabled, onClick = onPreview)) {
                A2uiPreview(design.a2ui, d.apps, d.columns, 0, d.appLabels, d.appIcons, d.wallpaperBytes, d.wallpaperLight, d.wallpaperSeed, cornerRadiusDp = 10)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(design.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    if (design.badge.isNotEmpty()) {
                        Surface(shape = MaterialTheme.shapes.small, color = if (picked) c.primary else c.secondaryContainer) {
                            Text(design.badge, style = MaterialTheme.typography.labelSmall, color = if (picked) c.onPrimary else c.onSecondaryContainer, modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp))
                        }
                    }
                }
                Text(design.about, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                FilledTonalIconButton(onClick = onPreview, enabled = enabled, modifier = Modifier.size(34.dp)) { Icon(Icons.Fullscreen, "Zoom & horizontal view", Modifier.size(18.dp)) }
                Row {
                    IconButton(onClick = onCustomize, enabled = enabled, modifier = Modifier.size(32.dp)) { Icon(Icons.Tune, "Customize", Modifier.size(18.dp)) }
                    if (deletable) IconButton(onClick = onDelete, enabled = enabled, modifier = Modifier.size(32.dp)) { Icon(Icons.Delete, "Delete preset", tint = c.error, modifier = Modifier.size(18.dp)) }
                }
            }
        }
    }
}

@Composable
private fun LookCard(
    design: Design, d: DesignsUi, picked: Boolean, enabled: Boolean, deletable: Boolean,
    onClick: () -> Unit, onPreview: () -> Unit, onCustomize: () -> Unit, onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = MaterialTheme.colorScheme
    Card(
        onClick = onClick, enabled = enabled, modifier = modifier.fillMaxWidth(),
        border = if (picked) BorderStroke(2.5.dp, c.primary) else null,
        colors = CardDefaults.cardColors(containerColor = if (picked) c.primaryContainer else c.surfaceContainerHigh),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.fillMaxWidth().clickable(enabled = enabled, onClick = onPreview)) {
                A2uiPreview(design.a2ui, d.apps, d.columns, 0, d.appLabels, d.appIcons, d.wallpaperBytes, d.wallpaperLight, d.wallpaperSeed)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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
                FilledTonalIconButton(onClick = onPreview, enabled = enabled) {
                    Icon(Icons.Fullscreen, "Zoom & horizontal view")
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
    val c = MaterialTheme.colorScheme
    if (!aiReady) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = c.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth().luminousAiSweep(active = false, seedColor = c.primary),
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "AI A2UI launchers need Claude (in Termux or with an API key). You can still customize every A2UI template below.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.onSurfaceVariant,
                )
                TextButton(onClick = onOpenSettings) {
                    Icon(Icons.Settings, null, Modifier.padding(end = 8.dp))
                    Text("Pick Claude in Settings")
                }
            }
        }
        return
    }
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = c.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth().luminousAiSweep(active = busy, seedColor = c.primary, cornerRadius = 28.dp),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (busy) {
                Text(
                    "Arranging TV tiles and layout…",
                    style = MaterialTheme.typography.labelLarge,
                    color = c.primary,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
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
}

@Preview(showBackground = true)
@Composable
fun DesignsPreview() {
    val picked = Looks.ALL.first()
    TvFreedomTheme {
        DesignsContent(
            state = UiState(info = PREVIEW_INFO, designs = DesignsUi(apps = PREVIEW_APPS, columns = 5, picked = picked)),
            aiReady = true,
            onBack = {}, onPick = {}, onCustomize = {}, onDeletePreset = {},
            onAskAi = {}, onOpenSettings = {}, onSend = {}, onUndo = {},
        )
    }
}

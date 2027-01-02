package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.energy.EnergyChip
import io.github.raghavsatyadev.appkit.energy.EnergyGhostButton
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergySecondaryButton
import io.github.raghavsatyadev.appkit.energy.EnergyTextField
import io.github.raghavsatyadev.appkit.energy.EnergyVolumetricOrb
import io.github.raghavsatyadev.appkit.energy.FourPointSparkIcon
import io.github.raghavsatyadev.appkit.energy.GlassPanel
import io.github.raghavsatyadev.appkit.energy.filamentPill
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
        preferredStyle = vm.settings.preferredLauncherStyle,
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
    preferredStyle: String = "tvfreedom_clean",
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
    var category by remember(preferredStyle) { mutableStateOf(Looks.defaultCategoryForStyle(preferredStyle)) }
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
    val appHint = if (d.apps.isNotEmpty()) "Previewed with your ${io.github.raghavsatyadev.tvfreedom.core.Text.count(d.apps.size, "TV app")}" else "Dynamic, lightweight TV launchers"

    val aiName = d.ai?.name
    val presetNames = d.presets.map { it.name }.toSet()
    fun aiKey(design: Design) = designContainerKey(design.name)
    fun presetKey(design: Design) = designContainerKey(design.name).takeIf { design.name != aiName }
    fun templateKey(design: Design) =
        designContainerKey(design.name).takeIf { design.name != aiName && design.name !in presetNames }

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
                    sharedKey = aiKey(d.ai),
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
                        sharedKey = presetKey(preset),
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
                EnergyChip(
                    selected = d.listView,
                    onClick = { onToggleListView(true) },
                    label = { Text("List") },
                    leadingIcon = { Icon(Icons.ListView, null, Modifier.size(16.dp)) },
                )
                EnergyChip(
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
                    EnergyChip(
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
                    EnergySecondaryButton(
                        onClick = { onPreview(picked) },
                        enabled = !state.busy,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Fullscreen, null, Modifier.padding(end = 6.dp).size(18.dp))
                        Text("Zoom & Landscape", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    EnergySecondaryButton(
                        onClick = pickWp,
                        enabled = !state.busy,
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
                    sharedKey = templateKey(design),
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

/** TVFreedom's signature 4-colour Google AI-era filament prompt field. */
@Composable
private fun AskField(aiReady: Boolean, busy: Boolean, onAsk: (String) -> Unit, onOpenSettings: () -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val c = MaterialTheme.colorScheme
    if (!aiReady) {
        GlassPanel(
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier.fillMaxWidth().filamentPill(continuous = false, cornerRadius = 22.dp),
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FourPointSparkIcon(size = 18.dp)
                    Text("AI Launcher Studio", style = MaterialTheme.typography.titleSmall)
                }
                Text(
                    "AI A2UI launchers need Claude (in Termux or with an API key). You can still customize every A2UI template below.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.onSurfaceVariant,
                )
                EnergyGhostButton(onClick = onOpenSettings) {
                    Icon(Icons.Settings, null, Modifier.padding(end = 8.dp))
                    Text("Pick Claude in Settings")
                }
            }
        }
        return
    }
    GlassPanel(
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier.fillMaxWidth().filamentPill(continuous = busy, cornerRadius = 22.dp),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FourPointSparkIcon(size = 18.dp)
                Text(
                    if (busy) "Arranging TV tiles and layout…" else "Describe your TV home screen",
                    style = MaterialTheme.typography.labelLarge,
                    color = c.primary,
                )
            }
            val canAsk = !busy && text.isNotBlank()
            EnergyTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier.fillMaxWidth(),
                enabled = !busy,
                singleLine = false,
                minLines = 2,
                placeholder = "Split screen OLED with big clock left, frosted apps right",
                supportingText = "Generates an editable A2UI layout. Customize any part before sending to TV.",
                trailingIcon = {
                    EnergyVolumetricOrb(
                        onClick = { if (canAsk) onAsk(text) },
                        enabled = canAsk,
                        active = canAsk,
                        hue = EnergyHue.Violet,
                        size = 40.dp,
                    ) { Icon(Icons.Next, "Generate A2UI", Modifier.size(18.dp)) }
                },
            )
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                A2uiPrompt.SUGGESTIONS.forEach { idea ->
                    EnergyChip(
                        onClick = { text = idea },
                        selected = false,
                        enabled = !busy,
                        label = { Text(idea, maxLines = 1) },
                    )
                }
            }
        }
    }
}

@Preview(name = "Designs dark", showBackground = true)
@Composable
fun DesignsPreview() {
    val picked = Looks.ALL.first()
    TvFreedomTheme(darkTheme = true) {
        DesignsContent(
            state = UiState(info = PREVIEW_INFO, designs = DesignsUi(apps = PREVIEW_APPS, columns = 5, picked = picked)),
            aiReady = true,
            onBack = {}, onPick = {}, onCustomize = {}, onDeletePreset = {},
            onAskAi = {}, onOpenSettings = {}, onSend = {}, onUndo = {},
        )
    }
}

@Preview(name = "Designs light", showBackground = true)
@Composable
private fun DesignsLightPreview() {
    val picked = Looks.ALL.first()
    TvFreedomTheme(darkTheme = false) {
        DesignsContent(
            state = UiState(info = PREVIEW_INFO, designs = DesignsUi(apps = PREVIEW_APPS, columns = 5, picked = picked)),
            aiReady = true,
            onBack = {}, onPick = {}, onCustomize = {}, onDeletePreset = {},
            onAskAi = {}, onOpenSettings = {}, onSend = {}, onUndo = {},
        )
    }
}

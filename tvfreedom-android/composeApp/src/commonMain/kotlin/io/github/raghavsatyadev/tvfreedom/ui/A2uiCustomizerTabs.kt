package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.energy.EnergyChip
import io.github.raghavsatyadev.appkit.energy.EnergyIconButton
import io.github.raghavsatyadev.appkit.energy.EnergySecondaryButton
import io.github.raghavsatyadev.appkit.energy.EnergySlider
import io.github.raghavsatyadev.appkit.energy.EnergySwitch
import io.github.raghavsatyadev.appkit.energy.EnergyTextField
import io.github.raghavsatyadev.appkit.energy.GlassPanel
import io.github.raghavsatyadev.tvfreedom.design.A2uiCatalog
import io.github.raghavsatyadev.tvfreedom.design.A2uiCodec
import io.github.raghavsatyadev.tvfreedom.design.A2uiDocument
import io.github.raghavsatyadev.tvfreedom.design.A2uiEditor
import io.github.raghavsatyadev.tvfreedom.design.A2uiTemplates
import kotlin.math.roundToInt

@Composable
internal fun LayoutTab(doc: A2uiDocument, onChange: (A2uiDocument) -> Unit) {
    val root = doc.node(doc.rootId)
    val children = root?.strList("children").orEmpty()
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        ChipSection("Composition", A2uiTemplates.COMPOSITIONS.map { it.first }, selected = "") { label ->
            A2uiTemplates.COMPOSITIONS.firstOrNull { it.first == label }?.let { (_, preset) ->
                onChange(A2uiEditor.switchComposition(doc, preset))
            }
        }
        ChipSection("Spacing density", A2uiCatalog.DENSITIES, doc.theme.density) { d ->
            onChange(A2uiEditor.updateTheme(doc) { copy(density = d) })
        }
        ToggleGroup("Sections") {
            ToggleRow("Status bar", doc.firstOf("StatusBar")?.bool("visible", true) == true) {
                onChange(A2uiEditor.toggleSection(doc, "StatusBar", it))
            }
            ToggleRow("Big / analog clock hero", doc.firstOf("ClockHero")?.bool("visible", true) == true) {
                onChange(A2uiEditor.toggleSection(doc, "ClockHero", it))
            }
            ToggleRow("Focused app spotlight", doc.firstOf("FocusSpotlight")?.bool("visible", true) == true) {
                onChange(A2uiEditor.toggleSection(doc, "FocusSpotlight", it))
            }
            ToggleRow("Continue watching row", doc.firstOf("ContinueWatching")?.bool("visible", true) == true) {
                onChange(A2uiEditor.toggleSection(doc, "ContinueWatching", it))
            }
            ToggleRow("Now playing pill", doc.showNowPlaying()) {
                onChange(A2uiEditor.setShowNowPlaying(doc, it))
            }
        }
        if (children.size > 1) {
            GroupLabel("Section order")
            GlassPanel(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large) {
                Column(Modifier.fillMaxWidth().padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    children.forEachIndexed { i, cid ->
                        val node = doc.node(cid)
                        val title = when (node?.component) {
                            "StatusBar" -> "Status bar"
                            "ClockHero" -> "Clock hero"
                            "FocusSpotlight" -> "Focus spotlight"
                            "ContinueWatching" -> "Continue watching"
                            "AppGrid" -> "App grid"
                            "Spacer" -> "Flexible spacer"
                            "Row" -> "Split columns"
                            else -> node?.component ?: cid
                        }
                        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(title, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            EnergyIconButton(onClick = { onChange(A2uiEditor.moveRootChild(doc, cid, -1)) }, enabled = i > 0) {
                                Icon(Icons.Up, "Move up")
                            }
                            EnergyIconButton(onClick = { onChange(A2uiEditor.moveRootChild(doc, cid, 1)) }, enabled = i < children.lastIndex) {
                                Icon(Icons.Down, "Move down")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun HeaderTab(doc: A2uiDocument, onChange: (A2uiDocument) -> Unit) {
    val bar = doc.firstOf("StatusBar")
    val clock = doc.firstOf("ClockHero")
    val spot = doc.firstOf("FocusSpotlight")
    val pills = bar?.strList("pills").orEmpty().filterNot { it == "bluetooth" }.ifEmpty { listOf("inputs", "wifi", "settings") }
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        EnergyTextField(
            value = doc.dataStr("customLabel"),
            onValueChange = { onChange(A2uiEditor.setCustomLabel(doc, it)) },
            label = "Custom room or TV label",
            placeholder = "Living Room · Home Theater",
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        if (clock != null) {
            ChipSection("Hero clock style", A2uiCatalog.CLOCK_VARIANTS, clock.str("variant", "editorial")) { v ->
                onChange(A2uiEditor.updateFirst(doc, "ClockHero") { withStr("variant", v) })
            }
            ChipSection("Hero clock size", A2uiCatalog.CLOCK_SIZES, clock.str("size", "lg")) { sz ->
                onChange(A2uiEditor.updateFirst(doc, "ClockHero") { withStr("size", sz) })
            }
            ChipSection("Hero clock alignment", listOf("start", "center", "end"), clock.str("align", "start")) { a ->
                onChange(A2uiEditor.updateFirst(doc, "ClockHero") { withStr("align", a) })
            }
        }
        if (bar != null) {
            ChipSection("Top bar pill style", A2uiCatalog.PILL_STYLES, bar.str("pillStyle", "glass")) { s ->
                onChange(A2uiEditor.updateFirst(doc, "StatusBar") { withStr("pillStyle", s) })
            }
            ToggleGroup("Status bar options") {
                ToggleRow("Time-of-day greeting", bar.bool("showGreeting", true)) {
                    onChange(A2uiEditor.updateFirst(doc, "StatusBar") { withBool("showGreeting", it) })
                }
                ToggleRow("Compact clock in bar", bar.bool("showClock", true)) {
                    onChange(A2uiEditor.updateFirst(doc, "StatusBar") { withBool("showClock", it) })
                }
                ToggleRow("Show date", bar.bool("showDate", true)) {
                    onChange(A2uiEditor.updateFirst(doc, "StatusBar") { withBool("showDate", it) })
                }
            }
            MultiChipSection("Top bar buttons", A2uiCatalog.PILLS, pills.toSet()) { pill ->
                val next = if (pill in pills) pills.filterNot { it == pill }.ifEmpty { listOf("settings") } else pills + pill
                onChange(A2uiEditor.updateFirst(doc, "StatusBar") { withList("pills", next) })
            }
        }
        if (spot != null) {
            ChipSection("Spotlight style", A2uiCatalog.SPOTLIGHT_VARIANTS, spot.str("variant", "cinematic")) { v ->
                onChange(A2uiEditor.updateFirst(doc, "FocusSpotlight") { withStr("variant", v) })
            }
        }
    }
}

@Composable
internal fun AppsTab(doc: A2uiDocument, onChange: (A2uiDocument) -> Unit) {
    val grid = doc.firstOf("AppGrid") ?: return
    val mode = grid.str("mode", "dock")
    val cols = grid.int("columns", 5).coerceIn(2, 7)
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        ChipSection("App layout mode", A2uiCatalog.GRID_MODES, mode) { m ->
            val style = if (m == "banner") "banner" else grid.str("tileStyle", "glass").let { if (it == "banner") "glass" else it }
            onChange(A2uiEditor.updateFirst(doc, "AppGrid") { withStr("mode", m).withStr("tileStyle", style) })
        }
        if (mode != "vrail" && mode != "list") {
            val safeCols = cols.coerceIn(2, 7)
            SliderRow("Apps per row", safeCols.toFloat(), 2f..7f, label = "$safeCols columns") { v ->
                onChange(A2uiEditor.updateFirst(doc, "AppGrid") { withInt("columns", v.roundToInt()) })
            }
        }
        ChipSection("Tile style", A2uiCatalog.TILE_STYLES, grid.str("tileStyle", "glass")) { s ->
            val m = if (s == "banner") "banner" else if (mode == "banner") "dock" else mode
            onChange(A2uiEditor.updateFirst(doc, "AppGrid") { withStr("tileStyle", s).withStr("mode", m) })
        }
        ChipSection("Tile shape", A2uiCatalog.TILE_SHAPES, grid.str("shape", "squircle")) { s ->
            onChange(A2uiEditor.updateFirst(doc, "AppGrid") { withStr("shape", s) })
        }
        ChipSection("App names", A2uiCatalog.LABEL_MODES, grid.str("labels", "always")) { l ->
            onChange(A2uiEditor.updateFirst(doc, "AppGrid") { withStr("labels", l) })
        }
        ChipSection("Focus highlight", A2uiCatalog.FOCUS_STYLES, grid.str("focusStyle", "glow")) { f ->
            onChange(A2uiEditor.updateFirst(doc, "AppGrid") { withStr("focusStyle", f) })
        }
        if (mode == "dock" || mode == "rail" || mode == "vrail") {
            ChipSection("Dock tray style", A2uiCatalog.DOCK_STYLES, grid.str("dockStyle", "floating")) { d ->
                onChange(A2uiEditor.updateFirst(doc, "AppGrid") { withStr("dockStyle", d) })
            }
        }
        if (mode == "dock" || mode == "rail") {
            ChipSection("Dock alignment", A2uiCatalog.DOCK_ALIGNS, grid.str("dockAlign", "stretch")) { a ->
                onChange(A2uiEditor.updateFirst(doc, "AppGrid") { withStr("dockAlign", a) })
            }
        }
    }
}

@Composable
internal fun AiJsonTab(
    doc: A2uiDocument,
    rawJson: String? = null,
    onRawJsonChange: (String) -> Unit = {},
    aiReady: Boolean,
    busy: Boolean,
    onAskAiTweak: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onApplyRawJson: (A2uiDocument) -> Unit,
) {
    var tweak by rememberSaveable { mutableStateOf("") }
    val defaultJson = remember(doc) { A2uiCodec.toJson(doc, pretty = true) }
    var localRaw by remember(doc) { mutableStateOf(defaultJson) }
    val rawText = rawJson ?: localRaw
    var jsonError by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        GroupLabel("Refine this A2UI layout with AI")
        if (!aiReady) {
            Text(
                "Connect Claude in Settings (Termux or API key) to iterate on this A2UI surface with prompts.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            EnergySecondaryButton(onClick = onOpenSettings) {
                Icon(Icons.Settings, null, Modifier.padding(end = 8.dp))
                Text("Open AI Settings")
            }
        } else {
            EnergyTextField(
                value = tweak,
                onValueChange = { tweak = it },
                enabled = !busy,
                singleLine = false,
                minLines = 3,
                label = "Describe what to change",
                placeholder = "Move clock to left split panel, pure OLED black, warm amber rings",
                modifier = Modifier.fillMaxWidth(),
            )
            EnergySecondaryButton(
                onClick = { if (tweak.isNotBlank()) { onAskAiTweak(tweak); tweak = "" } },
                enabled = !busy && tweak.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Send, null, Modifier.padding(end = 8.dp))
                Text("Ask AI to refine this A2UI")
            }
        }

        Spacer(Modifier.height(4.dp))
        GroupLabel("A2UI v1.0 JSON source")
        EnergyTextField(
            value = rawText,
            onValueChange = { localRaw = it; onRawJsonChange(it); jsonError = "" },
            label = "A2UI JSON source",
            singleLine = false,
            minLines = 6,
            maxLines = 14,
            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            isError = jsonError.isNotEmpty(),
            supportingText = jsonError.takeIf { it.isNotEmpty() },
            modifier = Modifier.fillMaxWidth(),
        )
        EnergySecondaryButton(
            onClick = {
                A2uiCodec.parse(rawText)
                    .onSuccess { jsonError = ""; onApplyRawJson(it) }
                    .onFailure { jsonError = it.message ?: "Invalid A2UI JSON" }
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(Icons.Done, null, Modifier.padding(end = 8.dp))
            Text("Validate & apply A2UI JSON")
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChipSection(title: String, items: List<String>, selected: String, onPick: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GroupLabel(title)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items.forEach { item ->
                EnergyChip(
                    selected = item.equals(selected, ignoreCase = true),
                    onClick = { onPick(item) },
                    label = { Text(item.replaceFirstChar { it.uppercase() }) },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MultiChipSection(title: String, items: List<String>, selected: Set<String>, onToggle: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GroupLabel(title)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items.forEach { item ->
                EnergyChip(
                    selected = item in selected,
                    onClick = { onToggle(item) },
                    label = { Text(item.replaceFirstChar { it.uppercase() }) },
                )
            }
        }
    }
}

@Composable
private fun ToggleGroup(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GroupLabel(title)
        GlassPanel(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp)) { content() }
        }
    }
}

@Composable
private fun ToggleRow(title: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        EnergySwitch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun SliderRow(
    title: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    label: String,
    onValueChange: (Float) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        EnergySlider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            modifier = Modifier.semantics {
                contentDescription = title
                stateDescription = label
            },
        )
    }
}

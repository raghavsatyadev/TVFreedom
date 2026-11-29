@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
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
            Text("Section order", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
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
                            IconButton(onClick = { onChange(A2uiEditor.moveRootChild(doc, cid, -1)) }, enabled = i > 0) {
                                Icon(Icons.Up, "Move up")
                            }
                            IconButton(onClick = { onChange(A2uiEditor.moveRootChild(doc, cid, 1)) }, enabled = i < children.lastIndex) {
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
        OutlinedTextField(
            value = doc.dataStr("customLabel"),
            onValueChange = { onChange(A2uiEditor.setCustomLabel(doc, it)) },
            label = { Text("Custom room or TV label") },
            placeholder = { Text("Living Room · Home Theater") },
            singleLine = true,
            shape = MaterialTheme.shapes.extraLarge,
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
    val cols = grid.int("columns", 5).coerceIn(3, 7)
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        ChipSection("App layout mode", A2uiCatalog.GRID_MODES, mode) { m ->
            val style = if (m == "banner") "banner" else grid.str("tileStyle", "glass").let { if (it == "banner") "glass" else it }
            onChange(A2uiEditor.updateFirst(doc, "AppGrid") { withStr("mode", m).withStr("tileStyle", style) })
        }
        SliderRow("Apps per row", cols.toFloat(), 3f..7f, steps = 3, label = "$cols columns") { v ->
            onChange(A2uiEditor.updateFirst(doc, "AppGrid") { withInt("columns", v.roundToInt()) })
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
        if (mode == "dock" || mode == "rail") {
            ChipSection("Dock tray style", A2uiCatalog.DOCK_STYLES, grid.str("dockStyle", "floating")) { d ->
                onChange(A2uiEditor.updateFirst(doc, "AppGrid") { withStr("dockStyle", d) })
            }
        }
    }
}

@Composable
internal fun StyleTab(doc: A2uiDocument, onChange: (A2uiDocument) -> Unit) {
    var hexInput by remember(doc.theme.accent) { mutableStateOf(doc.theme.accent) }
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        ChipSection("Dynamic backdrop", A2uiCatalog.BACKDROPS, doc.theme.backdrop) { b ->
            onChange(A2uiEditor.updateTheme(doc) { copy(backdrop = b, trueBlack = b == "oled") })
        }
        ToggleGroup("Display") {
            ToggleRow("OLED pure black canvas", doc.theme.trueBlack) { tb ->
                onChange(A2uiEditor.updateTheme(doc) { copy(trueBlack = tb, backdrop = if (tb) "oled" else if (backdrop == "oled") "aurora" else backdrop) })
            }
        }
        Text("Accent color", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            A2uiCatalog.ACCENT_SWATCHES.forEach { (hex, name) ->
                val selected = doc.theme.accent.equals(hex, ignoreCase = true)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.clip(MaterialTheme.shapes.medium).clickable {
                        hexInput = hex
                        onChange(A2uiEditor.updateTheme(doc) { copy(accent = hex) })
                    }.padding(4.dp),
                ) {
                    val dotColor = if (hex.isEmpty()) MaterialTheme.colorScheme.primary else parse(hex)
                    Box(
                        Modifier.size(34.dp).clip(CircleShape).background(dotColor)
                            .border(if (selected) 3.dp else 1.dp, if (selected) MaterialTheme.colorScheme.onSurface else Color.White.copy(alpha = 0.25f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (selected) Icon(Icons.Done, name, tint = MaterialTheme.colorScheme.surface, modifier = Modifier.size(16.dp))
                    }
                    Text(name, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
        OutlinedTextField(
            value = hexInput,
            onValueChange = { v ->
                hexInput = v
                val clean = v.trim().uppercase()
                if (clean.isEmpty() || Regex("^#[0-9A-F]{6}$").matches(clean)) {
                    onChange(A2uiEditor.updateTheme(doc) { copy(accent = clean) })
                }
            },
            label = { Text("Custom hex accent (empty = dynamic)") },
            placeholder = { Text("#7CA8F0") },
            singleLine = true,
            shape = MaterialTheme.shapes.extraLarge,
            modifier = Modifier.fillMaxWidth(),
        )
        ChipSection("Card surface", A2uiCatalog.SURFACES, doc.theme.surfaceStyle) { s ->
            onChange(A2uiEditor.updateTheme(doc) { copy(surfaceStyle = s) })
        }
        SliderRow("Corner radius", doc.theme.cornerRadius.toFloat(), 8f..32f, steps = 5, label = "${doc.theme.cornerRadius} dp") { v ->
            onChange(A2uiEditor.updateTheme(doc) { copy(cornerRadius = v.roundToInt()) })
        }
        SliderRow("Typography scale", doc.theme.fontScale, 0.85f..1.20f, steps = 6, label = "${(doc.theme.fontScale * 100).roundToInt()}%") { v ->
            onChange(A2uiEditor.updateTheme(doc) { copy(fontScale = (v * 20f).roundToInt() / 20f) })
        }
    }
}

@Composable
internal fun AiJsonTab(
    doc: A2uiDocument,
    aiReady: Boolean,
    busy: Boolean,
    onAskAiTweak: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onApplyRawJson: (A2uiDocument) -> Unit,
) {
    var tweak by remember { mutableStateOf("") }
    var rawText by remember(doc) { mutableStateOf(A2uiCodec.toJson(doc, pretty = true)) }
    var jsonError by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Refine this A2UI layout with AI", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        if (!aiReady) {
            Text("Connect Claude in Settings (Termux or API key) to iterate on this A2UI surface with prompts.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FilledTonalButton(onClick = onOpenSettings, shapes = ButtonDefaults.shapes()) {
                Icon(Icons.Settings, null, Modifier.padding(end = 8.dp))
                Text("Open AI Settings")
            }
        } else {
            OutlinedTextField(
                value = tweak,
                onValueChange = { tweak = it },
                enabled = !busy,
                minLines = 2,
                label = { Text("Describe what to change") },
                placeholder = { Text("Move clock to left split panel, pure OLED black, warm amber rings") },
                shape = MaterialTheme.shapes.extraLarge,
                modifier = Modifier.fillMaxWidth(),
            )
            FilledTonalButton(
                onClick = { if (tweak.isNotBlank()) { onAskAiTweak(tweak); tweak = "" } },
                enabled = !busy && tweak.isNotBlank(),
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Send, null, Modifier.padding(end = 8.dp))
                Text("Ask AI to refine this A2UI")
            }
        }

        Spacer(Modifier.height(4.dp))
        Text("A2UI v1.0 JSON source", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        OutlinedTextField(
            value = rawText,
            onValueChange = { rawText = it; jsonError = "" },
            minLines = 8,
            maxLines = 14,
            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            isError = jsonError.isNotEmpty(),
            supportingText = if (jsonError.isNotEmpty()) { { Text(jsonError) } } else null,
            shape = MaterialTheme.shapes.large,
            modifier = Modifier.fillMaxWidth(),
        )
        FilledTonalButton(
            onClick = {
                A2uiCodec.parse(rawText)
                    .onSuccess { jsonError = ""; onApplyRawJson(it) }
                    .onFailure { jsonError = it.message ?: "Invalid A2UI JSON" }
            },
            shapes = ButtonDefaults.shapes(),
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
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items.forEach { item ->
                FilterChip(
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
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items.forEach { item ->
                FilterChip(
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
        Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp)) { content() }
        }
    }
}

@Composable
private fun ToggleRow(title: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SliderRow(title: String, value: Float, range: ClosedFloatingPointRange<Float>, steps: Int, label: String, onValueChange: (Float) -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Slider(value = value, onValueChange = onValueChange, valueRange = range, steps = steps)
    }
}

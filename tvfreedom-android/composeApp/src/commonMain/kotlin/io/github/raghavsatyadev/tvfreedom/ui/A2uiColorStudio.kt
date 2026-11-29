@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.tvfreedom.design.A2uiCatalog
import io.github.raghavsatyadev.tvfreedom.design.A2uiDocument
import io.github.raghavsatyadev.tvfreedom.design.A2uiEditor
import kotlin.math.roundToInt

/**
 * Full Wallpaper & Color Studio tab inside the A2UI Customizer:
 * - Pick any wallpaper photo from phone, preview with auto WCAG Light/Dark contrast & scrim slider
 * - Auto-extract harmonious swatches from the wallpaper
 * - Customize Accent, Background, Surface/Dock, and Text & Icon colors independently (with Auto reset)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StyleTab(
    doc: A2uiDocument,
    wallpaperBytes: ByteArray?,
    wallpaperSwatches: List<String>,
    wallpaperLight: Boolean,
    onPickWallpaper: (ByteArray) -> Unit,
    onClearWallpaper: () -> Unit,
    onChange: (A2uiDocument) -> Unit,
) {
    val pickPhoto = rememberImagePicker(onPickWallpaper)
    val wpBmp = remember(wallpaperBytes) { wallpaperBytes?.let { decodeImage(it, maxWidth = 480) } }
    val hasWp = doc.theme.wallpaperMode == "custom" && wallpaperBytes != null

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // --- 1. Custom Wallpaper & Auto Palette ---
        Text("Background wallpaper", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        Modifier
                            .width(96.dp)
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (wpBmp != null) {
                            Image(wpBmp, "Wallpaper", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        } else {
                            Icon(Icons.Image, "No wallpaper", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            if (hasWp) {
                                if (wallpaperLight) "Bright wallpaper \u00B7 Auto light UI" else "Dark wallpaper \u00B7 Auto dark UI"
                            } else "No wallpaper set",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(onClick = pickPhoto, shapes = ButtonDefaults.shapes()) {
                                Icon(Icons.Image, null, Modifier.padding(end = 6.dp).size(18.dp))
                                Text(if (wallpaperBytes != null) "Change" else "Choose photo")
                            }
                            if (wallpaperBytes != null) {
                                OutlinedButton(onClick = onClearWallpaper, shapes = ButtonDefaults.shapes()) {
                                    Text("Remove")
                                }
                            }
                        }
                    }
                }

                if (wallpaperBytes != null) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Use wallpaper on this layout", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Switch(
                            checked = doc.theme.wallpaperMode == "custom",
                            onCheckedChange = { on ->
                                onChange(A2uiEditor.updateTheme(doc) {
                                    copy(
                                        wallpaperMode = if (on) "custom" else "none",
                                        trueBlack = if (on) false else trueBlack,
                                        backdrop = if (on) "wallpaper" else if (backdrop == "wallpaper") "aurora" else backdrop,
                                    )
                                })
                            },
                        )
                    }
                }

                if (hasWp) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Match UI palette to wallpaper", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Switch(
                            checked = doc.theme.wallpaperPalette,
                            onCheckedChange = { on ->
                                onChange(A2uiEditor.updateTheme(doc) {
                                    copy(wallpaperPalette = on, accent = if (on) "" else accent)
                                })
                            },
                        )
                    }
                    StudioSlider(
                        title = "Readability scrim",
                        value = doc.theme.wallpaperDim.toFloat(),
                        range = 0f..80f,
                        steps = 7,
                        label = "${doc.theme.wallpaperDim}%",
                    ) { v ->
                        onChange(A2uiEditor.updateTheme(doc) { copy(wallpaperDim = v.roundToInt()) })
                    }
                }
            }
        }

        // Extracted wallpaper swatches (one tap applies to Accent!)
        if (hasWp && wallpaperSwatches.isNotEmpty()) {
            ColorPickerBlock(
                title = "From your wallpaper (tap for accent)",
                value = doc.theme.accent,
                swatches = listOf("" to "Auto") + wallpaperSwatches.mapIndexed { i, hex -> hex to "Tone ${i + 1}" },
                showHexInput = false,
            ) { hex ->
                onChange(A2uiEditor.updateTheme(doc) { copy(accent = hex, wallpaperPalette = hex.isEmpty()) })
            }
        }

        // --- 2. Contrast Mode & Backdrop ---
        Text("Contrast mode (prevents invisible icons)", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("auto" to "Auto (WCAG)", "dark" to "Dark UI", "light" to "Light UI").forEach { (id, lbl) ->
                FilterChip(
                    selected = doc.theme.themeMode.equals(id, ignoreCase = true),
                    onClick = {
                        onChange(A2uiEditor.updateTheme(doc) {
                            copy(themeMode = id, trueBlack = if (id == "light") false else trueBlack)
                        })
                    },
                    label = { Text(lbl) },
                )
            }
        }

        if (!hasWp) {
            Text("Dynamic backdrop", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                A2uiCatalog.BACKDROPS.filterNot { it == "wallpaper" }.forEach { b ->
                    FilterChip(
                        selected = doc.theme.backdrop.equals(b, ignoreCase = true),
                        onClick = {
                            onChange(A2uiEditor.updateTheme(doc) { copy(backdrop = b, trueBlack = b == "oled") })
                        },
                        label = { Text(b.replaceFirstChar { it.uppercase() }) },
                    )
                }
            }
        }

        Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("OLED pure black canvas", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Switch(
                    checked = doc.theme.trueBlack,
                    onCheckedChange = { tb ->
                        onChange(A2uiEditor.updateTheme(doc) {
                            copy(
                                trueBlack = tb,
                                wallpaperMode = if (tb) "none" else wallpaperMode,
                                backdrop = if (tb) "oled" else if (backdrop == "oled") "aurora" else backdrop,
                            )
                        })
                    },
                )
            }
        }

        // --- 3. Full Custom Color Controls ---
        ColorPickerBlock(
            title = "Accent color",
            value = doc.theme.accent,
            swatches = A2uiCatalog.ACCENT_SWATCHES,
        ) { hex -> onChange(A2uiEditor.updateTheme(doc) { copy(accent = hex) }) }

        ColorPickerBlock(
            title = "Background / scrim color",
            value = doc.theme.bgColor,
            swatches = A2uiCatalog.BG_SWATCHES,
        ) { hex ->
            onChange(A2uiEditor.updateTheme(doc) {
                copy(bgColor = hex, trueBlack = hex == "#000000")
            })
        }

        ColorPickerBlock(
            title = "Dock, card & pill surface color",
            value = doc.theme.surfaceColor,
            swatches = A2uiCatalog.SURFACE_SWATCHES,
        ) { hex -> onChange(A2uiEditor.updateTheme(doc) { copy(surfaceColor = hex) }) }

        ColorPickerBlock(
            title = "Text & icon color",
            value = doc.theme.textColor,
            swatches = A2uiCatalog.TEXT_SWATCHES,
        ) { hex -> onChange(A2uiEditor.updateTheme(doc) { copy(textColor = hex) }) }

        // --- 4. Geometry & Typography ---
        Text("Card surface style", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            A2uiCatalog.SURFACES.forEach { s ->
                FilterChip(
                    selected = doc.theme.surfaceStyle.equals(s, ignoreCase = true),
                    onClick = { onChange(A2uiEditor.updateTheme(doc) { copy(surfaceStyle = s) }) },
                    label = { Text(s.replaceFirstChar { it.uppercase() }) },
                )
            }
        }

        StudioSlider("Corner radius", doc.theme.cornerRadius.toFloat(), 8f..32f, 5, "${doc.theme.cornerRadius} dp") { v ->
            onChange(A2uiEditor.updateTheme(doc) { copy(cornerRadius = v.roundToInt()) })
        }
        StudioSlider("Typography scale", doc.theme.fontScale, 0.85f..1.20f, 6, "${(doc.theme.fontScale * 100).roundToInt()}%") { v ->
            onChange(A2uiEditor.updateTheme(doc) { copy(fontScale = (v * 20f).roundToInt() / 20f) })
        }
    }
}

@Composable
private fun ColorPickerBlock(
    title: String,
    value: String,
    swatches: List<Pair<String, String>>,
    showHexInput: Boolean = true,
    onPick: (String) -> Unit,
) {
    var hexInput by remember(value) { mutableStateOf(value) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            swatches.forEach { (hex, name) ->
                val selected = value.equals(hex, ignoreCase = true)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.clip(MaterialTheme.shapes.medium).clickable {
                        hexInput = hex
                        onPick(hex)
                    }.padding(4.dp),
                ) {
                    val dotColor = if (hex.isEmpty()) MaterialTheme.colorScheme.primary else parse(hex)
                    val tickTint = A2uiColorResolver.contrastInk(dotColor)
                    Box(
                        Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                            .border(
                                if (selected) 3.dp else 1.dp,
                                if (selected) MaterialTheme.colorScheme.onSurface else Color.White.copy(alpha = 0.25f),
                                CircleShape,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (selected) Icon(Icons.Done, name, tint = tickTint, modifier = Modifier.size(16.dp))
                    }
                    Text(name, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
        if (showHexInput) {
            OutlinedTextField(
                value = hexInput,
                onValueChange = { v ->
                    hexInput = v
                    val clean = v.trim().uppercase()
                    if (clean.isEmpty() || Regex("^#[0-9A-F]{6}$").matches(clean)) onPick(clean)
                },
                label = { Text("Hex (empty = auto contrast)") },
                placeholder = { Text("#7CA8F0") },
                singleLine = true,
                shape = MaterialTheme.shapes.extraLarge,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun StudioSlider(
    title: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    label: String,
    onValueChange: (Float) -> Unit,
) {
    Column {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Slider(value = value, onValueChange = onValueChange, valueRange = range, steps = steps)
    }
}

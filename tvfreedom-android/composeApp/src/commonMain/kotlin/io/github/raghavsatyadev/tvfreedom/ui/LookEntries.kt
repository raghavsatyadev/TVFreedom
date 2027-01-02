package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.energy.EnergyBadge
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergyIconButton
import io.github.raghavsatyadev.appkit.energy.EnergySecondaryButton
import io.github.raghavsatyadev.appkit.energy.GlassPanel
import io.github.raghavsatyadev.appkit.nav.sharedContainer
import io.github.raghavsatyadev.tvfreedom.design.Design

@Composable
internal fun LookEntry(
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
    sharedKey: String? = null,
) {
    if (listView) {
        LookListRow(design, d, picked, enabled, deletable, onClick, onPreview, onCustomize, onDelete, modifier, sharedKey)
    } else {
        LookCard(design, d, picked, enabled, deletable, onClick, onPreview, onCustomize, onDelete, modifier, sharedKey)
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
    sharedKey: String? = null,
) {
    val c = MaterialTheme.colorScheme
    GlassPanel(
        onClick = if (enabled) onClick else null,
        modifier = modifier.fillMaxWidth(),
        hue = if (picked) EnergyHue.Violet else null,
        glow = { if (picked) 0.55f else 0f },
    ) {
        Row(
            Modifier.fillMaxWidth().padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(thumbnailShare(sharedKey, 10.dp).width(126.dp).clickable(enabled = enabled, onClick = onPreview)) {
                A2uiPreview(design.a2ui, d.apps, d.columns, 0, d.appLabels, d.appIcons, d.wallpaperBytes, d.wallpaperLight, d.wallpaperSeed, cornerRadiusDp = 10)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(design.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    if (design.badge.isNotEmpty()) {
                        EnergyBadge(hue = if (picked) EnergyHue.Violet else null, filled = picked) {
                            Text(design.badge, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                Text(design.about, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                EnergyIconButton(onClick = onPreview, enabled = enabled) {
                    Icon(Icons.Fullscreen, "Zoom & horizontal view", Modifier.size(18.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    EnergyIconButton(onClick = onCustomize, enabled = enabled) {
                        Icon(Icons.Tune, "Customize", Modifier.size(18.dp))
                    }
                    if (deletable) {
                        EnergyIconButton(onClick = onDelete, enabled = enabled) {
                            Icon(Icons.Delete, "Delete preset", tint = EnergyHue.Coral.toneInk, modifier = Modifier.size(18.dp))
                        }
                    }
                }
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
    onPreview: () -> Unit,
    onCustomize: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    sharedKey: String? = null,
) {
    val c = MaterialTheme.colorScheme
    GlassPanel(
        onClick = if (enabled) onClick else null,
        modifier = modifier.fillMaxWidth(),
        hue = if (picked) EnergyHue.Violet else null,
        glow = { if (picked) 0.55f else 0f },
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(thumbnailShare(sharedKey, 16.dp).fillMaxWidth().clickable(enabled = enabled, onClick = onPreview)) {
                A2uiPreview(design.a2ui, d.apps, d.columns, 0, d.appLabels, d.appIcons, d.wallpaperBytes, d.wallpaperLight, d.wallpaperSeed)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(design.name, style = MaterialTheme.typography.titleMedium)
                        if (design.badge.isNotEmpty()) {
                            EnergyBadge(hue = if (picked) EnergyHue.Violet else null, filled = picked) {
                                Text(design.badge, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    Text(design.about, style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                }
                if (deletable) {
                    EnergyIconButton(onClick = onDelete, enabled = enabled) {
                        Icon(Icons.Delete, "Delete preset", tint = EnergyHue.Coral.toneInk)
                    }
                }
                EnergyIconButton(onClick = onPreview, enabled = enabled) {
                    Icon(Icons.Fullscreen, "Zoom & horizontal view")
                }
                EnergySecondaryButton(onClick = onCustomize, enabled = enabled) {
                    Icon(Icons.Tune, null, Modifier.padding(end = 4.dp).size(16.dp))
                    Text("Edit")
                }
            }
        }
    }
}

/** The thumbnail's side of the container transform into the full preview, if this entry holds [key]. */
@Composable
private fun thumbnailShare(key: String?, corner: Dp): Modifier =
    if (key == null) Modifier else Modifier.sharedContainer(key, cardCorner = corner)

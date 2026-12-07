@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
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
    /** Container key shared with the full preview screen, or null when another entry already holds it. */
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
            Box(thumbnailShare(sharedKey, 10.dp).width(126.dp).clickable(enabled = enabled, onClick = onPreview)) {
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
                FilledTonalIconButton(onClick = onPreview, enabled = enabled, modifier = Modifier.minimumInteractiveComponentSize().size(34.dp)) { Icon(Icons.Fullscreen, "Zoom & horizontal view", Modifier.size(18.dp)) }
                Row {
                    IconButton(onClick = onCustomize, enabled = enabled, modifier = Modifier.minimumInteractiveComponentSize().size(32.dp)) { Icon(Icons.Tune, "Customize", Modifier.size(18.dp)) }
                    if (deletable) IconButton(onClick = onDelete, enabled = enabled, modifier = Modifier.minimumInteractiveComponentSize().size(32.dp)) { Icon(Icons.Delete, "Delete preset", tint = c.error, modifier = Modifier.size(18.dp)) }
                }
            }
        }
    }
}

@Composable
private fun LookCard(
    design: Design, d: DesignsUi, picked: Boolean, enabled: Boolean, deletable: Boolean,
    onClick: () -> Unit, onPreview: () -> Unit, onCustomize: () -> Unit, onDelete: () -> Unit,
    modifier: Modifier = Modifier, sharedKey: String? = null,
) {
    val c = MaterialTheme.colorScheme
    Card(
        onClick = onClick, enabled = enabled, modifier = modifier.fillMaxWidth(),
        border = if (picked) BorderStroke(2.5.dp, c.primary) else null,
        colors = CardDefaults.cardColors(containerColor = if (picked) c.primaryContainer else c.surfaceContainerHigh),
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

/** The thumbnail's side of the container transform into the full preview, if this entry holds [key]. */
@Composable
private fun thumbnailShare(key: String?, corner: Dp): Modifier =
    if (key == null) Modifier else Modifier.sharedContainer(key, cardCorner = corner)

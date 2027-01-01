package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import io.github.raghavsatyadev.appkit.energy.EnergyButton
import io.github.raghavsatyadev.appkit.energy.EnergyCheckbox
import io.github.raghavsatyadev.appkit.energy.EnergyDialog
import io.github.raghavsatyadev.appkit.energy.EnergyGhostButton
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergyTextField
import io.github.raghavsatyadev.appkit.energy.GlassPanel
import io.github.raghavsatyadev.tvfreedom.tv.STREAMING_CATALOG

@Composable
internal fun RemoteAppLauncherDialog(
    apps: List<Pair<String, String>>,
    appIcons: Map<String, ByteArray>,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var q by remember { mutableStateOf("") }
    val filtered =
        remember(apps, q) {
            val s = q.trim().lowercase()
            if (s.isEmpty()) apps
            else apps.filter { s in it.second.lowercase() || s in it.first.lowercase() }
        }
    val c = MaterialTheme.colorScheme
    EnergyDialog(
        modifier = Modifier.padding(horizontal = 16.dp).widthIn(max = 520.dp).fillMaxWidth(),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Apps, null) },
        title = { Text("Open an app on TV") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                EnergyTextField(
                    value = q,
                    onValueChange = { q = it },
                    label = "Search",
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier.fillMaxWidth().heightIn(max = 340.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(filtered, key = { (pkg, _) -> pkg }) { (pkg, name) ->
                        val iconBytes = appIcons[pkg]
                        val bmp = remember(iconBytes) { iconBytes?.let { decodeImage(it, maxWidth = 96) } }
                        GlassPanel(
                            onClick = { onPick(pkg) },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(EnergyHue.Violet.core.copy(alpha = 0.22f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (bmp != null) {
                                        Image(
                                            bitmap = bmp,
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    } else {
                                        Text(
                                            text = name.trim().firstOrNull()?.uppercase() ?: "?",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = c.onSurface,
                                        )
                                    }
                                }
                                Text(
                                    text = name,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = c.onSurface,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            EnergyGhostButton(onClick = onDismiss) { Text("Close") }
        },
    )
}

@Composable
internal fun ShortcutPickerDialog(
    current: Set<String>,
    installed: List<Pair<String, String>>,
    onSave: (List<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    var picked by remember { mutableStateOf(current.toList()) }
    val options =
        remember(installed) {
            val map = linkedMapOf<String, String>()
            STREAMING_CATALOG.forEach { map[it.pkg] = it.name }
            installed.forEach { (pkg, name) -> if (pkg !in map) map[pkg] = name }
            map.entries.map { it.key to it.value }
        }
    EnergyDialog(
        modifier = Modifier.padding(horizontal = 16.dp).widthIn(max = 520.dp).fillMaxWidth(),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Edit, null) },
        title = { Text("Pick up to 3 streaming buttons") },
        text = {
            LazyColumn(
                Modifier.heightIn(max = 340.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                itemsIndexed(options, key = { _, (pkg, _) -> pkg }) { i, (pkg, name) ->
                    val checked = pkg in picked
                    TvGlassRow(
                        index = i,
                        count = options.size,
                        onClick = {
                            picked = when {
                                checked -> picked - pkg
                                picked.size < 3 -> picked + pkg
                                else -> picked.drop(1) + pkg
                            }
                        },
                        trailingContent = { EnergyCheckbox(checked = checked, onCheckedChange = null) },
                    ) {
                        Text(name)
                    }
                }
            }
        },
        confirmButton = {
            EnergyButton(onClick = { onSave(picked) }) {
                Spacer(Modifier.width(4.dp))
                Text("Save (${picked.size}/3)")
            }
        },
        dismissButton = {
            EnergyGhostButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

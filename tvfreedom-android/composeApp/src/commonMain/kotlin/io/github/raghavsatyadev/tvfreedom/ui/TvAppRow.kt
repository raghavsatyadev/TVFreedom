package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.energy.EnergyGhostButton
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.isDarkEnergy
import io.github.raghavsatyadev.tvfreedom.tv.TvApp

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TvAppRow(
    app: TvApp,
    index: Int,
    total: Int,
    expanded: Boolean,
    busy: Boolean,
    modifier: Modifier = Modifier,
    onToggleExpand: () -> Unit,
    onOpen: () -> Unit,
    onStop: () -> Unit,
    onToggleEnable: () -> Unit,
    onUninstall: () -> Unit,
) {
    val bmp = remember(app.iconPng) { app.iconPng?.let { decodeImage(it, 96) } }
    val status =
        listOfNotNull(
            "Running".takeIf { app.isRunning },
            "Off".takeIf { app.isDisabled },
            "Your app".takeIf { app.isUser },
            "Protected".takeIf { app.isProtected },
        ).joinToString(" · ")
    val emeraldInk = if (isDarkEnergy) EnergyHue.Emerald.darkInk else EnergyHue.Emerald.ink
    val goldInk = if (isDarkEnergy) EnergyHue.Gold.darkInk else EnergyHue.Gold.ink
    val statusColor = if (app.isRunning) emeraldInk else MaterialTheme.colorScheme.onSurfaceVariant

    TvGlassRow(
        index = index,
        count = total,
        onClick = onToggleExpand,
        modifier = modifier,
        leadingContent = {
            if (bmp != null) {
                Image(bmp, null, Modifier.size(36.dp).clip(RoundedCornerShape(8.dp)))
            } else {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Apps,
                        null,
                        Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        supportingContent = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val badgeKind = when {
                        app.isProtected -> PackageSafetyKind.BLOCKED
                        app.breakageWarning != null -> PackageSafetyKind.CAUTION
                        else -> PackageSafetyKind.SAFE
                    }
                    val badgeLabel = when {
                        app.isProtected -> "Blocked"
                        app.breakageWarning != null -> "Caution"
                        else -> "Safe"
                    }
                    PackageSafetyBadge(kind = badgeKind, label = badgeLabel)
                    Text(
                        app.pkg,
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (status.isNotEmpty()) {
                    Text(status, style = MaterialTheme.typography.bodySmall, color = statusColor)
                }
                if (app.breakageWarning != null && expanded) {
                    Text(app.breakageWarning, color = goldInk, style = MaterialTheme.typography.bodySmall)
                }
                AnimatedVisibility(expanded) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(top = 6.dp),
                    ) {
                        if (!app.isDisabled) {
                            EnergyGhostButton(onClick = onOpen, enabled = !busy) {
                                Icon(Icons.Play, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Open")
                            }
                            if (!app.isProtected && app.isRunning) {
                                EnergyGhostButton(onClick = onStop, enabled = !busy, hue = EnergyHue.Gold) {
                                    Icon(Icons.Stop, null, Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Force stop")
                                }
                            }
                        }
                        if (!app.isProtected) {
                            EnergyGhostButton(onClick = onToggleEnable, enabled = !busy) {
                                Icon(if (app.isDisabled) Icons.Done else Icons.Block, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (app.isDisabled) "Turn on" else "Turn off")
                            }
                        }
                        if (app.isUser && !app.isProtected) {
                            EnergyGhostButton(onClick = onUninstall, enabled = !busy, hue = EnergyHue.Coral) {
                                Icon(Icons.Delete, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Uninstall")
                            }
                        }
                    }
                }
            }
        },
    ) {
        Text(app.label)
    }
}

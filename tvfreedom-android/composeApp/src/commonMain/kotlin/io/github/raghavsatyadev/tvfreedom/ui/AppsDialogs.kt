@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import io.github.raghavsatyadev.appkit.motion.animateCountUp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import io.github.raghavsatyadev.tvfreedom.tv.MonitorParse
import io.github.raghavsatyadev.tvfreedom.tv.TvApp
import kotlin.math.roundToInt

/** Filter chip for turned-off TV apps with an animated tabular-numeral counter pill. */
@Composable
internal fun OffFilterChip(
    selected: Boolean,
    count: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val animated by animateCountUp(count)
    val shown = animated.roundToInt().coerceAtLeast(0)
    val scheme = MaterialTheme.colorScheme
    val pillBg = if (selected) scheme.primary else scheme.secondaryContainer
    val pillFg = if (selected) scheme.onPrimary else scheme.onSecondaryContainer

    FilterChip(
        selected = selected,
        onClick = onClick,
        modifier = modifier,
        label = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text("Off")
                if (shown > 0 || count > 0) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(pillBg)
                            .padding(horizontal = 6.dp, vertical = 1.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = shown.toString(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum",
                            ),
                            color = pillFg,
                        )
                    }
                }
            }
        },
    )
}

/**
 * Non-interactive token drawn inside [FlyToTargetHost] during a confirmed disable/restore flight.
 * Uses only Box/background/border (never Surface/Card) so it never intercepts taps underneath.
 */
@Composable
internal fun AppFlightBadge(
    label: String,
    iconPng: ByteArray?,
    disabled: Boolean,
) {
    val bmp = remember(iconPng) { iconPng?.let { decodeImage(it, 64) } }
    val scheme = MaterialTheme.colorScheme
    val bg = if (disabled) scheme.secondaryContainer else scheme.primaryContainer
    val fg = if (disabled) scheme.onSecondaryContainer else scheme.onPrimaryContainer
    val stroke = if (disabled) scheme.outlineVariant else scheme.primary.copy(alpha = 0.45f)

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .border(1.dp, stroke, RoundedCornerShape(12.dp))
            .padding(start = 6.dp, end = 10.dp, top = 5.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = null,
                modifier = Modifier.size(20.dp).clip(RoundedCornerShape(5.dp)),
            )
        } else {
            Icon(
                imageVector = if (disabled) Icons.Block else Icons.Apps,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(16.dp),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 120.dp),
        )
    }
}

/** Empty-state card shown when the active filter or search query matches no TV apps. */
@Composable
internal fun AppsEmptyState(
    filter: AppFilter,
    query: String,
    onReset: () -> Unit,
) {
    val q = query.trim()
    val message = when {
        q.isNotEmpty() -> "No apps match \"$q\"."
        filter == AppFilter.DISABLED -> "No apps are turned off."
        filter == AppFilter.RUNNING -> "No apps are running right now."
        filter == AppFilter.USER -> "No apps you installed yet."
        else -> "No apps found."
    }
    Card(
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(Icons.Apps, null, Modifier.size(32.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (q.isNotEmpty() || filter != AppFilter.ALL) {
                TextButton(onClick = onReset, shapes = ButtonDefaults.shapes()) {
                    Text(if (q.isNotEmpty()) "Clear search" else "Show all apps")
                }
            }
        }
    }
}

/** Confirmation dialog before disabling or re-enabling a TV app. */
@Composable
internal fun AppToggleConfirmDialog(
    app: TvApp,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        modifier = Modifier.padding(horizontal = 16.dp).widthIn(max = 520.dp).fillMaxWidth(),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        onDismissRequest = onDismiss,
        icon = { Icon(if (app.isDisabled) Icons.Done else Icons.Block, null) },
        title = { Text(if (app.isDisabled) "Turn on ${app.label}?" else "Turn off ${app.label}?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (app.isDisabled) "${app.pkg} will be turned back on."
                    else "${app.pkg} will be disabled (never uninstalled). You can undo this in Restore anytime."
                )
                if (!app.isDisabled && app.breakageWarning != null) {
                    Text(app.breakageWarning, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            Button(onClick = onConfirm, shapes = ButtonDefaults.shapes()) {
                Text(if (app.isDisabled) "Turn on" else "Turn off")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) { Text("Cancel") }
        },
    )
}

/** Confirmation dialog before uninstalling a user-installed TV app. */
@Composable
internal fun AppUninstallConfirmDialog(
    app: TvApp,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        modifier = Modifier.padding(horizontal = 16.dp).widthIn(max = 520.dp).fillMaxWidth(),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Delete, null, tint = MaterialTheme.colorScheme.error) },
        title = { Text("Uninstall ${app.label}?") },
        text = { Text("Removes ${app.pkg} and its data from this TV. You can reinstall it later from the store or an APK.") },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
                shapes = ButtonDefaults.shapes(),
            ) { Text("Uninstall") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) { Text("Cancel") }
        },
    )
}

/** Pre-install inspection dialog for APK, split APKs, and bundle files. */
@Composable
internal fun InstallInspectDialog(
    pending: PendingInstall,
    progress: Float?,
    busy: Boolean,
    onInstall: () -> Unit,
    onDismiss: () -> Unit,
) {
    val m = pending.meta
    val old = pending.installed
    val summary = when {
        old == null -> "New app (${m.versionName.ifEmpty { "v${m.versionCode}" }})."
        pending.isDowngrade -> "Older version than on the TV (${old.versionName.ifEmpty { old.versionCode }} → ${m.versionName.ifEmpty { m.versionCode }})."
        else -> "Updates the TV's copy from ${old.versionName.ifEmpty { old.versionCode }} to ${m.versionName.ifEmpty { m.versionCode }}. Its settings stay."
    }
    AlertDialog(
        modifier = Modifier.padding(horizontal = 16.dp).widthIn(max = 520.dp).fillMaxWidth(),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        onDismissRequest = { if (!busy) onDismiss() },
        icon = { Icon(Icons.Upload, null) },
        title = { Text("Install ${m.label}?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(summary, color = if (pending.isDowngrade) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                Text(
                    m.pkg,
                    fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val splitInfo = if (m.splits.size > 1) "${m.splits.size} split APKs · " else ""
                Text(
                    "$splitInfo${MonitorParse.formatBytes(m.totalBytes)} (${m.sourceName})",
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (progress != null) {
                    LinearWavyProgressIndicator(
                        progress = { progress },
                        amplitude = { 1f },
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = onInstall, enabled = !busy, shapes = ButtonDefaults.shapes()) {
                Text(if (pending.isUpdate) "Update" else "Install")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy, shapes = ButtonDefaults.shapes()) { Text("Cancel") }
        },
    )
}

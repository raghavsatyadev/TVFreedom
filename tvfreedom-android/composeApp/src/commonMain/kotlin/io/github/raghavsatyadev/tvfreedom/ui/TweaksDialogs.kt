package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import io.github.raghavsatyadev.appkit.energy.EnergyButton
import io.github.raghavsatyadev.appkit.energy.EnergyCheckbox
import io.github.raghavsatyadev.appkit.energy.EnergyDialog
import io.github.raghavsatyadev.appkit.energy.EnergyGhostButton
import io.github.raghavsatyadev.tvfreedom.tv.AltLauncher

@Composable
internal fun TweaksDialogs(
    busy: Boolean,
    stockHomePkg: String,
    warnDownload: AltLauncher?,
    pendingDownload: PendingLauncherDownload?,
    confirmSwitch: AltLauncher?,
    disableStock: Boolean,
    askAccessibility: AltLauncher?,
    onDismissWarnDownload: () -> Unit,
    onDownloadLauncher: (AltLauncher) -> Unit,
    onConfirmDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onDisableStockChange: (Boolean) -> Unit,
    onConfirmSwitch: (AltLauncher, Boolean) -> Unit,
    onDismissConfirmSwitch: () -> Unit,
    onConfirmAccessibility: () -> Unit,
    onDismissAccessibility: () -> Unit,
) {
    warnDownload?.let { launcher ->
        EnergyDialog(
            modifier = Modifier.padding(horizontal = 16.dp).widthIn(max = 520.dp).fillMaxWidth(),
            properties = DialogProperties(usePlatformDefaultWidth = false),
            onDismissRequest = onDismissWarnDownload,
            icon = { Icon(Icons.Download, null) },
            title = { Text("Download ${launcher.name}?") },
            text = {
                Text("TVFreedom will fetch the latest release APK from github.com/${launcher.githubRepo} and show its package and signing fingerprint before installing.")
            },
            confirmButton = {
                EnergyButton(onClick = { onDismissWarnDownload(); onDownloadLauncher(launcher) }) {
                    Text("Download")
                }
            },
            dismissButton = {
                EnergyGhostButton(onClick = onDismissWarnDownload) { Text("Cancel") }
            },
        )
    }

    pendingDownload?.let { dl ->
        EnergyDialog(
            modifier = Modifier.padding(horizontal = 16.dp).widthIn(max = 520.dp).fillMaxWidth(),
            properties = DialogProperties(usePlatformDefaultWidth = false),
            onDismissRequest = onCancelDownload,
            icon = { Icon(Icons.Shield, null) },
            title = { Text("Install ${dl.launcher.name}?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Release ${dl.tag} (${dl.sig.versionName.ifEmpty { "v${dl.sig.versionCode}" }})")
                    Text(dl.sig.pkg, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
                    Text("Signer SHA-256:", style = MaterialTheme.typography.labelMedium)
                    Text(
                        dl.sig.certSha256,
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                EnergyButton(onClick = onConfirmDownload, enabled = !busy) { Text("Install on TV") }
            },
            dismissButton = {
                EnergyGhostButton(onClick = onCancelDownload, enabled = !busy) { Text("Cancel") }
            },
        )
    }

    confirmSwitch?.let { launcher ->
        EnergyDialog(
            modifier = Modifier.padding(horizontal = 16.dp).widthIn(max = 520.dp).fillMaxWidth(),
            properties = DialogProperties(usePlatformDefaultWidth = false),
            onDismissRequest = onDismissConfirmSwitch,
            icon = { Icon(Icons.Home, null) },
            title = { Text("Make ${launcher.name} the home screen?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Only the TV's built-in launcher (${stockHomePkg.ifEmpty { "stock" }}) is ever turned off, and only after verifying Home opens ${launcher.name}. You can switch back anytime.")
                    if (stockHomePkg.isNotEmpty()) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            EnergyCheckbox(checked = disableStock, onCheckedChange = onDisableStockChange)
                            Text("Turn off TV's built-in launcher (recommended on Google TV / Fire TV)", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            },
            confirmButton = {
                EnergyButton(onClick = { onDismissConfirmSwitch(); onConfirmSwitch(launcher, disableStock) }) {
                    Text("Switch home")
                }
            },
            dismissButton = {
                EnergyGhostButton(onClick = onDismissConfirmSwitch) { Text("Cancel") }
            },
        )
    }

    askAccessibility?.let { launcher ->
        EnergyDialog(
            modifier = Modifier.padding(horizontal = 16.dp).widthIn(max = 520.dp).fillMaxWidth(),
            properties = DialogProperties(usePlatformDefaultWidth = false),
            onDismissRequest = onDismissAccessibility,
            icon = { Icon(Icons.Shield, null) },
            title = { Text("Enable ${launcher.name}'s Home button helper?") },
            text = {
                Text("${launcher.name} includes an optional accessibility service so pressing Home always opens it even when the stock launcher stays enabled. Turn it on?")
            },
            confirmButton = {
                EnergyButton(onClick = onConfirmAccessibility) { Text("Yes, turn on") }
            },
            dismissButton = {
                EnergyGhostButton(onClick = onDismissAccessibility) { Text("No thanks") }
            },
        )
    }
}

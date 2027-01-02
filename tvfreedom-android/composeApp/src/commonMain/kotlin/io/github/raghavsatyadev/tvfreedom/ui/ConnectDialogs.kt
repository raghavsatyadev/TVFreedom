@file:OptIn(ExperimentalMaterial3Api::class)

package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import io.github.raghavsatyadev.appkit.energy.EnergyButton
import io.github.raghavsatyadev.appkit.energy.EnergyDialog
import io.github.raghavsatyadev.appkit.energy.EnergyGhostButton
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergyIconButton
import io.github.raghavsatyadev.appkit.energy.EnergySheet
import io.github.raghavsatyadev.appkit.energy.EnergyTextField
import io.github.raghavsatyadev.appkit.energy.GlassPanel

/**
 * Secondary bottom sheet on the Connect home screen for manual IP:port entry, Android 11+
 * 6-digit wireless pairing, ADB RSA key fingerprint, and brand-specific TV setup guides.
 */
@Composable
internal fun ConnectOptionsSheet(
    state: UiState,
    typedAddress: String,
    onTypedAddressChange: (String) -> Unit,
    onConnectAddress: (String) -> Unit,
    onShowPair: () -> Unit,
    onHidePair: () -> Unit,
    onPair: (String, String) -> Unit,
    onDismiss: () -> Unit,
) {
    var showGuide by rememberSaveable { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    EnergySheet(onDismissRequest = onDismiss, sheetState = sheetState, hue = EnergyHue.Violet) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Connect options & help", style = MaterialTheme.typography.titleLarge)

            GroupLabel("Add by IP address")
            EnergyTextField(
                value = typedAddress,
                onValueChange = onTypedAddressChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = "ip:port",
                placeholder = "192.168.1.20:5555",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                trailingIcon = {
                    EnergyIconButton(
                        onClick = { onConnectAddress(typedAddress) },
                        enabled = !state.busy && typedAddress.isNotBlank(),
                    ) { Icon(Icons.Next, "Connect") }
                },
            )

            if (state.showPair) {
                PairCard(
                    pairAddress = state.pairAddress,
                    busy = state.busy,
                    onPair = onPair,
                    onCancel = onHidePair,
                )
            } else {
                EnergyGhostButton(onClick = onShowPair, enabled = !state.busy) {
                    Icon(Icons.Link, null, Modifier.padding(end = 8.dp))
                    Text("Pair with a 6-digit code (Android 11+)")
                }
            }

            if (state.keyFingerprint.isNotEmpty()) {
                FingerprintCard(state.keyFingerprint)
            }

            EnergyGhostButton(onClick = { showGuide = !showGuide }) {
                Icon(Icons.Info, null, Modifier.padding(end = 8.dp))
                Text(if (showGuide) "Hide TV setup guide" else "How to turn on debugging by brand")
            }
            AnimatedVisibility(showGuide) { BrandSetupGuide(state.keyFingerprint) }
        }
    }
}

@Composable
private fun FingerprintCard(fingerprint: String) {
    GlassPanel(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Key, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                Text("This phone's ADB key fingerprint", style = MaterialTheme.typography.labelLarge)
            }
            Text(
                fingerprint,
                fontFamily = FontFamily.Monospace,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                "Match this when the TV asks \"Allow debugging?\".",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun PairCard(
    pairAddress: String,
    busy: Boolean,
    onPair: (String, String) -> Unit,
    onCancel: () -> Unit,
) {
    var address by rememberSaveable(pairAddress) { mutableStateOf(pairAddress) }
    var code by rememberSaveable { mutableStateOf("") }
    GlassPanel(modifier = Modifier.fillMaxWidth(), hue = EnergyHue.Cobalt, glow = { 0.35f }) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Pair with a code", style = MaterialTheme.typography.titleLarge)
            Text(
                "On the TV: Wireless debugging > Pair device with pairing code.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            EnergyTextField(
                value = address,
                onValueChange = { address = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = "ip:port the TV shows",
                placeholder = "192.168.1.20:37841",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            )
            EnergyTextField(
                value = code,
                onValueChange = { code = it.filter(Char::isDigit).take(6) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = "6-digit code",
                placeholder = "123456",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            )
            MainAction("Pair and connect", Icons.Link, enabled = !busy && code.length == 6 && address.isNotBlank()) {
                onPair(address, code)
            }
            EnergyGhostButton(onClick = onCancel, enabled = !busy) { Text("Cancel") }
        }
    }
}

@Composable
fun RenameTvDialog(current: String, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var name by rememberSaveable(current) { mutableStateOf(current) }
    EnergyDialog(
        modifier = Modifier.padding(horizontal = 16.dp).widthIn(max = 520.dp).fillMaxWidth(),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Edit, null) },
        title = { Text("Rename TV") },
        text = {
            EnergyTextField(
                value = name,
                onValueChange = { name = it },
                label = "TV name",
                placeholder = "Living Room TV",
                singleLine = true,
            )
        },
        confirmButton = {
            EnergyButton(onClick = { onSave(name) }) { Text("Save") }
        },
        dismissButton = {
            EnergyGhostButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
fun ForgetTvDialog(name: String, onForget: () -> Unit, onDismiss: () -> Unit) {
    EnergyDialog(
        modifier = Modifier.padding(horizontal = 16.dp).widthIn(max = 520.dp).fillMaxWidth(),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        onDismissRequest = onDismiss,
        hue = EnergyHue.Coral,
        icon = { Icon(Icons.Delete, null, tint = EnergyHue.Coral.toneInk) },
        title = { Text("Forget $name?") },
        text = { Text("Removes it from this phone's saved TVs. Nothing on the TV changes.") },
        confirmButton = {
            EnergyButton(onClick = onForget, hue = EnergyHue.Coral) { Text("Forget") }
        },
        dismissButton = {
            EnergyGhostButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

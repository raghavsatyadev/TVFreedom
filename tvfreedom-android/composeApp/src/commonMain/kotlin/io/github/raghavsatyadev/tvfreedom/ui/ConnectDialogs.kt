@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.window.DialogProperties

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
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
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
            OutlinedTextField(
                value = typedAddress,
                onValueChange = onTypedAddressChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("ip:port") },
                placeholder = { Text("192.168.1.20:5555") },
                shape = MaterialTheme.shapes.extraLarge,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                trailingIcon = {
                    FilledIconButton(
                        onClick = { onConnectAddress(typedAddress) },
                        enabled = !state.busy && typedAddress.isNotBlank(),
                        modifier = Modifier.padding(end = 4.dp),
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
                TextButton(onClick = onShowPair, enabled = !state.busy, shapes = ButtonDefaults.shapes()) {
                    Icon(Icons.Link, null, Modifier.padding(end = 8.dp))
                    Text("Pair with a 6-digit code (Android 11+)")
                }
            }

            if (state.keyFingerprint.isNotEmpty()) {
                FingerprintCard(state.keyFingerprint)
            }

            TextButton(onClick = { showGuide = !showGuide }, shapes = ButtonDefaults.shapes()) {
                Icon(Icons.Info, null, Modifier.padding(end = 8.dp))
                Text(if (showGuide) "Hide TV setup guide" else "How to turn on debugging by brand")
            }
            AnimatedVisibility(showGuide) { BrandSetupGuide(state.keyFingerprint) }
        }
    }
}

@Composable
private fun FingerprintCard(fingerprint: String) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Key, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                Text("This phone's ADB key fingerprint", style = MaterialTheme.typography.labelLarge)
            }
            Text(fingerprint, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Match this when the TV asks \"Allow debugging?\".", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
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
    Card(
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Pair with a code", style = MaterialTheme.typography.titleLarge)
            Text("On the TV: Wireless debugging > Pair device with pairing code.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedTextField(address, { address = it }, Modifier.fillMaxWidth(), singleLine = true,
                label = { Text("ip:port the TV shows") }, shape = MaterialTheme.shapes.large,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri))
            OutlinedTextField(code, { code = it.filter(Char::isDigit).take(6) }, Modifier.fillMaxWidth(), singleLine = true,
                label = { Text("6-digit code") }, shape = MaterialTheme.shapes.large,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword))
            MainAction("Pair and connect", Icons.Link, enabled = !busy && code.length == 6 && address.isNotBlank()) {
                onPair(address, code)
            }
            TextButton(onClick = onCancel, enabled = !busy, shapes = ButtonDefaults.shapes()) { Text("Cancel") }
        }
    }
}

@Composable
fun RenameTvDialog(current: String, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var name by rememberSaveable(current) { mutableStateOf(current) }
    AlertDialog(
        modifier = Modifier.padding(horizontal = 16.dp).widthIn(max = 520.dp).fillMaxWidth(),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Edit, null) },
        title = { Text("Rename TV") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("TV name") },
                placeholder = { Text("Living Room TV") },
                singleLine = true,
                shape = MaterialTheme.shapes.large,
            )
        },
        confirmButton = {
            Button(onClick = { onSave(name) }, shapes = ButtonDefaults.shapes()) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) { Text("Cancel") }
        },
    )
}

@Composable
fun ForgetTvDialog(name: String, onForget: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        modifier = Modifier.padding(horizontal = 16.dp).widthIn(max = 520.dp).fillMaxWidth(),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Delete, null, tint = MaterialTheme.colorScheme.error) },
        title = { Text("Forget $name?") },
        text = { Text("Removes it from this phone's saved TVs. Nothing on the TV changes.") },
        confirmButton = {
            Button(
                onClick = onForget,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
                shapes = ButtonDefaults.shapes(),
            ) { Text("Forget") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) { Text("Cancel") }
        },
    )
}

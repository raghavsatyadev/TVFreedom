@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.tvfreedom.tv.Candidate

/**
 * Interactive TV connection panel embedded directly inside TVFreedom's onboarding flow.
 * Supports LAN scan, one-tap candidate connection, manual IP:port entry, Android 11+
 * 6-digit wireless pairing, brand-specific debugging steps, and a live connected-TV pill.
 */
@Composable
fun InFlowTvConnectPanel(
    modifier: Modifier = Modifier,
    busy: Boolean = false,
    busyHeadline: String = "",
    notice: String = "",
    candidates: List<Candidate> = emptyList(),
    typedAddress: String = "",
    onTypedAddressChange: (String) -> Unit = {},
    showPairForm: Boolean = false,
    pairAddress: String = "",
    keyFingerprint: String = "",
    connectedTvName: String? = null,
    connectedTvAddress: String? = null,
    onScanTvs: () -> Unit = {},
    onConnectAddress: (String) -> Unit = {},
    onOpenPair: (String) -> Unit = {},
    onHidePair: () -> Unit = {},
    onPair: (String, String) -> Unit = { _, _ -> },
) {
    var showBrandHelp by rememberSaveable { mutableStateOf(false) }
    var pairAddr by remember(pairAddress) { mutableStateOf(pairAddress) }
    var pairCode by remember { mutableStateOf("") }
    val colors = MaterialTheme.colorScheme

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (connectedTvName != null) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = colors.primaryContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.Done, null, tint = colors.onPrimaryContainer, modifier = Modifier.size(20.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = connectedTvName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onPrimaryContainer,
                        )
                        if (!connectedTvAddress.isNullOrBlank()) {
                            Text(
                                text = "Connected · $connectedTvAddress",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onPrimaryContainer.copy(alpha = 0.85f),
                            )
                        }
                    }
                }
            }
        }

        if (notice.isNotBlank() && !busy) {
            Text(notice, style = MaterialTheme.typography.bodySmall, color = colors.error)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilledTonalButton(
                onClick = onScanTvs,
                enabled = !busy,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Search, null, Modifier.padding(end = 6.dp).size(18.dp))
                Text(if (busy && busyHeadline.isNotBlank()) busyHeadline else "Scan Wi-Fi")
            }
            TextButton(
                onClick = { if (showPairForm) onHidePair() else onOpenPair(pairAddress) },
                enabled = !busy,
                shapes = ButtonDefaults.shapes(),
            ) {
                Text(if (showPairForm) "Hide pair" else "Pair code")
            }
        }

        if (candidates.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                candidates.take(3).forEachIndexed { i, c ->
                    val count = candidates.size.coerceAtMost(3)
                    SegmentedListItem(
                        onClick = { if (c.pairing) onOpenPair(c.address) else onConnectAddress(c.address) },
                        shapes = seg(i, count),
                        colors = segColors(),
                        enabled = !busy,
                        leadingContent = { Icon(if (c.pairing) Icons.Link else Icons.Tv, null) },
                        trailingContent = { Icon(Icons.Next, null) },
                        supportingContent = { Text(if (c.pairing) "Pair with 6-digit code" else c.address) },
                    ) { Text(c.hostname.ifBlank { c.address }) }
                }
            }
        }

        OutlinedTextField(
            value = typedAddress,
            onValueChange = onTypedAddressChange,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text("TV IP:port") },
            placeholder = { Text("192.168.1.20:5555") },
            shape = MaterialTheme.shapes.large,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            trailingIcon = {
                FilledIconButton(
                    onClick = { onConnectAddress(typedAddress) },
                    enabled = !busy && typedAddress.isNotBlank(),
                    modifier = Modifier.padding(end = 4.dp),
                ) { Icon(Icons.Next, "Connect") }
            },
        )

        AnimatedVisibility(showPairForm) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = pairAddr,
                    onValueChange = { pairAddr = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Pairing ip:port") },
                    shape = MaterialTheme.shapes.large,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                )
                OutlinedTextField(
                    value = pairCode,
                    onValueChange = { pairCode = it.filter(Char::isDigit).take(6) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("6-digit code") },
                    shape = MaterialTheme.shapes.large,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                )
                Button(
                    onClick = { onPair(pairAddr, pairCode) },
                    enabled = !busy && pairCode.length == 6 && pairAddr.isNotBlank(),
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Pair & connect") }
            }
        }

        TextButton(
            onClick = { showBrandHelp = !showBrandHelp },
            shapes = ButtonDefaults.shapes(),
        ) {
            Icon(Icons.Info, null, Modifier.padding(end = 6.dp).size(16.dp))
            Text(if (showBrandHelp) "Hide TV brand steps" else "Brand-specific debugging steps")
        }
        AnimatedVisibility(showBrandHelp) {
            BrandSetupGuide(keyFingerprint)
        }
    }
}

@Preview(name = "In-flow connect dark", showBackground = true)
@Composable
private fun InFlowTvConnectPanelDarkPreview() {
    TvFreedomTheme(darkTheme = true) {
        InFlowTvConnectPanel(
            modifier = Modifier.padding(16.dp),
            connectedTvName = "Living Room TV",
            connectedTvAddress = "192.168.1.108:5555",
            candidates = listOf(Candidate(address = "192.168.1.108:5555", why = "mDNS", hostname = "MiTV")),
        )
    }
}

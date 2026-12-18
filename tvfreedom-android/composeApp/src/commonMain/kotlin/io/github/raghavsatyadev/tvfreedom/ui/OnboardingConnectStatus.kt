@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.tvfreedom.store.SavedTv
import io.github.raghavsatyadev.tvfreedom.tv.Candidate

@Composable
internal fun ConnectedTvBanner(name: String, address: String?, androidVersion: String?) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = colors.primaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(Icons.Done, null, tint = colors.onPrimaryContainer, modifier = Modifier.size(22.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = colors.onPrimaryContainer)
                val details = listOfNotNull(
                    address?.takeIf { it.isNotBlank() },
                    androidVersion?.takeIf { it.isNotBlank() }?.let { "Android $it" },
                ).joinToString(" · ")
                if (details.isNotEmpty()) {
                    Text(details, style = MaterialTheme.typography.bodySmall, color = colors.onPrimaryContainer.copy(alpha = 0.85f))
                }
            }
        }
    }
}

@Composable
internal fun LocalWifiNeededCard(onRequestLocalNetwork: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = colors.surfaceContainerLow,
        border = BorderStroke(1.dp, colors.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Local Wi-Fi discovery is off. Allow access to find TVs automatically, or type your TV's IP and port below.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
            FilledTonalButton(onClick = onRequestLocalNetwork, shapes = ButtonDefaults.shapes()) {
                Icon(Icons.Wifi, null, Modifier.padding(end = 6.dp).size(18.dp))
                Text("Allow local Wi-Fi")
            }
        }
    }
}

@Composable
internal fun LiveStageCard(
    stage: OnboardingConnectStage,
    keyFingerprint: String,
    onRetry: () -> Unit,
    onDismissError: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    if (stage is OnboardingConnectStage.Failed) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = colors.errorContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Error, null, tint = colors.onErrorContainer, modifier = Modifier.size(18.dp))
                    Text(
                        text = if (stage.address.isNotBlank()) "Could not connect to ${stage.address}" else "Connection problem",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.onErrorContainer,
                    )
                }
                Text(stage.message, style = MaterialTheme.typography.bodySmall, color = colors.onErrorContainer)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(onClick = onRetry, shapes = ButtonDefaults.shapes()) {
                        Icon(Icons.Refresh, null, Modifier.padding(end = 6.dp).size(16.dp))
                        Text("Retry")
                    }
                    TextButton(onClick = onDismissError, shapes = ButtonDefaults.shapes()) {
                        Text("Dismiss", color = colors.onErrorContainer)
                    }
                }
            }
        }
        return
    }

    if (stage is OnboardingConnectStage.NeedsPairing) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = colors.secondaryContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Pairing code needed", style = MaterialTheme.typography.titleSmall, color = colors.onSecondaryContainer)
                Text(stage.message, style = MaterialTheme.typography.bodySmall, color = colors.onSecondaryContainer)
            }
        }
        return
    }

    val reachableDone = stage is OnboardingConnectStage.WaitingApproval ||
        stage is OnboardingConnectStage.ReadingInfo ||
        stage is OnboardingConnectStage.Connected
    val approvalDone = stage is OnboardingConnectStage.ReadingInfo || stage is OnboardingConnectStage.Connected
    val connectedDone = stage is OnboardingConnectStage.Connected
    val statusText = when (stage) {
        is OnboardingConnectStage.CheckingReachability -> "Checking reachability for ${stage.address}..."
        is OnboardingConnectStage.WaitingApproval -> "TV is reachable. Approve \"Allow debugging?\" on your TV screen."
        is OnboardingConnectStage.Pairing -> "Pairing with ${stage.address}..."
        is OnboardingConnectStage.FindingAfterPair -> "Paired. Finding ${stage.host}'s debugging port..."
        is OnboardingConnectStage.ReadingInfo -> "Reading TV details..."
        is OnboardingConnectStage.Connected -> "Connected to ${stage.name}"
        else -> ""
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = colors.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!connectedDone) {
                    LoadingIndicator(Modifier.size(28.dp))
                } else {
                    Icon(Icons.Done, null, tint = colors.primary, modifier = Modifier.size(22.dp))
                }
                Text(statusText, style = MaterialTheme.typography.bodyMedium, color = colors.onSurface, modifier = Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ProgressBadge("1. Reachable", active = stage is OnboardingConnectStage.CheckingReachability, done = reachableDone, modifier = Modifier.weight(1f))
                ProgressBadge("2. Approve TV", active = stage is OnboardingConnectStage.WaitingApproval, done = approvalDone, modifier = Modifier.weight(1f))
                ProgressBadge("3. Connected", active = stage is OnboardingConnectStage.ReadingInfo, done = connectedDone, modifier = Modifier.weight(1f))
            }
            if (stage is OnboardingConnectStage.WaitingApproval && keyFingerprint.isNotEmpty()) {
                Text(
                    text = "Key fingerprint: $keyFingerprint",
                    fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun ProgressBadge(label: String, active: Boolean, done: Boolean, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val bg = when {
        done -> colors.primaryContainer
        active -> colors.secondaryContainer
        else -> colors.surfaceContainerHighest
    }
    val fg = when {
        done -> colors.onPrimaryContainer
        active -> colors.onSecondaryContainer
        else -> colors.onSurfaceVariant
    }
    Surface(modifier = modifier, shape = RoundedCornerShape(10.dp), color = bg) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
        )
    }
}

@Composable
internal fun DiscoveredTvsSection(
    scanning: Boolean,
    connecting: Boolean,
    localNetworkGranted: Boolean,
    candidates: List<Candidate>,
    savedTvs: List<SavedTv>,
    onScanTvs: () -> Unit,
    onConnectSaved: (SavedTv) -> Unit,
    onSelectCandidate: (Candidate) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            itemVerticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("TVs on this Wi-Fi", style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
                if (scanning) LoadingIndicator(Modifier.size(18.dp))
            }
            TextButton(onClick = onScanTvs, enabled = !scanning && !connecting && localNetworkGranted, shapes = ButtonDefaults.shapes()) {
                Icon(Icons.Refresh, null, Modifier.padding(end = 4.dp).size(16.dp))
                Text(if (scanning) "Scanning" else "Scan again")
            }
        }
        if (savedTvs.isNotEmpty()) {
            savedTvs.forEachIndexed { i, saved ->
                SegmentedListItem(
                    onClick = { onConnectSaved(saved) },
                    shapes = seg(i, savedTvs.size),
                    colors = segColors(),
                    enabled = !connecting,
                    leadingContent = { Icon(Icons.Tv, null) },
                    trailingContent = { Icon(Icons.Next, null) },
                    supportingContent = { Text("${saved.address} · Saved TV") },
                ) { Text(saved.displayName) }
            }
        }
        if (candidates.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                candidates.forEachIndexed { i, c ->
                    SegmentedListItem(
                        onClick = { onSelectCandidate(c) },
                        shapes = seg(i, candidates.size),
                        colors = segColors(),
                        enabled = !connecting,
                        leadingContent = { Icon(if (c.pairing) Icons.Link else Icons.Tv, null) },
                        trailingContent = { Icon(Icons.Next, null) },
                        supportingContent = {
                            val mode = when {
                                c.pairing -> "Pair with 6-digit code"
                                c.why.startsWith("mDNS") -> "Wireless debugging"
                                else -> "Network debugging (port 5555)"
                            }
                            Text("${c.address} · $mode")
                        },
                    ) { Text(c.hostname.ifBlank { c.address }) }
                }
            }
        } else if (!scanning) {
            Text(
                text = if (localNetworkGranted) {
                    "No TVs found on Wi-Fi yet. Check that TV debugging is turned on, or enter the IP and port below."
                } else {
                    "Enter your TV's IP and port below."
                },
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }
    }
}

@Preview(name = "Live stage light", showBackground = true)
@Composable
private fun LiveStageLightPreview() {
    TvFreedomTheme(darkTheme = false) {
        LiveStageCard(
            stage = OnboardingConnectStage.WaitingApproval("192.168.1.108:5555"),
            keyFingerprint = "A1:B2:C3:D4",
            onRetry = {},
            onDismissError = {},
        )
    }
}

@Preview(name = "Live stage error dark", showBackground = true)
@Composable
private fun LiveStageErrorDarkPreview() {
    TvFreedomTheme(darkTheme = true) {
        LiveStageCard(
            stage = OnboardingConnectStage.Failed("192.168.1.108:5555", "Could not reach TV."),
            keyFingerprint = "",
            onRetry = {},
            onDismissError = {},
        )
    }
}

package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.energy.EnergyBadge
import io.github.raghavsatyadev.appkit.energy.EnergyGhostButton
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergyOpenRing
import io.github.raghavsatyadev.appkit.energy.EnergySecondaryButton
import io.github.raghavsatyadev.appkit.energy.GlassPanel
import io.github.raghavsatyadev.appkit.energy.isDarkEnergy
import io.github.raghavsatyadev.tvfreedom.store.SavedTv
import io.github.raghavsatyadev.tvfreedom.tv.Candidate

@Composable
internal fun ConnectedTvBanner(name: String, address: String?, androidVersion: String?) {
    val accent = if (isDarkEnergy) EnergyHue.Emerald.darkInk else EnergyHue.Emerald.ink
    GlassPanel(
        shape = RoundedCornerShape(18.dp),
        hue = EnergyHue.Emerald,
        glow = { 0.50f },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(Icons.Done, null, tint = accent, modifier = Modifier.size(22.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                val details = listOfNotNull(
                    address?.takeIf { it.isNotBlank() },
                    androidVersion?.takeIf { it.isNotBlank() }?.let { "Android $it" },
                ).joinToString(" · ")
                if (details.isNotEmpty()) {
                    Text(details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
internal fun LocalWifiNeededCard(onRequestLocalNetwork: () -> Unit) {
    GlassPanel(
        shape = RoundedCornerShape(18.dp),
        hue = EnergyHue.Gold,
        glow = { 0.35f },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "The app cannot look for TVs yet. Allow access, or type your TV's address below.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            EnergySecondaryButton(onClick = onRequestLocalNetwork) {
                Icon(Icons.Wifi, null, Modifier.padding(end = 6.dp).size(18.dp))
                Text("Allow local network")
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
        val coralInk = if (isDarkEnergy) EnergyHue.Coral.darkInk else EnergyHue.Coral.ink
        GlassPanel(
            shape = RoundedCornerShape(18.dp),
            hue = EnergyHue.Coral,
            glow = { 0.45f },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Error, null, tint = coralInk, modifier = Modifier.size(18.dp))
                    Text(
                        text = if (stage.address.isNotBlank()) "Could not connect to ${stage.address}" else "Connection problem",
                        style = MaterialTheme.typography.titleSmall,
                        color = coralInk,
                    )
                }
                Text(stage.message, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EnergySecondaryButton(onClick = onRetry, hue = EnergyHue.Coral) {
                        Icon(Icons.Refresh, null, Modifier.padding(end = 6.dp).size(16.dp))
                        Text("Retry")
                    }
                    EnergyGhostButton(onClick = onDismissError) {
                        Text("Dismiss")
                    }
                }
            }
        }
        return
    }

    if (stage is OnboardingConnectStage.NeedsPairing) {
        GlassPanel(
            shape = RoundedCornerShape(18.dp),
            hue = EnergyHue.Gold,
            glow = { 0.40f },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Pairing code needed", style = MaterialTheme.typography.titleSmall)
                Text(stage.message, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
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
        is OnboardingConnectStage.CheckingReachability -> "Looking for ${stage.address}..."
        is OnboardingConnectStage.WaitingApproval -> "Found it. Choose Allow on your TV screen."
        is OnboardingConnectStage.Pairing -> "Pairing with ${stage.address}..."
        is OnboardingConnectStage.FindingAfterPair -> "Paired. Connecting to ${stage.host}..."
        is OnboardingConnectStage.ReadingInfo -> "Reading TV details..."
        is OnboardingConnectStage.Connected -> "Connected to ${stage.name}"
        else -> ""
    }

    GlassPanel(
        shape = RoundedCornerShape(18.dp),
        hue = if (connectedDone) EnergyHue.Emerald else EnergyHue.Cobalt,
        glow = { 0.45f },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!connectedDone) {
                    EnergyOpenRing(size = 24.dp, strokeWidth = 3.dp, hue = EnergyHue.Cobalt)
                } else {
                    Icon(Icons.Done, null, tint = EnergyHue.Emerald.toneInk, modifier = Modifier.size(22.dp))
                }
                Text(statusText, style = MaterialTheme.typography.bodyMedium, color = colors.onSurface, modifier = Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ProgressBadge("1. Find", active = stage is OnboardingConnectStage.CheckingReachability, done = reachableDone, modifier = Modifier.weight(1f))
                ProgressBadge("2. Allow", active = stage is OnboardingConnectStage.WaitingApproval, done = approvalDone, modifier = Modifier.weight(1f))
                ProgressBadge("3. Connect", active = stage is OnboardingConnectStage.ReadingInfo, done = connectedDone, modifier = Modifier.weight(1f))
            }
            if (stage is OnboardingConnectStage.WaitingApproval && keyFingerprint.isNotEmpty()) {
                Text(
                    text = "The TV should show this key: $keyFingerprint",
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
    val hue = when {
        done -> EnergyHue.Emerald
        active -> EnergyHue.Cobalt
        else -> null
    }
    EnergyBadge(
        modifier = modifier,
        hue = hue,
        shape = RoundedCornerShape(10.dp),
    ) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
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
                if (scanning) EnergyOpenRing(size = 18.dp, strokeWidth = 2.5.dp, hue = EnergyHue.Cobalt)
            }
            EnergyGhostButton(onClick = onScanTvs, enabled = !scanning && !connecting && localNetworkGranted) {
                Icon(Icons.Refresh, null, Modifier.padding(end = 4.dp).size(16.dp))
                Text(if (scanning) "Scanning" else "Scan again")
            }
        }
        if (savedTvs.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                savedTvs.forEachIndexed { i, saved ->
                    TvGlassRow(
                        index = i,
                        count = savedTvs.size,
                        onClick = { onConnectSaved(saved) },
                        enabled = !connecting,
                        leadingContent = { Icon(Icons.Tv, null) },
                        trailingContent = { Icon(Icons.Next, null) },
                        supportingContent = { Text("${saved.address} · Saved TV") },
                    ) { Text(saved.displayName) }
                }
            }
        }
        if (candidates.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                candidates.forEachIndexed { i, c ->
                    TvGlassRow(
                        index = i,
                        count = candidates.size,
                        onClick = { onSelectCandidate(c) },
                        enabled = !connecting,
                        hue = if (c.pairing) EnergyHue.Gold else EnergyHue.Cobalt,
                        glow = 0.25f,
                        leadingContent = { Icon(if (c.pairing) Icons.Link else Icons.Tv, null) },
                        trailingContent = { Icon(Icons.Next, null) },
                        supportingContent = {
                            val mode = when {
                                c.pairing -> "Pair with 6-digit code"
                                c.why.startsWith("mDNS") -> "Wireless debugging"
                                else -> "Network debugging (port 5555)"
                            }
                            Text(if (c.hostname.isBlank()) mode else "${c.address} · $mode")
                        },
                    ) { Text(c.hostname.ifBlank { c.address }) }
                }
            }
        } else if (!scanning) {
            Text(
                text = if (localNetworkGranted) {
                    "No TVs found on Wi-Fi yet. Check that TV debugging is turned on, or type the TV's address below."
                } else {
                    "You can still type the TV's address below."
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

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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import io.github.raghavsatyadev.appkit.energy.EnergyButton
import io.github.raghavsatyadev.appkit.energy.EnergyDialog
import io.github.raghavsatyadev.appkit.energy.EnergyGhostButton
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergyIconButton
import io.github.raghavsatyadev.appkit.energy.GlassPanel
import io.github.raghavsatyadev.tvfreedom.tv.AccessReport
import io.github.raghavsatyadev.tvfreedom.tv.AdbClient
import io.github.raghavsatyadev.tvfreedom.tv.AuthorizedKey

/** Thin stateful shell for "Who has access" ADB audit screen. */
@Composable
fun AccessScreen(vm: TvFreedomViewModel) {
    AccessContent(
        state = vm.state,
        onBack = { vm.go(Screen.TV) },
        onRefresh = vm::refreshAccess,
        onAnswerPrompt = vm::answerDebugPrompt,
        onToggleKnown = vm::toggleKnownClient,
        onRevokeOthers = vm::revokeOtherAdbKeys,
    )
}

/** Stateless, previewable "Who has access" ADB connections & authorized keys screen. */
@Composable
fun AccessContent(
    state: UiState,
    onBack: () -> Unit = {},
    onRefresh: () -> Unit = {},
    onAnswerPrompt: (Boolean, Boolean) -> Unit = { _, _ -> },
    onToggleKnown: (String) -> Unit = {},
    onRevokeOthers: () -> Unit = {},
) {
    val s = state
    val a = s.access
    val report = a.report
    var confirmRevoke by remember { mutableStateOf(false) }

    Page(
        title = "Who has access",
        state = s,
        subtitle = s.savedTv?.displayName ?: s.info?.model,
        onBack = onBack,
        stageHue = EnergyHue.Cobalt,
        actions = {
            EnergyIconButton(onClick = onRefresh, enabled = !s.busy) { Icon(Icons.Refresh, "Refresh") }
        },
    ) {
        if (report.allowPromptVisible) {
            item(key = "prompt") {
                GlassPanel(modifier = Modifier.fillMaxWidth(), hue = EnergyHue.Gold, glow = { 0.45f }) {
                    Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("\"Allow debugging?\" is open on the TV", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "You can answer the TV's dialog right from this phone.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            EnergyButton(onClick = { onAnswerPrompt(true, true) }, hue = EnergyHue.Emerald) {
                                Text("Always allow")
                            }
                            EnergyGhostButton(onClick = { onAnswerPrompt(false, false) }) {
                                Text("Dismiss")
                            }
                        }
                    }
                }
            }
        }

        item(key = "conn:label") { GroupLabel("Connected now (${report.connected.size})") }
        if (report.connected.isEmpty()) {
            item(key = "conn:none") {
                TvGlassRow(
                    index = 0,
                    count = 1,
                    leadingContent = { Icon(Icons.Shield, null, tint = EnergyHue.Emerald.toneInk) },
                ) {
                    Text("Only this phone's session")
                }
            }
        } else {
            report.connected.forEachIndexed { i, client ->
                item(key = "conn:${client.ip}:${client.remotePort}") {
                    val safe = client.isThisPhone || client.markedMine
                    TvGlassRow(
                        index = i,
                        count = report.connected.size,
                        hue = if (safe) EnergyHue.Emerald else EnergyHue.Coral,
                        glow = 0.25f,
                        leadingContent = {
                            Icon(
                                if (safe) Icons.Shield else Icons.Warning,
                                null,
                                tint = if (safe) EnergyHue.Emerald.toneInk else EnergyHue.Coral.toneInk,
                            )
                        },
                        trailingContent = if (!client.isThisPhone) ({
                            EnergyGhostButton(onClick = { onToggleKnown(client.ip) }) {
                                Text(if (client.markedMine) "Marked mine" else "It's mine")
                            }
                        }) else null,
                        supportingContent = {
                            Text(
                                when {
                                    client.isThisPhone -> "This phone · port ${client.localPort}"
                                    client.markedMine -> "Another device you marked as yours · port ${client.localPort}"
                                    else -> "Another computer on your network · port ${client.localPort}"
                                },
                            )
                        },
                    ) { Text(client.ip) }
                }
            }
        }

        item(key = "keys:label") { GroupLabel("Computers this TV allows (${report.keys.size})") }
        report.keys.forEachIndexed { i, key ->
            item(key = "key:${key.fingerprint}") {
                TvGlassRow(
                    index = i,
                    count = report.keys.size,
                    leadingContent = {
                        Icon(
                            Icons.Key,
                            null,
                            tint = if (key.isThisPhone) EnergyHue.Emerald.toneInk else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                    supportingContent = {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(key.fingerprint, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.labelSmall)
                            if (key.lastSeen.isNotEmpty()) {
                                Text(
                                    "Last seen: ${key.lastSeen}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    },
                ) { Text(key.label) }
            }
        }

        item(key = "revoke") {
            MainAction(
                text = "Remove all computers except this phone",
                icon = Icons.Delete,
                enabled = !s.busy,
                hue = EnergyHue.Coral,
                onClick = { confirmRevoke = true },
            )
        }
    }

    if (confirmRevoke) {
        EnergyDialog(
            modifier = Modifier.padding(horizontal = 16.dp).widthIn(max = 520.dp).fillMaxWidth(),
            properties = DialogProperties(usePlatformDefaultWidth = false),
            onDismissRequest = { confirmRevoke = false },
            hue = EnergyHue.Coral,
            icon = { Icon(Icons.Shield, null, tint = EnergyHue.Coral.toneInk) },
            title = { Text("Revoke other ADB keys?") },
            text = {
                Text(
                    "Removes every other computer authorized to reach this TV over ADB, keeping only this phone (or opens Developer options if the TV locks the key file). This can't be undone from the phone.",
                )
            },
            confirmButton = {
                EnergyButton(
                    onClick = { confirmRevoke = false; onRevokeOthers() },
                    hue = EnergyHue.Coral,
                ) { Text("Remove others") }
            },
            dismissButton = {
                EnergyGhostButton(onClick = { confirmRevoke = false }) { Text("Cancel") }
            },
        )
    }
}

@Preview(name = "Access dark", showBackground = true)
@Composable
fun AccessPreview() {
    AccessPreviewSample(darkTheme = true)
}

@Preview(name = "Access light", showBackground = true)
@Composable
private fun AccessLightPreview() {
    AccessPreviewSample(darkTheme = false)
}

@Composable
private fun AccessPreviewSample(darkTheme: Boolean) {
    val report = AccessReport(
        connected = listOf(
            AdbClient("192.168.1.37", 49122, 5555, isThisPhone = true, markedMine = true),
            AdbClient("192.168.1.50", 51404, 5555, isThisPhone = false, markedMine = false),
        ),
        keys = listOf(
            AuthorizedKey("This phone (TVFreedom)", "A2:37:F4:1B:78:70:38:6B:55:CE:A6:FC:38:79:ED:6E", "just now", true, ""),
            AuthorizedKey("raghav@laptop", "14:9A:0B:33:E1:72:44:8F:01:22:33:44:55:66:77:88", "2d ago", false, ""),
        ),
    )
    TvFreedomTheme(darkTheme = darkTheme) {
        AccessContent(state = UiState(info = PREVIEW_INFO, access = AccessUi(report = report)))
    }
}

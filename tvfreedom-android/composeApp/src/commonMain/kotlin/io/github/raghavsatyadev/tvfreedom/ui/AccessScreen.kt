@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.tvfreedom.tv.AccessReport
import io.github.raghavsatyadev.tvfreedom.tv.AdbClient
import io.github.raghavsatyadev.tvfreedom.tv.AuthorizedKey
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.window.DialogProperties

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
        actions = {
            IconButton(onClick = onRefresh, enabled = !s.busy) { Icon(Icons.Refresh, "Refresh") }
        },
    ) {
        if (report.allowPromptVisible) {
            item(key = "prompt") {
                Card(
                    shape = MaterialTheme.shapes.extraLarge,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                ) {
                    Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("\"Allow debugging?\" is open on the TV", style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onTertiaryContainer)
                        Text("You can answer the TV's dialog right from this phone.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onTertiaryContainer)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { onAnswerPrompt(true, true) }, shapes = ButtonDefaults.shapes()) {
                                Text("Always allow")
                            }
                            TextButton(onClick = { onAnswerPrompt(false, false) }, shapes = ButtonDefaults.shapes()) {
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
                SegmentedListItem(onClick = {}, shapes = seg(0, 1), colors = segColors(),
                    leadingContent = { Icon(Icons.Shield, null) }) {
                    Text("Only this phone's session")
                }
            }
        } else {
            report.connected.forEachIndexed { i, client ->
                item(key = "conn:${client.ip}:${client.remotePort}") {
                    SegmentedListItem(
                        onClick = {},
                        shapes = seg(i, report.connected.size),
                        colors = segColors(),
                        leadingContent = {
                            Icon(
                                if (client.isThisPhone || client.markedMine) Icons.Shield else Icons.Warning,
                                null,
                                tint = if (client.isThisPhone || client.markedMine) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                            )
                        },
                        trailingContent = if (!client.isThisPhone) ({
                            TextButton(onClick = { onToggleKnown(client.ip) }, shapes = ButtonDefaults.shapes()) {
                                Text(if (client.markedMine) "Marked mine" else "It's mine")
                            }
                        }) else null,
                        supportingContent = {
                            Text(
                                when {
                                    client.isThisPhone -> "This phone · port ${client.localPort}"
                                    client.markedMine -> "Another device you marked as yours · port ${client.localPort}"
                                    else -> "Another computer on your network · port ${client.localPort}"
                                }
                            )
                        },
                    ) { Text(client.ip) }
                }
            }
        }

        item(key = "keys:label") { GroupLabel("Computers this TV allows (${report.keys.size})") }
        report.keys.forEachIndexed { i, key ->
            item(key = "key:${key.fingerprint}") {
                SegmentedListItem(
                    onClick = {},
                    shapes = seg(i, report.keys.size),
                    colors = segColors(),
                    leadingContent = {
                        Icon(Icons.Key, null, tint = if (key.isThisPhone) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                    },
                    supportingContent = {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(key.fingerprint, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.labelSmall)
                            if (key.lastSeen.isNotEmpty()) {
                                Text("Last seen: ${key.lastSeen}", style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    },
                ) { Text(key.label) }
            }
        }

        item(key = "revoke") {
            Button(
                onClick = { confirmRevoke = true },
                enabled = !s.busy,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Delete, null, Modifier.padding(end = 8.dp))
                Text("Remove all computers except this phone")
            }
        }
    }

    if (confirmRevoke) {
        AlertDialog(
            modifier = Modifier.padding(horizontal = 16.dp).widthIn(max = 520.dp).fillMaxWidth(),
            properties = DialogProperties(usePlatformDefaultWidth = false),
            onDismissRequest = { confirmRevoke = false },
            icon = { Icon(Icons.Shield, null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Revoke other ADB keys?") },
            text = { Text("Removes every other computer authorized to reach this TV over ADB, keeping only this phone (or opens Developer options if the TV locks the key file). This can't be undone from the phone.") },
            confirmButton = {
                Button(
                    onClick = { confirmRevoke = false; onRevokeOthers() },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                    shapes = ButtonDefaults.shapes(),
                ) { Text("Remove others") }
            },
            dismissButton = {
                TextButton(onClick = { confirmRevoke = false }, shapes = ButtonDefaults.shapes()) { Text("Cancel") }
            },
        )
    }
}

@Preview(showBackground = true)
@Composable
fun AccessPreview() {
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
    TvFreedomTheme {
        AccessContent(state = UiState(info = PREVIEW_INFO, access = AccessUi(report = report)))
    }
}

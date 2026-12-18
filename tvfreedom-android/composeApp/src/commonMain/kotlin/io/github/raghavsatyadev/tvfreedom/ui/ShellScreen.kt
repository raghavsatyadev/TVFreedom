@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.raghavsatyadev.tvfreedom.tv.ShellSafety
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.window.DialogProperties

data class ShellEntry(val id: Long, val command: String, val output: String)

private val QUICK_SHELL_CMDS = listOf(
    "getprop ro.product.model",
    "pm list packages -3",
    "df -h /data",
    "ip -4 addr show",
    "wm size && wm density",
    "logcat -d -t 40",
)

/** Stateful shell for the interactive ADB Shell terminal. */
@Composable
fun ShellScreen(vm: TvFreedomViewModel) {
    val copyText = rememberCopyText()
    ShellContent(
        state = vm.state,
        onBack = { vm.go(Screen.TV) },
        onRun = vm::runShellCommand,
        onClear = vm::clearShell,
        onCopyAll = { text -> copyText(text); vm.tellNotice("Copied shell output to clipboard.") },
    )
}

/** Stateless, previewable ADB Shell screen. */
@Composable
fun ShellContent(
    state: UiState,
    onBack: () -> Unit = {},
    onRun: (String) -> Unit = {},
    onClear: () -> Unit = {},
    onCopyAll: (String) -> Unit = {},
) {
    val s = state
    val sh = s.shell
    var input by rememberSaveable { mutableStateOf("") }
    var pendingConfirm by remember { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()

    LaunchedEffect(sh.entries.size) {
        if (sh.entries.isNotEmpty()) listState.animateScrollToItem(sh.entries.size - 1)
    }

    fun submit(raw: String) {
        val cmd = raw.trim()
        if (cmd.isEmpty() || s.busy) return
        if (ShellSafety.isMutating(cmd)) {
            pendingConfirm = cmd
        } else {
            input = ""
            onRun(cmd)
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text("ADB Shell") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Back, "Back") } },
                actions = {
                    if (sh.entries.isNotEmpty()) {
                        IconButton(onClick = {
                            onCopyAll(sh.entries.joinToString("\n\n") { "$ ${it.command}\n${it.output}" })
                        }) { Icon(Icons.Copy, "Copy all output") }
                        IconButton(onClick = onClear) { Icon(Icons.Delete, "Clear") }
                    }
                },
            )
        },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
                Column(
                    Modifier.fillMaxWidth().imePadding().navigationBarsPadding().padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        QUICK_SHELL_CMDS.forEach { preset ->
                            AssistChip(
                                onClick = { submit(preset) },
                                label = { Text(preset, fontFamily = FontFamily.Monospace, fontSize = 11.sp) },
                            )
                        }
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = input,
                            onValueChange = { input = it },
                            placeholder = { Text("Enter shell command…") },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                            shape = MaterialTheme.shapes.extraLarge,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(onSend = { submit(input) }),
                            modifier = Modifier.weight(1f),
                        )
                        FilledIconButton(onClick = { submit(input) }, enabled = !s.busy && input.isNotBlank()) {
                            Icon(Icons.Send, "Run")
                        }
                    }
                }
            }
        },
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).padding(horizontal = 12.dp, vertical = 8.dp)) {
            if (s.notice.isNotEmpty()) {
                Notice(s.notice)
            }
            Card(
                modifier = Modifier.weight(1f).fillMaxWidth().padding(top = 4.dp),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
            ) {
                if (sh.entries.isEmpty()) {
                    Column(
                        Modifier.fillMaxSize().padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(Icons.Terminal, null, tint = MaterialTheme.colorScheme.primary)
                        Text("Shell on ${s.savedTv?.displayName ?: s.info?.model ?: "TV"}",
                            style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
                        Text("Read-only commands run right away. Any command that changes the TV asks first.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp))
                    }
                } else {
                    SelectionContainer {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize().padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            items(sh.entries, key = { it.id }) { entry ->
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        "$ ${entry.command}",
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.tertiary,
                                    )
                                    Text(
                                        entry.output.ifEmpty { "(no output)" },
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.5.sp,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pendingConfirm?.let { cmd ->
        AlertDialog(
            modifier = Modifier.padding(horizontal = 16.dp).widthIn(max = 520.dp).fillMaxWidth(),
            properties = DialogProperties(usePlatformDefaultWidth = false),
            onDismissRequest = { pendingConfirm = null },
            icon = { Icon(Icons.Warning, null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Run command that changes TV?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("This command may modify files, apps or settings on your TV. Shell commands are not automatically undone by Restore.")
                    Text(cmd, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingConfirm = null
                        input = ""
                        onRun(cmd)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                    shapes = ButtonDefaults.shapes(),
                ) { Text("Run") }
            },
            dismissButton = {
                TextButton(onClick = { pendingConfirm = null }, shapes = ButtonDefaults.shapes()) { Text("Cancel") }
            },
        )
    }
}

@Preview(showBackground = true)
@Composable
fun ShellPreview() {
    val entries = listOf(
        ShellEntry(1L, "getprop ro.product.model", "MiTV-MOOR0"),
        ShellEntry(2L, "df -h /data", "/dev/block/dm-3  11G  2.4G  8.8G  21% /data"),
    )
    TvFreedomTheme {
        ShellContent(state = UiState(info = PREVIEW_INFO, shell = ShellUi(entries = entries)))
    }
}

@file:OptIn(ExperimentalMaterial3Api::class)

package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.window.DialogProperties
import io.github.raghavsatyadev.appkit.energy.EnergyButton
import io.github.raghavsatyadev.appkit.energy.EnergyChip
import io.github.raghavsatyadev.appkit.energy.EnergyDialog
import io.github.raghavsatyadev.appkit.energy.EnergyGhostButton
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergyIconButton
import io.github.raghavsatyadev.appkit.energy.EnergyScaffold
import io.github.raghavsatyadev.appkit.energy.EnergyTextField
import io.github.raghavsatyadev.appkit.energy.EnergyVolumetricOrb
import io.github.raghavsatyadev.appkit.energy.GlassPanel
import io.github.raghavsatyadev.appkit.energy.StageLight
import io.github.raghavsatyadev.appkit.energy.energyTopBarColors
import io.github.raghavsatyadev.appkit.energy.isDarkEnergy
import io.github.raghavsatyadev.tvfreedom.tv.ShellSafety

data class ShellEntry(val id: Long, val command: String, val output: String)

private val QUICK_SHELL_CMDS =
    listOf(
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
        onCopyAll = { text ->
            copyText(text)
            vm.tellNotice("Copied shell output to clipboard.")
        },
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
    val emeraldInk = if (isDarkEnergy) EnergyHue.Emerald.darkInk else EnergyHue.Emerald.ink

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

    EnergyScaffold(
        topBar = {
            TopAppBar(
                title = { Text("ADB Shell") },
                navigationIcon = { EnergyIconButton(onClick = onBack) { Icon(Icons.Back, "Back") } },
                colors = energyTopBarColors(),
                actions = {
                    if (sh.entries.isNotEmpty()) {
                        EnergyIconButton(
                            onClick = {
                                onCopyAll(sh.entries.joinToString("\n\n") { "$ ${it.command}\n${it.output}" })
                            },
                        ) {
                            Icon(Icons.Copy, "Copy all output")
                        }
                        EnergyIconButton(onClick = onClear) { Icon(Icons.Delete, "Clear") }
                    }
                },
            )
        },
        bottomBar = {
            GlassPanel(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            ) {
                Column(
                    Modifier.fillMaxWidth().imePadding().navigationBarsPadding().padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        QUICK_SHELL_CMDS.forEach { preset ->
                            EnergyChip(
                                onClick = { submit(preset) },
                                selected = false,
                                hue = EnergyHue.Cobalt,
                                label = { Text(preset, fontFamily = FontFamily.Monospace, fontSize = 11.sp) },
                            )
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        EnergyTextField(
                            value = input,
                            onValueChange = { input = it },
                            placeholder = "Enter shell command…",
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(onSend = { submit(input) }),
                            hue = EnergyHue.Cobalt,
                            modifier = Modifier.weight(1f),
                        )
                        val canRun = !s.busy && input.isNotBlank()
                        EnergyVolumetricOrb(
                            onClick = { if (canRun) submit(input) },
                            enabled = canRun,
                            active = canRun,
                            hue = EnergyHue.Cobalt,
                            size = 48.dp,
                        ) {
                            Icon(Icons.Send, "Run", Modifier.size(20.dp))
                        }
                    }
                }
            }
        },
    ) { pad ->
        StageLight(hue = { EnergyHue.Cobalt }, gain = { 0.25f })
        Column(Modifier.fillMaxSize().padding(pad).padding(horizontal = 12.dp, vertical = 8.dp)) {
            s.notice?.takeIf { it.text.isNotEmpty() }?.let { Notice(it) }
            GlassPanel(
                modifier = Modifier.weight(1f).fillMaxWidth().padding(top = 4.dp),
                shape = MaterialTheme.shapes.large,
            ) {
                if (sh.entries.isEmpty()) {
                    Column(
                        Modifier.fillMaxSize().padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(Icons.Terminal, null, tint = EnergyHue.Cobalt.toneInk)
                        Text(
                            "Shell on ${s.savedTv?.displayName ?: s.info?.model ?: "TV"}",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                        Text(
                            "Read-only commands run right away. Any command that changes the TV asks first.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp),
                        )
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
                                        color = emeraldInk,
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
        EnergyDialog(
            modifier = Modifier.padding(horizontal = 16.dp).widthIn(max = 520.dp).fillMaxWidth(),
            properties = DialogProperties(usePlatformDefaultWidth = false),
            onDismissRequest = { pendingConfirm = null },
            hue = EnergyHue.Coral,
            icon = { Icon(Icons.Warning, null, tint = EnergyHue.Coral.toneInk) },
            title = { Text("Run command that changes TV?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "This command may modify files, apps or settings on your TV. Shell commands are not automatically undone by Restore.",
                    )
                    Text(
                        cmd,
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            },
            confirmButton = {
                EnergyButton(
                    onClick = {
                        pendingConfirm = null
                        input = ""
                        onRun(cmd)
                    },
                    hue = EnergyHue.Coral,
                ) {
                    Text("Run")
                }
            },
            dismissButton = {
                EnergyGhostButton(onClick = { pendingConfirm = null }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Preview(name = "Shell dark", showBackground = true)
@Composable
fun ShellPreview() {
    val entries =
        listOf(
            ShellEntry(1L, "getprop ro.product.model", "MiTV-MOOR0"),
            ShellEntry(2L, "df -h /data", "/dev/block/dm-3  11G  2.4G  8.8G  21% /data"),
        )
    TvFreedomTheme(darkTheme = true) {
        ShellContent(state = UiState(info = PREVIEW_INFO, shell = ShellUi(entries = entries)))
    }
}

@Preview(name = "Shell light", showBackground = true)
@Composable
private fun ShellLightPreview() {
    val entries =
        listOf(
            ShellEntry(1L, "getprop ro.product.model", "MiTV-MOOR0"),
            ShellEntry(2L, "df -h /data", "/dev/block/dm-3  11G  2.4G  8.8G  21% /data"),
        )
    TvFreedomTheme(darkTheme = false) {
        ShellContent(state = UiState(info = PREVIEW_INFO, shell = ShellUi(entries = entries)))
    }
}

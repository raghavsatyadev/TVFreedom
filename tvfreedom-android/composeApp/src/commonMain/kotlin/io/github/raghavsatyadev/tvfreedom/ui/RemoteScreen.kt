@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.tvfreedom.tv.KeyCodes
import io.github.raghavsatyadev.tvfreedom.tv.RemoteMode
import io.github.raghavsatyadev.tvfreedom.tv.STREAMING_CATALOG

/**
 * Full-featured phone Remote with pinned controls (never scroll away):
 * D-pad, Touchpad, Mouse Pointer (/dev/uhid), Game Controller (/dev/uhid), keyboard input,
 * fixed-HDMI volume detection, streaming shortcuts, any-app launcher, screen-off and restart.
 */
@Composable
fun RemoteScreen(vm: TvFreedomViewModel) {
    val s = vm.state
    val r = s.remote
    val haptic = LocalHapticFeedback.current
    var modeMenu by remember { mutableStateOf(false) }
    var moreMenu by remember { mutableStateOf(false) }
    var showKeyboard by rememberSaveable { mutableStateOf(false) }
    var showAllApps by remember { mutableStateOf(false) }
    var editShortcuts by remember { mutableStateOf(false) }
    var confirmRestart by remember { mutableStateOf(false) }
    var typed by remember { mutableStateOf("") }

    DisposableEffect(Unit) { onDispose { vm.closeRemote() } }

    fun sendKey(code: Int) {
        if (r.haptics) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        vm.remoteKey(code)
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text(s.savedTv?.displayName ?: s.info?.model ?: "Remote") },
                navigationIcon = {
                    IconButton(onClick = { vm.go(Screen.TV) }) { Icon(Icons.Back, "Back") }
                },
                actions = {
                    Box {
                        TextButton(onClick = { modeMenu = true }, shapes = ButtonDefaults.shapes()) {
                            Icon(modeIcon(r.mode), null, Modifier.padding(end = 6.dp))
                            Text(r.mode.label)
                        }
                        DropdownMenu(expanded = modeMenu, onDismissRequest = { modeMenu = false }) {
                            RemoteMode.entries.forEach { m ->
                                DropdownMenuItem(
                                    text = { Text(m.label) },
                                    leadingIcon = { Icon(modeIcon(m), null) },
                                    onClick = { modeMenu = false; vm.setRemoteMode(m) },
                                )
                            }
                        }
                    }
                    Box {
                        IconButton(onClick = { moreMenu = true }) { Icon(Icons.More, "More options") }
                        DropdownMenu(expanded = moreMenu, onDismissRequest = { moreMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("Screen off (keep audio)") },
                                leadingIcon = { Icon(Icons.ScreenOff, null) },
                                onClick = { moreMenu = false; vm.remoteScreenOff() },
                            )
                            DropdownMenuItem(
                                text = { Text("Restart TV") },
                                leadingIcon = { Icon(Icons.Power, null) },
                                onClick = { moreMenu = false; confirmRestart = true },
                            )
                            DropdownMenuItem(
                                text = { Text(if (r.haptics) "Key vibration: On" else "Key vibration: Off") },
                                leadingIcon = { Icon(Icons.Touch, null) },
                                onClick = { moreMenu = false; vm.toggleRemoteHaptics() },
                            )
                            DropdownMenuItem(
                                text = { Text("Edit streaming buttons") },
                                leadingIcon = { Icon(Icons.Edit, null) },
                                onClick = { moreMenu = false; editShortcuts = true },
                            )
                        }
                    }
                },
            )
        },
    ) { pad ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(pad)
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (s.notice.isNotEmpty()) Notice(s.notice)

            Box(Modifier.weight(1f).fillMaxWidth()) {
                AnimatedContent(targetState = r.mode, label = "remote-mode") { mode ->
                    when (mode) {
                        RemoteMode.DPAD -> DpadControl(onKey = ::sendKey)
                        RemoteMode.TOUCHPAD -> TouchpadControl(onKey = ::sendKey)
                        RemoteMode.POINTER -> PointerControl(uhidError = r.uhidError, onMouse = vm::remoteMouse)
                        RemoteMode.GAMEPAD -> GamepadControl(
                            uhidError = r.uhidError,
                            onGamepad = vm::remoteGamepad,
                            onHome = { sendKey(KeyCodes.HOME) },
                        )
                    }
                }
            }

            AnimatedVisibility(showKeyboard) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = typed,
                        onValueChange = { typed = it },
                        placeholder = { Text("Type on TV…") },
                        singleLine = true,
                        shape = MaterialTheme.shapes.extraLarge,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = {
                            if (typed.isNotEmpty()) { vm.remoteText(typed); typed = "" }
                            sendKey(KeyCodes.ENTER)
                        }),
                        modifier = Modifier.weight(1f),
                    )
                    FilledTonalIconButton(onClick = { sendKey(KeyCodes.DEL) }) { Icon(Icons.Back, "Backspace") }
                    FilledTonalIconButton(onClick = {
                        if (typed.isNotEmpty()) { vm.remoteText(typed); typed = "" }
                        else sendKey(KeyCodes.ENTER)
                    }) { Icon(Icons.Send, "Send") }
                }
            }

            if (r.mode != RemoteMode.GAMEPAD) {
                Surface(
                    shape = MaterialTheme.shapes.extraLarge,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            FilledTonalIconButton(onClick = { sendKey(KeyCodes.BACK) }) { Icon(Icons.Back, "Back") }
                            FilledTonalIconButton(onClick = { sendKey(KeyCodes.HOME) }) { Icon(Icons.Home, "Home") }
                            FilledTonalIconButton(onClick = { sendKey(KeyCodes.MENU) }) { Icon(Icons.Menu, "Menu") }
                            FilledTonalIconButton(onClick = { sendKey(KeyCodes.PLAY_PAUSE) }) { Icon(Icons.Play, "Play/Pause") }
                            FilledTonalIconButton(onClick = { showKeyboard = !showKeyboard }) { Icon(Icons.Keyboard, "Keyboard") }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                            FilledTonalIconButton(onClick = { sendKey(KeyCodes.VOLUME_MUTE) }, enabled = !r.fixedVolume) {
                                Icon(Icons.VolumeOff, "Mute")
                            }
                            FilledTonalIconButton(onClick = { sendKey(KeyCodes.VOLUME_DOWN) }, enabled = !r.fixedVolume) {
                                Icon(Icons.VolumeDown, "Volume down")
                            }
                            FilledTonalIconButton(onClick = { sendKey(KeyCodes.VOLUME_UP) }, enabled = !r.fixedVolume) {
                                Icon(Icons.VolumeUp, "Volume up")
                            }
                            if (r.fixedVolume) {
                                Text("Fixed HDMI vol", style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                r.shortcuts.take(3).forEach { svc ->
                    FilledTonalButton(
                        onClick = { vm.remoteLaunchApp(svc.pkg) },
                        modifier = Modifier.weight(1f),
                        shapes = ButtonDefaults.shapes(),
                    ) { Text(svc.name, maxLines = 1) }
                }
                FilledTonalIconButton(onClick = { showAllApps = true }) { Icon(Icons.Apps, "Open any app") }
            }
        }
    }

    if (showAllApps) {
        RemoteAppLauncherDialog(
            apps = r.installedApps,
            onPick = { pkg -> showAllApps = false; vm.remoteLaunchApp(pkg) },
            onDismiss = { showAllApps = false },
        )
    }

    if (editShortcuts) {
        ShortcutPickerDialog(
            current = r.shortcuts.map { it.pkg }.toSet(),
            installed = r.installedApps,
            onSave = { pkgs -> editShortcuts = false; vm.setRemoteShortcuts(pkgs) },
            onDismiss = { editShortcuts = false },
        )
    }

    if (confirmRestart) {
        AlertDialog(
            onDismissRequest = { confirmRestart = false },
            icon = { Icon(Icons.Power, null) },
            title = { Text("Restart TV?") },
            text = { Text("Reboots the TV and checks that its home screen comes back.") },
            confirmButton = {
                TextButton(onClick = { confirmRestart = false; vm.rebootAndCheck() }, shapes = ButtonDefaults.shapes()) { Text("Restart") }
            },
            dismissButton = {
                TextButton(onClick = { confirmRestart = false }, shapes = ButtonDefaults.shapes()) { Text("Cancel") }
            },
        )
    }
}

private fun modeIcon(mode: RemoteMode) = when (mode) {
    RemoteMode.DPAD -> Icons.Remote
    RemoteMode.TOUCHPAD -> Icons.Touch
    RemoteMode.POINTER -> Icons.Mouse
    RemoteMode.GAMEPAD -> Icons.Gamepad
}

@Composable
private fun RemoteAppLauncherDialog(
    apps: List<Pair<String, String>>,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var q by remember { mutableStateOf("") }
    val filtered = remember(apps, q) {
        val s = q.trim().lowercase()
        if (s.isEmpty()) apps else apps.filter { s in it.second.lowercase() || s in it.first.lowercase() }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Apps, null) },
        title = { Text("Open an app on TV") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(q, { q = it }, label = { Text("Search") }, singleLine = true,
                    shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth())
                LazyColumn(Modifier.heightIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    itemsIndexed(filtered, key = { _, (pkg, _) -> pkg }) { i, (pkg, name) ->
                        SegmentedListItem(
                            onClick = { onPick(pkg) },
                            shapes = seg(i, filtered.size),
                            colors = segColors(),
                        ) { Text(name) }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) { Text("Close") } },
    )
}

@Composable
private fun ShortcutPickerDialog(
    current: Set<String>,
    installed: List<Pair<String, String>>,
    onSave: (List<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    var picked by remember { mutableStateOf(current.toList()) }
    val options = remember(installed) {
        val map = linkedMapOf<String, String>()
        STREAMING_CATALOG.forEach { map[it.pkg] = it.name }
        installed.forEach { (pkg, name) -> if (pkg !in map) map[pkg] = name }
        map.entries.map { it.key to it.value }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Edit, null) },
        title = { Text("Pick up to 3 streaming buttons") },
        text = {
            LazyColumn(Modifier.heightIn(max = 340.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                itemsIndexed(options, key = { _, (pkg, _) -> pkg }) { i, (pkg, name) ->
                    val checked = pkg in picked
                    SegmentedListItem(
                        onClick = {
                            picked = when {
                                checked -> picked - pkg
                                picked.size < 3 -> picked + pkg
                                else -> picked.drop(1) + pkg
                            }
                        },
                        shapes = seg(i, options.size),
                        colors = segColors(),
                        trailingContent = { Checkbox(checked = checked, onCheckedChange = null) },
                    ) { Text(name) }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(picked) }, shapes = ButtonDefaults.shapes()) {
                Spacer(Modifier.width(4.dp)); Text("Save (${picked.size}/3)")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) { Text("Cancel") } },
    )
}

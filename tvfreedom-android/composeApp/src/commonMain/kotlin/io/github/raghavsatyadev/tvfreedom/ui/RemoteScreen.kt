@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.tvfreedom.tv.KeyCodes
import io.github.raghavsatyadev.tvfreedom.tv.RemoteMode
import io.github.raghavsatyadev.tvfreedom.tv.STREAMING_CATALOG
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.window.DialogProperties

/** Thin stateful shell for the phone Remote; tears down transient `/dev/uhid` helper on exit. */
@Composable
fun RemoteScreen(vm: TvFreedomViewModel) {
    DisposableEffect(Unit) { onDispose { vm.closeRemote() } }
    RemoteContent(
        title = vm.state.savedTv?.displayName ?: vm.state.info?.model ?: "Remote",
        notice = vm.state.notice,
        remote = vm.state.remote,
        onBack = { vm.go(Screen.TV) },
        onMode = vm::setRemoteMode,
        onKey = vm::remoteKey,
        onText = vm::remoteText,
        onMouse = vm::remoteMouse,
        onGamepad = vm::remoteGamepad,
        onToggleHaptics = vm::toggleRemoteHaptics,
        onScreenOff = vm::remoteScreenOff,
        onScreenOn = vm::remoteScreenOn,
        onRestart = vm::rebootAndCheck,
        onLaunchApp = vm::remoteLaunchApp,
        onSaveShortcuts = vm::setRemoteShortcuts,
    )
}

/** Stateless, previewable Remote screen with pinned D-pad/Touchpad/Pointer/Gamepad, keyboard & shortcuts. */
@Composable
fun RemoteContent(
    title: String,
    notice: String,
    remote: RemoteUi,
    onBack: () -> Unit = {},
    onMode: (RemoteMode) -> Unit = {},
    onKey: (Int) -> Unit = {},
    onText: (String) -> Unit = {},
    onMouse: (Int, Int, Int, Int) -> Unit = { _, _, _, _ -> },
    onGamepad: (Int, Int, Int, Int) -> Unit = { _, _, _, _ -> },
    onToggleHaptics: () -> Unit = {},
    onScreenOff: () -> Unit = {},
    onScreenOn: () -> Unit = {},
    onRestart: () -> Unit = {},
    onLaunchApp: (String) -> Unit = {},
    onSaveShortcuts: (List<String>) -> Unit = {},
) {
    val r = remote
    val haptic = LocalHapticFeedback.current
    var modeMenu by remember { mutableStateOf(false) }
    var moreMenu by remember { mutableStateOf(false) }
    var showKeyboard by rememberSaveable { mutableStateOf(false) }
    var showAllApps by remember { mutableStateOf(false) }
    var editShortcuts by remember { mutableStateOf(false) }
    var confirmRestart by remember { mutableStateOf(false) }
    var typed by remember { mutableStateOf("") }

    fun sendKey(code: Int) {
        if (r.haptics) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onKey(code)
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.Back, "Back") }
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
                                    onClick = { modeMenu = false; onMode(m) },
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
                                onClick = { moreMenu = false; onScreenOff() },
                            )
                            DropdownMenuItem(
                                text = { Text("Wake screen") },
                                leadingIcon = { Icon(Icons.Tv, null) },
                                onClick = { moreMenu = false; onScreenOn() },
                            )
                            DropdownMenuItem(
                                text = { Text("Restart TV") },
                                leadingIcon = { Icon(Icons.Power, null) },
                                onClick = { moreMenu = false; confirmRestart = true },
                            )
                            DropdownMenuItem(
                                text = { Text(if (r.haptics) "Key vibration: On" else "Key vibration: Off") },
                                leadingIcon = { Icon(Icons.Touch, null) },
                                onClick = { moreMenu = false; onToggleHaptics() },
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
            if (notice.isNotEmpty()) Notice(notice)

            Box(Modifier.weight(1f).fillMaxWidth()) {
                AnimatedContent(targetState = r.mode, label = "remote-mode") { mode ->
                    when (mode) {
                        RemoteMode.DPAD -> DpadControl(onKey = ::sendKey)
                        RemoteMode.TOUCHPAD -> TouchpadControl(onKey = ::sendKey)
                        RemoteMode.POINTER -> PointerControl(uhidError = r.uhidError, onMouse = onMouse)
                        RemoteMode.GAMEPAD -> GamepadControl(
                            uhidError = r.uhidError,
                            onGamepad = onGamepad,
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
                            if (typed.isNotEmpty()) { onText(typed); typed = "" }
                            sendKey(KeyCodes.ENTER)
                        }),
                        modifier = Modifier.weight(1f),
                    )
                    FilledTonalIconButton(onClick = { sendKey(KeyCodes.DEL) }) { Icon(Icons.Back, "Backspace") }
                    FilledTonalIconButton(onClick = {
                        if (typed.isNotEmpty()) { onText(typed); typed = "" }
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
                        onClick = { onLaunchApp(svc.pkg) },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        shapes = ButtonDefaults.shapes(),
                    ) { Text(svc.name, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
                }
                FilledTonalIconButton(onClick = { showAllApps = true }) { Icon(Icons.Apps, "Open any app") }
            }
        }
    }

    if (showAllApps) {
        RemoteAppLauncherDialog(
            apps = r.installedApps,
            appIcons = r.appIcons,
            onPick = { pkg -> showAllApps = false; onLaunchApp(pkg) },
            onDismiss = { showAllApps = false },
        )
    }

    if (editShortcuts) {
        ShortcutPickerDialog(
            current = r.shortcuts.map { it.pkg }.toSet(),
            installed = r.installedApps,
            onSave = { pkgs -> editShortcuts = false; onSaveShortcuts(pkgs) },
            onDismiss = { editShortcuts = false },
        )
    }

    if (confirmRestart) {
        AlertDialog(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).widthIn(max = 520.dp),
            properties = DialogProperties(usePlatformDefaultWidth = false),
            onDismissRequest = { confirmRestart = false },
            icon = { Icon(Icons.Power, null) },
            title = { Text("Restart TV?") },
            text = { Text("Reboots the TV and checks that its home screen comes back.") },
            confirmButton = {
                TextButton(onClick = { confirmRestart = false; onRestart() }, shapes = ButtonDefaults.shapes()) { Text("Restart") }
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
    appIcons: Map<String, ByteArray>,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var q by remember { mutableStateOf("") }
    val filtered = remember(apps, q) {
        val s = q.trim().lowercase()
        if (s.isEmpty()) apps else apps.filter { s in it.second.lowercase() || s in it.first.lowercase() }
    }
    val c = MaterialTheme.colorScheme
    AlertDialog(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).widthIn(max = 520.dp),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Apps, null) },
        title = { Text("Open an app on TV") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = q,
                    onValueChange = { q = it },
                    label = { Text("Search") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth(),
                )
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier.fillMaxWidth().heightIn(max = 340.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(filtered, key = { (pkg, _) -> pkg }) { (pkg, name) ->
                        val iconBytes = appIcons[pkg]
                        val bmp = remember(iconBytes) { iconBytes?.let { decodeImage(it, maxWidth = 96) } }
                        Surface(
                            onClick = { onPick(pkg) },
                            shape = RoundedCornerShape(16.dp),
                            color = c.surfaceContainerHigh,
                            tonalElevation = 1.dp,
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(c.primaryContainer.copy(alpha = 0.7f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (bmp != null) {
                                        Image(
                                            bitmap = bmp,
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    } else {
                                        Text(
                                            text = name.trim().firstOrNull()?.uppercase() ?: "?",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = c.onPrimaryContainer,
                                        )
                                    }
                                }
                                Text(
                                    text = name,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = c.onSurface,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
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
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).widthIn(max = 520.dp),
        properties = DialogProperties(usePlatformDefaultWidth = false),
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

@Preview(showBackground = true)
@Composable
fun RemoteDpadPreview() {
    TvFreedomTheme {
        RemoteContent(
            title = "Living Room TV",
            notice = "",
            remote = RemoteUi(mode = RemoteMode.DPAD, shortcuts = STREAMING_CATALOG.take(3), ready = true),
        )
    }
}

@Preview(showBackground = true)
@Composable
fun RemoteGamepadPreview() {
    TvFreedomTheme {
        RemoteContent(
            title = "Living Room TV",
            notice = "",
            remote = RemoteUi(mode = RemoteMode.GAMEPAD, shortcuts = STREAMING_CATALOG.take(3), ready = true),
        )
    }
}

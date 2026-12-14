@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.tvfreedom.store.SavedTv
import io.github.raghavsatyadev.tvfreedom.store.formatAge
import kotlinx.coroutines.delay
import io.github.raghavsatyadev.appkit.theme.ui.ExpressiveThemeToggleButton

/**
 * Multi-TV home: saved TVs on top with auto-reconnect, live Wi-Fi discovery refreshing every 10 s,
 * manual IP:port, Android 11+ wireless pairing, RSA fingerprint, and brand-specific setup steps.
 */
@Composable
fun ConnectScreen(vm: TvFreedomViewModel) {
    val s = vm.state
    var renaming by remember { mutableStateOf<SavedTv?>(null) }
    var forgetting by remember { mutableStateOf<SavedTv?>(null) }
    var showGuide by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (!s.searched && !s.busy) vm.discover()
        while (true) {
            delay(10_000)
            vm.quietDiscover()
        }
    }

    Page("Your TVs", s, actions = {
        ExpressiveThemeToggleButton(vm.themeMode, vm::pickThemeMode)
        IconButton(onClick = vm::discover, enabled = !s.busy) { Icon(Icons.Refresh, "Rescan") }
        IconButton(onClick = { vm.go(Screen.SETTINGS) }) { Icon(Icons.Settings, "Settings") }
    }) {
        if (s.savedTvs.isNotEmpty()) {
            item(key = "saved:label") { GroupLabel("Saved TVs") }
            s.savedTvs.forEachIndexed { i, saved ->
                item(key = "saved:${saved.id}") {
                    // The TV hub grows out of this row once connected, and shrinks back into it on disconnect.
                    val origin = ContainerOrigin(savedTvContainerKey(saved.id), ROW_CORNER)
                    SavedTvRow(
                        saved = saved,
                        index = i,
                        total = s.savedTvs.size,
                        enabled = !s.busy,
                        modifier = Modifier.containerSource(origin),
                        onConnect = { vm.openFrom(Screen.TV, origin) { connectSaved(saved) } },
                        onRename = { renaming = saved },
                        onForget = { forgetting = saved },
                    )
                }
            }
        }
        if (s.candidates.isNotEmpty()) {
            item(key = "wifi:label") { GroupLabel("On this Wi-Fi") }
            s.candidates.forEachIndexed { i, c ->
                item(key = "cand:${c.address}") {
                    SegmentedListItem(
                        onClick = { if (c.pairing) vm.showPair(c.address) else vm.connect(c.address) },
                        shapes = seg(i, s.candidates.size), colors = segColors(),
                        enabled = !s.busy,
                        leadingContent = { Icon(if (c.pairing) Icons.Link else Icons.Tv, null) },
                        trailingContent = { Icon(Icons.Next, null) },
                        supportingContent = {
                            Text(when {
                                c.pairing -> "Pair with a code"
                                c.why.startsWith("mDNS") -> "Wireless debugging"
                                else -> "Network debugging"
                            })
                        },
                    ) { Text(if (c.hostname.isNotEmpty()) "${c.hostname} (${c.address})" else c.address) }
                }
            }
        }
        if (s.searched && s.candidates.isEmpty() && s.savedTvs.isEmpty() && !s.busy) item(key = "empty") { NothingFound() }
        if (s.searched && !s.busy) item(key = "rescan") {
            TextButton(onClick = vm::discover, shapes = ButtonDefaults.shapes()) {
                Icon(Icons.Refresh, null, Modifier.padding(end = 8.dp))
                Text("Rescan now")
            }
        }
        item(key = "addr:label") { GroupLabel("Add by address") }
        item(key = "addr:field") { AddressField(vm) }
        if (s.showPair) item(key = "pair:card") { PairCard(vm) }
        else item(key = "pair:btn") {
            TextButton(onClick = { vm.showPair() }, enabled = !s.busy, shapes = ButtonDefaults.shapes()) {
                Icon(Icons.Link, null, Modifier.padding(end = 8.dp))
                Text("Pair with a code (Android 11+)")
            }
        }
        if (s.keyFingerprint.isNotEmpty()) item(key = "key:fp") { FingerprintCard(s.keyFingerprint) }
        item(key = "guide:toggle") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { showGuide = !showGuide }, shapes = ButtonDefaults.shapes()) {
                    Icon(Icons.Info, null, Modifier.padding(end = 8.dp))
                    Text(if (showGuide) "Hide TV setup guide" else "How to turn on debugging by brand")
                }
                AnimatedVisibility(showGuide) { BrandSetupGuide(s.keyFingerprint) }
            }
        }
    }

    renaming?.let { target ->
        RenameTvDialog(
            current = target.displayName,
            onSave = { name -> vm.renameSavedTv(target.id, name); renaming = null },
            onDismiss = { renaming = null },
        )
    }
    forgetting?.let { target ->
        ForgetTvDialog(
            name = target.displayName,
            onForget = { vm.forgetSavedTv(target.id); forgetting = null },
            onDismiss = { forgetting = null },
        )
    }
}

@Composable
private fun SavedTvRow(
    saved: SavedTv,
    index: Int,
    total: Int,
    enabled: Boolean,
    onConnect: () -> Unit,
    onRename: () -> Unit,
    onForget: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val age = formatAge(saved.lastSeenMs)
    val cacheNote = buildList {
        saved.cachedRamUsedMb?.let { u ->
            saved.cachedRamTotalMb?.let { t -> add("RAM $u/$t MB") } ?: add("RAM $u MB")
        }
        saved.cachedStorageTotalMb?.let { tot ->
            val used = saved.cachedStorageUsedMb ?: 0L
            val freeGb = ((tot - used).coerceAtLeast(0L) / 102.4).toInt() / 10.0
            add("$freeGb GB free")
        }
        if (age.isNotEmpty()) add("seen $age")
    }.joinToString(" · ")
    SegmentedListItem(
        onClick = onConnect,
        shapes = seg(index, total),
        modifier = modifier,
        colors = segColors(),
        enabled = enabled,
        leadingContent = { Icon(Icons.Tv, null) },
        supportingContent = {
            Column {
                Text(listOfNotNull(saved.address, saved.android.takeIf { it.isNotEmpty() }?.let { "Android $it" }).joinToString(" · "))
                if (cacheNote.isNotEmpty()) {
                    Text(cacheNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onRename, enabled = enabled) { Icon(Icons.Edit, "Rename TV") }
                IconButton(onClick = onForget, enabled = enabled) { Icon(Icons.Delete, "Forget TV") }
            }
        },
    ) { Text(saved.displayName) }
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
fun RenameTvDialog(current: String, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var name by remember(current) { mutableStateOf(current) }
    AlertDialog(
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

@Composable
private fun NothingFound() {
    Card(shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
        Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ShapeBadge(Icons.Tv, MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer, size = 76)
            Text("No TVs found", style = MaterialTheme.typography.headlineSmall)
            Text("Turn on network debugging on the TV. Keep both on the same Wi-Fi.",
                style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun AddressField(vm: TvFreedomViewModel) {
    val address = vm.typedAddress
    OutlinedTextField(address, { vm.typedAddress = it }, Modifier.fillMaxWidth(), singleLine = true,
        label = { Text("ip:port") }, placeholder = { Text("192.168.1.20:5555") },
        shape = MaterialTheme.shapes.extraLarge,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
        trailingIcon = {
            FilledIconButton(onClick = { vm.connect(address) }, enabled = !vm.state.busy && address.isNotBlank(),
                modifier = Modifier.padding(end = 4.dp)) { Icon(Icons.Next, "Connect") }
        })
}

@Composable
private fun PairCard(vm: TvFreedomViewModel) {
    val s = vm.state
    var address by remember(s.pairAddress) { mutableStateOf(s.pairAddress) }
    var code by remember { mutableStateOf("") }
    Card(shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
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
            MainAction("Pair and connect", Icons.Link, enabled = !s.busy && code.length == 6 && address.isNotBlank()) {
                vm.pair(address, code)
            }
            TextButton(onClick = vm::hidePair, enabled = !s.busy, shapes = ButtonDefaults.shapes()) { Text("Cancel") }
        }
    }
}

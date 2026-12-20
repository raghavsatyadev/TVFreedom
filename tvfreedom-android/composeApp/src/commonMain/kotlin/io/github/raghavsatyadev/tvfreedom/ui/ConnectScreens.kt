@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.components.OverflowMenu
import io.github.raghavsatyadev.appkit.components.OverflowMenuItem
import io.github.raghavsatyadev.appkit.theme.AppThemeMode
import io.github.raghavsatyadev.appkit.theme.ui.ExpressiveThemeToggleButton
import io.github.raghavsatyadev.tvfreedom.store.SavedTv
import io.github.raghavsatyadev.tvfreedom.store.formatAge
import io.github.raghavsatyadev.tvfreedom.tv.Candidate
import kotlinx.coroutines.delay

/** Thin stateful shell for the disconnected TVFreedom hero home screen. */
@Composable
fun ConnectScreen(vm: TvFreedomViewModel) {
    val s = vm.state
    var renaming by remember { mutableStateOf<SavedTv?>(null) }
    var forgetting by remember { mutableStateOf<SavedTv?>(null) }

    // Without network access Android answers every search with its own device picker, so only search
    // unasked once access is granted. Tapping Scan asks for access first.
    val localNetwork = rememberPermission(Permission.LOCAL_NETWORK) { vm.discover() }
    val canSearch = localNetwork.granted
    LaunchedEffect(canSearch) {
        if (!canSearch) return@LaunchedEffect
        if (!s.searched && !s.busy) vm.discover()
        while (true) {
            delay(10_000)
            vm.quietDiscover()
        }
    }

    ConnectHomeContent(
        state = s,
        themeMode = vm.themeMode,
        typedAddress = vm.typedAddress,
        onTypedAddressChange = { vm.typedAddress = it },
        onThemeModeChange = vm::pickThemeMode,
        onDiscover = { if (localNetwork.granted) vm.discover() else localNetwork.ask() },
        onSettings = { vm.go(Screen.SETTINGS) },
        onConnectSaved = { saved, origin -> vm.openFrom(Screen.TV, origin) { connectSaved(saved) } },
        onConnectCandidate = { c -> if (c.pairing) vm.showPair(c.address) else vm.connect(c.address) },
        onConnectAddress = vm::connect,
        onShowPair = vm::showPair,
        onHidePair = vm::hidePair,
        onPair = vm::pair,
        onRenameClick = { renaming = it },
        onForgetClick = { forgetting = it },
    )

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

/**
 * Stateless, de-convoluted Home screen when no TV is connected:
 * - Hero card with animated Phone ↔ Wi-Fi ↔ TV diagram and ONE clear primary CTA
 * - Compact saved/discovered TV list (only when present)
 * - Manual IP, Android 11+ pairing code, RSA fingerprint & brand guide tucked in a secondary sheet.
 */
@Composable
fun ConnectHomeContent(
    state: UiState,
    themeMode: AppThemeMode = AppThemeMode.DARK,
    typedAddress: String = "",
    onTypedAddressChange: (String) -> Unit = {},
    onThemeModeChange: (AppThemeMode) -> Unit = {},
    onDiscover: () -> Unit = {},
    onSettings: () -> Unit = {},
    onConnectSaved: (SavedTv, ContainerOrigin) -> Unit = { _, _ -> },
    onConnectCandidate: (Candidate) -> Unit = {},
    onConnectAddress: (String) -> Unit = {},
    onShowPair: (String) -> Unit = {},
    onHidePair: () -> Unit = {},
    onPair: (String, String) -> Unit = { _, _ -> },
    onRenameClick: (SavedTv) -> Unit = {},
    onForgetClick: (SavedTv) -> Unit = {},
) {
    var showAdvancedSheet by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(state.showPair) {
        if (state.showPair) showAdvancedSheet = true
    }

    val primarySaved = state.savedTvs.firstOrNull()
    val savedAddresses = remember(state.savedTvs) { state.savedTvs.mapTo(hashSetOf()) { it.address } }
    val foundCandidates = remember(state.candidates, savedAddresses) {
        state.candidates.filterNot { c -> !c.pairing && c.address in savedAddresses }
    }
    val primaryCandidate = foundCandidates.firstOrNull() ?: state.candidates.firstOrNull()

    Page(
        title = "TVFreedom",
        state = state,
        actions = {
            ExpressiveThemeToggleButton(mode = themeMode, onModeChange = onThemeModeChange)
            OverflowMenu(
                listOf(
                    OverflowMenuItem("Rescan", rememberVectorPainter(Icons.Refresh), enabled = !state.busy && !state.scanning, onClick = onDiscover),
                    OverflowMenuItem("Settings", rememberVectorPainter(Icons.Settings), onClick = onSettings),
                ),
            )
        },
    ) {
        // Hero card + ONE clear primary action
        item(key = "hero:disconnected") {
            Card(
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    TvRadarSweepOrb(
                        scanning = state.scanning,
                        candidateCount = state.candidates.size,
                        onScan = onDiscover,
                    )
                    Text(
                        text = "Connect your TV",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Then remove ads and bloatware, set a clean home screen, or pick packages yourself.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    when {
                        primarySaved != null -> {
                            val origin = ContainerOrigin(savedTvContainerKey(primarySaved.id), ROW_CORNER)
                            MainAction(
                                text = "Connect ${primarySaved.displayName}",
                                icon = Icons.Tv,
                                enabled = !state.busy,
                                onClick = { onConnectSaved(primarySaved, origin) },
                            )
                        }
                        primaryCandidate != null -> {
                            val label = primaryCandidate.hostname.ifBlank { primaryCandidate.address }
                            MainAction(
                                text = if (primaryCandidate.pairing) "Pair $label" else "Connect $label",
                                icon = if (primaryCandidate.pairing) Icons.Link else Icons.Tv,
                                enabled = !state.busy,
                                onClick = { onConnectCandidate(primaryCandidate) },
                            )
                        }
                        else -> {
                            MainAction(
                                text = "Scan Wi-Fi for TV",
                                icon = Icons.Search,
                                enabled = !state.busy,
                                onClick = onDiscover,
                            )
                        }
                    }
                }
            }
        }

        if (state.savedTvs.isNotEmpty()) {
            item(key = "saved:label") { GroupLabel("Saved TVs") }
            state.savedTvs.forEachIndexed { i, saved ->
                item(key = "saved:${saved.id}") {
                    val origin = ContainerOrigin(savedTvContainerKey(saved.id), ROW_CORNER)
                    SavedTvRow(
                        saved = saved,
                        index = i,
                        total = state.savedTvs.size,
                        enabled = !state.busy,
                        modifier = Modifier.containerSource(origin),
                        onConnect = { onConnectSaved(saved, origin) },
                        onRename = { onRenameClick(saved) },
                        onForget = { onForgetClick(saved) },
                    )
                }
            }
        }

        if (foundCandidates.isNotEmpty()) {
            item(key = "wifi:label") { GroupLabel("Found on this Wi-Fi") }
            foundCandidates.forEachIndexed { i, c ->
                item(key = "cand:${c.address}") {
                    SegmentedListItem(
                        onClick = { onConnectCandidate(c) },
                        shapes = seg(i, foundCandidates.size),
                        colors = segColors(),
                        enabled = !state.busy,
                        leadingContent = { Icon(if (c.pairing) Icons.Link else Icons.Tv, null) },
                        trailingContent = { Icon(Icons.Next, null) },
                        supportingContent = {
                            Text(when {
                                c.pairing -> "Pair with a 6-digit code"
                                c.why.startsWith("mDNS tls") -> "Wireless debugging"
                                else -> "Network debugging"
                            })
                        },
                    ) { Text(if (c.hostname.isNotEmpty()) "${c.hostname} (${c.address})" else c.address) }
                }
            }
        }

        // Secondary sheet trigger: Manual IP, Android 11+ pairing code, RSA fingerprint & brand guide
        item(key = "connect:more") {
            SegmentedListItem(
                onClick = { showAdvancedSheet = true },
                shapes = seg(0, 1),
                colors = segColors(),
                enabled = !state.busy,
                leadingContent = { Icon(Icons.Link, null) },
                trailingContent = { Icon(Icons.Next, null) },
                supportingContent = { Text("Enter IP:port, pair with 6-digit code, or view brand setup steps") },
            ) { Text("Manual IP, pairing & setup help") }
        }
    }

    if (showAdvancedSheet) {
        ConnectOptionsSheet(
            state = state,
            typedAddress = typedAddress,
            onTypedAddressChange = onTypedAddressChange,
            onConnectAddress = { addr ->
                showAdvancedSheet = false
                onConnectAddress(addr)
            },
            onShowPair = { onShowPair("") },
            onHidePair = onHidePair,
            onPair = { addr, code ->
                showAdvancedSheet = false
                onPair(addr, code)
            },
            onDismiss = {
                showAdvancedSheet = false
                if (state.showPair) onHidePair()
            },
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

@Preview(name = "Connect hero dark", showBackground = true)
@Composable
private fun ConnectHomeDarkPreview() {
    TvFreedomTheme(darkTheme = true) {
        ConnectHomeContent(
            state = UiState(searched = true),
            themeMode = AppThemeMode.DARK,
        )
    }
}

@Preview(name = "Connect hero light", showBackground = true)
@Composable
private fun ConnectHomeLightPreview() {
    TvFreedomTheme(darkTheme = false) {
        ConnectHomeContent(
            state = UiState(
                searched = true,
                candidates = listOf(Candidate(address = "192.168.1.108:5555", why = "mDNS", pairing = false, hostname = "MiBox-4")),
            ),
            themeMode = AppThemeMode.LIGHT,
        )
    }
}

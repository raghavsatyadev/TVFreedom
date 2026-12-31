package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.components.OverflowMenu
import io.github.raghavsatyadev.appkit.components.OverflowMenuItem
import io.github.raghavsatyadev.appkit.energy.AuroraShape
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergyIconButton
import io.github.raghavsatyadev.appkit.energy.EnergyThemeToggleButton
import io.github.raghavsatyadev.appkit.energy.GlassPanel
import io.github.raghavsatyadev.appkit.energy.aurora
import io.github.raghavsatyadev.appkit.theme.AppThemeMode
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
 * Stateless, de-convoluted Home screen when no TV is connected.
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

    val savedAddresses = remember(state.savedTvs) { state.savedTvs.mapTo(hashSetOf()) { it.address } }
    val foundCandidates = remember(state.candidates, savedAddresses) {
        state.candidates.filterNot { c -> !c.pairing && c.address in savedAddresses }
    }
    val heroHue = when {
        state.scanning -> EnergyHue.Cobalt
        foundCandidates.isNotEmpty() || state.savedTvs.isNotEmpty() -> EnergyHue.Emerald
        else -> EnergyHue.Violet
    }

    Page(
        title = "TVFreedom",
        state = state,
        stageHue = heroHue,
        actions = {
            EnergyThemeToggleButton(
                mode = themeMode,
                onModeChange = onThemeModeChange,
                toLightLabel = "Switch to light theme",
                toDarkLabel = "Switch to dark theme",
            )
            OverflowMenu(
                listOf(
                    OverflowMenuItem("Rescan", rememberVectorPainter(Icons.Refresh), enabled = !state.busy && !state.scanning, onClick = onDiscover),
                    OverflowMenuItem("Settings", rememberVectorPainter(Icons.Settings), onClick = onSettings),
                ),
            )
        },
    ) {
        item(key = "hero:disconnected") {
            val auroraTime = remember { mutableFloatStateOf(0f) }
            GlassPanel(
                modifier = Modifier
                    .fillMaxWidth()
                    .aurora(hue = { heroHue }, shape = AuroraShape.HALO, time = auroraTime),
                hue = heroHue,
                glow = { if (state.scanning) 0.60f else 0.32f },
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 26.dp, horizontal = 20.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    TvRadarSweepOrb(
                        scanning = state.scanning,
                        candidateCount = state.candidates.size,
                        onScan = onDiscover,
                    )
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
            item(key = "wifi:label") { GroupLabel("Found on this Wi-Fi", hue = EnergyHue.Cobalt) }
            foundCandidates.forEachIndexed { i, c ->
                item(key = "cand:${c.address}") {
                    TvGlassRow(
                        index = i,
                        count = foundCandidates.size,
                        onClick = { onConnectCandidate(c) },
                        enabled = !state.busy,
                        hue = if (c.pairing) EnergyHue.Gold else EnergyHue.Cobalt,
                        glow = 0.28f,
                        leadingContent = { Icon(if (c.pairing) Icons.Link else Icons.Tv, null) },
                        trailingContent = { Icon(Icons.Next, null) },
                        supportingContent = {
                            Text(
                                when {
                                    c.pairing -> "Pair with a 6-digit code"
                                    c.why.startsWith("mDNS tls") -> "Wireless debugging"
                                    else -> "Network debugging"
                                },
                            )
                        },
                    ) { Text(if (c.hostname.isNotEmpty()) "${c.hostname} (${c.address})" else c.address) }
                }
            }
        }

        item(key = "connect:more") {
            TvGlassRow(
                index = 0,
                count = 1,
                onClick = { showAdvancedSheet = true },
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
    TvGlassRow(
        index = index,
        count = total,
        modifier = modifier,
        onClick = onConnect,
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
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                EnergyIconButton(onClick = onRename, enabled = enabled) { Icon(Icons.Edit, "Rename TV") }
                EnergyIconButton(onClick = onForget, enabled = enabled) { Icon(Icons.Delete, "Forget TV") }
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

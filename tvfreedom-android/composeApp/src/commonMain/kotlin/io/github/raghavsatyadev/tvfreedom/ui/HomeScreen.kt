package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.energy.EnergyGhostButton
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergyIconButton
import io.github.raghavsatyadev.appkit.energy.EnergyTextField
import io.github.raghavsatyadev.appkit.energy.GlassPanel
import io.github.raghavsatyadev.tvfreedom.flow.HomeDraft
import io.github.raghavsatyadev.tvfreedom.tv.HomeOps
import io.github.raghavsatyadev.tvfreedom.tv.LauncherConfig
import kotlinx.coroutines.launch

/**
 * Settings for plan phases 4 and 5: favourites in order, tiles per row, the screensaver's weather and calendars.
 */
@Composable
fun HomeScreen(vm: TvFreedomViewModel) {
    HomeScreenContent(
        state = vm.state,
        onBack = { vm.go(Screen.PLAN) },
        onLocate = vm::phonePlace,
        brandSlot = { BrandCard(vm) },
        onSave = vm::saveHome,
    )
}

/** Stateless, previewable Home screen settings page. */
@Composable
fun HomeScreenContent(
    state: UiState,
    onBack: () -> Unit = {},
    autoLocate: Boolean = true,
    onLocate: suspend () -> Place? = { null },
    brandSlot: @Composable () -> Unit = {},
    onSave: (LauncherConfig, Boolean, Boolean) -> Unit = { _, _, _ -> },
) {
    val draft = state.homeDraft
    Page("Home screen settings", state, onBack = onBack) {
        if (draft != null) {
            item(key = "form:${draft.hashCode()}") {
                HomeForm(
                    state = state,
                    draft = draft,
                    autoLocate = autoLocate,
                    onLocate = onLocate,
                    brandSlot = brandSlot,
                    onSave = onSave,
                )
            }
        }
    }
}

@Composable
private fun HomeForm(
    state: UiState,
    draft: HomeDraft,
    autoLocate: Boolean,
    onLocate: suspend () -> Place?,
    brandSlot: @Composable () -> Unit,
    onSave: (LauncherConfig, Boolean, Boolean) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val c = state.homeConfig ?: draft.config
    val favourites = remember { mutableStateListOf<String>().apply { addAll(c.favourites) } }
    var columns by remember { mutableStateOf(c.columns) }
    var place by remember { mutableStateOf(c.place) }
    var lat by remember { mutableStateOf(c.latitude) }
    var lon by remember { mutableStateOf(c.longitude) }
    var calendars by remember { mutableStateOf(c.calendars) }
    var black by remember { mutableStateOf(c.trueBlack) }
    var watching by remember { mutableStateOf(c.continueWatching) }
    var stopMiTvPlus by remember { mutableStateOf(state.stopMiTvPlusBg) }
    var locating by remember { mutableStateOf("") }
    val old = draft.olderLauncher

    fun locate() = scope.launch {
        locating = "Finding this phone's town…"
        val p = onLocate()
        locating = if (p == null) "This phone couldn't tell where it is. Type the town and its coordinates." else ""
        if (p != null) { place = p.name.ifEmpty { place }; lat = p.latitude; lon = p.longitude }
    }
    val permission = if (autoLocate) rememberPermission(Permission.LOCATION) { if (it) locate() } else null
    LaunchedEffect(autoLocate) {
        if (autoLocate && lat.isEmpty() && permission != null) {
            if (permission.granted) locate() else permission.ask()
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            "A simple home screen with your favourite apps first, and a clock screensaver with the weather and " +
                "holidays. Restore brings the old home screen back.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        GroupLabel("Favourites, in order")
        if (old) Text(
            "The home screen on the TV is an older version, so TVFreedom can't read its favourites. Leave this " +
                "list as it is to keep them, or change it to replace them.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (favourites.isEmpty()) Text("No favourites: every app shows in one grid.", style = MaterialTheme.typography.bodyMedium)
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            favourites.forEachIndexed { i, pkg ->
                TvGlassRow(
                    index = i,
                    count = favourites.size,
                    leadingContent = { Text("${i + 1}", style = MaterialTheme.typography.titleMedium) },
                    supportingContent = { Text(pkg, style = MaterialTheme.typography.bodySmall) },
                    trailingContent = {
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            EnergyIconButton(onClick = { favourites.add(i - 1, favourites.removeAt(i)) }, enabled = i > 0) { Icon(Icons.Up, "Move up") }
                            EnergyIconButton(onClick = { favourites.add(i + 1, favourites.removeAt(i)) }, enabled = i < favourites.size - 1) {
                                Icon(Icons.Expand, "Move down")
                            }
                            EnergyIconButton(onClick = { favourites.removeAt(i) }) { Icon(Icons.Close, "Remove") }
                        }
                    },
                ) { Text(appName(pkg)) }
            }
        }
        val others = draft.apps.filter { it !in favourites }.sortedBy { appName(it).lowercase() }
        if (others.isNotEmpty()) {
            GroupLabel("Add a favourite")
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                others.forEachIndexed { i, pkg ->
                    TvGlassRow(
                        index = i,
                        count = others.size,
                        onClick = { favourites.add(pkg) },
                        supportingContent = { Text(pkg, style = MaterialTheme.typography.bodySmall) },
                        trailingContent = { Icon(Icons.Add, "Add") },
                    ) { Text(appName(pkg)) }
                }
            }
        }

        GroupLabel("Tiles per row")
        TvGlassRow(
            index = 0,
            count = 1,
            supportingContent = { Text(if (draft.reported) "What the TV uses now" else "Fits this TV's screen") },
            trailingContent = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    EnergyGhostButton(onClick = { columns-- }, enabled = columns > 3) { Text("−", style = MaterialTheme.typography.titleLarge) }
                    EnergyGhostButton(onClick = { columns++ }, enabled = columns < 6) { Text("+", style = MaterialTheme.typography.titleLarge) }
                }
            },
        ) { Text("$columns per row") }

        GroupLabel("Extras, off unless you turn them on")
        if (draft.wifiOwnedBySetupWraith) {
            GlassPanel(modifier = Modifier.fillMaxWidth(), hue = EnergyHue.Gold, glow = { 0.35f }) {
                Text(
                    "Your TV's Wi-Fi was set up by Setup Wizard. TVFreedom is keeping it enabled so Wi-Fi stays connected — use Safe Home Redirect in Tweaks if the stock Home returns.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(14.dp),
                )
            }
        }
        val hasMiTvPlus = draft.miTvPlusBgMode != null
        val miTvAlreadyOff = draft.miTvPlusBgMode == "ignore"
        val extraCount = if (hasMiTvPlus) 3 else 2
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            TvToggleRow(
                index = 0,
                count = extraCount,
                checked = black,
                onCheckedChange = { black = it },
                supportingContent = { Text("Best on OLED TVs. App colours still show on the tiles.") },
            ) { Text("Pure black background") }
            TvToggleRow(
                index = 1,
                count = extraCount,
                checked = watching,
                onCheckedChange = { watching = it },
                supportingContent = { Text("A row of shows you started, from apps that share them with the TV.") },
            ) { Text("Continue watching") }
            if (hasMiTvPlus) {
                TvToggleRow(
                    index = 2,
                    count = extraCount,
                    checked = stopMiTvPlus || miTvAlreadyOff,
                    onCheckedChange = { stopMiTvPlus = it },
                    enabled = !miTvAlreadyOff,
                    supportingContent = {
                        Text(if (miTvAlreadyOff) "Already stopped in the background." else "Keeps Mi TV+ usable, but stops it running after you press Home. Restore puts it back.")
                    },
                ) { Text("Stop Mi TV+ in background") }
            }
        }

        GroupLabel("Screensaver")
        GlassPanel(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Weather for", style = MaterialTheme.typography.titleSmall)
                EnergyTextField(value = place, onValueChange = { place = it }, modifier = Modifier.fillMaxWidth(), label = "Town", singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val decimal = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                    EnergyTextField(
                        value = lat,
                        onValueChange = { lat = it },
                        modifier = Modifier.weight(1f),
                        label = "Latitude",
                        singleLine = true,
                        keyboardOptions = decimal,
                    )
                    EnergyTextField(
                        value = lon,
                        onValueChange = { lon = it },
                        modifier = Modifier.weight(1f),
                        label = "Longitude",
                        singleLine = true,
                        keyboardOptions = decimal,
                    )
                }
                if (locating.isNotEmpty()) Text(
                    locating,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                SecondAction("Use this phone's location", Icons.Place) {
                    if (permission == null || permission.granted) locate() else permission.ask()
                }
                EnergyTextField(
                    value = calendars,
                    onValueChange = { calendars = it },
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    label = "Calendars to show",
                    supportingText = (if (old) "TVFreedom can't read the ones the TV shows now: type them again. " else "") +
                        "Names as synced on the TV, separated by |. For example: Holidays in India",
                )
            }
        }

        GroupLabel("Company branding")
        brandSlot()

        MainAction("Use these settings", Icons.Done) {
            onSave(
                c.copy(
                    favourites = favourites.toList(),
                    columns = columns,
                    place = place.trim(),
                    latitude = lat.trim(),
                    longitude = lon.trim(),
                    calendars = calendars.trim(),
                    trueBlack = black,
                    continueWatching = watching,
                ),
                draft.installed != null && favourites.toList() == draft.config.favourites,
                stopMiTvPlus && !miTvAlreadyOff,
            )
        }
    }
}

/** A readable name for a TV app from its package (adb can't read app labels). */
fun appName(pkg: String): String = KNOWN_APPS[pkg] ?: pkg.split('.')
    .lastOrNull { it.lowercase() !in GENERIC && it.length > 2 }?.replaceFirstChar { it.uppercase() } ?: pkg

private val GENERIC = setOf("com", "org", "android", "androidtv", "tv", "app", "apps", "google", "livingroom", "leanback", "atv")

private val KNOWN_APPS = mapOf(
    "com.netflix.ninja" to "Netflix",
    "com.amazon.amazonvideo.livingroom" to "Prime Video",
    "in.startv.hotstar" to "JioHotstar",
    "com.mitv.tvhome.mitvplus" to "Mi TV+",
    "com.google.android.youtube.tv" to "YouTube",
    "com.google.android.youtube.tvmusic" to "YouTube Music",
    "org.jellyfin.androidtv" to "Jellyfin",
    "com.plexapp.android" to "Plex",
    "com.android.vending" to "Play Store",
    "com.spotify.tv.android" to "Spotify",
    "com.disney.disneyplus" to "Disney+",
    "com.google.android.apps.tv.launcherx" to "Google TV",
    "org.smarttube.stable" to "SmartTube",
    "org.smarttube.beta" to "SmartTube",
    "com.liskovsoft.smarttubetv" to "SmartTube",
    "com.liskovsoft.smarttubetv.beta" to "SmartTube",
    "com.sonyliv" to "Sony LIV",
    "com.jio.media.stb.ondemand" to "JioCinema",
    "com.zee5.androidtv" to "ZEE5",
    HomeOps.LAUNCHER to "TVFreedom home",
)

@Composable
private fun HomeScreenPreviewSample(darkTheme: Boolean) {
    val draft = HomeDraft(
        apps = PREVIEW_APPS,
        config = LauncherConfig(
            favourites = listOf("com.netflix.ninja", "com.google.android.youtube.tv"),
            columns = 4,
            place = "Bengaluru",
            latitude = "12.97",
            longitude = "77.59",
        ),
        homeOff = emptyList(),
        dreamOff = emptyList(),
        oldScreensaver = HomeOps.CLOCK_DREAM,
        installed = 45L,
        bundled = 45L,
        fromLists = true,
        reported = true,
        currentHome = HomeOps.LAUNCHER,
    )
    TvFreedomTheme(darkTheme = darkTheme) {
        HomeScreenContent(
            state = UiState(info = PREVIEW_INFO, homeDraft = draft, homeConfig = draft.config),
            autoLocate = false,
        )
    }
}

@Preview(name = "Home settings dark", showBackground = true)
@Composable
private fun HomeScreenDarkPreview() {
    HomeScreenPreviewSample(darkTheme = true)
}

@Preview(name = "Home settings light", showBackground = true)
@Composable
private fun HomeScreenLightPreview() {
    HomeScreenPreviewSample(darkTheme = false)
}

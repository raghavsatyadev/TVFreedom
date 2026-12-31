package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.energy.EnergyChip
import io.github.raghavsatyadev.appkit.energy.EnergyGhostButton
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergyIconButton
import io.github.raghavsatyadev.appkit.energy.EnergyOpenRing
import io.github.raghavsatyadev.appkit.energy.EnergyTextField
import io.github.raghavsatyadev.appkit.energy.isDarkEnergy
import io.github.raghavsatyadev.appkit.motion.FlyToTargetHost
import io.github.raghavsatyadev.appkit.motion.flySource
import io.github.raghavsatyadev.appkit.motion.flyTarget
import io.github.raghavsatyadev.appkit.motion.rememberFlyToTargetState
import io.github.raghavsatyadev.tvfreedom.core.Text as CoreText
import io.github.raghavsatyadev.tvfreedom.store.formatAge
import io.github.raghavsatyadev.tvfreedom.tv.TvApp

private const val OFF_COUNTER_KEY = "apps:off_counter"
private const val ACTIVE_LIST_KEY = "apps:active_list"
private const val APP_FLIGHT_MS = 500

private fun appSourceKey(pkg: String): String = "apps:row:$pkg"

private val FilterDisplayOrder =
    listOf(
        AppFilter.ALL,
        AppFilter.DISABLED,
        AppFilter.RUNNING,
        AppFilter.USER,
        AppFilter.SYSTEM,
    )

/** Stateful shell for App manager + APK / split / bundle sideloader + TV app store launcher. */
@Composable
fun AppsScreen(vm: TvFreedomViewModel) {
    val pickApk = rememberApkPicker(vm::onApkPicked)
    var hideCritical by rememberSaveable { mutableStateOf(vm.settings.hideCriticalSystemPackages) }
    AppsContent(
        state = vm.state,
        hideCritical = hideCritical,
        onToggleHideCritical = {
            hideCritical = it
            vm.settings.hideCriticalSystemPackages = it
        },
        onBack = { vm.go(Screen.TV) },
        onPickApk = pickApk,
        onOpenStore = { vm.openTvStore() },
        onRefresh = vm::refreshApps,
        onFilter = vm::setAppFilter,
        onOpenApp = vm::openTvApp,
        onStopApp = vm::stopTvApp,
        onToggleEnable = vm::toggleTvAppEnabled,
        onUninstall = vm::uninstallTvApp,
        onConfirmInstall = vm::confirmPendingInstall,
        onCancelInstall = vm::cancelPendingInstall,
    )
}

/** Stateless, previewable Apps & Sideloader screen. */
@Composable
fun AppsContent(
    state: UiState,
    hideCritical: Boolean = true,
    onToggleHideCritical: (Boolean) -> Unit = {},
    onBack: () -> Unit = {},
    onPickApk: () -> Unit = {},
    onOpenStore: () -> Unit = {},
    onRefresh: () -> Unit = {},
    onFilter: (AppFilter) -> Unit = {},
    onOpenApp: (TvApp) -> Unit = {},
    onStopApp: (TvApp) -> Unit = {},
    onToggleEnable: (TvApp) -> Unit = {},
    onUninstall: (TvApp) -> Unit = {},
    onConfirmInstall: () -> Unit = {},
    onCancelInstall: () -> Unit = {},
) {
    val a = state.apps
    var query by rememberSaveable { mutableStateOf("") }
    var expandedPkg by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmToggle by remember { mutableStateOf<TvApp?>(null) }
    var confirmUninstall by remember { mutableStateOf<TvApp?>(null) }

    val flyState = rememberFlyToTargetState()
    val pendingOrigins = remember { mutableStateMapOf<String, Offset>() }
    val realOffCount =
        remember(a.apps, hideCritical) {
            a.apps.count { it.isDisabled && (!hideCritical || !it.isProtected) }
        }
    var displayedOffCount by remember { mutableIntStateOf(realOffCount) }
    var pendingLandings by remember { mutableIntStateOf(0) }
    var lastHandledEventId by remember { mutableLongStateOf(a.lastToggleEvent?.id ?: 0L) }
    val latestOffCount by rememberUpdatedState(realOffCount)

    LaunchedEffect(realOffCount, pendingLandings) {
        if (pendingLandings == 0 && (a.lastToggleEvent?.id ?: 0L) <= lastHandledEventId) {
            displayedOffCount = realOffCount
        }
    }

    LaunchedEffect(a.lastToggleEvent?.id) {
        val event = a.lastToggleEvent ?: return@LaunchedEffect
        if (event.id <= lastHandledEventId) return@LaunchedEffect
        lastHandledEventId = event.id
        val capturedOrigin = pendingOrigins.remove(event.pkg)
        val iconPng = a.apps.firstOrNull { it.pkg == event.pkg }?.iconPng
        val rowKey = appSourceKey(event.pkg)
        val sourceCenter =
            when {
                event.disabled -> flyState.sourceBounds(rowKey)?.center ?: capturedOrigin
                a.filter == AppFilter.DISABLED ->
                    flyState.sourceBounds(rowKey)?.center
                        ?: capturedOrigin
                        ?: flyState.sourceBounds(OFF_COUNTER_KEY)?.center
                else -> flyState.sourceBounds(OFF_COUNTER_KEY)?.center ?: capturedOrigin
            }
        val targetKey =
            when {
                event.disabled -> OFF_COUNTER_KEY
                a.filter != AppFilter.DISABLED && flyState.targetBounds(rowKey) != null -> rowKey
                else -> ACTIVE_LIST_KEY
            }
        if (sourceCenter != null) {
            pendingLandings += 1
            flyState.launchFrom(
                sourceInRoot = sourceCenter,
                targetKey = targetKey,
                maxDurationMillis = APP_FLIGHT_MS,
                onLand = {
                    pendingLandings = (pendingLandings - 1).coerceAtLeast(0)
                    if (pendingLandings == 0) displayedOffCount = latestOffCount
                },
            ) {
                AppFlightBadge(label = event.label, iconPng = iconPng, disabled = event.disabled)
            }
        } else if (pendingLandings == 0) {
            displayedOffCount = latestOffCount
        }
    }

    val filtered =
        remember(a.apps, a.filter, query, hideCritical) {
            val q = query.trim().lowercase()
            a.apps.filter { app ->
                if (hideCritical && app.isProtected) return@filter false
                val matchesFilter =
                    when (a.filter) {
                        AppFilter.ALL -> true
                        AppFilter.USER -> app.isUser
                        AppFilter.RUNNING -> app.isRunning
                        AppFilter.DISABLED -> app.isDisabled
                        AppFilter.SYSTEM -> !app.isUser
                    }
                matchesFilter && (q.isEmpty() || q in app.label.lowercase() || q in app.pkg.lowercase())
            }
        }

    val age = formatAge(a.lastSeenMs)
    val sub =
        when {
            a.apps.isNotEmpty() && age.isNotEmpty() -> "${CoreText.count(a.apps.size, "app")} · last seen $age"
            a.apps.isNotEmpty() -> "${CoreText.count(a.apps.size, "app")} on TV"
            else -> state.savedTv?.displayName
        }

    FlyToTargetHost(state = flyState) {
        Page(
            title = "Apps",
            state = state,
            subtitle = sub,
            onBack = onBack,
            actions = {
                EnergyIconButton(onClick = onOpenStore, enabled = !state.busy) {
                    Icon(Icons.Store, "Open TV Store")
                }
                EnergyIconButton(onClick = onRefresh, enabled = !state.busy && !a.loading) {
                    Icon(Icons.Refresh, "Refresh apps")
                }
            },
            fab = Fab("Install APK", Icons.Add, onPickApk),
            pinnedHeader = {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterDisplayOrder.forEach { f ->
                        when (f) {
                            AppFilter.DISABLED ->
                                OffFilterChip(
                                    selected = a.filter == f,
                                    count = displayedOffCount,
                                    onClick = { onFilter(f) },
                                    modifier = Modifier
                                        .flyTarget(OFF_COUNTER_KEY, pulseScale = 0.08f)
                                        .flySource(OFF_COUNTER_KEY),
                                )
                            AppFilter.ALL ->
                                EnergyChip(
                                    selected = a.filter == f,
                                    onClick = { onFilter(f) },
                                    label = { Text(f.label) },
                                    modifier = Modifier.flyTarget(ACTIVE_LIST_KEY, pulseScale = 0.06f),
                                )
                            else ->
                                EnergyChip(
                                    selected = a.filter == f,
                                    onClick = { onFilter(f) },
                                    label = { Text(f.label) },
                                )
                        }
                    }
                    EnergyChip(
                        selected = hideCritical,
                        onClick = { onToggleHideCritical(!hideCritical) },
                        label = { Text("Hide critical") },
                        leadingIcon = { Icon(Icons.Shield, null, Modifier.size(16.dp)) },
                    )
                }
            },
        ) {
            item(key = "quick") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SecondAction(
                        "Install APK / Bundle",
                        Icons.Upload,
                        enabled = !state.busy,
                        modifier = Modifier.weight(1f),
                        onClick = onPickApk,
                    )
                    SecondAction("TV Store", Icons.Store, enabled = !state.busy, onClick = onOpenStore)
                }
            }
            item(key = "search") {
                EnergyTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = "Search apps",
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (a.loading && a.apps.isEmpty()) {
                item(key = "loading") {
                    Column(
                        Modifier.fillMaxWidth().padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        EnergyOpenRing()
                        Text(
                            "Reading app names and icons from TV…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else if (filtered.isEmpty()) {
                item(key = "empty") {
                    AppsEmptyState(
                        filter = a.filter,
                        query = query,
                        onReset = {
                            if (query.isNotBlank()) query = "" else onFilter(AppFilter.ALL)
                        },
                    )
                }
            }
            filtered.forEachIndexed { i, app ->
                item(key = "app:${app.pkg}") {
                    val key = appSourceKey(app.pkg)
                    TvAppRow(
                        app = app,
                        index = i,
                        total = filtered.size,
                        expanded = expandedPkg == app.pkg,
                        busy = state.busy,
                        modifier = Modifier.flySource(key).flyTarget(key, pulseScale = 0.03f),
                        onToggleExpand = { expandedPkg = if (expandedPkg == app.pkg) null else app.pkg },
                        onOpen = { onOpenApp(app) },
                        onStop = { onStopApp(app) },
                        onToggleEnable = { confirmToggle = app },
                        onUninstall = { confirmUninstall = app },
                    )
                }
            }
        }
    }

    confirmToggle?.let { app ->
        AppToggleConfirmDialog(
            app = app,
            onConfirm = {
                flyState.sourceBounds(appSourceKey(app.pkg))?.center?.let { pendingOrigins[app.pkg] = it }
                confirmToggle = null
                onToggleEnable(app)
            },
            onDismiss = { confirmToggle = null },
        )
    }

    confirmUninstall?.let { app ->
        AppUninstallConfirmDialog(
            app = app,
            onConfirm = {
                confirmUninstall = null
                onUninstall(app)
            },
            onDismiss = { confirmUninstall = null },
        )
    }

    a.pendingInstall?.let { pending ->
        InstallInspectDialog(
            pending = pending,
            progress = a.installProgress,
            busy = state.busy,
            onInstall = onConfirmInstall,
            onDismiss = onCancelInstall,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TvAppRow(
    app: TvApp,
    index: Int,
    total: Int,
    expanded: Boolean,
    busy: Boolean,
    modifier: Modifier = Modifier,
    onToggleExpand: () -> Unit,
    onOpen: () -> Unit,
    onStop: () -> Unit,
    onToggleEnable: () -> Unit,
    onUninstall: () -> Unit,
) {
    val bmp = remember(app.iconPng) { app.iconPng?.let { decodeImage(it, 96) } }
    val status =
        listOfNotNull(
            "Running".takeIf { app.isRunning },
            "Off".takeIf { app.isDisabled },
            "Your app".takeIf { app.isUser },
            "Protected".takeIf { app.isProtected },
        ).joinToString(" · ")
    val emeraldInk = if (isDarkEnergy) EnergyHue.Emerald.darkInk else EnergyHue.Emerald.ink
    val goldInk = if (isDarkEnergy) EnergyHue.Gold.darkInk else EnergyHue.Gold.ink
    val statusColor = if (app.isRunning) emeraldInk else MaterialTheme.colorScheme.onSurfaceVariant

    TvGlassRow(
        index = index,
        count = total,
        onClick = onToggleExpand,
        modifier = modifier,
        leadingContent = {
            if (bmp != null) {
                Image(bmp, null, Modifier.size(36.dp).clip(RoundedCornerShape(8.dp)))
            } else {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Apps,
                        null,
                        Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        supportingContent = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val badgeKind = when {
                        app.isProtected -> PackageSafetyKind.BLOCKED
                        app.breakageWarning != null -> PackageSafetyKind.CAUTION
                        else -> PackageSafetyKind.SAFE
                    }
                    val badgeLabel = when {
                        app.isProtected -> "Blocked"
                        app.breakageWarning != null -> "Caution"
                        else -> "Safe"
                    }
                    PackageSafetyBadge(kind = badgeKind, label = badgeLabel)
                    Text(
                        app.pkg,
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (status.isNotEmpty()) {
                    Text(status, style = MaterialTheme.typography.bodySmall, color = statusColor)
                }
                if (app.breakageWarning != null && expanded) {
                    Text(app.breakageWarning, color = goldInk, style = MaterialTheme.typography.bodySmall)
                }
                AnimatedVisibility(expanded) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(top = 6.dp),
                    ) {
                        if (!app.isDisabled) {
                            EnergyGhostButton(onClick = onOpen, enabled = !busy) {
                                Icon(Icons.Play, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Open")
                            }
                            if (!app.isProtected && app.isRunning) {
                                EnergyGhostButton(onClick = onStop, enabled = !busy, hue = EnergyHue.Gold) {
                                    Icon(Icons.Stop, null, Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Force stop")
                                }
                            }
                        }
                        if (!app.isProtected) {
                            EnergyGhostButton(onClick = onToggleEnable, enabled = !busy) {
                                Icon(if (app.isDisabled) Icons.Done else Icons.Block, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (app.isDisabled) "Turn on" else "Turn off")
                            }
                        }
                        if (app.isUser && !app.isProtected) {
                            EnergyGhostButton(onClick = onUninstall, enabled = !busy, hue = EnergyHue.Coral) {
                                Icon(Icons.Delete, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Uninstall")
                            }
                        }
                    }
                }
            }
        },
    ) {
        Text(app.label)
    }
}

private val AppsScreenPreviewList =
    listOf(
        TvApp("org.smarttube.stable", "SmartTube", isUser = true, isDisabled = false, isRunning = true, guardReason = "", breakageWarning = null),
        TvApp("com.netflix.ninja", "Netflix", isUser = false, isDisabled = false, isRunning = false, guardReason = "", breakageWarning = null),
        TvApp("com.mitv.tvhome.mitvplus", "Mi TV+", isUser = false, isDisabled = true, isRunning = false, guardReason = "", breakageWarning = null),
        TvApp("com.google.android.katniss", "Google Assistant", isUser = false, isDisabled = false, isRunning = true, guardReason = "voice", breakageWarning = "Stops voice search from the remote."),
    )

@Preview(name = "Apps dark", showBackground = true)
@Composable
fun AppsPreview() {
    TvFreedomTheme(darkTheme = true) {
        AppsContent(state = UiState(info = PREVIEW_INFO, apps = AppsUi(apps = AppsScreenPreviewList)))
    }
}

@Preview(name = "Apps light", showBackground = true)
@Composable
private fun AppsLightPreview() {
    TvFreedomTheme(darkTheme = false) {
        AppsContent(state = UiState(info = PREVIEW_INFO, apps = AppsUi(apps = AppsScreenPreviewList)))
    }
}

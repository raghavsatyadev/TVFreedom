package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewModelScope
import io.github.raghavsatyadev.appkit.energy.EnergyGhostButton
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergyIconButton
import io.github.raghavsatyadev.appkit.energy.GlassPanel
import io.github.raghavsatyadev.appkit.energy.isDarkEnergy
import io.github.raghavsatyadev.tvfreedom.store.ReleaseInfo
import io.github.raghavsatyadev.tvfreedom.store.UpdateCheck
import io.github.raghavsatyadev.tvfreedom.tv.AccessOps
import io.github.raghavsatyadev.tvfreedom.tv.AccessReport
import kotlin.time.Clock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ShellUi(val entries: List<ShellEntry> = emptyList())

data class AccessUi(val report: AccessReport = AccessReport(), val loading: Boolean = false)

data class UpdatesUi(
    val releases: List<ReleaseInfo> = emptyList(),
    val latestNew: ReleaseInfo? = null,
    val checking: Boolean = false,
)

// Shell, Who Has Access, Update Check, and Changelog ViewModel actions.

fun TvFreedomViewModel.tellNotice(msg: String) = tellOk(msg)

fun TvFreedomViewModel.openShell() = update { copy(screen = Screen.SHELL, notice = null) }

fun TvFreedomViewModel.clearShell() = update { copy(shell = ShellUi()) }

fun TvFreedomViewModel.runShellCommand(cmd: String) =
    job("Running command") {
        val t = ensureConnected() ?: return@job tell("Lost connection to the TV.")
        val out = withContext(Dispatchers.IO) { t.sh(cmd) }
        val entry = ShellEntry(Clock.System.now().toEpochMilliseconds(), cmd, out)
        update { copy(shell = shell.copy(entries = (shell.entries + entry).takeLast(100))) }
    }

fun TvFreedomViewModel.openAccess() {
    update { copy(screen = Screen.ACCESS, notice = null) }
    refreshAccess()
}

fun TvFreedomViewModel.refreshAccess() {
    update { copy(access = access.copy(loading = true)) }
    viewModelScope.launch {
        try {
            val t = ensureConnected() ?: return@launch tell("Lost connection to the TV.")
            val known =
                settings.knownClients.split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet()
            val report =
                withContext(Dispatchers.IO) {
                    AccessOps(t).inspect(link.localIp(), link.keyBase64(), link.keyFingerprint(), known)
                }
            update { copy(access = access.copy(report = report)) }
        } catch (e: Exception) {
            tell("Could not check ADB access: ${e.message}")
        } finally {
            update { copy(access = access.copy(loading = false)) }
        }
    }
}

fun TvFreedomViewModel.toggleKnownClient(ip: String) {
    val cur =
        settings.knownClients.split(',').map { it.trim() }.filter { it.isNotEmpty() }.toMutableSet()
    if (ip in cur) cur.remove(ip) else cur.add(ip)
    settings.knownClients = cur.joinToString(",")
    refreshAccess()
}

fun TvFreedomViewModel.revokeOtherAdbKeys() =
    job("Revoking other computers") {
        val t = ensureConnected() ?: return@job tell("Lost connection to the TV.")
        val info = state.info
        val (ok, msg) =
            withContext(Dispatchers.IO) {
                AccessOps(t).revokeOthers(link.keyBase64()) { oldKeys ->
                    if (info != null) storage.writeAdbKeysBackup(info, oldKeys)
                }
            }
        if (ok) tellOk(msg) else tell(msg)
        refreshAccess()
    }

fun TvFreedomViewModel.answerDebugPrompt(allow: Boolean, alwaysAllow: Boolean) =
    job("Answering TV prompt") {
        val t = ensureConnected() ?: return@job tell("Lost connection to the TV.")
        val msg = withContext(Dispatchers.IO) { AccessOps(t).answerDebugPrompt(allow, alwaysAllow) }
        if (msg.startsWith("No prompt")) tell(msg) else tellOk(msg)
        refreshAccess()
    }

fun TvFreedomViewModel.checkUpdates(force: Boolean = false) {
    if (!force && (!platform.selfUpdate || !settings.checkUpdates)) return
    if (state.updates.checking) return
    update { copy(updates = updates.copy(checking = true)) }
    viewModelScope.launch {
        try {
            val list =
                withContext(Dispatchers.IO) {
                    UpdateCheck.fetch(platform.net, platform.appVersionName, force)
                }
            val newest = if (platform.selfUpdate) list.firstOrNull { it.isNewer } else null
            update { copy(updates = updates.copy(releases = list, latestNew = newest)) }
        } catch (_: Throwable) {
            // Offline or GitHub rate-limited: stay quiet unless user explicitly opened Changelog.
        } finally {
            update { copy(updates = updates.copy(checking = false)) }
        }
    }
}

fun TvFreedomViewModel.openChangelog() {
    update { copy(screen = Screen.CHANGELOG, notice = null) }
    checkUpdates(force = true)
}

@Suppress("UNUSED_PARAMETER")
fun TvFreedomViewModel.installUpdate(release: ReleaseInfo) {
    if (!platform.selfUpdate) return
    platform.updates.check(manual = true)
}

fun TvFreedomViewModel.githubIssueUrl(deviceReport: Boolean): String =
    UpdateCheck.issueUrl(state.info, platform.appVersionName, deviceReport)

/** Stateful shell for Changelog & Update screen. */
@Composable
fun ChangelogScreen(vm: TvFreedomViewModel) {
    val openUrl = rememberOpenUrl()
    ChangelogContent(
        state = vm.state,
        appVersion = vm.platform.appVersionName,
        onBack = {
            val s = vm.state
            vm.go(
                backTarget(Screen.CHANGELOG, s.info != null, vm.settings.onboarded, s.containerOrigins)
                    ?: Screen.SETTINGS,
            )
        },
        onRefresh = { vm.checkUpdates(force = true) },
        onOpenUrl = openUrl,
        selfUpdate = vm.platform.selfUpdate,
        onInstall = vm::installUpdate,
    )
}

/** Stateless, previewable Changelog & Update screen. */
@Composable
fun ChangelogContent(
    state: UiState,
    appVersion: String,
    onBack: () -> Unit = {},
    onRefresh: () -> Unit = {},
    onOpenUrl: (String) -> Unit = {},
    selfUpdate: Boolean = false,
    onInstall: (ReleaseInfo) -> Unit = {},
) {
    val u = state.updates
    Page(
        title = "What's new",
        state = state,
        subtitle = "Installed: v$appVersion",
        onBack = onBack,
        stageHue = if (u.latestNew != null && selfUpdate) EnergyHue.Gold else EnergyHue.Violet,
        actions = {
            EnergyIconButton(onClick = onRefresh, enabled = !u.checking) { Icon(Icons.Refresh, "Check now") }
        },
    ) {
        u.latestNew
            ?.takeIf { selfUpdate }
            ?.let { newer ->
                item(key = "update:banner") {
                    val goldInk = if (isDarkEnergy) EnergyHue.Gold.darkInk else EnergyHue.Gold.ink
                    GlassPanel(modifier = Modifier.fillMaxWidth(), hue = EnergyHue.Gold, glow = { 0.50f }) {
                        Column(
                            Modifier.fillMaxWidth().padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                "Update available: ${newer.tag}",
                                style = MaterialTheme.typography.titleMedium,
                                color = goldInk,
                            )
                            Text(
                                "Published ${newer.publishedAt}. Signed APK from GitHub Releases.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (newer.apkUrl.isNotEmpty()) {
                                MainAction("Update now", Icons.Update, hue = EnergyHue.Gold) { onInstall(newer) }
                            } else {
                                SecondAction("Open GitHub release", Icons.Update) { onOpenUrl(newer.htmlUrl) }
                            }
                        }
                    }
                }
            }
        if (u.releases.isEmpty() && !u.checking) {
            item(key = "empty") {
                GlassPanel(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        Modifier.fillMaxWidth().padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text("Could not load release notes.", style = MaterialTheme.typography.titleMedium)
                        if (selfUpdate) {
                            EnergyGhostButton(onClick = { onOpenUrl(UpdateCheck.RELEASES_URL) }) {
                                Text("View releases on GitHub")
                            }
                        }
                    }
                }
            }
        }
        u.releases.forEach { rel ->
            item(key = "rel:${rel.tag}") {
                GlassPanel(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large) {
                    Column(
                        Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(rel.name, style = MaterialTheme.typography.titleMedium)
                            Text(
                                rel.publishedAt,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (rel.notes.isNotEmpty()) {
                            Text(
                                rel.notes,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun ChangelogPreview() {
    val releases =
        listOf(
            ReleaseInfo(
                "v0.6.0",
                "TVFreedom 0.6.0",
                "- Full Remote with mouse pointer & gamepad\n- App manager, APK/bundle sideloader & Wi-Fi files",
                "",
                "2026-11-30",
                true,
            ),
            ReleaseInfo(
                "v0.5.1",
                "TVFreedom 0.5.1",
                "- Bundled TVFreedomHome.apk and plain restore labels",
                "",
                "2026-11-26",
                false,
            ),
        )
    TvFreedomTheme {
        ChangelogContent(
            state = UiState(updates = UpdatesUi(releases = releases, latestNew = releases.first())),
            appVersion = "0.5.1",
            selfUpdate = true,
        )
    }
}

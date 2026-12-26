@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewModelScope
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
  // Without self-update (Google Play) nothing checks by itself; the changelog still loads its
  // notes.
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

/**
 * Hands the update to AppKit's updater: a manual check finds the newest release and its dialog at
 * the app root downloads it and opens the installer (asking for "Install unknown apps" first).
 */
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
    // Opened from the hub's update card, back returns there (and the screen shrinks into the card).
    onBack = {
      val s = vm.state
      vm.go(
        backTarget(Screen.CHANGELOG, s.info != null, vm.settings.onboarded, s.containerOrigins)
          ?: Screen.SETTINGS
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
    actions = {
      IconButton(onClick = onRefresh, enabled = !u.checking) { Icon(Icons.Refresh, "Check now") }
    },
  ) {
    u.latestNew
      ?.takeIf { selfUpdate }
      ?.let { newer ->
        item(key = "update:banner") {
          Card(
            shape = MaterialTheme.shapes.extraLarge,
            colors =
              CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
          ) {
            Column(
              Modifier.fillMaxWidth().padding(18.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(
                "Update available: ${newer.tag}",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
              )
              Text(
                "Published ${newer.publishedAt}. Signed APK from GitHub Releases.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
              )
              if (newer.apkUrl.isNotEmpty()) {
                SecondAction("Update now", Icons.Update) { onInstall(newer) }
              } else {
                SecondAction("Open GitHub release", Icons.Update) { onOpenUrl(newer.htmlUrl) }
              }
            }
          }
        }
      }
    if (u.releases.isEmpty() && !u.checking) {
      item(key = "empty") {
        Card(
          shape = MaterialTheme.shapes.extraLarge,
          colors =
            CardDefaults.cardColors(
              containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
            ),
        ) {
          Column(
            Modifier.fillMaxWidth().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text("Could not load release notes.", style = MaterialTheme.typography.titleMedium)
            if (selfUpdate) {
              TextButton(
                onClick = { onOpenUrl(UpdateCheck.RELEASES_URL) },
                shapes = ButtonDefaults.shapes(),
              ) {
                Text("View releases on GitHub")
              }
            }
          }
        }
      }
    }
    u.releases.forEach { rel ->
      item(key = "rel:${rel.tag}") {
        Card(
          shape = MaterialTheme.shapes.large,
          colors =
            CardDefaults.cardColors(
              containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
            ),
        ) {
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

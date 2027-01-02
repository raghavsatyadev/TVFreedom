@file:OptIn(ExperimentalMaterial3Api::class)

package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import io.github.raghavsatyadev.appkit.energy.EnergyButton
import io.github.raghavsatyadev.appkit.energy.EnergyChip
import io.github.raghavsatyadev.appkit.energy.EnergyDialog
import io.github.raghavsatyadev.appkit.energy.EnergyGhostButton
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergyIconButton
import io.github.raghavsatyadev.appkit.energy.EnergyOpenRing
import io.github.raghavsatyadev.appkit.energy.EnergySheet
import io.github.raghavsatyadev.appkit.energy.GlassPanel
import io.github.raghavsatyadev.appkit.energy.isDarkEnergy
import io.github.raghavsatyadev.tvfreedom.tv.FileOps
import io.github.raghavsatyadev.tvfreedom.tv.MonitorParse
import io.github.raghavsatyadev.tvfreedom.tv.TvFile
import io.github.raghavsatyadev.tvfreedom.tv.TvFileKind

/** Stateful shell for TV file browser and Wi-Fi transfer. */
@Composable
fun FilesScreen(vm: TvFreedomViewModel) {
    val pickFiles = rememberFilesPicker(vm::sendFilesToTv)
    FilesContent(
        state = vm.state,
        onBack = { vm.go(Screen.TV) },
        onPickFiles = pickFiles,
        onBrowse = vm::browseTvDir,
        onGoParent = vm::goParentTvDir,
        onOpenFile = vm::openTvFile,
        onSaveFile = vm::saveTvFileToPhone,
        onDeleteFile = vm::deleteTvFile,
        onDismissVlc = vm::dismissVlcOffer,
        onVlcStore = vm::installVlcFromStore,
        onVlcDownload = vm::installVlcFromVideoLan,
    )
}

/** Stateless, previewable Files screen (Download/Movies/Music/Pictures, transfer, play on TV, delete). */
@Composable
fun FilesContent(
    state: UiState,
    onBack: () -> Unit = {},
    onPickFiles: () -> Unit = {},
    onBrowse: (String) -> Unit = {},
    onGoParent: () -> Unit = {},
    onOpenFile: (TvFile) -> Unit = {},
    onSaveFile: (TvFile) -> Unit = {},
    onDeleteFile: (TvFile) -> Unit = {},
    onDismissVlc: () -> Unit = {},
    onVlcStore: () -> Unit = {},
    onVlcDownload: () -> Unit = {},
) {
    val f = state.files
    var sheetFile by remember { mutableStateOf<TvFile?>(null) }
    var confirmDelete by remember { mutableStateOf<TvFile?>(null) }
    var confirmVlcDownload by remember { mutableStateOf(false) }
    val coralInk = if (isDarkEnergy) EnergyHue.Coral.darkInk else EnergyHue.Coral.ink

    val canGoUp = f.currentDir.trimEnd('/') != "/sdcard" && f.currentDir.trimEnd('/') != "/storage/emulated/0" &&
        FileOps.QUICK_FOLDERS.none { it.second == f.currentDir.trimEnd('/') }

    Page(
        title = "Files",
        state = state,
        subtitle = f.currentDir,
        onBack = onBack,
        stageHue = EnergyHue.Cobalt,
        actions = {
            if (canGoUp) EnergyIconButton(onClick = onGoParent, enabled = !state.busy) { Icon(Icons.Up, "Parent folder") }
            EnergyIconButton(onClick = { onBrowse(f.currentDir) }, enabled = !state.busy && !f.loading) { Icon(Icons.Refresh, "Refresh") }
        },
        fab = Fab("Send to TV", Icons.Upload, onPickFiles),
    ) {
        item(key = "folders") {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FileOps.QUICK_FOLDERS.forEach { (label, path) ->
                    EnergyChip(
                        selected = f.currentDir.trimEnd('/') == path,
                        onClick = { onBrowse(path) },
                        hue = EnergyHue.Cobalt,
                        label = { Text(label) },
                    )
                }
            }
        }
        if (f.transferProgress != null) {
            item(key = "transfer") {
                GlassPanel(modifier = Modifier.fillMaxWidth(), hue = EnergyHue.Cobalt, glow = { 0.45f }) {
                    Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(f.transferLabel.ifEmpty { "Transferring…" }, style = MaterialTheme.typography.titleMedium)
                        WavyBar(f.transferProgress, Modifier.fillMaxWidth(), hue = EnergyHue.Cobalt)
                    }
                }
            }
        }
        if (f.loading && f.files.isEmpty()) {
            item(key = "loading") {
                Column(Modifier.fillMaxWidth().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    EnergyOpenRing(hue = EnergyHue.Cobalt)
                }
            }
        } else if (!f.loading && f.files.isEmpty()) {
            item(key = "empty") {
                GlassPanel(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        Modifier.fillMaxWidth().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        ShapeBadge(Icons.Folder, MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer, size = 72)
                        Text("This folder is empty", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            "Tap Send to TV to copy videos, music, pictures or APKs from this phone.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        f.files.forEachIndexed { i, file ->
            item(key = "file:${file.path}") {
                TvGlassRow(
                    index = i,
                    count = f.files.size,
                    onClick = { if (file.isDir) onBrowse(file.path) else sheetFile = file },
                    enabled = !state.busy,
                    leadingContent = { Icon(fileIcon(file.kind), null) },
                    trailingContent = { Icon(if (file.isDir) Icons.Next else Icons.More, null) },
                    supportingContent = {
                        val sub = if (file.isDir) "Folder · ${file.modified}"
                        else "${MonitorParse.formatBytes(file.sizeBytes)} · ${file.modified}"
                        Text(sub, style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"))
                    },
                ) { Text(file.name) }
            }
        }
    }

    sheetFile?.let { file ->
        EnergySheet(onDismissRequest = { sheetFile = null }, hue = EnergyHue.Cobalt) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(file.name, style = MaterialTheme.typography.titleLarge)
                Text(
                    "${MonitorParse.formatBytes(file.sizeBytes)} · ${file.path}",
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val openable = file.kind in setOf(TvFileKind.VIDEO, TvFileKind.AUDIO, TvFileKind.IMAGE, TvFileKind.APK)
                val n = if (openable) 3 else 2
                var idx = 0
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    if (openable) {
                        TvGlassRow(
                            index = idx++,
                            count = n,
                            onClick = { sheetFile = null; onOpenFile(file) },
                            leadingContent = { Icon(if (file.kind == TvFileKind.APK) Icons.Upload else Icons.Play, null) },
                        ) { Text(if (file.kind == TvFileKind.APK) "Install on TV" else "Open on TV") }
                    }
                    TvGlassRow(
                        index = idx++,
                        count = n,
                        onClick = { sheetFile = null; onSaveFile(file) },
                        leadingContent = { Icon(Icons.Download, null) },
                    ) { Text("Save to your phone") }
                    TvGlassRow(
                        index = idx,
                        count = n,
                        onClick = { sheetFile = null; confirmDelete = file },
                        hue = EnergyHue.Coral,
                        glow = 0.25f,
                        leadingContent = { Icon(Icons.Delete, null, tint = coralInk) },
                    ) { Text("Delete on TV", color = coralInk) }
                }
            }
        }
    }

    confirmDelete?.let { file ->
        EnergyDialog(
            modifier = Modifier.padding(horizontal = 16.dp).widthIn(max = 520.dp).fillMaxWidth(),
            properties = DialogProperties(usePlatformDefaultWidth = false),
            onDismissRequest = { confirmDelete = null },
            hue = EnergyHue.Coral,
            icon = { Icon(Icons.Delete, null, tint = coralInk) },
            title = { Text("Delete ${file.name}?") },
            text = { Text("Permanently removes ${file.path} from the TV.") },
            confirmButton = {
                EnergyButton(onClick = { confirmDelete = null; onDeleteFile(file) }, hue = EnergyHue.Coral) { Text("Delete") }
            },
            dismissButton = {
                EnergyGhostButton(onClick = { confirmDelete = null }) { Text("Cancel") }
            },
        )
    }

    f.offerVlcFor?.let { file ->
        EnergyDialog(
            modifier = Modifier.padding(horizontal = 16.dp).widthIn(max = 520.dp).fillMaxWidth(),
            properties = DialogProperties(usePlatformDefaultWidth = false),
            onDismissRequest = onDismissVlc,
            icon = { Icon(Icons.Movie, null) },
            title = { Text("No player on the TV") },
            text = { Text("Nothing on this TV can play ${file.name}. Install VLC from the TV's store, or download the signed official VLC APK from VideoLAN?") },
            confirmButton = {
                EnergyButton(onClick = { confirmVlcDownload = true }) { Text("Get from VideoLAN") }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    EnergyGhostButton(onClick = onVlcStore) { Text("Open TV store") }
                    EnergyGhostButton(onClick = onDismissVlc) { Text("Cancel") }
                }
            },
        )
    }

    if (confirmVlcDownload) {
        EnergyDialog(
            modifier = Modifier.padding(horizontal = 16.dp).widthIn(max = 520.dp).fillMaxWidth(),
            properties = DialogProperties(usePlatformDefaultWidth = false),
            onDismissRequest = { confirmVlcDownload = false },
            icon = { Icon(Icons.Shield, null) },
            title = { Text("Download VLC from VideoLAN?") },
            text = { Text("TVFreedom will download the official VLC APK from get.videolan.org and verify VideoLAN's signing key before installing it on your TV.") },
            confirmButton = {
                EnergyButton(onClick = { confirmVlcDownload = false; onVlcDownload() }) { Text("Download & install") }
            },
            dismissButton = {
                EnergyGhostButton(onClick = { confirmVlcDownload = false }) { Text("Cancel") }
            },
        )
    }
}

private fun fileIcon(kind: TvFileKind) = when (kind) {
    TvFileKind.FOLDER -> Icons.Folder
    TvFileKind.VIDEO -> Icons.Movie
    TvFileKind.AUDIO -> Icons.Music
    TvFileKind.IMAGE -> Icons.Image
    TvFileKind.APK -> Icons.Apps
    TvFileKind.OTHER -> Icons.File
}

@Preview(name = "Files dark", showBackground = true)
@Composable
fun FilesPreview() {
    FilesPreviewSample(darkTheme = true)
}

@Preview(name = "Files light", showBackground = true)
@Composable
private fun FilesLightPreview() {
    FilesPreviewSample(darkTheme = false)
}

@Composable
private fun FilesPreviewSample(darkTheme: Boolean) {
    val files = listOf(
        TvFile("Movies", "/sdcard/Download/Movies", true, 4096, "2026-11-28 20:15", TvFileKind.FOLDER, "inode/directory"),
        TvFile("Documentary_4K.mkv", "/sdcard/Download/Documentary_4K.mkv", false, 1_850_000_000L, "2026-11-29 19:00", TvFileKind.VIDEO, "video/x-matroska"),
        TvFile("SmartTube.apk", "/sdcard/Download/SmartTube.apk", false, 36_500_000L, "2026-11-29 18:10", TvFileKind.APK, "application/vnd.android.package-archive"),
    )
    TvFreedomTheme(darkTheme = darkTheme) {
        FilesContent(state = UiState(info = PREVIEW_INFO, files = FilesUi(files = files)))
    }
}

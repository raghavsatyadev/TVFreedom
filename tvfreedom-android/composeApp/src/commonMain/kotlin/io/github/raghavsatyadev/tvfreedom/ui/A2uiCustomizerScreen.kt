@file:OptIn(ExperimentalMaterial3Api::class)

package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import io.github.raghavsatyadev.appkit.energy.EnergyButton
import io.github.raghavsatyadev.appkit.energy.EnergyChip
import io.github.raghavsatyadev.appkit.energy.EnergyDialog
import io.github.raghavsatyadev.appkit.energy.EnergyDivider
import io.github.raghavsatyadev.appkit.energy.EnergyGhostButton
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergyIconButton
import io.github.raghavsatyadev.appkit.energy.EnergyScaffold
import io.github.raghavsatyadev.appkit.energy.EnergyTextField
import io.github.raghavsatyadev.appkit.energy.GlassPanel
import io.github.raghavsatyadev.appkit.energy.StageLight
import io.github.raghavsatyadev.appkit.energy.energyTopBarColors
import io.github.raghavsatyadev.tvfreedom.design.A2uiDocument
import io.github.raghavsatyadev.tvfreedom.design.A2uiEditor
import io.github.raghavsatyadev.tvfreedom.design.A2uiTemplates
import io.github.raghavsatyadev.tvfreedom.design.Design
import io.github.raghavsatyadev.tvfreedom.design.Looks

/** Full-screen interactive A2UI Studio for customizing any template or AI-generated TV launcher. */
@Composable
fun A2uiCustomizerScreen(vm: TvFreedomViewModel) {
    val s = vm.state
    val d = s.designs
    val draft =
        d.draft
            ?: d.picked
            ?: Design(
                "Aurora Glass",
                "Dynamic A2UI launcher",
                A2uiTemplates.AURORA_GLASS.toLegacyLook(),
                A2uiTemplates.AURORA_GLASS,
            )
    A2uiCustomizerContent(
        design = draft,
        apps = d.apps,
        appLabels = d.appLabels,
        appIcons = d.appIcons,
        wallpaperBytes = d.wallpaperBytes,
        wallpaperSwatches = d.wallpaperSwatches,
        wallpaperLight = d.wallpaperLight,
        columns = d.columns,
        busy = s.busy,
        headline = s.headline,
        notice = s.notice,
        aiReady = vm.aiWritesDesigns(),
        rawJson = vm.customizerRawJson,
        onRawJsonChange = { vm.customizerRawJson = it },
        onBack = {
            vm.customizerRawJson = null
            vm.go(Screen.DESIGNS)
        },
        onUpdateDoc = {
            vm.customizerRawJson = null
            vm.updateDraftA2ui(it)
        },
        onPickWallpaper = vm::pickWallpaper,
        onClearWallpaper = vm::clearWallpaper,
        onSavePreset = vm::saveCustomPreset,
        onAskAiTweak = vm::tweakDraftWithAi,
        onOpenSettings = { vm.go(Screen.SETTINGS) },
        onSend = vm::sendDraftDesign,
    )
}

@Composable
fun A2uiCustomizerContent(
    design: Design,
    apps: List<String>,
    appLabels: Map<String, String> = emptyMap(),
    appIcons: Map<String, ByteArray> = emptyMap(),
    wallpaperBytes: ByteArray? = null,
    wallpaperSwatches: List<String> = emptyList(),
    wallpaperLight: Boolean = false,
    columns: Int,
    busy: Boolean,
    headline: String,
    notice: NoticeMessage?,
    aiReady: Boolean,
    rawJson: String? = null,
    onRawJsonChange: (String) -> Unit = {},
    onBack: () -> Unit,
    onUpdateDoc: (A2uiDocument) -> Unit,
    onPickWallpaper: (ByteArray) -> Unit = {},
    onClearWallpaper: () -> Unit = {},
    onSavePreset: (String) -> Unit,
    onAskAiTweak: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onSend: () -> Unit,
) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var focusedIdx by rememberSaveable { mutableIntStateOf(0) }
    var showSaveDialog by rememberSaveable { mutableStateOf(false) }
    var presetName by rememberSaveable(design.name) { mutableStateOf(design.name) }
    val previewApps = apps.ifEmpty { PREVIEW_SAMPLE_APPS }

    EnergyScaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Customize A2UI", style = MaterialTheme.typography.titleLarge)
                        Text(
                            design.name,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                navigationIcon = { EnergyIconButton(onClick = onBack) { Icon(Icons.Back, "Back") } },
                actions = {
                    EnergyGhostButton(onClick = { showSaveDialog = true }, enabled = !busy) {
                        Text("Save preset")
                    }
                },
                colors = energyTopBarColors(),
            )
        },
        bottomBar = {
            GlassPanel(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MainAction(
                        text = if (busy && headline.isNotEmpty()) headline else "Send to TV",
                        icon = Icons.Tv,
                        enabled = !busy,
                        onClick = onSend,
                    )
                }
            }
        },
    ) { pad ->
        StageLight(hue = { EnergyHue.Violet }, gain = { 0.25f })
        Column(Modifier.fillMaxSize().padding(pad)) {
            if (notice != null && notice.text.isNotEmpty()) {
                BoxNotice(notice)
            }

            Column(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                A2uiPreview(
                    doc = design.a2ui,
                    apps = previewApps,
                    fallbackColumns = columns,
                    focusedIndex = focusedIdx,
                    appLabels = appLabels,
                    appIcons = appIcons,
                    wallpaperBytes = wallpaperBytes,
                    wallpaperLight = wallpaperLight,
                    wallpaperSeedHex = wallpaperSwatches.firstOrNull().orEmpty(),
                )
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Simulate focus:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    previewApps.take(5).forEachIndexed { idx, pkg ->
                        EnergyChip(
                            selected = idx == focusedIdx,
                            onClick = { focusedIdx = idx },
                            label = {
                                Text(appLabels[pkg]?.takeIf { it.isNotBlank() } ?: appName(pkg), maxLines = 1)
                            },
                        )
                    }
                }
            }

            val tabs = listOf("Layout", "Header", "Apps", "Wallpaper & Colors", "AI & JSON")
            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                tabs.forEachIndexed { i, title ->
                    EnergyChip(
                        selected = tab == i,
                        onClick = { tab = i },
                        label = { Text(title, maxLines = 1) },
                    )
                }
            }
            EnergyDivider()

            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                when (tab) {
                    0 -> LayoutTab(design.a2ui, onUpdateDoc)
                    1 -> HeaderTab(design.a2ui, onUpdateDoc)
                    2 -> AppsTab(design.a2ui, onUpdateDoc)
                    3 ->
                        StyleTab(
                            doc = design.a2ui,
                            wallpaperBytes = wallpaperBytes,
                            wallpaperSwatches = wallpaperSwatches,
                            wallpaperLight = wallpaperLight,
                            onPickWallpaper = onPickWallpaper,
                            onClearWallpaper = onClearWallpaper,
                            onChange = onUpdateDoc,
                        )
                    4 ->
                        AiJsonTab(
                            doc = design.a2ui,
                            rawJson = rawJson,
                            onRawJsonChange = onRawJsonChange,
                            aiReady = aiReady,
                            busy = busy,
                            onAskAiTweak = onAskAiTweak,
                            onOpenSettings = onOpenSettings,
                            onApplyRawJson = onUpdateDoc,
                        )
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showSaveDialog) {
        EnergyDialog(
            modifier = Modifier.padding(horizontal = 16.dp).widthIn(max = 520.dp).fillMaxWidth(),
            properties = DialogProperties(usePlatformDefaultWidth = false),
            onDismissRequest = { showSaveDialog = false },
            title = { Text("Save custom A2UI preset") },
            text = {
                EnergyTextField(
                    value = presetName,
                    onValueChange = { presetName = it },
                    label = "Preset name",
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                EnergyButton(
                    onClick = {
                        val n = presetName.trim().ifEmpty { "My A2UI Home" }
                        onUpdateDoc(A2uiEditor.setTitle(design.a2ui, n))
                        onSavePreset(n)
                        showSaveDialog = false
                    },
                ) {
                    Text("Save")
                }
            },
            dismissButton = { EnergyGhostButton(onClick = { showSaveDialog = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun BoxNotice(notice: NoticeMessage) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) { Notice(notice) }
}

private val PREVIEW_SAMPLE_APPS =
    listOf(
        "com.netflix.ninja",
        "com.amazon.amazonvideo.livingroom",
        "com.google.android.youtube.tv",
        "com.plexapp.android",
        "com.spotify.tv.android",
    )

@Preview(name = "Customizer dark", showBackground = true)
@Composable
fun A2uiCustomizerPreview() {
    A2uiCustomizerPreviewSample(darkTheme = true)
}

@Preview(name = "Customizer light", showBackground = true)
@Composable
private fun A2uiCustomizerLightPreview() {
    A2uiCustomizerPreviewSample(darkTheme = false)
}

@Composable
private fun A2uiCustomizerPreviewSample(darkTheme: Boolean) {
    val split = Looks.ALL[1]
    TvFreedomTheme(darkTheme = darkTheme) {
        A2uiCustomizerContent(
            design = split,
            apps = PREVIEW_APPS,
            columns = 5,
            busy = false,
            headline = "",
            notice = null,
            aiReady = true,
            onBack = {},
            onUpdateDoc = {},
            onSavePreset = {},
            onAskAiTweak = {},
            onOpenSettings = {},
            onSend = {},
        )
    }
}

@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.tvfreedom.design.Design
import io.github.raghavsatyadev.tvfreedom.design.Looks
import kotlin.math.roundToInt

/** Full-screen zoomable + horizontal/landscape viewer for every A2UI launcher loaded with the user's real TV apps. */
@Composable
fun A2uiFullPreviewScreen(vm: TvFreedomViewModel) {
    val s = vm.state
    val d = s.designs
    val list = d.allDesigns.ifEmpty { Looks.ALL }
    val active = d.picked ?: list.first()
    A2uiFullPreviewContent(
        design = active,
        allDesigns = list,
        apps = d.apps,
        appLabels = d.appLabels,
        appIcons = d.appIcons,
        wallpaperBytes = d.wallpaperBytes,
        wallpaperLight = d.wallpaperLight,
        wallpaperSeedHex = d.wallpaperSeed,
        columns = d.columns,
        busy = s.busy,
        headline = s.headline,
        notice = s.notice,
        onBack = { vm.go(Screen.DESIGNS) },
        onPick = vm::pickDesign,
        onCustomize = vm::openCustomizer,
        onSend = vm::sendDesign,
    )
}

@Composable
fun A2uiFullPreviewContent(
    design: Design,
    allDesigns: List<Design>,
    apps: List<String>,
    appLabels: Map<String, String> = emptyMap(),
    appIcons: Map<String, ByteArray> = emptyMap(),
    wallpaperBytes: ByteArray? = null,
    wallpaperLight: Boolean = false,
    wallpaperSeedHex: String = "",
    columns: Int = 5,
    busy: Boolean = false,
    headline: String = "",
    notice: NoticeMessage? = null,
    initialHorizontal: Boolean = false,
    onBack: () -> Unit = {},
    onPick: (Design) -> Unit = {},
    onCustomize: (Design) -> Unit = {},
    onSend: () -> Unit = {},
) {
    var horizontal by rememberSaveable { mutableStateOf(initialHorizontal) }
    var showHud by remember { mutableStateOf(true) }
    var zoom by rememberSaveable { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    var focusedIdx by rememberSaveable { mutableIntStateOf(0) }

    val shownNotice = notice?.takeIf { it.text.isNotEmpty() && !busy }
    val previewApps = apps.ifEmpty { FULL_PREVIEW_SAMPLE_APPS }
    val designs = allDesigns.ifEmpty { listOf(design) }
    val curIdx = designs.indexOfFirst { it.name == design.name }.coerceAtLeast(0)

    fun resetTransform() {
        zoom = 1f
        pan = Offset.Zero
    }

    fun stepDesign(delta: Int) {
        val next = designs[(curIdx + delta + designs.size) % designs.size]
        onPick(next)
    }

    if (horizontal) {
        SystemBack(enabled = true) {
            horizontal = false
            resetTransform()
        }
        HorizontalFullStage(
            design = design,
            index = curIdx,
            total = designs.size,
            previewApps = previewApps,
            appLabels = appLabels,
            appIcons = appIcons,
            wallpaperBytes = wallpaperBytes,
            wallpaperLight = wallpaperLight,
            wallpaperSeedHex = wallpaperSeedHex,
            columns = columns,
            focusedIdx = focusedIdx,
            zoom = zoom,
            pan = pan,
            showHud = showHud,
            busy = busy,
            notice = shownNotice,
            onZoomPan = { z, p -> zoom = z; pan = p },
            onToggleHud = { showHud = !showHud },
            onCycleZoom = {
                val next = if (zoom < 1.7f) 2f else 1f
                zoom = next
                if (next <= 1f) pan = Offset.Zero
            },
            onNextFocus = { focusedIdx = (focusedIdx + 1) % previewApps.size.coerceAtLeast(1) },
            onPrev = { stepDesign(-1) },
            onNext = { stepDesign(1) },
            onCustomize = { onCustomize(design) },
            onSend = onSend,
            onExitHorizontal = {
                horizontal = false
                resetTransform()
            },
        )
        return
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(design.name, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "${curIdx + 1} of ${designs.size} \u00B7 ${io.github.raghavsatyadev.tvfreedom.core.Text.count(previewApps.size, "TV app")}",
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Back, "Back") } },
                actions = {
                    IconButton(onClick = { resetTransform(); horizontal = true }) {
                        Icon(Icons.Rotate, "Horizontal full screen")
                    }
                    IconButton(onClick = { onCustomize(design) }, enabled = !busy) {
                        Icon(Icons.Tune, "Customize in Studio")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, tonalElevation = 3.dp) {
                Row(
                    Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilledTonalButton(
                        onClick = { onCustomize(design) },
                        enabled = !busy,
                        shapes = ButtonDefaults.shapes(),
                    ) {
                        Icon(Icons.Tune, null, Modifier.padding(end = 6.dp))
                        Text("Edit")
                    }
                    Box(Modifier.weight(1f)) {
                        MainAction(
                            text = if (busy && headline.isNotEmpty()) headline else "Send to TV",
                            icon = Icons.Tv,
                            enabled = !busy,
                            onClick = onSend,
                        )
                    }
                }
            }
        },
    ) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            shownNotice?.let { Notice(it, Modifier.padding(horizontal = 16.dp)) }
            // Zoomable cinema stage (pinch 1x-3x, pan, double-tap toggle)
            BoxWithConstraints(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(Color(0xFF05060A))
                    .clipToBounds()
                    .pointerInput(Unit) {
                        detectTransformGestures { centroid, drag, gestureZoom, _ ->
                            val oldZ = zoom
                            val nextZ = (oldZ * gestureZoom).coerceIn(1f, 4f)
                            zoom = nextZ
                            if (nextZ <= 1.01f) {
                                pan = Offset.Zero
                            } else {
                                val center = Offset(size.width / 2f, size.height / 2f)
                                val focus = centroid - center
                                val ratio = nextZ / oldZ
                                val raw = (pan - focus) * ratio + focus + drag
                                pan = clampPan(raw, size.width.toFloat(), size.height.toFloat(), size.width.toFloat(), size.height.toFloat(), nextZ)
                            }
                        }
                    }
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onDoubleTap = {
                                if (zoom > 1.15f) resetTransform() else zoom = 2f
                            },
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp)
                        .graphicsLayer {
                            scaleX = zoom
                            scaleY = zoom
                            translationX = pan.x
                            translationY = pan.y
                        },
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
                        wallpaperSeedHex = wallpaperSeedHex,
                        cornerRadiusDp = 14,
                    )
                }

                // Floating zoom + hint pill
                Surface(
                    color = Color(0xB811131B),
                    shape = CircleShape,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(10.dp),
                ) {
                    Text(
                        if (zoom > 1.02f) "${(zoom * 100).roundToInt()}% \u00B7 Drag to pan \u00B7 Double-tap to reset"
                        else "Pinch or double-tap to zoom \u00B7 Tap Horizontal for full screen",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    )
                }
            }

            // Zoom presets + single-line Landscape trigger
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    listOf(1f to "1x", 1.5f to "1.5x", 2f to "2x", 3f to "3x").forEach { (lvl, lbl) ->
                        FilterChip(
                            selected = kotlin.math.abs(zoom - lvl) < 0.15f,
                            onClick = { zoom = lvl; if (lvl <= 1f) pan = Offset.Zero },
                            label = { Text(lbl, maxLines = 1, softWrap = false) },
                        )
                    }
                }
                FilledTonalButton(
                    onClick = { resetTransform(); horizontal = true },
                    shapes = ButtonDefaults.shapes(),
                ) {
                    Icon(Icons.Rotate, null, Modifier.padding(end = 6.dp))
                    Text("Landscape", maxLines = 1, softWrap = false)
                }
            }

            // Simulate D-pad focus across the user's real TV apps
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Focus app:", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                previewApps.take(8).forEachIndexed { idx, pkg ->
                    FilterChip(
                        selected = idx == focusedIdx,
                        onClick = { focusedIdx = idx },
                        label = { Text(appLabels[pkg]?.takeIf { it.isNotBlank() } ?: appName(pkg), maxLines = 1) },
                    )
                }
            }

            // Quick template switcher rail across all templates + presets + AI looks
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                IconButton(onClick = { stepDesign(-1) }) { Icon(Icons.Prev, "Previous template") }
                Row(
                    Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    designs.forEach { item ->
                        val selected = item.name == design.name
                        Surface(
                            onClick = { onPick(item) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = if (selected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                        ) {
                            Column(Modifier.padding(horizontal = 12.dp, vertical = 7.dp)) {
                                Text(item.name, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                                if (item.badge.isNotEmpty()) {
                                    Text(item.badge, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                }
                            }
                        }
                    }
                }
                IconButton(onClick = { stepDesign(1) }) { Icon(Icons.Next, "Next template") }
            }
        }
    }
}

private val FULL_PREVIEW_SAMPLE_APPS = listOf(
    "com.netflix.ninja", "com.amazon.amazonvideo.livingroom", "in.startv.hotstar",
    "com.google.android.youtube.tv", "com.plexapp.android", "com.spotify.tv.android",
    "com.android.vending", "org.jellyfin.androidtv",
)

@Preview(showBackground = true)
@Composable
fun A2uiFullPreviewPortraitPreview() {
    val all = Looks.ALL
    TvFreedomTheme {
        A2uiFullPreviewContent(
            design = all[9],
            allDesigns = all,
            apps = PREVIEW_APPS,
            columns = 5,
        )
    }
}

@Preview(showBackground = true)
@Composable
fun A2uiFullPreviewHorizontalPreview() {
    val all = Looks.ALL
    TvFreedomTheme {
        A2uiFullPreviewContent(
            design = all[8],
            allDesigns = all,
            apps = PREVIEW_APPS,
            columns = 5,
            initialHorizontal = true,
        )
    }
}

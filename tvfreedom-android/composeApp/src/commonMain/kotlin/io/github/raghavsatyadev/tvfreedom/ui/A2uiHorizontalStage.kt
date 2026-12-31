package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergyIconButton
import io.github.raghavsatyadev.appkit.energy.EnergySecondaryButton
import io.github.raghavsatyadev.appkit.energy.GlassPanel
import io.github.raghavsatyadev.tvfreedom.design.Design
import kotlin.math.roundToInt

/** Full-screen 90°-rotated horizontal TV launcher stage with focal pinch-to-zoom (1x-4x) and smooth pan. */
@Composable
internal fun HorizontalFullStage(
    design: Design,
    index: Int,
    total: Int,
    previewApps: List<String>,
    appLabels: Map<String, String>,
    appIcons: Map<String, ByteArray>,
    wallpaperBytes: ByteArray?,
    wallpaperLight: Boolean,
    wallpaperSeedHex: String,
    columns: Int,
    focusedIdx: Int,
    zoom: Float,
    pan: Offset,
    showHud: Boolean,
    busy: Boolean,
    notice: NoticeMessage?,
    onZoomPan: (Float, Offset) -> Unit,
    onToggleHud: () -> Unit,
    onCycleZoom: () -> Unit,
    onNextFocus: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onCustomize: () -> Unit,
    onSend: () -> Unit,
    onExitHorizontal: () -> Unit,
) {
    val density = LocalDensity.current
    val curZoom by rememberUpdatedState(zoom)
    val curPan by rememberUpdatedState(pan)
    val curOnZoomPan by rememberUpdatedState(onZoomPan)
    val curOnToggleHud by rememberUpdatedState(onToggleHud)
    val curOnCycleZoom by rememberUpdatedState(onCycleZoom)

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Color(0xFF000000))
            .clipToBounds(),
        contentAlignment = Alignment.Center,
    ) {
        val rotate90 = maxHeight > maxWidth
        val availW = (if (rotate90) maxHeight else maxWidth) - 16.dp
        val availH = (if (rotate90) maxWidth else maxHeight) - 16.dp
        val stageW = minOf(availW, availH * (16f / 9f)).coerceAtLeast(160.dp)
        val stageH = stageW * (9f / 16f)
        val stageWpx = with(density) { stageW.toPx() }
        val stageHpx = with(density) { stageH.toPx() }
        val renderedW by rememberUpdatedState(if (rotate90) stageHpx else stageWpx)
        val renderedH by rememberUpdatedState(if (rotate90) stageWpx else stageHpx)
        val viewWpx = with(density) { maxWidth.toPx() }
        val viewHpx = with(density) { maxHeight.toPx() }
        val boundedPan = if (zoom <= 1.01f) Offset.Zero else clampPan(pan, renderedW, renderedH, viewWpx, viewHpx, zoom)

        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTransformGestures { centroid, drag, gestureZoom, _ ->
                        val oldZ = curZoom
                        val nextZ = (oldZ * gestureZoom).coerceIn(1f, 4f)
                        if (nextZ <= 1.01f) {
                            curOnZoomPan(1f, Offset.Zero)
                        } else {
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val focus = centroid - center
                            val ratio = nextZ / oldZ
                            val raw = (curPan - focus) * ratio + focus + drag
                            val nextPan = clampPan(raw, renderedW, renderedH, size.width.toFloat(), size.height.toFloat(), nextZ)
                            curOnZoomPan(nextZ, nextPan)
                        }
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { curOnToggleHud() },
                        onDoubleTap = { curOnCycleZoom() },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .requiredSize(stageW, stageH)
                    .graphicsLayer {
                        rotationZ = if (rotate90) 90f else 0f
                        scaleX = zoom
                        scaleY = zoom
                        translationX = boundedPan.x
                        translationY = boundedPan.y
                    },
            ) {
                A2uiPreview(
                    design.a2ui, previewApps, columns, focusedIdx,
                    appLabels, appIcons, wallpaperBytes, wallpaperLight, wallpaperSeedHex,
                    cornerRadiusDp = 10, modifier = Modifier.fillMaxSize(),
                )
            }
        }

        if (showHud) {
            GlassPanel(
                color = Color(0xCC0D0F18),
                shape = CircleShape,
                hue = EnergyHue.Violet,
                glow = { 0.30f },
                modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Row(
                    Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    EnergyIconButton(onClick = onPrev) { Icon(Icons.Prev, "Previous", tint = Color.White) }
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 6.dp)) {
                        Text(design.name, style = MaterialTheme.typography.labelLarge, color = Color.White, maxLines = 1)
                        Text(
                            "${index + 1}/$total \u00B7 ${(zoom * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.72f),
                        )
                    }
                    EnergyIconButton(onClick = onNext) { Icon(Icons.Next, "Next", tint = Color.White) }
                    EnergyIconButton(onClick = onExitHorizontal) { Icon(Icons.Close, "Exit horizontal view", tint = Color.White) }
                }
            }
            GlassPanel(
                color = Color(0xCC0D0F18),
                shape = CircleShape,
                hue = EnergyHue.Violet,
                glow = { 0.30f },
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Row(
                    Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    EnergySecondaryButton(onClick = onCycleZoom) { Text(if (zoom < 1.7f) "2x" else "1x") }
                    EnergySecondaryButton(onClick = onNextFocus) { Text("Focus next") }
                    EnergyIconButton(onClick = onCustomize, enabled = !busy) { Icon(Icons.Tune, "Edit", tint = Color.White) }
                    EnergyIconButton(onClick = onSend, enabled = !busy) { Icon(Icons.Tv, "Send to TV", tint = Color.White) }
                }
            }
        }
        notice?.let {
            Notice(
                it,
                Modifier.align(Alignment.BottomCenter).navigationBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, bottom = 84.dp).widthIn(max = 520.dp),
            )
        }
    }
}

internal fun clampPan(raw: Offset, renderedW: Float, renderedH: Float, viewW: Float, viewH: Float, zoom: Float): Offset {
    val maxX = ((renderedW * zoom - viewW) / 2f).coerceAtLeast(0f)
    val maxY = ((renderedH * zoom - viewH) / 2f).coerceAtLeast(0f)
    return Offset(raw.x.coerceIn(-maxX, maxX), raw.y.coerceIn(-maxY, maxY))
}

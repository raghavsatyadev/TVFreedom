package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.raghavsatyadev.tvfreedom.design.A2uiComponent
import io.github.raghavsatyadev.tvfreedom.design.A2uiDocument

/**
 * Live 16:9 Compose renderer of any [A2uiDocument] — mirrors the native Android TV A2UI renderer 1-to-1:
 * custom wallpaper with WCAG light/dark auto-contrast, full custom color overrides, dynamic backdrops,
 * split-screen Rows, ClockHero, FocusSpotlight, StatusBar, AppGrid, real TV app labels/icons, and
 * explicit proportional line-heights so mini ListView thumbnails never stretch or clip.
 */
@Composable
fun A2uiPreview(
    doc: A2uiDocument,
    apps: List<String>,
    fallbackColumns: Int = 5,
    focusedIndex: Int = 0,
    appLabels: Map<String, String> = emptyMap(),
    appIcons: Map<String, ByteArray> = emptyMap(),
    wallpaperBytes: ByteArray? = null,
    wallpaperLight: Boolean = false,
    wallpaperSeedHex: String = "",
    cornerRadiusDp: Int = 16,
    modifier: Modifier = Modifier,
) {
    val list = apps.ifEmpty { SAMPLE_APPS }
    val bundle = PreviewApps(list, appLabels, appIcons)
    val focusIdx = focusedIndex.coerceIn(0, (list.size - 1).coerceAtLeast(0))
    val focusedPkg = list.getOrNull(focusIdx)
    val hasWp = doc.theme.wallpaperMode == "custom" && wallpaperBytes != null
    val wpBmp = remember(wallpaperBytes, hasWp) { if (hasWp) wallpaperBytes?.let { decodeImage(it, maxWidth = 960) } else null }
    val colors = A2uiColorResolver.resolve(doc.theme, focusedPkg, hasWp && wpBmp != null, wallpaperLight, wallpaperSeedHex)
    val trueBlack = doc.theme.trueBlack || doc.theme.backdrop == "oled"

    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(cornerRadiusDp.dp))
            .background(
                when {
                    trueBlack -> Color.Black
                    colors.customBg != null -> colors.customBg
                    colors.isLight -> Color(0xFFF3F5FA)
                    else -> Color(0xFF07080D)
                },
            ),
    ) {
        val k = maxWidth / 960.dp
        if (wpBmp != null) {
            Image(wpBmp, "Wallpaper", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            if (colors.scrimAlpha > 0f) {
                Box(Modifier.fillMaxSize().background(colors.scrimColor.copy(alpha = colors.scrimAlpha)))
            }
            val edge = if (colors.isLight) Color.White else Color.Black
            val edgeA = if (colors.isLight) 0.28f else 0.45f
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to edge.copy(alpha = edgeA), 0.28f to Color.Transparent, 0.60f to Color.Transparent, 1f to edge.copy(alpha = edgeA))))
        } else if (!trueBlack) {
            BackdropLayer(doc.theme.backdrop, colors)
        }
        val root = doc.node(doc.rootId)
        if (root != null) {
            RenderNode(
                doc = doc,
                node = root,
                apps = bundle,
                focusedPkg = focusedPkg,
                colors = colors,
                fallbackCols = fallbackColumns,
                k = k,
                visited = emptySet(),
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun BackdropLayer(style: String, colors: PreviewColors) {
    val tint = colors.accent
    val dark = colors.customBg ?: if (colors.isLight) Color(0xFFF3F5FA) else Color(0xFF0A0B11)
    val deep = colors.customBg?.let { lerp(it, if (colors.isLight) Color.White else Color.Black, 0.16f) }
        ?: if (colors.isLight) Color(0xFFE9EEF7) else Color(0xFF06070B)
    val base = when (style) {
        "horizon" -> Brush.verticalGradient(listOf(lerp(dark, tint, if (colors.isLight) 0.24f else 0.55f), dark, deep))
        "minimal" -> Brush.verticalGradient(listOf(if (colors.customBg != null) dark else lerp(dark, tint, 0.14f), deep))
        "cinema" -> Brush.verticalGradient(listOf(dark, deep))
        else -> Brush.verticalGradient(listOf(lerp(dark, tint, if (colors.isLight) 0.16f else 0.28f), dark, deep))
    }
    Box(Modifier.fillMaxSize().background(base))
    val glowA = if (colors.isLight) 0.20f else 0.34f
    when (style) {
        "aurora", "spotlight", "mesh", "cinema" -> {
            val c1 = when (style) {
                "spotlight" -> Offset(0.32f, 0.25f)
                "mesh" -> Offset(0.16f, 0.20f)
                "cinema" -> Offset(0.50f, 0.45f)
                else -> Offset(0.80f, 0.15f)
            }
            Box(
                Modifier.fillMaxSize().background(
                    Brush.radialGradient(
                        colors = listOf(tint.copy(alpha = glowA), tint.copy(alpha = glowA * 0.25f), Color.Transparent),
                        center = Offset(c1.x * 1000f, c1.y * 560f),
                        radius = 520f,
                    ),
                ),
            )
            if (style == "aurora" || style == "mesh") {
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.radialGradient(
                            colors = listOf(tint.copy(alpha = glowA * 0.65f), Color.Transparent),
                            center = Offset(if (style == "mesh") 840f else 150f, 480f),
                            radius = 440f,
                        ),
                    ),
                )
            }
        }
    }
}

@Composable
private fun RenderNode(
    doc: A2uiDocument,
    node: A2uiComponent,
    apps: PreviewApps,
    focusedPkg: String?,
    colors: PreviewColors,
    fallbackCols: Int,
    k: Float,
    visited: Set<String>,
    modifier: Modifier = Modifier,
) {
    if (node.id in visited || !node.bool("visible", true)) return
    val nextVisited = visited + node.id
    val padScale = when (doc.theme.density) { "airy" -> 1.15f; "compact" -> 0.82f; else -> 1f }
    val fs = doc.theme.fontScale

    when (node.component) {
        "Column" -> {
            val pad = (node.int("padding", 0) * padScale).dp * k
            val gap = (node.int("gap", 12) * padScale).dp * k
            Column(modifier.padding(pad), verticalArrangement = Arrangement.spacedBy(gap)) {
                node.strList("children").forEach { cid ->
                    val child = doc.node(cid) ?: return@forEach
                    val w = child.float("weight", 0f)
                    val defaultFill = child.component == "AppGrid" &&
                        (child.str("mode", "dock") == "wall" || child.str("mode", "dock") == "banner")
                    val effW = if (w > 0f) w else if (defaultFill) 1f else 0f
                    val cm = if (effW > 0f) Modifier.weight(effW).fillMaxWidth() else Modifier.fillMaxWidth()
                    RenderNode(doc, child, apps, focusedPkg, colors, fallbackCols, k, nextVisited, cm)
                }
            }
        }
        "Row" -> {
            val pad = (node.int("padding", 0) * padScale).dp * k
            val gap = (node.int("gap", 16) * padScale).dp * k
            Row(modifier.padding(pad), horizontalArrangement = Arrangement.spacedBy(gap)) {
                node.strList("children").forEach { cid ->
                    val child = doc.node(cid) ?: return@forEach
                    val w = child.float("weight", 0f)
                    val cm = if (w > 0f) Modifier.weight(w).fillMaxHeight() else Modifier.fillMaxHeight()
                    RenderNode(doc, child, apps, focusedPkg, colors, fallbackCols, k, nextVisited, cm)
                }
            }
        }
        "Card" -> {
            val radius = (node.int("radius", doc.theme.cornerRadius)).dp * k
            val pad = (node.int("padding", 16) * padScale).dp * k
            val style = node.str("style", doc.theme.surfaceStyle)
            val fill = when {
                doc.theme.trueBlack && style == "outline" -> Color.Transparent
                doc.theme.trueBlack -> Color(0xFF121319)
                style == "outline" -> if (colors.isLight) Color.White.copy(alpha = 0.2f) else Color.Black.copy(alpha = 0.2f)
                else -> colors.dockFill
            }
            Box(
                modifier
                    .clip(RoundedCornerShape(radius))
                    .background(fill)
                    .border(1.dp, if (style == "flat") Color.Transparent else colors.border, RoundedCornerShape(radius))
                    .padding(pad),
            ) {
                val cid = node.str("child").ifEmpty { node.strList("children").firstOrNull().orEmpty() }
                doc.node(cid)?.let { RenderNode(doc, it, apps, focusedPkg, colors, fallbackCols, k, nextVisited, Modifier.fillMaxWidth()) }
            }
        }
        "Spacer" -> Spacer(modifier)
        "StatusBar" -> PreviewStatusBar(doc, node, colors, k, fs, modifier)
        "ClockHero" -> PreviewClockHero(node, colors, k, fs, modifier)
        "FocusSpotlight" -> PreviewSpotlight(node, apps, focusedPkg, colors, k, fs, modifier)
        "ContinueWatching" -> Unit
        "AppGrid" -> PreviewAppGrid(doc, node, apps, focusedPkg, colors, fallbackCols, k, fs, modifier)
        "Text" -> {
            val txt = node.str("text").ifEmpty { doc.dataStr("customLabel") }
            if (txt.isNotEmpty()) {
                val sp = 16f * k * fs
                Text(txt, color = colors.onBg, fontSize = sp.sp, lineHeight = (sp * 1.15f).sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = modifier)
            }
        }
        "Badge" -> {
            val txt = node.str("text").ifEmpty { doc.dataStr("badge") }
            if (txt.isNotEmpty()) {
                val sp = 11f * k * fs
                Box(modifier) {
                    Text(
                        txt, color = colors.onAccent, fontSize = sp.sp, lineHeight = (sp * 1.15f).sp, maxLines = 1,
                        modifier = Modifier.clip(CircleShape).background(colors.accent.copy(alpha = 0.85f)).padding(horizontal = 10.dp * k, vertical = 4.dp * k),
                    )
                }
            }
        }
        "Divider" -> Box(modifier.height(1.dp).background(colors.divider))
        "QuickActions" -> PreviewPills(node, colors, k, fs)
    }
}

@Composable
private fun PreviewStatusBar(doc: A2uiDocument, node: A2uiComponent, colors: PreviewColors, k: Float, fs: Float, modifier: Modifier) {
    val label = doc.dataStr("customLabel")
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            if (node.bool("showGreeting", true) || label.isNotEmpty()) {
                val greet = if (label.isNotEmpty()) "${label.uppercase()} \u00B7 GOOD EVENING" else "GOOD EVENING"
                val sp = 11f * k * fs
                Text(greet, color = colors.onBgMuted, fontSize = sp.sp, lineHeight = (sp * 1.15f).sp, letterSpacing = (2.0f * k).sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (node.bool("showClock", true) || node.bool("showDate", true)) {
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp * k)) {
                    if (node.bool("showClock", true)) {
                        val sp = 36f * k * fs
                        Text("9:41", color = colors.onBg, fontSize = sp.sp, lineHeight = (sp * 1.08f).sp, fontWeight = FontWeight.Light, maxLines = 1)
                    }
                    if (node.bool("showDate", true)) {
                        val sp = 12f * k * fs
                        Text("MON 30 NOV", color = colors.onBgMuted, fontSize = sp.sp, lineHeight = (sp * 1.15f).sp, maxLines = 1, modifier = Modifier.padding(bottom = 4.dp * k))
                    }
                }
            }
        }
        PreviewPills(node, colors, k, fs)
    }
}

@Composable
private fun PreviewPills(node: A2uiComponent, colors: PreviewColors, k: Float, fs: Float) {
    val pillStyle = node.str("pillStyle", "glass")
    val pills = node.strList("pills").filterNot { it == "bluetooth" }.ifEmpty { listOf("inputs", "wifi", "settings") }
    val fill = when (pillStyle) {
        "minimal" -> if (colors.hasWallpaper) colors.pillFill else Color.Transparent
        "tonal" -> colors.accent.copy(alpha = 0.28f)
        else -> colors.pillFill
    }
    val ink = if (pillStyle == "minimal" && !colors.hasWallpaper) colors.onBg else colors.pillInk
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp * k)) {
        pills.take(4).forEach { id ->
            if (pillStyle == "icon") {
                val vec = when (id) {
                    "inputs" -> Icons.Tv
                    "wifi" -> Icons.Wifi
                    "apps" -> Icons.Apps
                    else -> Icons.Settings
                }
                Box(
                    Modifier.size(36.dp * k).clip(CircleShape).background(fill).border(0.75.dp, colors.pillStroke, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(vec, id, tint = ink, modifier = Modifier.size(18.dp * k))
                }
            } else {
                val sp = 11.5f * k * fs
                Text(
                    id.replaceFirstChar { it.uppercase() },
                    color = ink,
                    fontSize = sp.sp,
                    lineHeight = (sp * 1.15f).sp,
                    maxLines = 1,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(fill)
                        .border(0.75.dp, colors.pillStroke, CircleShape)
                        .padding(horizontal = 12.dp * k, vertical = 5.dp * k),
                )
            }
        }
    }
}

@Composable
private fun PreviewClockHero(node: A2uiComponent, colors: PreviewColors, k: Float, fs: Float, modifier: Modifier) {
    val variant = node.str("variant", "editorial")
    val size = node.str("size", "lg")
    val align = when (node.str("align", "start")) {
        "center" -> Alignment.CenterHorizontally
        "end" -> Alignment.End
        else -> Alignment.Start
    }
    Column(modifier, horizontalAlignment = align) {
        when (variant) {
            "analog" -> {
                val dialDp = when (size) { "sm" -> 86f; "md" -> 108f; "xl" -> 148f; else -> 126f }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp * k)) {
                    Dial(colors.accent, k, Modifier.size(dialDp.dp * k), ink = colors.onBg)
                    if (node.bool("showDate", true)) {
                        Column {
                            val dSp = 24f * k * fs
                            val mSp = 14f * k * fs
                            Text("Monday", color = colors.onBg, fontSize = dSp.sp, lineHeight = (dSp * 1.15f).sp, fontWeight = FontWeight.Light, maxLines = 1)
                            Text("30 November", color = colors.onBgMuted, fontSize = mSp.sp, lineHeight = (mSp * 1.15f).sp, maxLines = 1)
                        }
                    }
                }
            }
            "stacked" -> {
                val sp = when (size) { "sm" -> 48f; "md" -> 58f; "xl" -> 76f; else -> 66f } * k * fs
                Text("09\n41", color = colors.onBg, fontSize = sp.sp, lineHeight = (sp * 0.94f).sp, fontWeight = FontWeight.SemiBold)
                Box(Modifier.padding(vertical = 6.dp * k).size(36.dp * k, 3.dp * k).clip(CircleShape).background(colors.accent))
                if (node.bool("showDate", true)) {
                    val dSp = 13f * k * fs
                    Text("Monday, 30 November", color = colors.onBgMuted, fontSize = dSp.sp, lineHeight = (dSp * 1.15f).sp, maxLines = 1)
                }
            }
            else -> {
                val sp = when {
                    variant == "compact" -> 40f
                    size == "sm" -> 54f
                    size == "md" -> 72f
                    size == "xl" -> 96f
                    else -> 82f
                } * k * fs
                Text("9:41", color = colors.onBg, fontSize = sp.sp, lineHeight = (sp * 1.05f).sp, fontWeight = FontWeight.Light, maxLines = 1)
                if (node.bool("showDate", true)) {
                    val dSp = 13.5f * k * fs
                    Text("Monday, 30 November", color = colors.onBgMuted, fontSize = dSp.sp, lineHeight = (dSp * 1.15f).sp, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun PreviewSpotlight(node: A2uiComponent, apps: PreviewApps, focusedPkg: String?, colors: PreviewColors, k: Float, fs: Float, modifier: Modifier) {
    val variant = node.str("variant", "cinematic")
    val align = when (node.str("align", "start")) { "center" -> Alignment.CenterHorizontally; "end" -> Alignment.End; else -> Alignment.Start }
    val title = focusedPkg?.let { apps.label(it) } ?: "Netflix"
    Column(modifier, horizontalAlignment = align) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp * k)) {
            if (variant != "ticker") Box(Modifier.size(3.5.dp * k, (if (variant == "minimal") 22 else 30).dp * k).clip(CircleShape).background(colors.accent))
            val sp = when (variant) { "ticker" -> 20f; "minimal" -> 26f; else -> 34f } * k * fs
            Text(title, color = colors.onBg, fontSize = sp.sp, lineHeight = (sp * 1.12f).sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (node.bool("showHint", variant != "ticker")) {
            val hSp = 12f * k * fs
            Text(
                "Pinned favourite \u00B7 Press OK to open",
                color = colors.onBgMuted,
                fontSize = hSp.sp,
                lineHeight = (hSp * 1.15f).sp,
                maxLines = 1,
                modifier = Modifier.padding(start = (if (variant == "ticker") 0 else 14).dp * k),
            )
        }
    }
}

private val SAMPLE_APPS = listOf(
    "com.netflix.ninja",
    "com.amazon.amazonvideo.livingroom",
    "in.startv.hotstar",
    "com.google.android.youtube.tv",
    "com.plexapp.android",
    "com.spotify.tv.android",
    "com.android.vending",
    "org.jellyfin.androidtv",
)

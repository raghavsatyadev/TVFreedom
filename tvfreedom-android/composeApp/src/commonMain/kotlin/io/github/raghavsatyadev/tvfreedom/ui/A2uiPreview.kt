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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.raghavsatyadev.tvfreedom.design.A2uiComponent
import io.github.raghavsatyadev.tvfreedom.design.A2uiDocument

/**
 * Live 16:9 Compose renderer of any [A2uiDocument] — mirrors the native Android TV A2UI renderer 1-to-1:
 * custom wallpaper with WCAG light/dark auto-contrast, full custom color overrides, dynamic backdrops,
 * split-screen Rows, Bento Cards, ClockHero (including split-flap), FocusSpotlight, ContinueWatching,
 * StatusBar, AppGrid, real TV app labels/icons, and explicit proportional line-heights.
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
            val align = when (node.str("gravity")) {
                "center", "center_horizontal" -> Alignment.CenterHorizontally
                "end", "right" -> Alignment.End
                else -> Alignment.Start
            }
            Column(modifier.padding(pad), verticalArrangement = Arrangement.spacedBy(gap), horizontalAlignment = align) {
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
            val vAlign = when (node.str("gravity")) {
                "center", "center_vertical" -> Alignment.CenterVertically
                "bottom" -> Alignment.Bottom
                else -> Alignment.Top
            }
            Row(modifier.padding(pad), horizontalArrangement = Arrangement.spacedBy(gap), verticalAlignment = vAlign) {
                node.strList("children").forEach { cid ->
                    val child = doc.node(cid) ?: return@forEach
                    val w = child.float("weight", 0f)
                    val cm = when {
                        w > 0f -> Modifier.weight(w).fillMaxHeight()
                        child.component == "Divider" -> Modifier.fillMaxHeight()
                        else -> Modifier
                    }
                    RenderNode(doc, child, apps, focusedPkg, colors, fallbackCols, k, nextVisited, cm)
                }
            }
        }
        "Card" -> {
            val radius = (node.int("radius", doc.theme.cornerRadius)).dp * k
            val pad = (node.int("padding", 16) * padScale).dp * k
            val style = node.str("style", doc.theme.surfaceStyle).lowercase()
            val nodeBg = node.str("bgColor").takeIf { it.isNotEmpty() }?.let { parse(it) }
            val fill = when {
                nodeBg != null -> nodeBg.copy(alpha = 0.86f)
                doc.theme.trueBlack && style == "outline" -> Color.Transparent
                doc.theme.trueBlack -> Color(0xFF121319)
                style == "tonal" || style == "elevated" -> colors.accent.copy(alpha = if (colors.isLight) 0.16f else 0.24f)
                style == "outline" -> if (colors.isLight) Color.White.copy(alpha = 0.22f) else Color.Black.copy(alpha = 0.20f)
                style == "flat" -> colors.surface.copy(alpha = 0.80f)
                else -> colors.dockFill
            }
            val borderCol = if (style == "flat") Color.Transparent else if (style == "outline") colors.accent.copy(alpha = 0.45f) else colors.border
            Box(
                modifier
                    .clip(RoundedCornerShape(radius))
                    .background(fill)
                    .border(1.dp, borderCol, RoundedCornerShape(radius))
                    .padding(pad),
            ) {
                val cid = node.str("child").ifEmpty { node.strList("children").firstOrNull().orEmpty() }
                doc.node(cid)?.let { child ->
                    val childMod = if (child.component == "Column" || child.component == "Row") Modifier.fillMaxSize() else Modifier.fillMaxWidth()
                    RenderNode(doc, child, apps, focusedPkg, colors, fallbackCols, k, nextVisited, childMod)
                }
            }
        }
        "Spacer" -> Spacer(modifier)
        "StatusBar" -> PreviewStatusBar(doc, node, colors, k, fs, modifier)
        "ClockHero" -> PreviewClockHero(doc, node, colors, k, fs, modifier)
        "FocusSpotlight" -> PreviewSpotlight(node, apps, focusedPkg, colors, k, fs, modifier)
        "ContinueWatching" -> PreviewContinueWatching(colors, k, fs, modifier)
        "AppGrid" -> PreviewAppGrid(doc, node, apps, focusedPkg, colors, fallbackCols, k, fs, modifier)
        "Text" -> {
            val txt = node.str("text").ifEmpty { doc.dataStr("customLabel") }
            if (txt.isNotEmpty()) {
                val variant = node.str("variant", "body").lowercase()
                val baseSp = when (variant) {
                    "display" -> 32f
                    "title" -> 21f
                    "overline" -> 11.5f
                    "caption" -> 12.5f
                    else -> 15f
                }
                val sp = baseSp * k * fs
                val weight = when (variant) {
                    "display", "title" -> FontWeight.Medium
                    "overline" -> FontWeight.SemiBold
                    else -> FontWeight.Normal
                }
                val nodeCol = node.str("textColor").takeIf { it.isNotEmpty() }?.let { parse(it) }
                val ink = nodeCol ?: if (variant == "overline" || variant == "caption") colors.onBgMuted else colors.onBg
                val align = when (node.str("align")) {
                    "center" -> TextAlign.Center
                    "end", "right" -> TextAlign.End
                    else -> TextAlign.Start
                }
                Text(
                    if (variant == "overline") txt.uppercase() else txt,
                    color = ink,
                    fontSize = sp.sp,
                    lineHeight = (sp * 1.15f).sp,
                    fontWeight = weight,
                    letterSpacing = if (variant == "overline") (2.0f * k).sp else 0.sp,
                    textAlign = align,
                    maxLines = node.int("maxLines", 2),
                    overflow = TextOverflow.Ellipsis,
                    modifier = modifier,
                )
            }
        }
        "Badge" -> {
            val txt = node.str("text").ifEmpty { doc.dataStr("badge") }
            if (txt.isNotEmpty()) {
                val sp = 11f * k * fs
                Box(modifier) {
                    Text(
                        txt, color = colors.onAccent, fontSize = sp.sp, lineHeight = (sp * 1.15f).sp, maxLines = 1,
                        modifier = Modifier.clip(CircleShape).background(colors.accent.copy(alpha = 0.88f)).padding(horizontal = 10.dp * k, vertical = 4.dp * k),
                    )
                }
            }
        }
        "Divider" -> {
            if (node.str("orientation", "horizontal") == "vertical") {
                Box(modifier.width(1.dp).background(colors.divider))
            } else {
                Box(modifier.height(1.dp).background(colors.divider))
            }
        }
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

private val SAMPLE_APPS = listOf(
    "com.netflix.ninja",
    "com.amazon.amazonvideo.livingroom",
    "in.startv.hotstar",
    "com.google.android.youtube.tv",
    "com.plexapp.android",
    "com.spotify.tv.android",
    "com.android.vending",
    "org.jellyfin.androidtv",
    "com.disney.disneyplus",
    "com.apple.atve.androidtv.appletv",
    "com.hulu.livingroomplus",
    "com.twitch.android.app",
    "org.xbmc.kodi",
    "com.google.android.videos",
    "com.teamsmart.videomanager.tv",
    "com.vimeo.android.videoapp",
    "com.crunchyroll.crunchyroid",
    "com.hbo.hbonow",
)

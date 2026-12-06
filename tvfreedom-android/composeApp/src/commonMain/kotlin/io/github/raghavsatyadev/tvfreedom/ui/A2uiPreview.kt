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
import androidx.compose.foundation.layout.wrapContentWidth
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
 * supports vertical edge rails, typographic lists, corner-anchored floating docks, island/bare status bars,
 * light/dark WCAG contrast, split-flap & analog clocks, ContinueWatching, and mathematically zero-cutoff scaling.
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
                    colors.isLight -> Color(0xFFF4F1EA)
                    else -> Color(0xFF08090D)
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
            Box(Modifier.fillMaxSize().focusedDuskWash(colors.accent, colors.isLight))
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
    val padScale = when (doc.theme.density) { "airy" -> 1.12f; "compact" -> 0.84f; else -> 1f }
    val fs = doc.theme.fontScale
    val strokeW = (1.dp * k).coerceAtLeast(0.5.dp)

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
                    val mode = child.str("mode", "dock")
                    val defaultFill = child.component == "AppGrid" && mode in setOf("wall", "banner", "vrail", "list")
                    val effW = if (w > 0f) w else if (defaultFill) 1f else 0f
                    val wrapW = child.component == "Badge" || child.component == "QuickActions"
                    val cm = when {
                        effW > 0f -> Modifier.weight(effW).fillMaxWidth()
                        wrapW -> Modifier.wrapContentWidth()
                        else -> Modifier.fillMaxWidth()
                    }
                    RenderNode(doc, child, apps, focusedPkg, colors, fallbackCols, k, nextVisited, cm)
                }
            }
        }
        "Row" -> {
            val pad = (node.int("padding", 0) * padScale).dp * k
            val gap = (node.int("gap", 16) * padScale).dp * k
            val fillsH = node.float("weight", 0f) > 0f || node.id == doc.rootId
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
                        w > 0f && fillsH -> Modifier.weight(w).fillMaxHeight()
                        w > 0f -> Modifier.weight(w)
                        child.component == "Divider" && fillsH -> Modifier.fillMaxHeight()
                        child.component == "AppGrid" && child.str("mode") == "vrail" && fillsH -> Modifier.fillMaxHeight()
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
                nodeBg != null -> nodeBg.copy(alpha = 0.88f)
                doc.theme.trueBlack && style == "outline" -> Color.Transparent
                doc.theme.trueBlack -> Color(0xFF111218)
                style == "tonal" || style == "elevated" -> colors.accent.copy(alpha = if (colors.isLight) 0.14f else 0.20f)
                style == "outline" -> if (colors.isLight) Color.White.copy(alpha = 0.24f) else Color.Black.copy(alpha = 0.18f)
                style == "flat" -> colors.surface.copy(alpha = 0.80f)
                else -> colors.dockFill
            }
            val borderCol = if (style == "flat") Color.Transparent else if (style == "outline") colors.accent.copy(alpha = 0.38f) else colors.border
            Box(
                modifier
                    .clip(RoundedCornerShape(radius))
                    .background(fill)
                    .border(strokeW, borderCol, RoundedCornerShape(radius))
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
            if (txt.isNotEmpty() && k >= 0.16f) {
                val variant = node.str("variant", "body").lowercase()
                val baseSp = when (variant) {
                    "display" -> 32f
                    "title" -> 21f
                    "overline" -> 11f
                    "caption" -> 12.5f
                    else -> 15f
                }
                val sp = (baseSp * k * fs).coerceAtLeast(3f)
                val weight = when (variant) {
                    "display", "title" -> FontWeight.Medium
                    "overline" -> FontWeight.Medium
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
                    letterSpacing = if (variant == "overline") (2.2f * k).sp else 0.sp,
                    textAlign = align,
                    maxLines = node.int("maxLines", 2),
                    overflow = TextOverflow.Ellipsis,
                    modifier = modifier,
                )
            }
        }
        "Badge" -> {
            val txt = node.str("text").ifEmpty { doc.dataStr("badge") }
            if (txt.isNotEmpty() && k >= 0.18f) {
                val sp = (10.5f * k * fs).coerceAtLeast(3f)
                Box(modifier) {
                    Text(
                        txt, color = colors.onAccent, fontSize = sp.sp, lineHeight = (sp * 1.15f).sp, maxLines = 1,
                        modifier = Modifier.clip(CircleShape).background(colors.accent.copy(alpha = 0.88f)).padding(horizontal = 10.dp * k, vertical = 3.5.dp * k),
                    )
                }
            }
        }
        "Divider" -> {
            val hair = (1.dp * k).coerceAtLeast(0.5.dp)
            if (node.str("orientation", "horizontal") == "vertical") {
                Box(modifier.width(hair).background(colors.divider))
            } else {
                Box(modifier.height(hair).background(colors.divider))
            }
        }
        "QuickActions" -> PreviewPills(node, colors, k, fs)
    }
}

@Composable
private fun PreviewStatusBar(doc: A2uiDocument, node: A2uiComponent, colors: PreviewColors, k: Float, fs: Float, modifier: Modifier) {
    val label = doc.dataStr("customLabel")
    val pillStyle = node.str("pillStyle", "bare")
    val strokeW = (0.75.dp * k).coerceAtLeast(0.5.dp)

    if (pillStyle == "island") {
        Box(modifier, contentAlignment = Alignment.Center) {
            Row(
                Modifier
                    .clip(CircleShape)
                    .background(colors.dockFill)
                    .border(strokeW, colors.dockBorder, CircleShape)
                    .padding(horizontal = 16.dp * k, vertical = 7.dp * k),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp * k),
            ) {
                if (node.bool("showClock", true)) {
                    val sp = (14f * k * fs).coerceAtLeast(4f)
                    Text("9:41", color = colors.onSurface, fontSize = sp.sp, lineHeight = (sp * 1.1f).sp, fontWeight = FontWeight.Medium, maxLines = 1)
                }
                if (node.bool("showDate", false) && k >= 0.18f) {
                    val sp = (11.5f * k * fs).coerceAtLeast(3f)
                    Text("TUE 2 DEC", color = colors.onSurface.copy(alpha = 0.65f), fontSize = sp.sp, lineHeight = (sp * 1.1f).sp, maxLines = 1)
                }
                PreviewPills(node.withStr("pillStyle", "bare"), colors, k, fs)
            }
        }
        return
    }

    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            if ((node.bool("showGreeting", true) || label.isNotEmpty()) && k >= 0.18f) {
                val greet = if (label.isNotEmpty()) label.uppercase() else "GOOD EVENING"
                val sp = (10.5f * k * fs).coerceAtLeast(3f)
                Text(greet, color = colors.onBgMuted, fontSize = sp.sp, lineHeight = (sp * 1.15f).sp, letterSpacing = (2.2f * k).sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (node.bool("showClock", true) || node.bool("showDate", true)) {
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp * k)) {
                    if (node.bool("showClock", true)) {
                        val sp = (32f * k * fs).coerceAtLeast(5f)
                        Text("9:41", color = colors.onBg, fontSize = sp.sp, lineHeight = (sp * 1.05f).sp, fontWeight = FontWeight.Light, maxLines = 1)
                    }
                    if (node.bool("showDate", true) && k >= 0.18f) {
                        val sp = (11.5f * k * fs).coerceAtLeast(3f)
                        Text("TUE 2 DEC", color = colors.onBgMuted, fontSize = sp.sp, lineHeight = (sp * 1.15f).sp, maxLines = 1, modifier = Modifier.padding(bottom = 4.dp * k))
                    }
                }
            }
        }
        PreviewPills(node, colors, k, fs)
    }
}

@Composable
private fun PreviewPills(node: A2uiComponent, colors: PreviewColors, k: Float, fs: Float) {
    val pillStyle = node.str("pillStyle", "bare")
    val vertical = node.str("orientation", "horizontal") == "vertical"
    val pills = node.strList("pills").filterNot { it == "bluetooth" }.ifEmpty { listOf("inputs", "wifi", "settings") }
    val strokeW = (0.75.dp * k).coerceAtLeast(0.5.dp)
    val fill = when (pillStyle) {
        "bare" -> Color.Transparent
        "minimal" -> if (colors.hasWallpaper) colors.pillFill else Color.Transparent
        "tonal" -> colors.accent.copy(alpha = if (colors.isLight) 0.18f else 0.24f)
        else -> colors.pillFill
    }
    val ink = when (pillStyle) {
        "bare" -> colors.onBg.copy(alpha = 0.78f)
        "minimal" -> if (!colors.hasWallpaper) colors.onBg else colors.pillInk
        "tonal" -> if (colors.isLight) colors.onBg else colors.pillInk
        else -> colors.pillInk
    }

    @Composable
    fun OnePill(id: String) {
        if (pillStyle == "icon" || pillStyle == "bare" || pillStyle == "island") {
            val vec = when (id) {
                "inputs" -> Icons.Tv
                "wifi" -> Icons.Wifi
                "apps" -> Icons.Apps
                else -> Icons.Settings
            }
            val boxSz = (if (pillStyle == "bare") 28f else 34f).dp * k
            val icSz = (if (pillStyle == "bare") 17f else 16f).dp * k
            val bgMod = if (pillStyle == "bare") Modifier else Modifier.clip(CircleShape).background(fill).border(strokeW, colors.pillStroke, CircleShape)
            Box(Modifier.size(boxSz).then(bgMod), contentAlignment = Alignment.Center) {
                Icon(vec, id, tint = ink, modifier = Modifier.size(icSz))
            }
        } else {
            val sp = (11f * k * fs).coerceAtLeast(3f)
            Text(
                id.replaceFirstChar { it.uppercase() },
                color = ink,
                fontSize = sp.sp,
                lineHeight = (sp * 1.15f).sp,
                maxLines = 1,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(fill)
                    .border(strokeW, colors.pillStroke, CircleShape)
                    .padding(horizontal = 11.dp * k, vertical = 4.5.dp * k),
            )
        }
    }

    if (vertical) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp * k), horizontalAlignment = Alignment.CenterHorizontally) {
            pills.take(4).forEach { OnePill(it) }
        }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp * k), verticalAlignment = Alignment.CenterVertically) {
            pills.take(4).forEach { OnePill(it) }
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
)

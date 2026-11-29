package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.raghavsatyadev.tvfreedom.design.A2uiComponent
import io.github.raghavsatyadev.tvfreedom.design.A2uiDocument

/**
 * Live 16:9 Compose renderer of any [A2uiDocument] — matching the native Android TV A2UI renderer:
 * dynamic atmospheric backdrops, split-screen `Row`s, `ClockHero`, `FocusSpotlight`, `StatusBar`,
 * `ContinueWatching`, `AppGrid` (`dock`, `wall`, `banner`, `rail`), and custom room labels.
 */
@Composable
fun A2uiPreview(
    doc: A2uiDocument,
    apps: List<String>,
    fallbackColumns: Int = 5,
    focusedIndex: Int = 0,
    modifier: Modifier = Modifier,
) {
    val list = apps.ifEmpty { SAMPLE_APPS }
    val focusIdx = focusedIndex.coerceIn(0, (list.size - 1).coerceAtLeast(0))
    val focusedPkg = list.getOrNull(focusIdx)
    val fixedAccent = doc.theme.accent.takeIf { it.isNotEmpty() }?.let { parse(it) }
    val tint = fixedAccent ?: focusedPkg?.let { appColor(it) } ?: Color(0xFF7CA8F0)
    val trueBlack = doc.theme.trueBlack || doc.theme.backdrop == "oled"

    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(16.dp))
            .background(if (trueBlack) Color.Black else Color(0xFF07080D)),
    ) {
        val k = maxWidth / 960.dp
        if (!trueBlack) {
            BackdropLayer(doc.theme.backdrop, tint)
        }
        val root = doc.node(doc.rootId)
        if (root != null) {
            RenderNode(
                doc = doc,
                node = root,
                apps = list,
                focusedPkg = focusedPkg,
                tint = tint,
                fallbackCols = fallbackColumns,
                k = k,
                visited = emptySet(),
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun BackdropLayer(style: String, tint: Color) {
    val dark = Color(0xFF0A0B11)
    val deep = Color(0xFF06070B)
    val base = when (style) {
        "horizon" -> Brush.verticalGradient(listOf(lerp(dark, tint, 0.55f), dark, deep))
        "minimal" -> Brush.verticalGradient(listOf(lerp(dark, tint, 0.16f), deep))
        "cinema" -> Brush.verticalGradient(listOf(Color(0xFF0C0D13), Color(0xFF050608)))
        else -> Brush.verticalGradient(listOf(lerp(dark, tint, 0.28f), dark, deep))
    }
    Box(Modifier.fillMaxSize().background(base))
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
                        colors = listOf(tint.copy(alpha = 0.34f), tint.copy(alpha = 0.08f), Color.Transparent),
                        center = Offset(c1.x * 1000f, c1.y * 560f),
                        radius = 520f,
                    ),
                ),
            )
            if (style == "aurora" || style == "mesh") {
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.radialGradient(
                            colors = listOf(tint.copy(alpha = 0.22f), Color.Transparent),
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
    apps: List<String>,
    focusedPkg: String?,
    tint: Color,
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
                    RenderNode(doc, child, apps, focusedPkg, tint, fallbackCols, k, nextVisited, cm)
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
                    RenderNode(doc, child, apps, focusedPkg, tint, fallbackCols, k, nextVisited, cm)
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
                style == "outline" -> Color.Black.copy(alpha = 0.2f)
                else -> lerp(Color(0xFF151722), tint, 0.14f).copy(alpha = 0.78f)
            }
            Box(
                modifier
                    .clip(RoundedCornerShape(radius))
                    .background(fill)
                    .border(1.dp, Color.White.copy(alpha = if (style == "flat") 0f else 0.14f), RoundedCornerShape(radius))
                    .padding(pad),
            ) {
                val cid = node.str("child").ifEmpty { node.strList("children").firstOrNull().orEmpty() }
                doc.node(cid)?.let { RenderNode(doc, it, apps, focusedPkg, tint, fallbackCols, k, nextVisited, Modifier.fillMaxWidth()) }
            }
        }
        "Spacer" -> Spacer(modifier)
        "StatusBar" -> PreviewStatusBar(doc, node, tint, k, fs, modifier)
        "ClockHero" -> PreviewClockHero(doc, node, tint, k, fs, modifier)
        "FocusSpotlight" -> PreviewSpotlight(node, focusedPkg, tint, k, fs, modifier)
        "ContinueWatching" -> PreviewContinueWatching(k, fs, modifier)
        "AppGrid" -> PreviewAppGrid(doc, node, apps, focusedPkg, tint, fallbackCols, k, fs, modifier)
        "Text" -> {
            val txt = node.str("text").ifEmpty { doc.dataStr("customLabel") }
            if (txt.isNotEmpty()) {
                Text(txt, color = Color.White, fontSize = (16 * k * fs).sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = modifier)
            }
        }
        "Badge" -> {
            val txt = node.str("text").ifEmpty { doc.dataStr("badge") }
            if (txt.isNotEmpty()) {
                Box(modifier) {
                    Text(
                        txt, color = Color.White, fontSize = (11 * k * fs).sp, maxLines = 1,
                        modifier = Modifier.clip(CircleShape).background(tint.copy(alpha = 0.35f)).padding(horizontal = 10.dp * k, vertical = 4.dp * k),
                    )
                }
            }
        }
        "Divider" -> Box(modifier.height(1.dp).background(Color.White.copy(alpha = 0.16f)))
        "QuickActions" -> PreviewPills(node, tint, k, fs)
    }
}

@Composable
private fun PreviewStatusBar(doc: A2uiDocument, node: A2uiComponent, tint: Color, k: Float, fs: Float, modifier: Modifier) {
    val label = doc.dataStr("customLabel")
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            if (node.bool("showGreeting", true) || label.isNotEmpty()) {
                val greet = if (label.isNotEmpty()) "${label.uppercase()} · GOOD EVENING" else "GOOD EVENING"
                Text(greet, color = Color.White.copy(alpha = 0.6f), fontSize = (11 * k * fs).sp, letterSpacing = (2.0 * k).sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (node.bool("showClock", true) || node.bool("showDate", true)) {
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp * k)) {
                    if (node.bool("showClock", true)) {
                        Text("9:41", color = Color.White, fontSize = (36 * k * fs).sp, lineHeight = (40 * k * fs).sp, fontWeight = FontWeight.Light, maxLines = 1)
                    }
                    if (node.bool("showDate", true)) {
                        Text("MON 30 NOV", color = Color.White.copy(alpha = 0.65f), fontSize = (12 * k * fs).sp, maxLines = 1, modifier = Modifier.padding(bottom = 4.dp * k))
                    }
                }
            }
        }
        PreviewPills(node, tint, k, fs)
    }
}

@Composable
private fun PreviewPills(node: A2uiComponent, tint: Color, k: Float, fs: Float) {
    val pillStyle = node.str("pillStyle", "glass")
    val pills = node.strList("pills").ifEmpty { listOf("inputs", "wifi", "bluetooth", "settings") }
    val fill = when (pillStyle) {
        "minimal" -> Color.Transparent
        "tonal" -> lerp(Color(0xFF232531), tint, 0.3f)
        else -> Color.White.copy(alpha = 0.14f)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp * k)) {
        pills.take(4).forEach { id ->
            val text = if (pillStyle == "icon") id.take(1).uppercase() else id.replaceFirstChar { it.uppercase() }
            Text(
                text, color = Color.White.copy(alpha = 0.9f), fontSize = (11.5f * k * fs).sp, maxLines = 1,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(fill)
                    .border(0.75.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                    .padding(horizontal = (if (pillStyle == "icon") 8 else 12).dp * k, vertical = 5.dp * k),
            )
        }
    }
}

@Composable
private fun PreviewClockHero(doc: A2uiDocument, node: A2uiComponent, tint: Color, k: Float, fs: Float, modifier: Modifier) {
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
                    Dial(tint, k, Modifier.size(dialDp.dp * k))
                    if (node.bool("showDate", true)) {
                        Column {
                            Text("Monday", color = Color.White, fontSize = (24 * k * fs).sp, fontWeight = FontWeight.Light, maxLines = 1)
                            Text("30 November", color = Color.White.copy(alpha = 0.65f), fontSize = (14 * k * fs).sp, maxLines = 1)
                        }
                    }
                }
            }
            "stacked" -> {
                val sp = when (size) { "sm" -> 48f; "md" -> 58f; "xl" -> 76f; else -> 66f } * k * fs
                Text("09\n41", color = Color.White, fontSize = sp.sp, lineHeight = (sp * 0.94f).sp, fontWeight = FontWeight.SemiBold)
                Box(Modifier.padding(vertical = 6.dp * k).size(36.dp * k, 3.dp * k).clip(CircleShape).background(tint))
                if (node.bool("showDate", true)) {
                    Text("Monday, 30 November", color = Color.White.copy(alpha = 0.65f), fontSize = (13 * k * fs).sp, maxLines = 1)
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
                Text("9:41", color = Color.White, fontSize = sp.sp, lineHeight = (sp * 1.05f).sp, fontWeight = FontWeight.Light, maxLines = 1)
                if (node.bool("showDate", true)) {
                    Text("Monday, 30 November", color = Color.White.copy(alpha = 0.65f), fontSize = (13.5f * k * fs).sp, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun PreviewSpotlight(node: A2uiComponent, focusedPkg: String?, tint: Color, k: Float, fs: Float, modifier: Modifier) {
    val variant = node.str("variant", "cinematic")
    val align = when (node.str("align", "start")) { "center" -> Alignment.CenterHorizontally; "end" -> Alignment.End; else -> Alignment.Start }
    val title = focusedPkg?.let { appName(it) } ?: "Netflix"
    Column(modifier, horizontalAlignment = align) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp * k)) {
            if (variant != "ticker") Box(Modifier.size(3.5.dp * k, (if (variant == "minimal") 22 else 30).dp * k).clip(CircleShape).background(tint))
            val sp = when (variant) { "ticker" -> 20f; "minimal" -> 26f; else -> 34f } * k * fs
            Text(title, color = Color.White, fontSize = sp.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (node.bool("showHint", variant != "ticker")) {
            Text("Pinned favourite · Press OK to open", color = Color.White.copy(alpha = 0.55f), fontSize = (12 * k * fs).sp, maxLines = 1,
                modifier = Modifier.padding(start = (if (variant == "ticker") 0 else 14).dp * k))
        }
    }
}

@Composable
private fun PreviewContinueWatching(k: Float, fs: Float, modifier: Modifier) {
    Row(
        modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp * k),
    ) {
        Text("CONTINUE WATCHING", color = Color.White.copy(alpha = 0.50f), fontSize = (9.5f * k * fs).sp, letterSpacing = (1.6 * k).sp)
        repeat(3) { i ->
            Box(
                Modifier.size(48.dp * k, 18.dp * k).clip(RoundedCornerShape(5.dp * k))
                    .background(Color.White.copy(alpha = 0.08f + i * 0.02f))
                    .border(0.5.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(5.dp * k)),
            )
        }
    }
}

@Composable
private fun PreviewAppGrid(
    doc: A2uiDocument,
    node: A2uiComponent,
    apps: List<String>,
    focusedPkg: String?,
    tint: Color,
    fallbackCols: Int,
    k: Float,
    fs: Float,
    modifier: Modifier,
) {
    val mode = node.str("mode", "dock")
    val cols = node.int("columns", fallbackCols).coerceIn(3, 7)
    val tileStyle = if (mode == "banner") "banner" else node.str("tileStyle", "glass")
    val shape = node.str("shape", "squircle")
    val labels = node.str("labels", "always")
    val dockStyle = node.str("dockStyle", "floating")
    val r = doc.theme.cornerRadius.dp * k

    if (mode == "dock" || mode == "rail") {
        val trayMod = when {
            mode == "rail" || dockStyle == "none" -> Modifier.fillMaxWidth()
            dockStyle == "pill" -> Modifier.fillMaxWidth().clip(CircleShape).background(Color(0xB412141D)).border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape).padding(horizontal = 16.dp * k, vertical = 10.dp * k)
            dockStyle == "edge" -> Modifier.fillMaxWidth().clip(RoundedCornerShape(r + 6.dp * k)).border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(r + 6.dp * k)).padding(10.dp * k)
            else -> Modifier.fillMaxWidth().clip(RoundedCornerShape(r + 6.dp * k)).background(Color(0xA612141D)).border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(r + 6.dp * k)).padding(10.dp * k)
        }
        Row(modifier.then(trayMod), horizontalArrangement = Arrangement.spacedBy(8.dp * k)) {
            apps.take(cols).forEach { pkg ->
                PreviewTile(pkg, pkg == focusedPkg, tileStyle, shape, labels, tint, r, k, fs, Modifier.weight(1f))
            }
        }
    } else {
        val effCols = if (tileStyle == "banner") cols.coerceIn(3, 5) else cols
        val rows = if (tileStyle == "banner") 2 else 2
        Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp * k)) {
            apps.take(effCols * rows).chunked(effCols).forEach { line ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp * k)) {
                    line.forEach { pkg ->
                        PreviewTile(pkg, pkg == focusedPkg, tileStyle, shape, labels, tint, r, k, fs, Modifier.weight(1f))
                    }
                    repeat(effCols - line.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun PreviewTile(
    pkg: String,
    focused: Boolean,
    tileStyle: String,
    shape: String,
    labels: String,
    tint: Color,
    cornerRadius: androidx.compose.ui.unit.Dp,
    k: Float,
    fs: Float,
    modifier: Modifier,
) {
    val appCol = appColor(pkg)
    val tileShape = when {
        tileStyle == "banner" -> RoundedCornerShape(minOf(cornerRadius, 14.dp * k))
        shape == "circle" -> CircleShape
        shape == "rounded" -> RoundedCornerShape(minOf(cornerRadius, 14.dp * k))
        shape == "flower" -> shapeFor("flower", pkg)
        shape == "mixed" -> shapeFor("", pkg)
        else -> RoundedCornerShape(cornerRadius)
    }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        val ratio = if (tileStyle == "banner") 16f / 9f else 1f
        val fill = when (tileStyle) {
            "banner" -> Brush.linearGradient(listOf(lerp(Color(0xFF1A1D28), appCol, 0.65f), lerp(Color(0xFF0E1017), appCol, 0.25f)))
            "tinted" -> Brush.linearGradient(listOf(if (focused) tint else tint.copy(alpha = 0.55f), if (focused) tint else tint.copy(alpha = 0.45f)))
            "minimal" -> Brush.linearGradient(listOf(Color.Transparent, Color.Transparent))
            "color" -> Brush.linearGradient(listOf(lerp(Color(0xFF1A1D28), appCol, if (focused) 0.42f else 0.22f), Color(0xFF141620)))
            else -> Brush.linearGradient(listOf(Color(0xC21C1F2B), Color(0xB4141620)))
        }
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(ratio)
                .then(if (focused) Modifier.border(2.dp * k, tint, tileShape).padding(3.dp * k) else Modifier)
                .clip(tileShape)
                .background(fill)
                .border(0.75.dp, Color.White.copy(alpha = if (tileStyle == "minimal") 0f else if (focused) 0.5f else 0.14f), tileShape),
            contentAlignment = Alignment.Center,
        ) {
            if (tileStyle == "banner") {
                Text(appName(pkg), color = Color.White, fontSize = (14 * k * fs).sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 8.dp * k))
            } else {
                val badgeBg = if (tileStyle == "tinted") Color.Transparent else appCol
                val badgeInk = if (tileStyle == "tinted") Color(0xFF101014) else Color.White
                Box(
                    Modifier.fillMaxSize(0.56f).clip(RoundedCornerShape(10.dp * k)).background(badgeBg),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(appName(pkg).take(1), color = badgeInk, fontSize = (22 * k * fs).sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        val showLabel = when (labels) { "off" -> false; "focus" -> focused; else -> true }
        if (labels != "off") {
            Text(
                if (showLabel) appName(pkg) else "",
                color = Color.White.copy(alpha = if (focused) 1f else 0.72f),
                fontSize = (11.5f * k * fs).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 4.dp * k),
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

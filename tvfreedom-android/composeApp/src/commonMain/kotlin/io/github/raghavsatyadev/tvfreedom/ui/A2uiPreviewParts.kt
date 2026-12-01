package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.raghavsatyadev.tvfreedom.design.A2uiComponent
import io.github.raghavsatyadev.tvfreedom.design.A2uiDocument

/** Procedural zero-bitmap backdrops matching TV's A2uiBackdropView 1-to-1. */
@Composable
internal fun BackdropLayer(style: String, colors: PreviewColors) {
    val tint = colors.accent
    val dark = colors.customBg ?: if (colors.isLight) Color(0xFFF3F5FA) else Color(0xFF0A0B11)
    val deep = colors.customBg?.let { lerp(it, if (colors.isLight) Color.White else Color.Black, 0.22f) }
        ?: if (colors.isLight) Color(0xFFE7ECF6) else Color(0xFF050609)

    when (style) {
        "sunset" -> {
            val top = if (colors.isLight) Color(0xFFFFEDE4) else Color(0xFF28112B)
            val mid = if (colors.isLight) Color(0xFFFFD8C4) else Color(0xFF4A1B2E)
            val bot = if (colors.isLight) Color(0xFFFDF3EA) else Color(0xFF120A12)
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(top, mid, bot))))
            Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(Color(0xFFFF7A59).copy(alpha = 0.50f), Color(0xFFF5A623).copy(alpha = 0.20f), Color.Transparent), center = Offset(720f, 150f), radius = 520f)))
        }
        "ocean" -> {
            val top = if (colors.isLight) Color(0xFFE3F4FA) else Color(0xFF071D2E)
            val mid = if (colors.isLight) Color(0xFFD0EDF7) else Color(0xFF0B2C40)
            val bot = if (colors.isLight) Color(0xFFEDF8FC) else Color(0xFF050E17)
            Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(top, mid, bot))))
            Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(Color(0xFF38BDF8).copy(alpha = 0.42f), Color(0xFF0EA5E9).copy(alpha = 0.14f), Color.Transparent), center = Offset(220f, 140f), radius = 480f)))
            Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(Color(0xFF14B8A6).copy(alpha = 0.34f), Color.Transparent), center = Offset(860f, 460f), radius = 440f)))
        }
        "forest" -> {
            val top = if (colors.isLight) Color(0xFFE5F4EB) else Color(0xFF0A221A)
            val mid = if (colors.isLight) Color(0xFFD5ECDF) else Color(0xFF103024)
            val bot = if (colors.isLight) Color(0xFFF0F8F3) else Color(0xFF06110D)
            Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(top, mid, bot))))
            Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(Color(0xFF34D399).copy(alpha = 0.38f), Color.Transparent), center = Offset(780f, 130f), radius = 500f)))
            Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(Color(0xFF10B981).copy(alpha = 0.25f), Color.Transparent), center = Offset(180f, 480f), radius = 420f)))
        }
        "aurora_live" -> {
            val base = if (colors.isLight) Color(0xFFEDF1FA) else Color(0xFF090D1C)
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(base, deep))))
            Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(Color(0xFFA78BFA).copy(alpha = 0.48f), Color.Transparent), center = Offset(200f, 120f), radius = 480f)))
            Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(Color(0xFF2DD4BF).copy(alpha = 0.40f), Color.Transparent), center = Offset(780f, 160f), radius = 500f)))
            Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(tint.copy(alpha = 0.32f), Color.Transparent), center = Offset(500f, 470f), radius = 420f)))
        }
        "graphite" -> {
            val g1 = colors.customBg ?: if (colors.isLight) Color(0xFFECEEF3) else Color(0xFF1B1E26)
            val g2 = if (colors.isLight) Color(0xFFDFE3EC) else Color(0xFF0F1117)
            Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(g1, g2))))
            Canvas(Modifier.fillMaxSize()) {
                drawLine(
                    color = (if (colors.isLight) Color.Black else Color.White).copy(alpha = 0.08f),
                    start = Offset(size.width * 0.65f, 0f),
                    end = Offset(size.width * 0.35f, size.height),
                    strokeWidth = size.width * 0.14f,
                )
            }
        }
        "grid" -> {
            val top = colors.customBg ?: if (colors.isLight) Color(0xFFF2F3F8) else Color(0xFF0C081A)
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(top, lerp(top, tint, if (colors.isLight) 0.12f else 0.24f), deep))))
            Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(tint.copy(alpha = if (colors.isLight) 0.22f else 0.40f), Color.Transparent), center = Offset(500f, 200f), radius = 460f)))
            Canvas(Modifier.fillMaxSize()) {
                val lineColor = tint.copy(alpha = if (colors.isLight) 0.16f else 0.20f)
                val step = (size.width / 16f).coerceAtLeast(10f)
                var x = step
                while (x < size.width) {
                    drawLine(lineColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                    x += step
                }
                var y = step
                while (y < size.height) {
                    drawLine(lineColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                    y += step
                }
            }
        }
        "bicolor" -> {
            val canvasBg = colors.customBg ?: if (colors.isLight) Color(0xFFF3F1EA) else Color(0xFF0F121B)
            val panelBg = if (colors.isLight) lerp(canvasBg, tint, 0.20f) else lerp(canvasBg, tint, 0.32f)
            Box(Modifier.fillMaxSize().background(canvasBg))
            Canvas(Modifier.fillMaxSize()) {
                drawRect(color = panelBg, size = size.copy(width = size.width * 0.40f))
                drawLine(
                    color = tint.copy(alpha = if (colors.isLight) 0.38f else 0.48f),
                    start = Offset(size.width * 0.40f, 0f),
                    end = Offset(size.width * 0.40f, size.height),
                    strokeWidth = (size.width * 0.004f).coerceAtLeast(1.5f),
                )
            }
        }
        "halo" -> {
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(dark, deep))))
            Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(tint.copy(alpha = if (colors.isLight) 0.32f else 0.52f), tint.copy(alpha = 0.14f), Color.Transparent), center = Offset(500f, 250f), radius = 440f)))
            Canvas(Modifier.fillMaxSize()) {
                val r = size.height * 0.38f
                val strokeColor = tint.copy(alpha = if (colors.isLight) 0.18f else 0.22f)
                drawCircle(strokeColor, radius = r, center = Offset(size.width * 0.5f, size.height * 0.44f), style = androidx.compose.ui.graphics.drawscope.Stroke(width = (size.width * 0.003f).coerceAtLeast(1f)))
                drawCircle(strokeColor.copy(alpha = strokeColor.alpha * 0.55f), radius = r * 1.45f, center = Offset(size.width * 0.5f, size.height * 0.44f), style = androidx.compose.ui.graphics.drawscope.Stroke(width = (size.width * 0.002f).coerceAtLeast(1f)))
            }
        }
        "horizon" -> {
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(lerp(dark, tint, if (colors.isLight) 0.34f else 0.68f), dark, deep))))
            Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(tint.copy(alpha = if (colors.isLight) 0.28f else 0.48f), Color.Transparent), center = Offset(500f, 40f), radius = 540f)))
        }
        "minimal" -> {
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(if (colors.customBg != null) dark else lerp(dark, tint, if (colors.isLight) 0.08f else 0.16f), deep))))
        }
        "cinema" -> {
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(lerp(dark, tint, 0.12f), deep))))
            Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(tint.copy(alpha = if (colors.isLight) 0.22f else 0.42f), tint.copy(alpha = 0.10f), Color.Transparent), center = Offset(500f, 240f), radius = 500f)))
        }
        else -> {
            val base = Brush.verticalGradient(listOf(lerp(dark, tint, if (colors.isLight) 0.20f else 0.34f), dark, deep))
            Box(Modifier.fillMaxSize().background(base))
            val glowA = if (colors.isLight) 0.26f else 0.44f
            val c1 = when (style) {
                "spotlight" -> Offset(0.30f, 0.24f)
                "mesh" -> Offset(0.16f, 0.20f)
                else -> Offset(0.80f, 0.14f)
            }
            Box(
                Modifier.fillMaxSize().background(
                    Brush.radialGradient(
                        colors = listOf(tint.copy(alpha = glowA), tint.copy(alpha = glowA * 0.28f), Color.Transparent),
                        center = Offset(c1.x * 1000f, c1.y * 560f),
                        radius = 520f,
                    ),
                ),
            )
            if (style == "aurora" || style == "mesh" || style == "spotlight") {
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.radialGradient(
                            colors = listOf(tint.copy(alpha = glowA * 0.68f), Color.Transparent),
                            center = Offset(if (style == "mesh") 840f else if (style == "spotlight") 850f else 150f, 470f),
                            radius = 450f,
                        ),
                    ),
                )
            }
        }
    }
}

@Composable
internal fun PreviewClockHero(doc: A2uiDocument, node: A2uiComponent, colors: PreviewColors, k: Float, fs: Float, modifier: Modifier) {
    val variant = node.str("variant", "editorial")
    val size = node.str("size", "lg")
    val align = when (node.str("align", "start")) {
        "center" -> Alignment.CenterHorizontally
        "end" -> Alignment.End
        else -> Alignment.Start
    }
    val explicitLabel = node.str("label")
    val showGreeting = node.bool("showGreeting", false)
    Column(modifier, horizontalAlignment = align) {
        if (showGreeting || explicitLabel.isNotEmpty()) {
            val txt = explicitLabel.ifEmpty { doc.dataStr("customLabel").ifEmpty { "GOOD EVENING" } }.uppercase()
            val gSp = 11f * k * fs
            Text(txt, color = colors.onBgMuted, fontSize = gSp.sp, lineHeight = (gSp * 1.15f).sp, letterSpacing = (2.0f * k).sp, maxLines = 1, modifier = Modifier.padding(bottom = 4.dp * k))
        }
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
            "splitflap" -> {
                val tileSp = when (size) { "sm" -> 34f; "md" -> 46f; "xl" -> 66f; else -> 56f } * k * fs
                val padH = when (size) { "sm" -> 10f; "md" -> 13f; "xl" -> 18f; else -> 15f }
                val padV = when (size) { "sm" -> 6f; "md" -> 8f; "xl" -> 12f; else -> 10f }
                val r = RoundedCornerShape(10.dp * k)
                val tileBg = if (colors.isLight) Color.White.copy(alpha = 0.90f) else Color(0xFF151822).copy(alpha = 0.92f)
                val tileInk = if (colors.isLight) Color(0xFF12141C) else Color.White
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp * k)) {
                    listOf("09", "41").forEachIndexed { idx, part ->
                        if (idx == 1) {
                            Text(":", color = colors.accent, fontSize = (tileSp * 0.85f).sp, fontWeight = FontWeight.Bold)
                        }
                        Box(
                            Modifier.clip(r).background(tileBg).border(1.dp, colors.accent.copy(alpha = 0.55f), r),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                part,
                                color = tileInk,
                                fontSize = tileSp.sp,
                                lineHeight = (tileSp * 1.05f).sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = padH.dp * k, vertical = padV.dp * k),
                            )
                            Box(Modifier.matchParentSize(), contentAlignment = Alignment.Center) {
                                Box(Modifier.fillMaxWidth().height(1.dp).background(colors.divider))
                            }
                        }
                    }
                }
                if (node.bool("showDate", true)) {
                    val dSp = 12.5f * k * fs
                    Text("MONDAY, 30 NOV", color = colors.onBgMuted, fontSize = dSp.sp, lineHeight = (dSp * 1.15f).sp, letterSpacing = (1.6f * k).sp, maxLines = 1, modifier = Modifier.padding(top = 6.dp * k))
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
internal fun PreviewSpotlight(node: A2uiComponent, apps: PreviewApps, focusedPkg: String?, colors: PreviewColors, k: Float, fs: Float, modifier: Modifier) {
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

/** Compact Continue Watching strip so templates with watch rails visually differentiate in phone previews. */
@Composable
internal fun PreviewContinueWatching(colors: PreviewColors, k: Float, fs: Float, modifier: Modifier) {
    val shows = listOf("Stranger Things" to 0.72f, "Planet Earth" to 0.38f, "F1 Highlights" to 0.56f)
    val hues = listOf(Color(0xFFB91C1C), Color(0xFF0F766E), Color(0xFF1D4ED8))
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp * k)) {
        val overSp = 10.5f * k * fs
        Text("CONTINUE WATCHING", color = colors.onBgMuted, fontSize = overSp.sp, lineHeight = (overSp * 1.15f).sp, letterSpacing = (1.8f * k).sp, maxLines = 1)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp * k)) {
            shows.forEachIndexed { i, (name, prog) ->
                val shape = RoundedCornerShape(10.dp * k)
                Box(
                    Modifier
                        .weight(1f)
                        .aspectRatio(16f / 7.5f)
                        .clip(shape)
                        .background(Brush.linearGradient(listOf(lerp(Color(0xFF151822), hues[i], 0.52f), Color(0xFF0C0E16))))
                        .border(0.75.dp, colors.border, shape)
                        .padding(horizontal = 8.dp * k, vertical = 6.dp * k),
                ) {
                    val tSp = 11f * k * fs
                    Text(name, color = Color.White, fontSize = tSp.sp, lineHeight = (tSp * 1.15f).sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.align(Alignment.TopStart))
                    Box(Modifier.fillMaxWidth().height(3.dp * k).clip(CircleShape).background(Color.White.copy(alpha = 0.22f)).align(Alignment.BottomStart)) {
                        Box(Modifier.fillMaxWidth(prog).height(3.dp * k).clip(CircleShape).background(colors.accent))
                    }
                }
            }
        }
    }
}

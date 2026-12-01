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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.raghavsatyadev.tvfreedom.design.A2uiComponent
import io.github.raghavsatyadev.tvfreedom.design.A2uiDocument

/** Refined, restrained zero-bitmap backdrops matching TV's A2uiBackdropView 1-to-1. */
@Composable
internal fun BackdropLayer(style: String, colors: PreviewColors) {
    val tint = colors.accent
    val dark = colors.customBg ?: if (colors.isLight) Color(0xFFF4F1EA) else Color(0xFF0E1015)
    val deep = colors.customBg?.let { lerp(it, if (colors.isLight) Color.White else Color.Black, if (colors.isLight) 0.14f else 0.24f) }
        ?: if (colors.isLight) Color(0xFFEBE7DF) else Color(0xFF07080B)

    when (style) {
        "sunset" -> {
            val top = if (colors.isLight) Color(0xFFFAF0E6) else Color(0xFF1F111D)
            val mid = if (colors.isLight) Color(0xFFF6DFCF) else Color(0xFF331823)
            val bot = if (colors.isLight) Color(0xFFFBF5EE) else Color(0xFF100A0F)
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(top, mid, bot))))
            Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(Color(0xFFE87B5A).copy(alpha = 0.34f), Color(0xFFE8A45C).copy(alpha = 0.12f), Color.Transparent), center = Offset(720f, 150f), radius = 580f)))
        }
        "ocean" -> {
            val top = if (colors.isLight) Color(0xFFEBF4F8) else Color(0xFF081824)
            val mid = if (colors.isLight) Color(0xFFDDECF3) else Color(0xFF0C2332)
            val bot = if (colors.isLight) Color(0xFFF2F8FA) else Color(0xFF060E15)
            Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(top, mid, bot))))
            Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(Color(0xFF38BDF8).copy(alpha = 0.24f), Color.Transparent), center = Offset(240f, 140f), radius = 560f)))
            Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(Color(0xFF14B8A6).copy(alpha = 0.20f), Color.Transparent), center = Offset(860f, 460f), radius = 480f)))
        }
        "forest" -> {
            val top = if (colors.isLight) Color(0xFFECF3EE) else Color(0xFF0A1914)
            val mid = if (colors.isLight) Color(0xFFE1ECE4) else Color(0xFF10241C)
            val bot = if (colors.isLight) Color(0xFFF3F7F4) else Color(0xFF060E0B)
            Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(top, mid, bot))))
            Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(Color(0xFF34D399).copy(alpha = 0.22f), Color.Transparent), center = Offset(780f, 140f), radius = 540f)))
        }
        "aurora_live" -> {
            val base = if (colors.isLight) Color(0xFFEFF2F8) else Color(0xFF0A0D16)
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(base, deep))))
            Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(Color(0xFF8B7CE8).copy(alpha = 0.28f), Color.Transparent), center = Offset(220f, 130f), radius = 540f)))
            Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(Color(0xFF2CB5A5).copy(alpha = 0.24f), Color.Transparent), center = Offset(780f, 180f), radius = 560f)))
        }
        "graphite" -> {
            val g1 = colors.customBg ?: if (colors.isLight) Color(0xFFEAE8E2) else Color(0xFF16181E)
            val g2 = if (colors.isLight) Color(0xFFE1DFD8) else Color(0xFF0E1015)
            Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(g1, g2))))
            Canvas(Modifier.fillMaxSize()) {
                drawLine(
                    color = (if (colors.isLight) Color.Black else Color.White).copy(alpha = 0.045f),
                    start = Offset(size.width * 0.68f, 0f),
                    end = Offset(size.width * 0.36f, size.height),
                    strokeWidth = size.width * 0.16f,
                )
            }
        }
        "grid" -> {
            val top = colors.customBg ?: if (colors.isLight) Color(0xFFF3F2EE) else Color(0xFF0D0F15)
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(top, lerp(top, deep, 0.45f)))))
            Canvas(Modifier.fillMaxSize()) {
                val lineColor = (if (colors.isLight) Color(0xFF18191D) else tint).copy(alpha = if (colors.isLight) 0.075f else 0.11f)
                val step = (size.width / 18f).coerceAtLeast(8f)
                var x = step
                while (x < size.width) {
                    drawLine(lineColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 0.8f)
                    x += step
                }
                var y = step
                while (y < size.height) {
                    drawLine(lineColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 0.8f)
                    y += step
                }
            }
        }
        "bicolor" -> {
            val canvasBg = colors.customBg ?: if (colors.isLight) Color(0xFFF2F4F8) else Color(0xFF0F1117)
            val panelBg = if (colors.isLight) lerp(canvasBg, tint, 0.12f) else lerp(canvasBg, tint, 0.18f)
            Box(Modifier.fillMaxSize().background(canvasBg))
            Canvas(Modifier.fillMaxSize()) {
                val splitX = size.width * 0.36f
                drawRect(color = panelBg, size = size.copy(width = splitX))
                drawLine(
                    color = (if (colors.isLight) Color.Black else Color.White).copy(alpha = 0.10f),
                    start = Offset(splitX, 0f),
                    end = Offset(splitX, size.height),
                    strokeWidth = 1f,
                )
            }
        }
        "halo" -> {
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(dark, deep))))
            Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(tint.copy(alpha = if (colors.isLight) 0.16f else 0.24f), Color.Transparent), center = Offset(500f, 260f), radius = 460f)))
            Canvas(Modifier.fillMaxSize()) {
                val r = size.height * 0.36f
                val ring = (if (colors.isLight) Color.Black else Color.White).copy(alpha = 0.09f)
                drawCircle(ring, radius = r, center = Offset(size.width * 0.5f, size.height * 0.48f), style = Stroke(width = 1f))
                drawCircle(ring.copy(alpha = 0.05f), radius = r * 1.48f, center = Offset(size.width * 0.5f, size.height * 0.48f), style = Stroke(width = 1f))
            }
        }
        "horizon" -> {
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(lerp(dark, tint, if (colors.isLight) 0.20f else 0.38f), dark, deep))))
            Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(tint.copy(alpha = if (colors.isLight) 0.16f else 0.28f), Color.Transparent), center = Offset(500f, 20f), radius = 580f)))
        }
        "minimal" -> {
            val start = if (colors.customBg != null) dark else lerp(dark, tint, if (colors.isLight) 0.04f else 0.08f)
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(start, deep))))
        }
        "cinema" -> {
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(lerp(dark, tint, 0.08f), deep))))
            Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(tint.copy(alpha = if (colors.isLight) 0.14f else 0.24f), Color.Transparent), center = Offset(500f, 220f), radius = 540f)))
        }
        else -> {
            val base = Brush.verticalGradient(listOf(lerp(dark, tint, if (colors.isLight) 0.12f else 0.20f), dark, deep))
            Box(Modifier.fillMaxSize().background(base))
            val glowA = if (colors.isLight) 0.16f else 0.28f
            val c1 = when (style) {
                "spotlight" -> Offset(0.28f, 0.24f)
                "mesh" -> Offset(0.18f, 0.22f)
                else -> Offset(0.78f, 0.16f)
            }
            Box(
                Modifier.fillMaxSize().background(
                    Brush.radialGradient(
                        colors = listOf(tint.copy(alpha = glowA), Color.Transparent),
                        center = Offset(c1.x * 1000f, c1.y * 560f),
                        radius = 560f,
                    ),
                ),
            )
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
    val showMicro = k >= 0.18f
    Column(modifier, horizontalAlignment = align) {
        if ((showGreeting || explicitLabel.isNotEmpty()) && showMicro) {
            val txt = explicitLabel.ifEmpty { doc.dataStr("customLabel").ifEmpty { "GOOD EVENING" } }.uppercase()
            val gSp = (11f * k * fs).coerceAtLeast(3f)
            Text(txt, color = colors.onBgMuted, fontSize = gSp.sp, lineHeight = (gSp * 1.15f).sp, letterSpacing = (2.2f * k).sp, maxLines = 1, modifier = Modifier.padding(bottom = 4.dp * k))
        }
        when (variant) {
            "analog" -> {
                val dialDp = when (size) { "sm" -> 84f; "md" -> 110f; "xl" -> 152f; else -> 128f }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp * k)) {
                    Dial(colors.accent, k, Modifier.size(dialDp.dp * k), ink = colors.onBg)
                    if (node.bool("showDate", true) && showMicro) {
                        Column {
                            val dSp = (22f * k * fs).coerceAtLeast(4f)
                            val mSp = (13f * k * fs).coerceAtLeast(3f)
                            Text("Tuesday", color = colors.onBg, fontSize = dSp.sp, lineHeight = (dSp * 1.12f).sp, fontWeight = FontWeight.Light, maxLines = 1)
                            Text("2 December", color = colors.onBgMuted, fontSize = mSp.sp, lineHeight = (mSp * 1.15f).sp, maxLines = 1)
                        }
                    }
                }
            }
            "splitflap" -> {
                val tileSp = (when (size) { "sm" -> 34f; "md" -> 46f; "xl" -> 64f; else -> 54f } * k * fs).coerceAtLeast(6f)
                val padH = when (size) { "sm" -> 10f; "md" -> 13f; "xl" -> 17f; else -> 15f }
                val padV = when (size) { "sm" -> 6f; "md" -> 8f; "xl" -> 11f; else -> 9f }
                val r = RoundedCornerShape(10.dp * k)
                val strokeW = (1.dp * k).coerceAtLeast(0.5.dp)
                val tileBg = if (colors.isLight) Color.White.copy(alpha = 0.94f) else Color(0xFF161922).copy(alpha = 0.94f)
                val tileInk = if (colors.isLight) Color(0xFF14151A) else Color.White
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp * k)) {
                    listOf("09", "41").forEachIndexed { idx, part ->
                        if (idx == 1) Text(":", color = colors.accent, fontSize = (tileSp * 0.82f).sp, fontWeight = FontWeight.SemiBold)
                        Box(
                            Modifier.clip(r).background(tileBg).border(strokeW, colors.border, r),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                part,
                                color = tileInk,
                                fontSize = tileSp.sp,
                                lineHeight = (tileSp * 1.04f).sp,
                                fontWeight = FontWeight.Medium,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = padH.dp * k, vertical = padV.dp * k),
                            )
                            Box(Modifier.matchParentSize(), contentAlignment = Alignment.Center) {
                                Box(Modifier.fillMaxWidth().height(strokeW).background(colors.divider))
                            }
                        }
                    }
                }
                if (node.bool("showDate", true) && showMicro) {
                    val dSp = (12f * k * fs).coerceAtLeast(3f)
                    Text("TUESDAY, 2 DEC", color = colors.onBgMuted, fontSize = dSp.sp, lineHeight = (dSp * 1.15f).sp, letterSpacing = (1.8f * k).sp, maxLines = 1, modifier = Modifier.padding(top = 6.dp * k))
                }
            }
            "stacked" -> {
                val sp = (when (size) { "sm" -> 46f; "md" -> 58f; "xl" -> 76f; else -> 66f } * k * fs).coerceAtLeast(7f)
                Text("09\n41", color = colors.onBg, fontSize = sp.sp, lineHeight = (sp * 0.92f).sp, fontWeight = FontWeight.Medium, letterSpacing = (-1.5f * k).sp)
                Box(Modifier.padding(vertical = 6.dp * k).size(28.dp * k, (2.5f * k).dp.coerceAtLeast(1.dp)).clip(CircleShape).background(colors.accent))
                if (node.bool("showDate", true) && showMicro) {
                    val dSp = (12.5f * k * fs).coerceAtLeast(3f)
                    Text("Tuesday, 2 December", color = colors.onBgMuted, fontSize = dSp.sp, lineHeight = (dSp * 1.15f).sp, maxLines = 1)
                }
            }
            else -> {
                val sp = (when {
                    variant == "compact" -> 38f
                    size == "sm" -> 52f
                    size == "md" -> 72f
                    size == "xl" -> 96f
                    else -> 82f
                } * k * fs).coerceAtLeast(7f)
                Text("9:41", color = colors.onBg, fontSize = sp.sp, lineHeight = (sp * 1.02f).sp, fontWeight = FontWeight.ExtraLight, letterSpacing = (-2f * k).sp, maxLines = 1)
                if (node.bool("showDate", true) && showMicro) {
                    val dSp = (13f * k * fs).coerceAtLeast(3f)
                    Text("Tuesday, 2 December", color = colors.onBgMuted, fontSize = dSp.sp, lineHeight = (dSp * 1.15f).sp, maxLines = 1)
                }
            }
        }
    }
}

@Composable
internal fun PreviewSpotlight(node: A2uiComponent, apps: PreviewApps, focusedPkg: String?, colors: PreviewColors, k: Float, fs: Float, modifier: Modifier) {
    val variant = node.str("variant", "stage")
    val align = when (node.str("align", "start")) { "center" -> Alignment.CenterHorizontally; "end" -> Alignment.End; else -> Alignment.Start }
    val title = focusedPkg?.let { apps.label(it) } ?: "Netflix"
    val showMicro = k >= 0.18f
    Column(modifier, horizontalAlignment = align) {
        if (variant == "corner" && showMicro) {
            val oSp = (10f * k * fs).coerceAtLeast(3f)
            Text("SELECTED", color = colors.onBgMuted, fontSize = oSp.sp, lineHeight = (oSp * 1.15f).sp, letterSpacing = (2.2f * k).sp, maxLines = 1)
        }
        val sp = (when (variant) {
            "stage" -> 48f
            "cinematic" -> 36f
            "corner" -> 28f
            "minimal" -> 24f
            else -> 18f
        } * k * fs).coerceAtLeast(5f)
        val weight = when (variant) {
            "stage" -> FontWeight.Light
            "cinematic", "corner" -> FontWeight.Medium
            else -> FontWeight.Normal
        }
        Text(
            title,
            color = colors.onBg,
            fontSize = sp.sp,
            lineHeight = (sp * 1.08f).sp,
            fontWeight = weight,
            letterSpacing = (-0.8f * k).sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (node.bool("showHint", variant == "stage") && showMicro) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp * k), modifier = Modifier.padding(top = 3.dp * k)) {
                Box(Modifier.size((6f * k).dp.coerceAtLeast(2.dp)).clip(CircleShape).background(colors.accent))
                val hSp = (11.5f * k * fs).coerceAtLeast(3f)
                Text("Ready to launch", color = colors.onBgMuted, fontSize = hSp.sp, lineHeight = (hSp * 1.15f).sp, maxLines = 1)
            }
        }
    }
}

/** Compact Continue Watching strip with thin editorial framing. */
@Composable
internal fun PreviewContinueWatching(colors: PreviewColors, k: Float, fs: Float, modifier: Modifier) {
    val shows = listOf("Severance" to 0.72f, "Planet Earth" to 0.38f, "F1 Drive" to 0.56f)
    val hues = listOf(Color(0xFF334155), Color(0xFF0F766E), Color(0xFF7C2D12))
    val strokeW = (0.75.dp * k).coerceAtLeast(0.5.dp)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(5.dp * k)) {
        if (k >= 0.18f) {
            val overSp = (10f * k * fs).coerceAtLeast(3f)
            Text("CONTINUE WATCHING", color = colors.onBgMuted, fontSize = overSp.sp, lineHeight = (overSp * 1.15f).sp, letterSpacing = (2.0f * k).sp, maxLines = 1)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp * k)) {
            shows.forEachIndexed { i, (name, prog) ->
                val shape = RoundedCornerShape(10.dp * k)
                Box(
                    Modifier
                        .weight(1f)
                        .aspectRatio(16f / 7.2f)
                        .clip(shape)
                        .background(Brush.linearGradient(listOf(lerp(Color(0xFF14161D), hues[i], 0.45f), Color(0xFF0A0C11))))
                        .border(strokeW, colors.border, shape)
                        .padding(horizontal = 8.dp * k, vertical = 5.dp * k),
                ) {
                    if (k >= 0.18f) {
                        val tSp = (10.5f * k * fs).coerceAtLeast(3f)
                        Text(name, color = Color.White.copy(alpha = 0.92f), fontSize = tSp.sp, lineHeight = (tSp * 1.15f).sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.align(Alignment.TopStart))
                    }
                    val barH = (2.5f * k).dp.coerceAtLeast(1.dp)
                    Box(Modifier.fillMaxWidth().height(barH).clip(CircleShape).background(Color.White.copy(alpha = 0.22f)).align(Alignment.BottomStart)) {
                        Box(Modifier.fillMaxWidth(prog).height(barH).clip(CircleShape).background(colors.accent))
                    }
                }
            }
        }
    }
}

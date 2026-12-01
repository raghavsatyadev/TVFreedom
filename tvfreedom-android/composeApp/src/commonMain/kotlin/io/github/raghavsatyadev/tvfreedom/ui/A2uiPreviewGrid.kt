package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.raghavsatyadev.tvfreedom.design.A2uiComponent
import io.github.raghavsatyadev.tvfreedom.design.A2uiDocument

internal data class PreviewApps(
    val list: List<String>,
    val labels: Map<String, String>,
    val icons: Map<String, ByteArray>,
) {
    fun label(pkg: String): String = labels[pkg]?.takeIf { it.isNotBlank() } ?: appName(pkg)
}

@Composable
internal fun PreviewAppGrid(
    doc: A2uiDocument,
    node: A2uiComponent,
    apps: PreviewApps,
    focusedPkg: String?,
    colors: PreviewColors,
    fallbackCols: Int,
    k: Float,
    fs: Float,
    modifier: Modifier,
) {
    val mode = node.str("mode", "dock")
    val cols = node.int("columns", fallbackCols).coerceIn(2, 7)
    val tileStyle = if (mode == "banner") "banner" else node.str("tileStyle", "glass")
    val shape = node.str("shape", "squircle")
    val labels = node.str("labels", "always")
    val focusStyle = node.str("focusStyle", "glow")
    val dockStyle = node.str("dockStyle", "floating")
    val r = doc.theme.cornerRadius.dp * k
    val labelInk = if (mode == "dock" && dockStyle != "none" && dockStyle != "edge") colors.onSurface else colors.onBg

    if (mode == "dock" || mode == "rail") {
        val trayMod = when {
            mode == "rail" || dockStyle == "none" -> Modifier.fillMaxWidth()
            dockStyle == "pill" -> Modifier.fillMaxWidth().clip(CircleShape).background(colors.dockFill).border(1.dp, colors.dockBorder, CircleShape).padding(horizontal = 16.dp * k, vertical = 10.dp * k)
            dockStyle == "edge" -> Modifier.fillMaxWidth().clip(RoundedCornerShape(r + 6.dp * k)).border(1.2.dp, colors.dockBorder, RoundedCornerShape(r + 6.dp * k)).padding(10.dp * k)
            else -> Modifier.fillMaxWidth().clip(RoundedCornerShape(r + 6.dp * k)).background(colors.dockFill).border(1.dp, colors.dockBorder, RoundedCornerShape(r + 6.dp * k)).padding(10.dp * k)
        }
        Row(modifier.then(trayMod), horizontalArrangement = Arrangement.spacedBy(8.dp * k)) {
            apps.list.take(cols).forEach { pkg ->
                PreviewTile(pkg, apps, pkg == focusedPkg, tileStyle, shape, labels, focusStyle, colors, labelInk, r, k, fs, Modifier.weight(1f))
            }
        }
    } else {
        val effCols = if (tileStyle == "banner") cols.coerceIn(2, 5) else cols
        val hasHero = doc.firstOf("ClockHero")?.bool("visible", true) == true ||
            doc.firstOf("ContinueWatching")?.bool("visible", true) == true
        val inSplit = doc.components.any { it.component == "Row" }
        val rows = when {
            tileStyle == "banner" && effCols == 2 -> 3
            tileStyle == "banner" -> 2
            inSplit -> 3
            !hasHero && effCols >= 5 -> 3
            else -> 2
        }
        Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp * k)) {
            apps.list.take(effCols * rows).chunked(effCols).forEach { line ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp * k)) {
                    line.forEach { pkg ->
                        PreviewTile(pkg, apps, pkg == focusedPkg, tileStyle, shape, labels, focusStyle, colors, labelInk, r, k, fs, Modifier.weight(1f))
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
    apps: PreviewApps,
    focused: Boolean,
    tileStyle: String,
    shape: String,
    labels: String,
    focusStyle: String,
    colors: PreviewColors,
    labelInk: Color,
    cornerRadius: Dp,
    k: Float,
    fs: Float,
    modifier: Modifier,
) {
    val label = apps.label(pkg)
    val iconBytes = apps.icons[pkg]
    val iconBmp = remember(iconBytes) { iconBytes?.let { decodeImage(it, maxWidth = 128) } }
    val appCol = appColor(pkg)
    val tint = colors.accent
    val tileShape = when {
        tileStyle == "banner" -> RoundedCornerShape(minOf(cornerRadius, 14.dp * k))
        shape == "circle" -> CircleShape
        shape == "sharp" -> RoundedCornerShape(6.dp * k)
        shape == "rounded" -> RoundedCornerShape(minOf(cornerRadius, 14.dp * k))
        shape == "flower" -> shapeFor("flower", pkg)
        shape == "mixed" -> shapeFor("", pkg)
        else -> RoundedCornerShape(cornerRadius)
    }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        val fill = when (tileStyle) {
            "banner" -> Brush.linearGradient(listOf(lerp(Color(0xFF1A1D28), appCol, 0.68f), lerp(Color(0xFF0E1017), appCol, 0.28f)))
            "tinted" -> Brush.linearGradient(listOf(if (focused) tint else tint.copy(alpha = if (colors.isLight) 0.24f else 0.48f), if (focused) tint else tint.copy(alpha = if (colors.isLight) 0.16f else 0.36f)))
            "minimal" -> Brush.linearGradient(listOf(Color.Transparent, Color.Transparent))
            "color" -> if (colors.isLight) {
                Brush.verticalGradient(listOf(lerp(Color(0xFFF5F6FA), appCol, if (focused) 0.38f else 0.22f), lerp(Color(0xFFE9ECF5), appCol, 0.15f)))
            } else {
                Brush.verticalGradient(listOf(lerp(Color(0xFF222534), appCol, if (focused) 0.56f else 0.34f), lerp(Color(0xFF12141D), appCol, 0.18f)))
            }
            else -> if (colors.isLight) {
                Brush.verticalGradient(listOf(lerp(Color(0xFFFAFBFE), appCol, if (focused) 0.34f else 0.18f).copy(alpha = 0.92f), lerp(Color(0xFFEDF0F7), appCol, 0.12f).copy(alpha = 0.86f)))
            } else {
                Brush.verticalGradient(listOf(lerp(Color(0xFF2A2D3C), appCol, if (focused) 0.44f else 0.24f).copy(alpha = 0.88f), lerp(Color(0xFF13151E), appCol, 0.14f).copy(alpha = 0.80f)))
            }
        }
        val tileStroke = when {
            tileStyle == "minimal" -> Color.Transparent
            focused -> tint.copy(alpha = 0.90f)
            colors.isLight -> Color.Black.copy(alpha = 0.14f)
            else -> Color.White.copy(alpha = 0.22f)
        }
        val focusMod = if (!focused) Modifier else when (focusStyle) {
            "ring" -> Modifier.border(2.5.dp * k, tint, tileShape).padding(3.5.dp * k)
            "glass" -> Modifier.clip(tileShape).background((if (colors.isLight) Color.Black else Color.White).copy(alpha = 0.16f)).border(1.5.dp * k, if (colors.isLight) Color(0xFF12141C) else Color.White, tileShape).padding(3.dp * k)
            "elevate" -> Modifier.clip(tileShape).background(tint.copy(alpha = 0.20f)).border(2.dp * k, if (colors.isLight) tint else Color.White, tileShape).padding(2.5.dp * k)
            else -> Modifier.clip(tileShape).background(tint.copy(alpha = 0.28f)).border(2.2.dp * k, tint, tileShape).padding(3.dp * k)
        }
        Box(
            Modifier
                .then(
                    if (tileStyle == "banner") Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                    else Modifier.fillMaxWidth().sizeIn(maxWidth = (92f * k).dp, maxHeight = (92f * k).dp).aspectRatio(1f),
                )
                .then(focusMod)
                .clip(tileShape)
                .background(fill)
                .border(0.75.dp, tileStroke, tileShape),
            contentAlignment = Alignment.Center,
        ) {
            if (tileStyle == "banner") {
                val bSp = 13.5f * k * fs
                Row(
                    Modifier.padding(horizontal = 8.dp * k),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp * k),
                ) {
                    if (iconBmp != null) {
                        Image(iconBmp, label, contentScale = ContentScale.Fit, modifier = Modifier.size(28.dp * k).clip(RoundedCornerShape(6.dp * k)))
                    }
                    Text(label, color = Color.White, fontSize = bSp.sp, lineHeight = (bSp * 1.15f).sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            } else if (iconBmp != null && tileStyle != "tinted") {
                val iconClip = when (shape) {
                    "circle" -> CircleShape
                    "sharp" -> RoundedCornerShape(4.dp * k)
                    else -> RoundedCornerShape(14.dp * k)
                }
                Image(iconBmp, label, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize(0.68f).clip(iconClip))
            } else {
                val badgeBg = if (tileStyle == "tinted") Color.Transparent else appCol
                val badgeInk = if (tileStyle == "tinted") {
                    if (focused) colors.onAccent else colors.onBg
                } else Color.White
                val lSp = 24f * k * fs
                Box(
                    Modifier.fillMaxSize(0.66f).clip(if (shape == "sharp") RoundedCornerShape(4.dp * k) else RoundedCornerShape(14.dp * k)).background(badgeBg),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(label.take(1), color = badgeInk, fontSize = lSp.sp, lineHeight = (lSp * 1.1f).sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        val showLabel = when (labels) { "off" -> false; "focus" -> focused; else -> true }
        if (labels != "off") {
            val tSp = 11.5f * k * fs
            Text(
                if (showLabel) label else "",
                color = labelInk.copy(alpha = if (focused) 1f else 0.78f),
                fontSize = tSp.sp,
                lineHeight = (tSp * 1.15f).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 4.dp * k),
            )
        }
    }
}

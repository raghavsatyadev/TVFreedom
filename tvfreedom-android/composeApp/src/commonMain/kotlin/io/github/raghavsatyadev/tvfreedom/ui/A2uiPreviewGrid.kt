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

/**
 * Mathematically zero-cutoff A2UI AppGrid preview renderer. Supports: `dock` (stretch or compact
 * corner/center island), `rail`, `vrail` (vertical edge rail), `list` (Niagara/Dieter Rams
 * typographic vertical list), `wall`, and `banner` — all sized to fit cleanly inside
 * [BoxWithConstraints] without ever slicing icons or labels.
 */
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
  val mode = node.str("mode", "dock").lowercase()
  val cols = node.int("columns", fallbackCols).coerceIn(1, 7)
  val tileStyle = if (mode == "banner") "banner" else node.str("tileStyle", "glass").lowercase()
  val shape = node.str("shape", "squircle").lowercase()
  val labels = node.str("labels", "always").lowercase()
  val focusStyle = node.str("focusStyle", "glow").lowercase()
  val dockStyle = node.str("dockStyle", "floating").lowercase()
  val dockAlign = node.str("dockAlign", "stretch").lowercase()
  val maxVis = node.int("maxVisible", cols).coerceIn(3, 15)
  val r = doc.theme.cornerRadius.dp * k
  val strokeW = (1.dp * k).coerceAtLeast(0.5.dp)
  val labelInk =
    if (mode in setOf("dock", "vrail") && dockStyle != "none" && dockStyle != "edge")
      colors.onSurface
    else colors.onBg

  when (mode) {
    "vrail" ->
      PreviewVerticalRail(
        apps,
        focusedPkg,
        maxVis.coerceIn(4, 6),
        tileStyle,
        shape,
        focusStyle,
        dockStyle,
        colors,
        r,
        strokeW,
        k,
        fs,
        modifier,
      )
    "list" -> PreviewTextList(apps, focusedPkg, maxVis.coerceIn(4, 6), colors, k, fs, modifier)
    "dock",
    "rail" -> {
      val count = maxVis.coerceIn(3, 7)
      val showLabels = labels != "off" && k >= 0.16f
      BoxWithConstraints(modifier) {
        val availW = maxWidth
        val gap = 10.dp * k
        val padH =
          (if (dockStyle == "pill") 18f else if (dockStyle == "none" || mode == "rail") 0f else 12f)
            .dp * k
        val padV = (if (dockStyle == "none" || mode == "rail") 2f else 10f).dp * k
        val maxSlot = ((availW - padH * 2 - gap * (count - 1)) / count).coerceAtLeast(8.dp)
        val targetTile = minOf(maxSlot, (if (dockAlign == "stretch") 86f else 74f).dp * k)
        val trayShape = if (dockStyle == "pill") CircleShape else RoundedCornerShape(r + 6.dp * k)
        val trayMod =
          when {
            mode == "rail" || dockStyle == "none" -> Modifier.padding(vertical = padV)
            dockStyle == "edge" ->
              Modifier.clip(trayShape)
                .border(strokeW, colors.dockBorder, trayShape)
                .padding(horizontal = padH, vertical = padV)
            else ->
              Modifier.clip(trayShape)
                .background(colors.dockFill)
                .border(strokeW, colors.dockBorder, trayShape)
                .padding(horizontal = padH, vertical = padV)
          }
        val hAlign =
          when (dockAlign) {
            "center" -> Alignment.Center
            "end",
            "right" -> Alignment.CenterEnd
            else -> Alignment.CenterStart
          }
        Box(Modifier.fillMaxWidth(), contentAlignment = hAlign) {
          Row(
            (if (dockAlign == "stretch") Modifier.fillMaxWidth() else Modifier).then(trayMod),
            horizontalArrangement =
              if (dockAlign == "stretch") Arrangement.SpaceEvenly else Arrangement.spacedBy(gap),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            apps.list.take(count).forEach { pkg ->
              PreviewTile(
                pkg = pkg,
                apps = apps,
                focused = pkg == focusedPkg,
                tileStyle = tileStyle,
                shape = shape,
                labels = if (showLabels) labels else "off",
                focusStyle = focusStyle,
                colors = colors,
                labelInk = labelInk,
                cornerRadius = r,
                tileSize = targetTile,
                bannerWidth = null,
                k = k,
                fs = fs,
                modifier =
                  if (dockAlign == "stretch") Modifier.weight(1f)
                  else Modifier.width(targetTile + 8.dp * k),
              )
            }
          }
        }
      }
    }
    else -> {
      // Wall or Banner: measure BOTH width and height so bottom row NEVER cuts off!
      val effCols = if (tileStyle == "banner") cols.coerceIn(2, 4) else cols.coerceIn(2, 6)
      BoxWithConstraints(modifier) {
        val gap = 10.dp * k
        val showLbl = labels != "off" && k >= 0.16f
        val lblH = if (showLbl) 17.dp * k else 0.dp
        val cellW = ((maxWidth - gap * (effCols - 1)) / effCols).coerceAtLeast(10.dp)
        val wantRows = if (tileStyle == "banner") 2 else if (effCols >= 5) 3 else 2
        val availH = maxHeight
        val rows =
          if (availH > 0.dp && availH < Dp.Infinity) {
            val perRowH =
              if (tileStyle == "banner") cellW * (9f / 16f) + lblH
              else minOf(cellW, 88.dp * k) + lblH
            val fit = ((availH + gap) / (perRowH + gap)).toInt().coerceIn(1, wantRows)
            fit
          } else wantRows
        val maxPerRow =
          if (availH > 0.dp && availH < Dp.Infinity) {
            ((availH - gap * (rows - 1)) / rows - lblH).coerceAtLeast(8.dp)
          } else 88.dp * k
        val tileSz = minOf(cellW * 0.92f, maxPerRow, 88.dp * k)
        val bannerW = if (tileStyle == "banner") minOf(cellW, maxPerRow * (16f / 9f)) else null

        Column(
          Modifier.fillMaxSize(),
          verticalArrangement = Arrangement.spacedBy(gap, Alignment.CenterVertically),
        ) {
          apps.list.take(effCols * rows).chunked(effCols).forEach { line ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
              line.forEach { pkg ->
                PreviewTile(
                  pkg = pkg,
                  apps = apps,
                  focused = pkg == focusedPkg,
                  tileStyle = tileStyle,
                  shape = shape,
                  labels = if (showLbl) labels else "off",
                  focusStyle = focusStyle,
                  colors = colors,
                  labelInk = labelInk,
                  cornerRadius = r,
                  tileSize = tileSz,
                  bannerWidth = bannerW,
                  k = k,
                  fs = fs,
                  modifier = Modifier.weight(1f),
                )
              }
              repeat(effCols - line.size) { Spacer(Modifier.weight(1f)) }
            }
          }
        }
      }
    }
  }
}

/** Sleek vertical edge icon rail (visionOS / spatial TV style) — guaranteed fit in height. */
@Composable
private fun PreviewVerticalRail(
  apps: PreviewApps,
  focusedPkg: String?,
  count: Int,
  tileStyle: String,
  shape: String,
  focusStyle: String,
  dockStyle: String,
  colors: PreviewColors,
  r: Dp,
  strokeW: Dp,
  k: Float,
  fs: Float,
  modifier: Modifier,
) {
  BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
    val gap = 10.dp * k
    val pad = (if (dockStyle == "none") 4f else 12f).dp * k
    val availH = if (maxHeight > 0.dp && maxHeight < Dp.Infinity) maxHeight else 460.dp * k
    val tileSz =
      minOf(((availH - pad * 2 - gap * (count - 1)) / count).coerceAtLeast(8.dp), 62.dp * k)
    val railShape = if (dockStyle == "pill") CircleShape else RoundedCornerShape(r + 4.dp * k)
    val bgMod =
      when (dockStyle) {
        "none" -> Modifier.padding(pad)
        "edge" ->
          Modifier.clip(railShape).border(strokeW, colors.dockBorder, railShape).padding(pad)
        else ->
          Modifier.clip(railShape)
            .background(colors.dockFill)
            .border(strokeW, colors.dockBorder, railShape)
            .padding(pad)
      }
    Column(
      bgMod,
      verticalArrangement = Arrangement.spacedBy(gap),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      apps.list.take(count).forEach { pkg ->
        PreviewTile(
          pkg = pkg,
          apps = apps,
          focused = pkg == focusedPkg,
          tileStyle = tileStyle,
          shape = shape,
          labels = "off",
          focusStyle = focusStyle,
          colors = colors,
          labelInk = colors.onSurface,
          cornerRadius = r,
          tileSize = tileSz,
          bannerWidth = null,
          k = k,
          fs = fs,
          modifier = Modifier,
        )
      }
    }
  }
}

/** Editorial text-first vertical app list (Niagara / Dieter Rams / B&O Hi-Fi style). */
@Composable
private fun PreviewTextList(
  apps: PreviewApps,
  focusedPkg: String?,
  count: Int,
  colors: PreviewColors,
  k: Float,
  fs: Float,
  modifier: Modifier,
) {
  BoxWithConstraints(modifier) {
    val availH = if (maxHeight > 0.dp && maxHeight < Dp.Infinity) maxHeight else 360.dp * k
    val rowGap = 6.dp * k
    val rowH = minOf(((availH - rowGap * (count - 1)) / count).coerceAtLeast(8.dp), 46.dp * k)
    val iconSz = (rowH * 0.62f).coerceAtLeast(5.dp)
    Column(
      Modifier.fillMaxHeight(),
      verticalArrangement = Arrangement.spacedBy(rowGap, Alignment.CenterVertically),
    ) {
      apps.list.take(count).forEach { pkg ->
        val focused = pkg == focusedPkg
        val label = apps.label(pkg)
        val iconBytes = apps.icons[pkg]
        val iconBmp = remember(iconBytes) { iconBytes?.let { decodeImage(it, maxWidth = 96) } }
        val pillBg =
          if (focused) colors.accent.copy(alpha = if (colors.isLight) 0.14f else 0.18f)
          else Color.Transparent
        Row(
          Modifier.fillMaxWidth()
            .height(rowH)
            .clip(RoundedCornerShape(10.dp * k))
            .background(pillBg)
            .padding(horizontal = 10.dp * k),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp * k),
        ) {
          Box(
            Modifier.size((6f * k).dp.coerceAtLeast(2.dp))
              .clip(CircleShape)
              .background(if (focused) colors.accent else Color.Transparent)
          )
          if (iconBmp != null) {
            Image(
              iconBmp,
              label,
              contentScale = ContentScale.Fit,
              modifier = Modifier.size(iconSz).clip(RoundedCornerShape(5.dp * k)),
            )
          } else {
            Box(
              Modifier.size(iconSz)
                .clip(CircleShape)
                .background(appColor(pkg).copy(alpha = if (focused) 1f else 0.65f)),
              contentAlignment = Alignment.Center,
            ) {
              if (k >= 0.18f) {
                val cSp = (11f * k * fs).coerceAtLeast(3f)
                Text(
                  label.take(1),
                  color = Color.White,
                  fontSize = cSp.sp,
                  fontWeight = FontWeight.SemiBold,
                  maxLines = 1,
                )
              }
            }
          }
          val sp = ((if (focused) 22f else 18f) * k * fs).coerceAtLeast(4f)
          Text(
            label,
            color = if (focused) colors.onBg else colors.onBgMuted,
            fontSize = sp.sp,
            lineHeight = (sp * 1.1f).sp,
            fontWeight = if (focused) FontWeight.Medium else FontWeight.Light,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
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
  tileSize: Dp,
  bannerWidth: Dp?,
  k: Float,
  fs: Float,
  modifier: Modifier,
) {
  val label = apps.label(pkg)
  val iconBytes = apps.icons[pkg]
  val iconBmp = remember(iconBytes) { iconBytes?.let { decodeImage(it, maxWidth = 128) } }
  val appCol = appColor(pkg)
  val tint = colors.accent
  val strokeW = (0.8.dp * k).coerceAtLeast(0.5.dp)
  val focusW = (2.2.dp * k).coerceAtLeast(1.dp)
  val tileShape =
    when {
      tileStyle == "banner" -> RoundedCornerShape(minOf(cornerRadius, 12.dp * k))
      shape == "circle" -> CircleShape
      shape == "sharp" -> RoundedCornerShape(6.dp * k)
      shape == "rounded" -> RoundedCornerShape(minOf(cornerRadius, 14.dp * k))
      shape == "flower" -> shapeFor("flower", pkg)
      shape == "mixed" -> shapeFor("", pkg)
      else -> RoundedCornerShape(minOf(cornerRadius, tileSize * 0.28f))
    }
  Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
    val fill =
      when (tileStyle) {
        "banner" ->
          Brush.linearGradient(
            listOf(lerp(Color(0xFF1A1D26), appCol, 0.58f), lerp(Color(0xFF0E1016), appCol, 0.22f))
          )
        "tinted" ->
          Brush.linearGradient(
            listOf(
              if (focused) tint else tint.copy(alpha = if (colors.isLight) 0.18f else 0.36f),
              if (focused) tint else tint.copy(alpha = if (colors.isLight) 0.12f else 0.26f),
            )
          )
        "minimal" -> Brush.linearGradient(listOf(Color.Transparent, Color.Transparent))
        "color" ->
          if (colors.isLight) {
            Brush.verticalGradient(
              listOf(
                lerp(Color(0xFFFFFFFF), appCol, if (focused) 0.26f else 0.14f),
                lerp(Color(0xFFF2F4F8), appCol, 0.10f),
              )
            )
          } else {
            Brush.verticalGradient(
              listOf(
                lerp(Color(0xFF222532), appCol, if (focused) 0.46f else 0.26f),
                lerp(Color(0xFF13151D), appCol, 0.14f),
              )
            )
          }
        else ->
          if (colors.isLight) {
            Brush.verticalGradient(
              listOf(
                Color.White.copy(alpha = 0.94f),
                lerp(Color(0xFFF3F5FA), appCol, 0.08f).copy(alpha = 0.88f),
              )
            )
          } else {
            Brush.verticalGradient(
              listOf(
                lerp(Color(0xFF262936), appCol, if (focused) 0.32f else 0.16f).copy(alpha = 0.88f),
                lerp(Color(0xFF14161F), appCol, 0.10f).copy(alpha = 0.80f),
              )
            )
          }
      }
    val tileStroke =
      when {
        tileStyle == "minimal" -> Color.Transparent
        focused -> tint.copy(alpha = 0.85f)
        colors.isLight -> Color.Black.copy(alpha = 0.10f)
        else -> Color.White.copy(alpha = 0.16f)
      }
    val focusMod =
      if (!focused) Modifier
      else
        when (focusStyle) {
          "ring" -> Modifier.border(focusW, tint, tileShape).padding(2.dp * k)
          "glass" ->
            Modifier.clip(tileShape)
              .background((if (colors.isLight) Color.Black else Color.White).copy(alpha = 0.14f))
              .border(
                focusW * 0.7f,
                if (colors.isLight) Color(0xFF12141C) else Color.White,
                tileShape,
              )
              .padding(2.dp * k)
          "elevate" ->
            Modifier.border(focusW, if (colors.isLight) tint else Color.White, tileShape)
              .padding(1.5.dp * k)
          else ->
            Modifier.clip(tileShape)
              .background(tint.copy(alpha = 0.22f))
              .border(focusW, tint, tileShape)
              .padding(2.dp * k)
        }
    val sizeMod =
      if (tileStyle == "banner") {
        if (bannerWidth != null) Modifier.width(bannerWidth).aspectRatio(16f / 9f)
        else Modifier.fillMaxWidth().aspectRatio(16f / 9f)
      } else {
        Modifier.size(tileSize)
      }
    Box(
      sizeMod
        .then(focusMod)
        .clip(tileShape)
        .background(fill)
        .border(strokeW, tileStroke, tileShape),
      contentAlignment = Alignment.Center,
    ) {
      if (tileStyle == "banner") {
        Row(
          Modifier.padding(horizontal = 8.dp * k),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp * k),
        ) {
          if (iconBmp != null) {
            Image(
              iconBmp,
              label,
              contentScale = ContentScale.Fit,
              modifier =
                Modifier.size((26f * k).dp.coerceAtLeast(6.dp)).clip(RoundedCornerShape(5.dp * k)),
            )
          }
          if (k >= 0.16f) {
            val bSp = (13f * k * fs).coerceAtLeast(3.5f)
            Text(
              label,
              color = Color.White,
              fontSize = bSp.sp,
              lineHeight = (bSp * 1.15f).sp,
              fontWeight = FontWeight.Medium,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      } else if (iconBmp != null && tileStyle != "tinted") {
        // ContentScale.Fit with comfortable inset prevents ANY icon edge cutoff!
        Image(
          iconBmp,
          label,
          contentScale = ContentScale.Fit,
          modifier = Modifier.fillMaxSize(0.64f),
        )
      } else {
        val badgeBg = if (tileStyle == "tinted") Color.Transparent else appCol
        val badgeInk =
          if (tileStyle == "tinted") (if (focused) colors.onAccent else colors.onBg)
          else Color.White
        val lSp = (20f * k * fs).coerceAtLeast(4f)
        Box(
          Modifier.fillMaxSize(0.62f)
            .clip(
              if (shape == "sharp") RoundedCornerShape(4.dp * k) else RoundedCornerShape(10.dp * k)
            )
            .background(badgeBg),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            label.take(1),
            color = badgeInk,
            fontSize = lSp.sp,
            lineHeight = (lSp * 1.05f).sp,
            fontWeight = FontWeight.SemiBold,
          )
        }
      }
    }
    val showLabel =
      when (labels) {
        "off" -> false
        "focus" -> focused
        else -> true
      }
    if (labels != "off" && k >= 0.16f) {
      val tSp = (10.5f * k * fs).coerceAtLeast(3f)
      Text(
        if (showLabel) label else "",
        color = labelInk.copy(alpha = if (focused) 1f else 0.72f),
        fontSize = tSp.sp,
        lineHeight = (tSp * 1.15f).sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(top = 3.dp * k),
      )
    }
  }
}

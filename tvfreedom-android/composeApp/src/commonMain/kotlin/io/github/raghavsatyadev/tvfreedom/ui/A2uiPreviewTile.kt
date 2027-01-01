package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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

@Composable
internal fun PreviewTile(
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

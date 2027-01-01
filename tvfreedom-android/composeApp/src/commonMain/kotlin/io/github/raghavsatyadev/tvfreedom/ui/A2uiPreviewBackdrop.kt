package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import io.github.raghavsatyadev.tvfreedom.design.A2uiGradient
import io.github.raghavsatyadev.tvfreedom.design.A2uiGradients

/** Refined, restrained zero-bitmap backdrops matching TV's A2uiBackdropView 1-to-1. */
@Composable
internal fun BackdropLayer(style: String, colors: PreviewColors) {
  val gradient = A2uiGradients.BY_ID[style]
  if (gradient != null) {
    GradientLayer(gradient, colors.isLight)
    return
  }
  val tint = colors.accent
  val dark = colors.customBg ?: if (colors.isLight) Color(0xFFF4F1EA) else Color(0xFF0E1015)
  val deep =
    colors.customBg?.let {
      lerp(
        it,
        if (colors.isLight) Color.White else Color.Black,
        if (colors.isLight) 0.14f else 0.24f,
      )
    } ?: if (colors.isLight) Color(0xFFEBE7DF) else Color(0xFF07080B)

  when (style) {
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
      Box(
        Modifier.fillMaxSize()
          .background(Brush.verticalGradient(listOf(top, lerp(top, deep, 0.45f))))
      )
      Canvas(Modifier.fillMaxSize()) {
        val lineColor =
          (if (colors.isLight) Color(0xFF18191D) else tint).copy(
            alpha = if (colors.isLight) 0.075f else 0.11f
          )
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
      Box(
        Modifier.fillMaxSize()
          .background(
            Brush.radialGradient(
              listOf(tint.copy(alpha = if (colors.isLight) 0.16f else 0.24f), Color.Transparent),
              center = Offset(500f, 260f),
              radius = 460f,
            )
          )
      )
      Canvas(Modifier.fillMaxSize()) {
        val r = size.height * 0.36f
        val ring = (if (colors.isLight) Color.Black else Color.White).copy(alpha = 0.09f)
        drawCircle(
          ring,
          radius = r,
          center = Offset(size.width * 0.5f, size.height * 0.48f),
          style = Stroke(width = 1f),
        )
        drawCircle(
          ring.copy(alpha = 0.05f),
          radius = r * 1.48f,
          center = Offset(size.width * 0.5f, size.height * 0.48f),
          style = Stroke(width = 1f),
        )
      }
    }
    "horizon" -> {
      Box(
        Modifier.fillMaxSize()
          .background(
            Brush.verticalGradient(
              listOf(lerp(dark, tint, if (colors.isLight) 0.20f else 0.38f), dark, deep)
            )
          )
      )
      Box(
        Modifier.fillMaxSize()
          .background(
            Brush.radialGradient(
              listOf(tint.copy(alpha = if (colors.isLight) 0.16f else 0.28f), Color.Transparent),
              center = Offset(500f, 20f),
              radius = 580f,
            )
          )
      )
    }
    "minimal" -> {
      val start =
        if (colors.customBg != null) dark
        else lerp(dark, tint, if (colors.isLight) 0.04f else 0.08f)
      Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(start, deep))))
    }
    "cinema" -> {
      Box(
        Modifier.fillMaxSize()
          .background(Brush.verticalGradient(listOf(lerp(dark, tint, 0.08f), deep)))
      )
      Box(
        Modifier.fillMaxSize()
          .background(
            Brush.radialGradient(
              listOf(tint.copy(alpha = if (colors.isLight) 0.14f else 0.24f), Color.Transparent),
              center = Offset(500f, 220f),
              radius = 540f,
            )
          )
      )
    }
    else -> {
      val base =
        Brush.verticalGradient(
          listOf(lerp(dark, tint, if (colors.isLight) 0.12f else 0.20f), dark, deep)
        )
      Box(Modifier.fillMaxSize().background(base))
      val glowA = if (colors.isLight) 0.16f else 0.28f
      val c1 =
        when (style) {
          "spotlight" -> Offset(0.28f, 0.24f)
          "mesh" -> Offset(0.18f, 0.22f)
          else -> Offset(0.78f, 0.16f)
        }
      Box(
        Modifier.fillMaxSize()
          .background(
            Brush.radialGradient(
              colors = listOf(tint.copy(alpha = glowA), Color.Transparent),
              center = Offset(c1.x * 1000f, c1.y * 560f),
              radius = 560f,
            )
          )
      )
    }
  }
}

/** Curated multi-stop palette, laid out like the TV's A2uiBackdropView. */
@Composable
private fun GradientLayer(g: A2uiGradient, isLight: Boolean) {
  val t = if (isLight) g.light else g.dark
  Canvas(Modifier.fillMaxSize()) {
    val maxDim = maxOf(size.width, size.height)
    fun glow(argb: Long, x: Float, y: Float, radius: Float) {
      val c = Color(argb)
      drawRect(
        Brush.radialGradient(
          listOf(c, c.copy(alpha = 0f)),
          center = Offset(size.width * x, size.height * y),
          radius = maxDim * radius,
        )
      )
    }
    drawRect(
      Brush.linearGradient(
        0f to Color(t.start),
        A2uiGradients.MID_STOP to Color(t.mid),
        1f to Color(t.end),
      )
    )
    glow(t.glow1, g.x1, g.y1, A2uiGradients.GLOW1_RADIUS)
    glow(t.glow2, g.x2, g.y2, A2uiGradients.GLOW2_RADIUS)
  }
}

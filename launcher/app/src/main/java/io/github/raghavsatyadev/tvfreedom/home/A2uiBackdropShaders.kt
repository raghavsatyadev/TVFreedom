package io.github.raghavsatyadev.tvfreedom.home

import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import io.github.raghavsatyadev.tvfreedom.home.A2uiBackdropView.Companion.blend
import io.github.raghavsatyadev.tvfreedom.home.A2uiBackdropView.Companion.withAlpha

/** The colours a procedural backdrop is built from; they follow the focused app's accent. */
internal class A2uiBackdropTones(
  val isLight: Boolean,
  val customBgColor: Int,
  val baseColor: Int,
  val topColor: Int,
  val primaryGlow: Int,
  val secondaryGlow: Int,
)

/** Sets the [base] fill and the two glow shaders of the procedural backdrop [style] for a [w] x [h] surface. */
internal fun A2uiBackdropTones.applyShaders(
  style: String,
  w: Float,
  h: Float,
  base: Paint,
  orb1: Paint,
  orb2: Paint,
) {
  val maxDim = maxOf(w, h)
  val deepEnd =
    if (customBgColor != 0) blend(customBgColor, if (isLight) Color.WHITE else Color.BLACK, 0.16f)
    else if (isLight) 0xFFEAEFF7.toInt() else 0xFF06070A.toInt()

  when (style) {
    "graphite" -> {
      val g1 =
        if (customBgColor != 0) customBgColor
        else if (isLight) 0xFFECEEF3.toInt() else 0xFF1B1E26.toInt()
      val g2 = if (isLight) 0xFFDFE3EC.toInt() else 0xFF0F1117.toInt()
      base.shader =
        LinearGradient(0f, 0f, w, h, intArrayOf(g1, g2), null, Shader.TileMode.CLAMP)
      orb1.shader = null
      orb2.shader = null
    }
    "grid" -> {
      val gTop =
        if (customBgColor != 0) customBgColor
        else if (isLight) 0xFFF3F2EE.toInt() else 0xFF0D0F15.toInt()
      base.shader =
        LinearGradient(
          0f,
          0f,
          0f,
          h,
          intArrayOf(gTop, blend(gTop, deepEnd, 0.45f)),
          null,
          Shader.TileMode.CLAMP,
        )
      orb1.shader = null
      orb2.shader = null
    }
    "bicolor" -> {
      val canvasBg =
        if (customBgColor != 0) customBgColor
        else if (isLight) 0xFFF2F4F8.toInt() else 0xFF0F1117.toInt()
      base.shader = null
      base.color = canvasBg
      orb1.shader = null
      orb2.shader = null
    }
    "halo" -> {
      base.shader =
        LinearGradient(0f, 0f, 0f, h, intArrayOf(baseColor, deepEnd), null, Shader.TileMode.CLAMP)
      orb1.shader =
        RadialGradient(
          w * 0.50f,
          h * 0.48f,
          maxDim * 0.48f,
          intArrayOf(withAlpha(primaryGlow, if (isLight) 0x26 else 0x3D), 0),
          null,
          Shader.TileMode.CLAMP,
        )
      orb2.shader = null
    }
    "horizon" -> {
      base.shader =
        LinearGradient(
          0f,
          0f,
          0f,
          h,
          intArrayOf(
            blend(baseColor, primaryGlow, if (isLight) 0.34f else 0.68f),
            baseColor,
            deepEnd,
          ),
          floatArrayOf(0f, 0.54f, 1f),
          Shader.TileMode.CLAMP,
        )
      orb1.shader =
        RadialGradient(
          w * 0.50f,
          -h * 0.08f,
          maxDim * 0.62f,
          intArrayOf(
            withAlpha(primaryGlow, if (isLight) 0x46 else 0x78),
            withAlpha(primaryGlow, 0x16),
            0,
          ),
          floatArrayOf(0f, 0.5f, 1f),
          Shader.TileMode.CLAMP,
        )
      orb2.shader = null
    }
    "spotlight" -> {
      base.shader =
        LinearGradient(0f, 0f, 0f, h, intArrayOf(topColor, deepEnd), null, Shader.TileMode.CLAMP)
      orb1.shader =
        RadialGradient(
          w * 0.30f,
          h * 0.24f,
          maxDim * 0.55f,
          intArrayOf(
            withAlpha(primaryGlow, if (isLight) 0x44 else 0x6E),
            withAlpha(secondaryGlow, 0x24),
            0,
          ),
          floatArrayOf(0f, 0.48f, 1f),
          Shader.TileMode.CLAMP,
        )
      orb2.shader =
        RadialGradient(
          w * 0.85f,
          h * 0.84f,
          maxDim * 0.44f,
          intArrayOf(withAlpha(secondaryGlow, 0x38), 0),
          null,
          Shader.TileMode.CLAMP,
        )
    }
    "mesh" -> {
      base.shader =
        LinearGradient(
          0f,
          0f,
          w,
          h,
          intArrayOf(topColor, baseColor, deepEnd),
          floatArrayOf(0f, 0.55f, 1f),
          Shader.TileMode.CLAMP,
        )
      orb1.shader =
        RadialGradient(
          w * 0.16f,
          h * 0.20f,
          maxDim * 0.52f,
          intArrayOf(
            withAlpha(primaryGlow, if (isLight) 0x3E else 0x64),
            withAlpha(primaryGlow, 0x14),
            0,
          ),
          floatArrayOf(0f, 0.52f, 1f),
          Shader.TileMode.CLAMP,
        )
      orb2.shader =
        RadialGradient(
          w * 0.84f,
          h * 0.68f,
          maxDim * 0.54f,
          intArrayOf(
            withAlpha(secondaryGlow, if (isLight) 0x3E else 0x68),
            withAlpha(secondaryGlow, 0x12),
            0,
          ),
          floatArrayOf(0f, 0.52f, 1f),
          Shader.TileMode.CLAMP,
        )
    }
    "cinema" -> {
      base.shader =
        LinearGradient(
          0f,
          0f,
          0f,
          h,
          intArrayOf(blend(baseColor, primaryGlow, 0.12f), deepEnd),
          null,
          Shader.TileMode.CLAMP,
        )
      orb1.shader =
        RadialGradient(
          w * 0.5f,
          h * 0.44f,
          maxDim * 0.58f,
          intArrayOf(
            withAlpha(primaryGlow, if (isLight) 0x38 else 0x66),
            withAlpha(secondaryGlow, 0x1A),
            0,
          ),
          floatArrayOf(0f, 0.52f, 1f),
          Shader.TileMode.CLAMP,
        )
      orb2.shader = null
    }
    "minimal" -> {
      val start =
        if (customBgColor != 0) customBgColor
        else blend(baseColor, secondaryGlow, if (isLight) 0.08f else 0.16f)
      base.shader =
        LinearGradient(0f, 0f, w, h, intArrayOf(start, deepEnd), null, Shader.TileMode.CLAMP)
      orb1.shader = null
      orb2.shader = null
    }
    else -> { // "aurora"
      base.shader =
        LinearGradient(
          0f,
          0f,
          w,
          h,
          intArrayOf(topColor, baseColor, deepEnd),
          floatArrayOf(0f, 0.52f, 1f),
          Shader.TileMode.CLAMP,
        )
      orb1.shader =
        RadialGradient(
          w * 0.80f,
          h * 0.14f,
          maxDim * 0.56f,
          intArrayOf(
            withAlpha(primaryGlow, if (isLight) 0x42 else 0x70),
            withAlpha(secondaryGlow, 0x28),
            0,
          ),
          floatArrayOf(0f, 0.46f, 1f),
          Shader.TileMode.CLAMP,
        )
      orb2.shader =
        RadialGradient(
          w * 0.14f,
          h * 0.88f,
          maxDim * 0.48f,
          intArrayOf(
            withAlpha(secondaryGlow, if (isLight) 0x38 else 0x5E),
            withAlpha(primaryGlow, 0x14),
            0,
          ),
          floatArrayOf(0f, 0.52f, 1f),
          Shader.TileMode.CLAMP,
        )
    }
  }
}

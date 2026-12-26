package io.github.raghavsatyadev.tvfreedom.home

import android.animation.ArgbEvaluator
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.view.View

/**
 * Ultra-lightweight dynamic backdrop + custom wallpaper renderer for A2UI TV surfaces. Draws either
 * a 1280x720 RGB_565 wallpaper (~1.8 MB RAM) with adaptive light/dark readability scrim, a custom
 * solid/tinted background color, or procedural radial/linear gradient shaders (~0 KB extra RAM).
 */
class A2uiBackdropView(ctx: Context) : View(ctx) {

  private var style = "aurora"
  private var trueBlack = false
  private var baseColor = 0xFF0A0B10.toInt()
  private var topColor = 0xFF151825.toInt()
  private var primaryGlow = 0xFF832E5C.toInt()
  private var secondaryGlow = 0xFF384B7A.toInt()
  private var customBgColor = 0
  private var isLight = false
  private var scrimColor = 0
  private var scrimAlpha = 0
  private var wallpaper: Bitmap? = null

  private val basePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
  private val orb1Paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
  private val orb2Paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
  private val vignettePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
  private val topScrimPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
  private val wpPaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
  private val scrimPaint = Paint()
  private val patternPaint = Paint(Paint.ANTI_ALIAS_FLAG)
  private val patternFillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
  private val wpMatrix = Matrix()
  private val orb1Matrix = Matrix()
  private val orb2Matrix = Matrix()
  private val argb = ArgbEvaluator()
  private var animator: ValueAnimator? = null
  private var shadersDirty = true
  private var auroraPhase = 0f
  private var auroraRunning = false
  private val lowRam = AppArtCache.detectLowRam(ctx)
  private val auroraTick =
    object : Runnable {
      override fun run() {
        if (!auroraRunning || !isAttachedToWindow || windowVisibility != VISIBLE) return
        auroraPhase += 0.012f
        val w = width.toFloat().coerceAtLeast(1f)
        val h = height.toFloat().coerceAtLeast(1f)
        orb1Matrix.setTranslate(
          kotlin.math.sin(auroraPhase.toDouble()).toFloat() * w * 0.08f,
          kotlin.math.cos(auroraPhase * 0.7).toFloat() * h * 0.06f,
        )
        orb2Matrix.setTranslate(
          kotlin.math.cos(auroraPhase * 0.6).toFloat() * w * 0.09f,
          kotlin.math.sin(auroraPhase * 0.9).toFloat() * h * 0.07f,
        )
        orb1Paint.shader?.setLocalMatrix(orb1Matrix)
        orb2Paint.shader?.setLocalMatrix(orb2Matrix)
        invalidate()
        postDelayed(this, 33L)
      }
    }

  init {
    importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
  }

  fun configure(
    backdropStyle: String,
    oledBlack: Boolean,
    colors: A2uiColors,
    wp: A2uiWallpaperInfo,
  ) {
    style = backdropStyle
    trueBlack = oledBlack || backdropStyle == "oled"
    wallpaper = if (colors.hasWallpaper) wp.bitmap else null
    applyImmediate(colors)
  }

  fun applyImmediate(c: A2uiColors) {
    animator?.cancel()
    isLight = c.isLight
    customBgColor = c.customBgColor
    scrimColor = c.scrimColor
    scrimAlpha = c.scrimAlpha
    val p = c.palette
    baseColor =
      when {
        trueBlack -> Color.BLACK
        customBgColor != 0 -> customBgColor
        isLight -> blend(0xFFF3F5FA.toInt(), c.accent, 0.08f)
        else -> blend(Color.BLACK, p.surface, 0.72f)
      }
    topColor =
      when {
        trueBlack -> Color.BLACK
        customBgColor != 0 -> blend(customBgColor, c.accent, 0.14f)
        isLight -> blend(0xFFFFFFFF.toInt(), c.accent, 0.12f)
        else -> blend(Color.BLACK, p.surfaceBright, 0.85f)
      }
    primaryGlow = c.accent
    secondaryGlow = c.accentContainer
    shadersDirty = true
    invalidate()
  }

  fun transitionTo(c: A2uiColors) {
    if (trueBlack || wallpaper != null) {
      applyImmediate(c)
      return
    }
    if (style in A2uiGradients.BY_ID) {
      // Curated colours only change with the light/dark mode, not with the focused app.
      if (isLight != c.isLight) applyImmediate(c)
      return
    }
    isLight = c.isLight
    customBgColor = c.customBgColor
    val p = c.palette
    val targetBase =
      when {
        customBgColor != 0 -> customBgColor
        isLight -> blend(0xFFF3F5FA.toInt(), c.accent, 0.08f)
        else -> blend(Color.BLACK, p.surface, 0.72f)
      }
    val targetTop =
      when {
        customBgColor != 0 -> blend(customBgColor, c.accent, 0.14f)
        isLight -> blend(0xFFFFFFFF.toInt(), c.accent, 0.12f)
        else -> blend(Color.BLACK, p.surfaceBright, 0.85f)
      }
    val targetPrimary = c.accent
    val targetSecondary = c.accentContainer
    if (targetPrimary == primaryGlow && targetBase == baseColor) return

    val fromBase = baseColor
    val fromTop = topColor
    val fromPrimary = primaryGlow
    val fromSecondary = secondaryGlow

    animator?.cancel()
    animator =
      ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 420L
        interpolator = Motion.DEFAULT_EFFECTS
        addUpdateListener { va ->
          val t = va.animatedValue as Float
          baseColor = argb.evaluate(t, fromBase, targetBase) as Int
          topColor = argb.evaluate(t, fromTop, targetTop) as Int
          primaryGlow = argb.evaluate(t, fromPrimary, targetPrimary) as Int
          secondaryGlow = argb.evaluate(t, fromSecondary, targetSecondary) as Int
          shadersDirty = true
          invalidate()
        }
        start()
      }
  }

  fun pause() {
    animator?.cancel()
    auroraRunning = false
    removeCallbacks(auroraTick)
  }

  fun resume() {
    // Animations off in the TV's settings: the backdrop stays still.
    if (!ValueAnimator.areAnimatorsEnabled()) return
    if (!lowRam && !trueBlack && wallpaper == null && style in LIVE_AURORA_STYLES) {
      if (!auroraRunning) {
        auroraRunning = true
        removeCallbacks(auroraTick)
        post(auroraTick)
      }
    }
  }

  override fun onWindowVisibilityChanged(visibility: Int) {
    super.onWindowVisibilityChanged(visibility)
    if (visibility == VISIBLE) resume() else pause()
  }

  override fun onDetachedFromWindow() {
    pause()
    super.onDetachedFromWindow()
  }

  override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
    super.onSizeChanged(w, h, oldw, oldh)
    shadersDirty = true
  }

  private fun rebuildShaders(w: Float, h: Float) {
    shadersDirty = false
    if (w <= 0f || h <= 0f) return

    val bmp = wallpaper
    if (bmp != null && !bmp.isRecycled) {
      // Center-crop matrix
      val scale = maxOf(w / bmp.width, h / bmp.height)
      val dx = (w - bmp.width * scale) * 0.5f
      val dy = (h - bmp.height * scale) * 0.5f
      wpMatrix.reset()
      wpMatrix.setScale(scale, scale)
      wpMatrix.postTranslate(dx, dy)
      scrimPaint.color = withAlpha(scrimColor, scrimAlpha)
      // Soft readability edge scrims (top bar + bottom dock)
      val edgeBase = if (isLight) 0x00FFFFFF else 0x00000000
      val edgePeak = if (isLight) 0x4C else 0x7A
      topScrimPaint.shader =
        LinearGradient(
          0f,
          0f,
          0f,
          h * 0.28f,
          intArrayOf(withAlpha(edgeBase, edgePeak), withAlpha(edgeBase, 0)),
          null,
          Shader.TileMode.CLAMP,
        )
      vignettePaint.shader =
        LinearGradient(
          0f,
          h * 0.56f,
          0f,
          h,
          intArrayOf(withAlpha(edgeBase, 0), withAlpha(edgeBase, edgePeak)),
          null,
          Shader.TileMode.CLAMP,
        )
      return
    }

    topScrimPaint.shader = null
    if (trueBlack) {
      basePaint.shader = null
      basePaint.color = Color.BLACK
      orb1Paint.shader = null
      orb2Paint.shader = null
      vignettePaint.shader = null
      return
    }

    val maxDim = maxOf(w, h)
    val gradient = A2uiGradients.BY_ID[style]
    if (gradient != null) {
      buildGradient(gradient, w, h, maxDim)
      return
    }

    A2uiBackdropTones(isLight, customBgColor, baseColor, topColor, primaryGlow, secondaryGlow)
      .applyShaders(style, w, h, basePaint, orb1Paint, orb2Paint)
    vignettePaint.shader = bottomVignette(h)
    BlurGlass.updateFromColors(topColor, baseColor, primaryGlow)
  }

  private fun bottomVignette(h: Float): Shader? =
    if (isLight) null
    else
      LinearGradient(
        0f,
        h * 0.62f,
        0f,
        h,
        intArrayOf(0x00000000, 0x48000000),
        null,
        Shader.TileMode.CLAMP,
      )

  /** Curated multi-stop palette: its colours come from [A2uiGradients], not from the accent. */
  private fun buildGradient(g: A2uiGradient, w: Float, h: Float, maxDim: Float) {
    val t = if (isLight) g.light else g.dark
    val start = t.start.toInt()
    val mid = t.mid.toInt()
    val glow1 = t.glow1.toInt()
    val glow2 = t.glow2.toInt()
    basePaint.shader =
      LinearGradient(
        0f,
        0f,
        w,
        h,
        intArrayOf(start, mid, t.end.toInt()),
        floatArrayOf(0f, A2uiGradients.MID_STOP, 1f),
        Shader.TileMode.CLAMP,
      )
    orb1Paint.shader =
      RadialGradient(
        w * g.x1,
        h * g.y1,
        maxDim * A2uiGradients.GLOW1_RADIUS,
        intArrayOf(glow1, withAlpha(glow1, 0)),
        null,
        Shader.TileMode.CLAMP,
      )
    orb2Paint.shader =
      RadialGradient(
        w * g.x2,
        h * g.y2,
        maxDim * A2uiGradients.GLOW2_RADIUS,
        intArrayOf(glow2, withAlpha(glow2, 0)),
        null,
        Shader.TileMode.CLAMP,
      )
    vignettePaint.shader = bottomVignette(h)
    BlurGlass.updateFromColors(
      start,
      mid,
      blend(mid, withAlpha(glow1, 0xFF), Color.alpha(glow1) / 255f),
    )
  }

  override fun onDraw(canvas: Canvas) {
    val w = width.toFloat()
    val h = height.toFloat()
    if (w <= 0f || h <= 0f) return
    if (shadersDirty) rebuildShaders(w, h)
    val bmp = wallpaper
    if (bmp != null && !bmp.isRecycled) {
      canvas.drawBitmap(bmp, wpMatrix, wpPaint)
      if (scrimAlpha > 0) canvas.drawRect(0f, 0f, w, h, scrimPaint)
      if (topScrimPaint.shader != null) canvas.drawRect(0f, 0f, w, h * 0.28f, topScrimPaint)
      if (vignettePaint.shader != null) canvas.drawRect(0f, h * 0.56f, w, h, vignettePaint)
      return
    }
    canvas.drawRect(0f, 0f, w, h, basePaint)
    if (orb1Paint.shader != null) canvas.drawRect(0f, 0f, w, h, orb1Paint)
    if (orb2Paint.shader != null) canvas.drawRect(0f, 0f, w, h, orb2Paint)
    if (!trueBlack) drawProceduralAccent(canvas, w, h)
    if (vignettePaint.shader != null && style != "bicolor")
      canvas.drawRect(0f, h * 0.62f, w, h, vignettePaint)
  }

  private fun drawProceduralAccent(canvas: Canvas, w: Float, h: Float) {
    when (style) {
      "graphite" -> {
        patternPaint.style = Paint.Style.STROKE
        patternPaint.color = withAlpha(if (isLight) Color.BLACK else Color.WHITE, 0x0C)
        patternPaint.strokeWidth = w * 0.16f
        canvas.drawLine(w * 0.68f, 0f, w * 0.36f, h, patternPaint)
      }
      "grid" -> {
        patternPaint.style = Paint.Style.STROKE
        patternPaint.color =
          withAlpha(if (isLight) 0xFF18191D.toInt() else primaryGlow, if (isLight) 0x14 else 0x1D)
        patternPaint.strokeWidth = 1f
        val step = (w / 18f).coerceAtLeast(32f)
        var x = step
        while (x < w) {
          canvas.drawLine(x, 0f, x, h, patternPaint)
          x += step
        }
        var y = step
        while (y < h) {
          canvas.drawLine(0f, y, w, y, patternPaint)
          y += step
        }
      }
      "bicolor" -> {
        val canvasBg =
          if (customBgColor != 0) customBgColor
          else if (isLight) 0xFFF2F4F8.toInt() else 0xFF0F1117.toInt()
        patternFillPaint.style = Paint.Style.FILL
        patternFillPaint.color = blend(canvasBg, primaryGlow, if (isLight) 0.12f else 0.18f)
        canvas.drawRect(0f, 0f, w * 0.36f, h, patternFillPaint)
        patternPaint.style = Paint.Style.STROKE
        patternPaint.color = withAlpha(if (isLight) Color.BLACK else Color.WHITE, 0x1A)
        patternPaint.strokeWidth = 1.5f
        canvas.drawLine(w * 0.36f, 0f, w * 0.36f, h, patternPaint)
      }
      "halo" -> {
        patternPaint.style = Paint.Style.STROKE
        val r = h * 0.36f
        patternPaint.color = withAlpha(if (isLight) Color.BLACK else Color.WHITE, 0x18)
        patternPaint.strokeWidth = 1.5f
        canvas.drawCircle(w * 0.50f, h * 0.48f, r, patternPaint)
        patternPaint.color = withAlpha(if (isLight) Color.BLACK else Color.WHITE, 0x0E)
        canvas.drawCircle(w * 0.50f, h * 0.48f, r * 1.48f, patternPaint)
      }
    }
  }

  companion object {
    val LIVE_AURORA_STYLES =
      setOf("aurora_live", "sunset", "ocean", "forest", "violet", "ember", "graphite")

    fun withAlpha(color: Int, alpha: Int): Int = (color and 0x00FFFFFF) or ((alpha and 0xFF) shl 24)

    fun blend(a: Int, b: Int, ratio: Float): Int {
      val r = ratio.coerceIn(0f, 1f)
      val inv = 1f - r
      val red = (Color.red(a) * inv + Color.red(b) * r).toInt()
      val grn = (Color.green(a) * inv + Color.green(b) * r).toInt()
      val blu = (Color.blue(a) * inv + Color.blue(b) * r).toInt()
      return Color.rgb(red, grn, blu)
    }
  }
}

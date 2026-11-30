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
 * Ultra-lightweight dynamic backdrop + custom wallpaper renderer for A2UI TV surfaces.
 * Draws either a 1280x720 RGB_565 wallpaper (~1.8 MB RAM) with adaptive light/dark readability scrim,
 * a custom solid/tinted background color, or procedural radial/linear gradient shaders (~0 KB extra RAM).
 */
class A2uiBackdropView(ctx: Context) : View(ctx) {

    private var style = "aurora"
    private var trueBlack = false
    private var baseColor = 0xFF0A0B10.toInt()
    private var topColor = 0xFF151825.toInt()
    private var primaryGlow = 0xFF6750A4.toInt()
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
    private val wpMatrix = Matrix()
    private val orb1Matrix = Matrix()
    private val orb2Matrix = Matrix()
    private val argb = ArgbEvaluator()
    private var animator: ValueAnimator? = null
    private var shadersDirty = true
    private var auroraPhase = 0f
    private var auroraRunning = false
    private val lowRam = AppArtCache.detectLowRam(ctx)
    private val auroraTick = object : Runnable {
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

    fun configure(backdropStyle: String, oledBlack: Boolean, colors: A2uiColors, wp: A2uiWallpaperInfo) {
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
        baseColor = when {
            trueBlack -> Color.BLACK
            customBgColor != 0 -> customBgColor
            isLight -> blend(0xFFF3F5FA.toInt(), c.accent, 0.08f)
            else -> blend(Color.BLACK, p.surface, 0.72f)
        }
        topColor = when {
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
        isLight = c.isLight
        customBgColor = c.customBgColor
        val p = c.palette
        val targetBase = when {
            customBgColor != 0 -> customBgColor
            isLight -> blend(0xFFF3F5FA.toInt(), c.accent, 0.08f)
            else -> blend(Color.BLACK, p.surface, 0.72f)
        }
        val targetTop = when {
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
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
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
            topScrimPaint.shader = LinearGradient(
                0f, 0f, 0f, h * 0.28f,
                intArrayOf(withAlpha(edgeBase, edgePeak), withAlpha(edgeBase, 0)),
                null, Shader.TileMode.CLAMP,
            )
            vignettePaint.shader = LinearGradient(
                0f, h * 0.56f, 0f, h,
                intArrayOf(withAlpha(edgeBase, 0), withAlpha(edgeBase, edgePeak)),
                null, Shader.TileMode.CLAMP,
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
        val deepEnd = if (customBgColor != 0) blend(customBgColor, if (isLight) Color.WHITE else Color.BLACK, 0.16f)
        else if (isLight) 0xFFEAEFF7.toInt() else 0xFF06070A.toInt()

        when (style) {
            "horizon" -> {
                basePaint.shader = LinearGradient(
                    0f, 0f, 0f, h,
                    intArrayOf(withAlpha(secondaryGlow, if (isLight) 0x66 else 0xCC), baseColor, deepEnd),
                    floatArrayOf(0f, 0.56f, 1f), Shader.TileMode.CLAMP,
                )
                orb1Paint.shader = RadialGradient(
                    w * 0.50f, -h * 0.12f, maxDim * 0.62f,
                    intArrayOf(withAlpha(primaryGlow, if (isLight) 0x36 else 0x58), withAlpha(primaryGlow, 0x10), 0),
                    floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP,
                )
                orb2Paint.shader = null
            }
            "spotlight" -> {
                basePaint.shader = LinearGradient(0f, 0f, 0f, h, intArrayOf(topColor, deepEnd), null, Shader.TileMode.CLAMP)
                orb1Paint.shader = RadialGradient(
                    w * 0.34f, h * 0.28f, maxDim * 0.55f,
                    intArrayOf(withAlpha(primaryGlow, if (isLight) 0x36 else 0x56), withAlpha(secondaryGlow, 0x1E), 0),
                    floatArrayOf(0f, 0.48f, 1f), Shader.TileMode.CLAMP,
                )
                orb2Paint.shader = RadialGradient(
                    w * 0.85f, h * 0.85f, maxDim * 0.42f,
                    intArrayOf(withAlpha(secondaryGlow, 0x2E), 0), null, Shader.TileMode.CLAMP,
                )
            }
            "mesh" -> {
                basePaint.shader = LinearGradient(0f, 0f, w, h, intArrayOf(topColor, baseColor, deepEnd), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
                orb1Paint.shader = RadialGradient(
                    w * 0.16f, h * 0.20f, maxDim * 0.52f,
                    intArrayOf(withAlpha(primaryGlow, if (isLight) 0x30 else 0x4E), withAlpha(primaryGlow, 0x10), 0),
                    floatArrayOf(0f, 0.52f, 1f), Shader.TileMode.CLAMP,
                )
                orb2Paint.shader = RadialGradient(
                    w * 0.84f, h * 0.68f, maxDim * 0.54f,
                    intArrayOf(withAlpha(secondaryGlow, if (isLight) 0x30 else 0x56), withAlpha(secondaryGlow, 0x0E), 0),
                    floatArrayOf(0f, 0.52f, 1f), Shader.TileMode.CLAMP,
                )
            }
            "cinema" -> {
                basePaint.shader = LinearGradient(0f, 0f, 0f, h, intArrayOf(topColor, deepEnd), null, Shader.TileMode.CLAMP)
                orb1Paint.shader = RadialGradient(
                    w * 0.5f, h * 0.45f, maxDim * 0.60f,
                    intArrayOf(withAlpha(secondaryGlow, if (isLight) 0x2A else 0x4C), withAlpha(primaryGlow, 0x14), 0),
                    floatArrayOf(0f, 0.52f, 1f), Shader.TileMode.CLAMP,
                )
                orb2Paint.shader = null
            }
            "minimal" -> {
                val start = if (customBgColor != 0) customBgColor else blend(baseColor, secondaryGlow, 0.14f)
                basePaint.shader = LinearGradient(0f, 0f, w, h, intArrayOf(start, deepEnd), null, Shader.TileMode.CLAMP)
                orb1Paint.shader = null
                orb2Paint.shader = null
            }
            else -> { // "aurora"
                basePaint.shader = LinearGradient(0f, 0f, w, h, intArrayOf(topColor, baseColor, deepEnd), floatArrayOf(0f, 0.52f, 1f), Shader.TileMode.CLAMP)
                orb1Paint.shader = RadialGradient(
                    w * 0.80f, h * 0.14f, maxDim * 0.56f,
                    intArrayOf(withAlpha(primaryGlow, if (isLight) 0x34 else 0x5C), withAlpha(secondaryGlow, 0x20), 0),
                    floatArrayOf(0f, 0.46f, 1f), Shader.TileMode.CLAMP,
                )
                orb2Paint.shader = RadialGradient(
                    w * 0.14f, h * 0.88f, maxDim * 0.48f,
                    intArrayOf(withAlpha(secondaryGlow, if (isLight) 0x2C else 0x4C), withAlpha(primaryGlow, 0x10), 0),
                    floatArrayOf(0f, 0.52f, 1f), Shader.TileMode.CLAMP,
                )
            }
        }
        vignettePaint.shader = if (isLight) null else LinearGradient(
            0f, h * 0.62f, 0f, h, intArrayOf(0x00000000, 0x48000000), null, Shader.TileMode.CLAMP,
        )
        BlurGlass.updateFromColors(topColor, baseColor, primaryGlow)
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
        if (vignettePaint.shader != null) canvas.drawRect(0f, h * 0.62f, w, h, vignettePaint)
    }

    companion object {
        val LIVE_AURORA_STYLES = setOf("aurora_live", "sunset", "ocean", "forest", "violet", "ember", "graphite")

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

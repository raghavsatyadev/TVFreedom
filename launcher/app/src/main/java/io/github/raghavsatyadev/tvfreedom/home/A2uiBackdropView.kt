package io.github.raghavsatyadev.tvfreedom.home

import android.animation.ArgbEvaluator
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.view.View

/**
 * Ultra-lightweight dynamic atmospheric backdrop for A2UI TV surfaces.
 * Draws smooth radial/linear gradient shaders directly on the window canvas:
 * ZERO offscreen bitmaps, ZERO LAYER_TYPE_HARDWARE allocations, ~0 KB extra RAM.
 */
class A2uiBackdropView(ctx: Context) : View(ctx) {

    private var style = "aurora"
    private var trueBlack = false
    private var baseColor = 0xFF0A0B10.toInt()
    private var topColor = 0xFF151825.toInt()
    private var primaryGlow = 0xFF6750A4.toInt()
    private var secondaryGlow = 0xFF384B7A.toInt()

    private val basePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val orb1Paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val orb2Paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val vignettePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val argb = ArgbEvaluator()
    private var animator: ValueAnimator? = null
    private var shadersDirty = true

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    fun configure(backdropStyle: String, oledBlack: Boolean, palette: Palette) {
        style = backdropStyle
        trueBlack = oledBlack || backdropStyle == "oled"
        applyImmediate(palette)
    }

    fun applyImmediate(p: Palette) {
        animator?.cancel()
        baseColor = if (trueBlack) Color.BLACK else blend(Color.BLACK, p.surface, 0.72f)
        topColor = if (trueBlack) Color.BLACK else blend(Color.BLACK, p.surfaceBright, 0.85f)
        primaryGlow = p.primary
        secondaryGlow = p.primaryContainer
        shadersDirty = true
        invalidate()
    }

    fun transitionTo(p: Palette) {
        if (trueBlack) return
        val targetBase = blend(Color.BLACK, p.surface, 0.72f)
        val targetTop = blend(Color.BLACK, p.surfaceBright, 0.85f)
        val targetPrimary = p.primary
        val targetSecondary = p.primaryContainer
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
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        shadersDirty = true
    }

    private fun rebuildShaders(w: Float, h: Float) {
        shadersDirty = false
        if (w <= 0f || h <= 0f) return
        if (trueBlack) {
            basePaint.shader = null
            basePaint.color = Color.BLACK
            orb1Paint.shader = null
            orb2Paint.shader = null
            vignettePaint.shader = null
            return
        }

        val maxDim = maxOf(w, h)
        when (style) {
            "horizon" -> {
                basePaint.shader = LinearGradient(
                    0f, 0f, 0f, h,
                    intArrayOf(withAlpha(secondaryGlow, 0xCC), baseColor, 0xFF06070A.toInt()),
                    floatArrayOf(0f, 0.56f, 1f),
                    Shader.TileMode.CLAMP,
                )
                orb1Paint.shader = RadialGradient(
                    w * 0.50f, -h * 0.12f, maxDim * 0.62f,
                    intArrayOf(withAlpha(primaryGlow, 0x58), withAlpha(primaryGlow, 0x16), 0),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP,
                )
                orb2Paint.shader = null
            }
            "spotlight" -> {
                basePaint.shader = LinearGradient(
                    0f, 0f, 0f, h,
                    intArrayOf(topColor, 0xFF07080D.toInt()),
                    null,
                    Shader.TileMode.CLAMP,
                )
                orb1Paint.shader = RadialGradient(
                    w * 0.34f, h * 0.28f, maxDim * 0.55f,
                    intArrayOf(withAlpha(primaryGlow, 0x56), withAlpha(secondaryGlow, 0x24), 0),
                    floatArrayOf(0f, 0.48f, 1f),
                    Shader.TileMode.CLAMP,
                )
                orb2Paint.shader = RadialGradient(
                    w * 0.85f, h * 0.85f, maxDim * 0.42f,
                    intArrayOf(withAlpha(secondaryGlow, 0x36), 0),
                    null,
                    Shader.TileMode.CLAMP,
                )
            }
            "mesh" -> {
                basePaint.shader = LinearGradient(
                    0f, 0f, w, h,
                    intArrayOf(topColor, baseColor, 0xFF08090E.toInt()),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP,
                )
                orb1Paint.shader = RadialGradient(
                    w * 0.16f, h * 0.20f, maxDim * 0.52f,
                    intArrayOf(withAlpha(primaryGlow, 0x4E), withAlpha(primaryGlow, 0x12), 0),
                    floatArrayOf(0f, 0.52f, 1f),
                    Shader.TileMode.CLAMP,
                )
                orb2Paint.shader = RadialGradient(
                    w * 0.84f, h * 0.68f, maxDim * 0.54f,
                    intArrayOf(withAlpha(secondaryGlow, 0x56), withAlpha(secondaryGlow, 0x10), 0),
                    floatArrayOf(0f, 0.52f, 1f),
                    Shader.TileMode.CLAMP,
                )
            }
            "cinema" -> {
                basePaint.shader = LinearGradient(
                    0f, 0f, 0f, h,
                    intArrayOf(0xFF0B0C11.toInt(), 0xFF050608.toInt()),
                    null,
                    Shader.TileMode.CLAMP,
                )
                orb1Paint.shader = RadialGradient(
                    w * 0.5f, h * 0.45f, maxDim * 0.60f,
                    intArrayOf(withAlpha(secondaryGlow, 0x4C), withAlpha(primaryGlow, 0x18), 0),
                    floatArrayOf(0f, 0.52f, 1f),
                    Shader.TileMode.CLAMP,
                )
                orb2Paint.shader = null
            }
            "minimal" -> {
                basePaint.shader = LinearGradient(
                    0f, 0f, w, h,
                    intArrayOf(blend(0xFF0C0D12.toInt(), secondaryGlow, 0.22f), 0xFF08090D.toInt()),
                    null,
                    Shader.TileMode.CLAMP,
                )
                orb1Paint.shader = null
                orb2Paint.shader = null
            }
            else -> { // "aurora" — dual atmospheric pools with velvet depth
                basePaint.shader = LinearGradient(
                    0f, 0f, w, h,
                    intArrayOf(topColor, baseColor, 0xFF07080C.toInt()),
                    floatArrayOf(0f, 0.52f, 1f),
                    Shader.TileMode.CLAMP,
                )
                orb1Paint.shader = RadialGradient(
                    w * 0.80f, h * 0.14f, maxDim * 0.56f,
                    intArrayOf(withAlpha(primaryGlow, 0x5C), withAlpha(secondaryGlow, 0x26), 0),
                    floatArrayOf(0f, 0.46f, 1f),
                    Shader.TileMode.CLAMP,
                )
                orb2Paint.shader = RadialGradient(
                    w * 0.14f, h * 0.88f, maxDim * 0.48f,
                    intArrayOf(withAlpha(secondaryGlow, 0x4C), withAlpha(primaryGlow, 0x12), 0),
                    floatArrayOf(0f, 0.52f, 1f),
                    Shader.TileMode.CLAMP,
                )
            }
        }
        // Subtle bottom cinema grounding scrim so dock/labels always pop cleanly.
        vignettePaint.shader = LinearGradient(
            0f, h * 0.62f, 0f, h,
            intArrayOf(0x00000000, 0x52000000),
            null,
            Shader.TileMode.CLAMP,
        )
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        if (shadersDirty) rebuildShaders(w, h)
        canvas.drawRect(0f, 0f, w, h, basePaint)
        if (orb1Paint.shader != null) canvas.drawRect(0f, 0f, w, h, orb1Paint)
        if (orb2Paint.shader != null) canvas.drawRect(0f, 0f, w, h, orb2Paint)
        if (vignettePaint.shader != null) canvas.drawRect(0f, h * 0.62f, w, h, vignettePaint)
    }

    companion object {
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

package io.github.raghavsatyadev.tvfreedom.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.view.View

/**
 * Zero-cost bilinear snapshot blur (`BlurGlass`) that works on Android TV 8-14 without `RenderEffect`.
 * Keeps a single 64x36 micro-backdrop bitmap (~9 KB RAM) refreshed only on wallpaper/scene change,
 * stretching the view's window-mapped micro-crop with `FILTER_BITMAP_FLAG` and a hairline specular rim.
 */
object BlurGlass {

    const val MICRO_W = 64
    const val MICRO_H = 36

    @Volatile
    var microBackdrop: Bitmap? = null
        private set

    @Volatile
    var averageTint: Int = 0xFF141824.toInt()
        private set

    /** Build a ~9 KB micro-snapshot from a software bitmap (e.g., before HARDWARE promotion). */
    fun updateFromWallpaper(src: Bitmap?) {
        if (src == null || src.isRecycled) {
            microBackdrop = null
            return
        }
        try {
            val tiny = Bitmap.createScaledBitmap(src, MICRO_W, MICRO_H, true)
            microBackdrop = tiny
            averageTint = sampleAverage(tiny)
        } catch (_: Throwable) {
            microBackdrop = null
        }
    }

    /** Build a ~9 KB micro-snapshot from procedural backdrop colors (zero full-res bitmap). */
    fun updateFromColors(topColor: Int, baseColor: Int, glowColor: Int) {
        try {
            val bmp = Bitmap.createBitmap(MICRO_W, MICRO_H, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
            p.shader = android.graphics.LinearGradient(
                0f, 0f, MICRO_W.toFloat(), MICRO_H.toFloat(),
                intArrayOf(topColor, baseColor, glowColor),
                floatArrayOf(0f, 0.55f, 1f),
                android.graphics.Shader.TileMode.CLAMP,
            )
            c.drawRect(0f, 0f, MICRO_W.toFloat(), MICRO_H.toFloat(), p)
            microBackdrop = bmp
            averageTint = sampleAverage(bmp)
        } catch (_: Throwable) {
        }
    }

    private fun sampleAverage(bmp: Bitmap): Int {
        var r = 0L; var g = 0L; var b = 0L; var n = 0L
        for (y in 0 until bmp.height step 4) {
            for (x in 0 until bmp.width step 4) {
                val px = bmp.getPixel(x, y)
                r += Color.red(px); g += Color.green(px); b += Color.blue(px); n++
            }
        }
        if (n == 0L) return 0xFF141824.toInt()
        return Color.rgb((r / n).toInt(), (g / n).toInt(), (b / n).toInt())
    }
}

/**
 * Drawable that renders a frosted-glass panel using [BlurGlass.microBackdrop] stretched over [host]'s
 * window coordinates, falling back to smoked glass on 1 GB low-RAM TVs or when no snapshot exists.
 */
class BlurGlassDrawable(
    private val host: View,
    private val radiusPx: Float,
    private val tintColor: Int = 0x52121620,
    private val rimColor: Int = 0x38FFFFFF,
    private val lowRam: Boolean = false,
) : Drawable() {

    private val bmpPaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
    private val tintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = tintColor }
    private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.25f
        color = rimColor
    }
    private val clipPath = Path()
    private val rectF = RectF()
    private val srcRect = Rect()
    private val loc = IntArray(2)

    override fun draw(canvas: Canvas) {
        val b = bounds
        if (b.isEmpty) return
        rectF.set(b)
        clipPath.reset()
        clipPath.addRoundRect(rectF, radiusPx, radiusPx, Path.Direction.CW)

        val micro = if (lowRam) null else BlurGlass.microBackdrop
        val rootW = host.rootView?.width?.coerceAtLeast(1) ?: 1920
        val rootH = host.rootView?.height?.coerceAtLeast(1) ?: 1080
        val save = canvas.save()
        canvas.clipPath(clipPath)
        if (micro != null && !micro.isRecycled) {
            host.getLocationInWindow(loc)
            val l = (loc[0].toFloat() / rootW * micro.width).toInt().coerceIn(0, micro.width - 1)
            val t = (loc[1].toFloat() / rootH * micro.height).toInt().coerceIn(0, micro.height - 1)
            val r = ((loc[0] + b.width()).toFloat() / rootW * micro.width).toInt().coerceIn(l + 1, micro.width)
            val bt = ((loc[1] + b.height()).toFloat() / rootH * micro.height).toInt().coerceIn(t + 1, micro.height)
            srcRect.set(l, t, r, bt)
            canvas.drawBitmap(micro, srcRect, b, bmpPaint)
        } else {
            val smoked = (BlurGlass.averageTint and 0x00FFFFFF) or 0xCC000000.toInt()
            tintPaint.color = smoked
        }
        canvas.drawRect(rectF, tintPaint)
        canvas.restoreToCount(save)
        canvas.drawRoundRect(rectF, radiusPx, radiusPx, rimPaint)
    }

    override fun setAlpha(alpha: Int) {
        bmpPaint.alpha = alpha
        tintPaint.alpha = alpha
        rimPaint.alpha = alpha
    }

    override fun setColorFilter(colorFilter: android.graphics.ColorFilter?) {
        bmpPaint.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Android API")
    override fun getOpacity(): Int = android.graphics.PixelFormat.TRANSLUCENT
}

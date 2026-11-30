package io.github.raghavsatyadev.tvfreedom.home

import android.app.ActivityManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Rect
import android.graphics.drawable.Drawable
import java.io.File
import java.io.FileOutputStream

/**
 * Bounded disk + shrink artwork cache for TV app banners and icons.
 * - Detects 1 GB / low-RAM TVs (`isLowRamDevice` or < 1.5 GB total RAM) and switches to RGB_565 + tighter caps.
 * - Centre-crops banners to exact target dimensions (`shrink`) and caches PNGs in `cacheDir/art_cache/`
 *   keyed by package `lastUpdateTime`, cutting native heap and cold-start decode work.
 */
class AppArtCache(private val ctx: Context) {

    val lowRam: Boolean = detectLowRam(ctx)
    private val dir: File = File(ctx.cacheDir, "art_cache").apply { mkdirs() }

    val iconCacheKb: Int get() = if (lowRam) 1024 else 2048
    val bannerCacheKb: Int get() = if (lowRam) 1536 else 3072
    val bannerConfig: Bitmap.Config get() = Bitmap.Config.RGB_565
    val iconConfig: Bitmap.Config get() = if (lowRam) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888

    fun readDisk(kind: String, pkg: String, updateTime: Long, cfg: Bitmap.Config): Bitmap? {
        val f = cacheFile(kind, pkg, updateTime)
        if (!f.isFile || f.length() < 64L) return null
        return try {
            val opts = BitmapFactory.Options().apply { inPreferredConfig = cfg }
            BitmapFactory.decodeFile(f.path, opts)
        } catch (_: Throwable) {
            null
        }
    }

    fun writeDisk(kind: String, pkg: String, updateTime: Long, bmp: Bitmap) {
        try {
            val f = cacheFile(kind, pkg, updateTime)
            val tmp = File(dir, "${f.name}.tmp")
            FileOutputStream(tmp).use { out ->
                bmp.compress(Bitmap.CompressFormat.PNG, 90, out)
            }
            tmp.renameTo(f)
        } catch (_: Throwable) {
        }
    }

    /** Centre-crop [d] into a bounded [targetW] x [targetH] bitmap (Apps.shrink). */
    fun shrink(d: Drawable, targetW: Int, targetH: Int, cfg: Bitmap.Config): Bitmap {
        val copy = d.constantState?.newDrawable()?.mutate() ?: d
        val bmp = Bitmap.createBitmap(targetW, targetH, cfg)
        val c = Canvas(bmp)
        val iw = copy.intrinsicWidth
        val ih = copy.intrinsicHeight
        if (iw > 0 && ih > 0) {
            val scale = maxOf(targetW.toFloat() / iw, targetH.toFloat() / ih)
            val dw = (iw * scale).toInt()
            val dh = (ih * scale).toInt()
            val left = (targetW - dw) / 2
            val top = (targetH - dh) / 2
            copy.bounds = Rect(left, top, left + dw, top + dh)
        } else {
            copy.setBounds(0, 0, targetW, targetH)
        }
        copy.draw(c)
        return bmp
    }

    fun packageUpdateTime(pkg: String): Long = try {
        ctx.packageManager.getPackageInfo(pkg, 0).lastUpdateTime
    } catch (_: Exception) {
        0L
    }

    private fun cacheFile(kind: String, pkg: String, updateTime: Long): File {
        val safe = pkg.replace(Regex("[^A-Za-z0-9._-]"), "_")
        return File(dir, "${kind}_${safe}_${updateTime}.png")
    }

    companion object {
        fun detectLowRam(ctx: Context): Boolean {
            val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return false
            if (am.isLowRamDevice) return true
            val mi = ActivityManager.MemoryInfo()
            am.getMemoryInfo(mi)
            return mi.totalMem in 1L..1_600_000_000L
        }
    }
}

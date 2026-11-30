package io.github.raghavsatyadev.tvfreedom.home

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import dynamiccolor.MaterialDynamicColors
import hct.Hct
import quantize.QuantizerCelebi
import scheme.SchemeFidelity
import score.Score
import kotlin.math.pow

/** Lightweight decoded wallpaper (1280x720 RGB_565 ~ 1.8 MB max RAM) plus WCAG luminance & HCT seed. */
data class A2uiWallpaperInfo(
    val bitmap: Bitmap?,
    val seedColor: Int,
    val avgLuma: Float,
    val topLuma: Float,
    val bottomLuma: Float,
) {
    val hasBitmap: Boolean get() = bitmap != null && !bitmap.isRecycled

    fun recycle() {
        try {
            if (bitmap != null && !bitmap.isRecycled) bitmap.recycle()
        } catch (_: Exception) {}
    }

    companion object {
        val EMPTY = A2uiWallpaperInfo(null, Palette.DEFAULT_SEED, 0f, 0f, 0f)

        fun load(ctx: Context): A2uiWallpaperInfo {
            val file = LogoProvider.wallpaperFile(ctx)
            if (!file.isFile || file.length() !in 128L..12_000_000L) return EMPTY
            return try {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.path, bounds)
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return EMPTY
                var sample = 1
                while (bounds.outWidth / (sample * 2) >= 1280 || bounds.outHeight / (sample * 2) >= 720) {
                    sample *= 2
                }
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.RGB_565
                }
                val bmp = BitmapFactory.decodeFile(file.path, opts) ?: return EMPTY
                analyze(bmp)
            } catch (_: Throwable) {
                EMPTY
            }
        }

        private fun analyze(bmp: Bitmap): A2uiWallpaperInfo {
            val sw = 48
            val sh = 27
            val pixels = IntArray(sw * sh)
            var sumAll = 0.0
            var sumTop = 0.0
            var sumBot = 0.0
            var cntTop = 0
            var cntBot = 0
            for (y in 0 until sh) {
                val py = ((y + 0.5f) * bmp.height / sh).toInt().coerceIn(0, bmp.height - 1)
                for (x in 0 until sw) {
                    val px = ((x + 0.5f) * bmp.width / sw).toInt().coerceIn(0, bmp.width - 1)
                    val c = bmp.getPixel(px, py)
                    pixels[y * sw + x] = c
                    val l = A2uiColors.relativeLuminance(c)
                    sumAll += l
                    if (y < sh / 4) { sumTop += l; cntTop++ }
                    if (y >= sh * 2 / 3) { sumBot += l; cntBot++ }
                }
            }
            val seed = try {
                val quant = QuantizerCelebi.quantize(pixels, 32)
                Score.score(quant, 1, Palette.DEFAULT_SEED, true).firstOrNull() ?: Palette.DEFAULT_SEED
            } catch (_: Throwable) {
                Palette.DEFAULT_SEED
            }
            BlurGlass.updateFromWallpaper(bmp)
            val hwBmp = try {
                bmp.copy(Bitmap.Config.HARDWARE, false)?.also { bmp.recycle() } ?: bmp
            } catch (_: Throwable) {
                bmp
            }
            return A2uiWallpaperInfo(
                bitmap = hwBmp,
                seedColor = seed,
                avgLuma = (sumAll / pixels.size).toFloat(),
                topLuma = if (cntTop > 0) (sumTop / cntTop).toFloat() else 0f,
                bottomLuma = if (cntBot > 0) (sumBot / cntBot).toFloat() else 0f,
            )
        }
    }
}

/**
 * Resolved WCAG-safe dynamic color palette for every A2UI component on the TV.
 * Automatically switches Light/Dark ink, glass pills, focus rims, dock trays, and clock contrast
 * so light wallpapers and custom colors NEVER suffer from white-on-white or black-on-black UI.
 */
data class A2uiColors(
    val isLight: Boolean,
    val palette: Palette,
    val accent: Int,
    val onAccent: Int,
    val accentContainer: Int,
    val onAccentContainer: Int,
    val onBg: Int,
    val onBgMuted: Int,
    val surfaceFill: Int,
    val onSurface: Int,
    val border: Int,
    val divider: Int,
    val pillFill: Int,
    val pillStroke: Int,
    val pillInk: Int,
    val pillFocusedFill: Int,
    val pillFocusedInk: Int,
    val dockFill: Int,
    val dockBorder: Int,
    val scrimColor: Int,
    val scrimAlpha: Int,
    val customBgColor: Int,
    val hasWallpaper: Boolean,
) {
    fun tileTop(appColor: Int, focused: Boolean, style: String): Int = when (style) {
        "color" -> if (isLight) {
            A2uiBackdropView.blend(0xFFF4F5FA.toInt(), appColor, if (focused) 0.34f else 0.20f)
        } else {
            A2uiBackdropView.blend(0xFF222534.toInt(), appColor, if (focused) 0.50f else 0.30f)
        }
        else -> { // glass
            val base = if (customSurface) surfaceFill else if (isLight) 0xFFFAFBFE.toInt() else 0xFF2A2D3C.toInt()
            val mix = A2uiBackdropView.blend(base, appColor, if (focused) 0.36f else 0.20f)
            A2uiBackdropView.withAlpha(mix, if (focused) 0xF0 else if (isLight) 0xDE else 0xCC)
        }
    }

    fun tileBottom(appColor: Int, focused: Boolean, style: String): Int = when (style) {
        "color" -> if (isLight) {
            A2uiBackdropView.blend(0xFFE9ECF5.toInt(), appColor, if (focused) 0.24f else 0.14f)
        } else {
            A2uiBackdropView.blend(0xFF12141D.toInt(), appColor, if (focused) 0.30f else 0.16f)
        }
        else -> {
            val base = if (customSurface) surfaceFill else if (isLight) 0xFFEDF0F7.toInt() else 0xFF13151E.toInt()
            val mix = A2uiBackdropView.blend(base, appColor, if (focused) 0.24f else 0.12f)
            A2uiBackdropView.withAlpha(mix, if (focused) 0xEB else if (isLight) 0xD2 else 0xBC)
        }
    }

    private val customSurface: Boolean
        get() = (surfaceFill and 0x00FFFFFF) != 0x0012141E && (surfaceFill and 0x00FFFFFF) != 0x00F6F7FB

    companion object {
        private val ROLES = MaterialDynamicColors()
        private const val DARK_INK = 0xFF12141C.toInt()
        private const val LIGHT_INK = 0xFFFFFFFF.toInt()

        fun resolve(theme: A2uiThemeSpec, basePalette: Palette, wp: A2uiWallpaperInfo): A2uiColors {
            val hasWp = theme.wallpaperMode == "custom" && wp.hasBitmap
            val isLight = when {
                theme.trueBlack -> false
                theme.themeMode == "light" -> true
                theme.themeMode == "dark" -> false
                hasWp -> wp.avgLuma > 0.54f
                theme.bgColor != 0 -> relativeLuminance(theme.bgColor) > 0.44f
                else -> false
            }

            val seed = when {
                theme.accentColor != 0 -> theme.accentColor
                hasWp && theme.wallpaperPalette -> wp.seedColor
                else -> basePalette.seed
            }
            val scheme = SchemeFidelity(Hct.fromInt(seed), !isLight, 0.0)
            val accent = if (theme.accentColor != 0) theme.accentColor else ROLES.primary().getArgb(scheme)
            val onAccent = contrastInk(accent)
            val accentContainer = ROLES.primaryContainer().getArgb(scheme)
            val onAccentContainer = contrastInk(accentContainer)

            val autoOnBg = if (isLight) DARK_INK else LIGHT_INK
            val onBg = if (theme.textColor != 0) theme.textColor else autoOnBg
            val onBgMuted = if (theme.secondaryTextColor != 0) theme.secondaryTextColor else A2uiBackdropView.withAlpha(onBg, 0xB8)

            val defaultSurface = if (isLight) {
                A2uiBackdropView.blend(0xFFF6F7FB.toInt(), accent, 0.06f)
            } else {
                A2uiBackdropView.blend(0xFF12141E.toInt(), basePalette.container, 0.40f)
            }
            val surfaceBase = if (theme.surfaceColor != 0) theme.surfaceColor else defaultSurface
            val onSurface = if (theme.textColor != 0 && contrastRatio(theme.textColor, surfaceBase) >= 3.5f) {
                theme.textColor
            } else {
                contrastInk(surfaceBase)
            }

            val border = if (isLight) 0x26000000 else 0x28FFFFFF
            val divider = if (isLight) 0x20000000 else 0x26FFFFFF

            val pillFill = when {
                theme.surfaceColor != 0 -> A2uiBackdropView.withAlpha(surfaceBase, 0xCC)
                isLight -> A2uiBackdropView.withAlpha(surfaceBase, 0xD6)
                hasWp -> A2uiBackdropView.withAlpha(0xFF10121B.toInt(), 0xA8)
                else -> 0x28FFFFFF
            }
            val pillInk = when {
                theme.surfaceColor != 0 -> contrastInk(surfaceBase)
                isLight -> DARK_INK
                else -> 0xF2FFFFFF.toInt()
            }
            val pillStroke = if (isLight) 0x24000000 else 0x33FFFFFF

            val dockAlpha = when {
                theme.surfaceColor != 0 -> 0xCC
                isLight -> 0xD4
                hasWp -> 0xB8
                else -> 0xA6
            }
            val dockFill = A2uiBackdropView.withAlpha(surfaceBase, dockAlpha)
            val dockBorder = if (isLight) 0x22000000 else 0x26FFFFFF

            val dimFrac = (theme.wallpaperDim.coerceIn(0, 80) / 100f)
            val scrimColor = when {
                theme.bgColor != 0 -> theme.bgColor and 0x00FFFFFF
                isLight -> 0x00FFFFFF
                else -> 0x00000000
            }
            val scrimAlpha = (if (isLight) dimFrac * 0.55f else dimFrac).coerceIn(0f, 0.85f).let { (it * 255f).toInt() }

            return A2uiColors(
                isLight = isLight,
                palette = basePalette,
                accent = accent,
                onAccent = onAccent,
                accentContainer = accentContainer,
                onAccentContainer = onAccentContainer,
                onBg = onBg,
                onBgMuted = onBgMuted,
                surfaceFill = surfaceBase,
                onSurface = onSurface,
                border = border,
                divider = divider,
                pillFill = pillFill,
                pillStroke = pillStroke,
                pillInk = pillInk,
                pillFocusedFill = accent,
                pillFocusedInk = onAccent,
                dockFill = dockFill,
                dockBorder = dockBorder,
                scrimColor = scrimColor,
                scrimAlpha = scrimAlpha,
                customBgColor = theme.bgColor,
                hasWallpaper = hasWp,
            )
        }

        /** Pick #12141C or #FFFFFF — whichever gives higher WCAG 2.1 contrast ratio against [bg]. */
        fun contrastInk(bg: Int): Int {
            val l = relativeLuminance(bg)
            val whiteRatio = (1.05f) / (l + 0.05f)
            val darkRatio = (l + 0.05f) / (0.05f + relativeLuminance(DARK_INK))
            return if (darkRatio >= whiteRatio) DARK_INK else LIGHT_INK
        }

        fun contrastRatio(fg: Int, bg: Int): Float {
            val l1 = relativeLuminance(fg)
            val l2 = relativeLuminance(bg)
            return (maxOf(l1, l2) + 0.05f) / (minOf(l1, l2) + 0.05f)
        }

        fun relativeLuminance(color: Int): Float {
            fun chan(c: Int): Float {
                val s = (c and 0xFF) / 255f
                return if (s <= 0.03928f) s / 12.92f else ((s + 0.055f) / 1.055f).pow(2.4f)
            }
            return 0.2126f * chan(Color.red(color)) + 0.7152f * chan(Color.green(color)) + 0.0722f * chan(Color.blue(color))
        }
    }
}

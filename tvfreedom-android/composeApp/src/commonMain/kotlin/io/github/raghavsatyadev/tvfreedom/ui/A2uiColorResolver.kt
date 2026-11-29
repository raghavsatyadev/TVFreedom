package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import io.github.raghavsatyadev.tvfreedom.core.BrandColors
import io.github.raghavsatyadev.tvfreedom.design.A2uiTheme
import kotlin.math.abs
import kotlin.math.pow

/** Extracted wallpaper luminance and harmonious accent swatches for the phone preview & color studio. */
data class WallpaperAnalysis(
    val avgLuma: Float,
    val isLight: Boolean,
    val swatches: List<String>,
) {
    val primarySeed: String get() = swatches.firstOrNull().orEmpty()
}

/** Resolved WCAG-safe colors for [A2uiPreview] — mirrors TV's `A2uiColors` 1-to-1. */
internal data class PreviewColors(
    val isLight: Boolean,
    val accent: Color,
    val onAccent: Color,
    val onBg: Color,
    val onBgMuted: Color,
    val surface: Color,
    val onSurface: Color,
    val border: Color,
    val divider: Color,
    val pillFill: Color,
    val pillInk: Color,
    val pillStroke: Color,
    val dockFill: Color,
    val dockBorder: Color,
    val customBg: Color?,
    val hasWallpaper: Boolean,
    val scrimColor: Color,
    val scrimAlpha: Float,
)

internal object A2uiColorResolver {
    private val DARK_INK = Color(0xFF12141C)
    private val LIGHT_INK = Color.White

    /** Analyze sampled ARGB wallpaper pixels for average WCAG luminance + up to 6 diverse accent swatches. */
    fun analyzeWallpaper(pixels: IntArray): WallpaperAnalysis {
        if (pixels.isEmpty()) return WallpaperAnalysis(0f, false, emptyList())
        var sumLuma = 0.0
        val binCount = IntArray(24)
        val binHue = FloatArray(24)
        val binSat = FloatArray(24)
        val binLight = FloatArray(24)
        for (argb in pixels) {
            sumLuma += relativeLuminance(Color(argb))
            val (h, s, l) = BrandColors.toHsl(argb)
            if (s < 0.18f || l < 0.08f || l > 0.94f) continue
            val b = (h / 15f).toInt().coerceIn(0, 23)
            binCount[b]++
            binHue[b] += h
            binSat[b] += s
            binLight[b] += l
        }
        val avgLuma = (sumLuma / pixels.size).toFloat()
        val isLight = avgLuma > 0.54f
        val targetLight = if (isLight) 0.42f else 0.66f

        val picked = mutableListOf<String>()
        val usedBins = mutableListOf<Int>()
        val ranked = binCount.indices.filter { binCount[it] > 0 }.sortedByDescending { binCount[it] }
        for (b in ranked) {
            if (usedBins.any { circularBinDist(it, b) < 2 }) continue
            usedBins += b
            val h = binHue[b] / binCount[b]
            val s = (binSat[b] / binCount[b]).coerceIn(0.40f, 0.80f)
            picked += BrandColors.hsl(h, s, targetLight).uppercase()
            if (picked.size >= 4) break
        }
        if (picked.isEmpty()) {
            picked += if (isLight) listOf("#3B63B8", "#2E7D6B", "#7A4DB8", "#B85D3B")
            else listOf("#7CA8F0", "#4CC29B", "#B594F5", "#E8A45C")
        } else {
            // Also offer a contrasting deeper/lighter companion of the top hue
            val topBin = usedBins.first()
            val topH = binHue[topBin] / binCount[topBin]
            val topS = (binSat[topBin] / binCount[topBin]).coerceIn(0.35f, 0.72f)
            picked += BrandColors.hsl(topH, topS, if (isLight) 0.28f else 0.78f).uppercase()
            picked += BrandColors.hsl((topH + 180f) % 360f, topS * 0.85f, targetLight).uppercase()
        }
        return WallpaperAnalysis(avgLuma, isLight, picked.distinct().take(6))
    }

    fun resolve(
        theme: A2uiTheme,
        focusedPkg: String?,
        hasWallpaper: Boolean,
        wallpaperLight: Boolean,
        wallpaperSeedHex: String,
    ): PreviewColors {
        val customBg = theme.bgColor.takeIf { it.isNotEmpty() }?.let { parse(it) }
        val customSurface = theme.surfaceColor.takeIf { it.isNotEmpty() }?.let { parse(it) }
        val customText = theme.textColor.takeIf { it.isNotEmpty() }?.let { parse(it) }
        val customMuted = theme.secondaryTextColor.takeIf { it.isNotEmpty() }?.let { parse(it) }
        val fixedAccent = theme.accent.takeIf { it.isNotEmpty() }?.let { parse(it) }
        val wpSeed = wallpaperSeedHex.takeIf { it.isNotEmpty() && hasWallpaper && theme.wallpaperPalette }?.let { parse(it) }

        val isLight = when {
            theme.trueBlack -> false
            theme.themeMode == "light" -> true
            theme.themeMode == "dark" -> false
            hasWallpaper -> wallpaperLight
            customBg != null -> relativeLuminance(customBg) > 0.44f
            else -> false
        }

        val accent = fixedAccent ?: wpSeed ?: focusedPkg?.let { appColor(it) } ?: Color(0xFF7CA8F0)
        val onAccent = contrastInk(accent)
        val onBg = customText ?: if (isLight) DARK_INK else LIGHT_INK
        val onBgMuted = customMuted ?: onBg.copy(alpha = 0.72f)

        val defaultSurface = if (isLight) lerp(Color(0xFFF6F7FB), accent, 0.06f) else lerp(Color(0xFF12141E), accent, 0.10f)
        val surface = customSurface ?: defaultSurface
        val onSurface = if (customText != null && contrastRatio(customText, surface) >= 3.5f) customText else contrastInk(surface)

        val border = if (isLight) Color.Black.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.18f)
        val divider = if (isLight) Color.Black.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.16f)

        val pillFill = when {
            customSurface != null -> surface.copy(alpha = 0.80f)
            isLight -> surface.copy(alpha = 0.84f)
            hasWallpaper -> Color(0xFF10121B).copy(alpha = 0.68f)
            else -> Color.White.copy(alpha = 0.16f)
        }
        val pillInk = when {
            customSurface != null -> contrastInk(surface)
            isLight -> DARK_INK
            else -> Color.White.copy(alpha = 0.94f)
        }
        val pillStroke = if (isLight) Color.Black.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.20f)

        val dockAlpha = when {
            customSurface != null -> 0.82f
            isLight -> 0.84f
            hasWallpaper -> 0.74f
            else -> 0.66f
        }
        val dockFill = surface.copy(alpha = dockAlpha)
        val dockBorder = if (isLight) Color.Black.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.16f)

        val dimFrac = theme.wallpaperDim.coerceIn(0, 80) / 100f
        val scrimColor = customBg ?: if (isLight) Color.White else Color.Black
        val scrimAlpha = (if (isLight) dimFrac * 0.55f else dimFrac).coerceIn(0f, 0.85f)

        return PreviewColors(
            isLight = isLight,
            accent = accent,
            onAccent = onAccent,
            onBg = onBg,
            onBgMuted = onBgMuted,
            surface = surface,
            onSurface = onSurface,
            border = border,
            divider = divider,
            pillFill = pillFill,
            pillInk = pillInk,
            pillStroke = pillStroke,
            dockFill = dockFill,
            dockBorder = dockBorder,
            customBg = customBg,
            hasWallpaper = hasWallpaper,
            scrimColor = scrimColor,
            scrimAlpha = scrimAlpha,
        )
    }

    fun contrastInk(bg: Color): Color {
        val l = relativeLuminance(bg)
        val whiteRatio = 1.05f / (l + 0.05f)
        val darkRatio = (l + 0.05f) / (0.05f + relativeLuminance(DARK_INK))
        return if (darkRatio >= whiteRatio) DARK_INK else LIGHT_INK
    }

    fun contrastRatio(fg: Color, bg: Color): Float {
        val l1 = relativeLuminance(fg)
        val l2 = relativeLuminance(bg)
        return (maxOf(l1, l2) + 0.05f) / (minOf(l1, l2) + 0.05f)
    }

    fun relativeLuminance(c: Color): Float {
        fun lin(v: Float) = if (v <= 0.03928f) v / 12.92f else ((v + 0.055f) / 1.055f).pow(2.4f)
        return 0.2126f * lin(c.red) + 0.7152f * lin(c.green) + 0.0722f * lin(c.blue)
    }

    private fun circularBinDist(a: Int, b: Int): Int {
        val d = abs(a - b)
        return minOf(d, 24 - d)
    }
}

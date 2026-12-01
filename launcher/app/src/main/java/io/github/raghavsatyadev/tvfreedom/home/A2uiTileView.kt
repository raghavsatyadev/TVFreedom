package io.github.raghavsatyadev.tvfreedom.home

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Outline
import android.graphics.PorterDuff
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.abs
import kotlin.math.roundToInt

/** Style configuration for an [A2uiTileView], driven directly by A2UI `AppGrid` node attributes. */
data class A2uiTileConfig(
    val tileStyle: String = "glass",   // "color" | "glass" | "banner" | "tinted" | "minimal"
    val shape: String = "squircle",    // "squircle" | "rounded" | "circle" | "pill" | "flower" | "mixed"
    val labels: String = "always",     // "always" | "focus" | "off"
    val focusStyle: String = "glow",   // "glow" | "ring" | "elevate" | "glass"
    val cardWidthDp: Int = 120,
    val cardHeightDp: Int = 120,
    val cornerRadiusDp: Int = 24,
    val fontScale: Float = 1f,
)

/**
 * Zero-clipping, dynamic focusable app tile for the A2UI TV launcher.
 * Supports full-color icons on frosted glass/tonal cards, 16:9 TV banners (with graceful branded fallback),
 * refined M3E tonal shapes (with full-color fallback instead of white squares), and crisp non-clipping labels.
 */
class A2uiTileView(
    ctx: Context,
    private val cfg: A2uiTileConfig,
    private val apps: A2uiApps,
) : LinearLayout(ctx) {

    private val density = resources.displayMetrics.density
    val card = FrameLayout(ctx)
    private val glowRim = View(ctx)
    private val plate = FrameLayout(ctx)
    private val iconView = ImageView(ctx)
    private val fallbackTitle = TextView(ctx)
    val labelView = TextView(ctx)

    private var boundPkg: String = ""
    private var isAddTile = false
    private var appColor = Palette.DEFAULT_SEED
    private var colors = A2uiColors.resolve(A2uiThemeSpec(), Palette.of(Palette.DEFAULT_SEED), A2uiWallpaperInfo.EMPTY)
    private var focused = false
    private var hasBannerBitmap = false
    private var shapeDrawable: CookieDrawable? = null

    private val plateBg = GradientDrawable()
    private val rimBg = GradientDrawable()
    private val dashedBg = GradientDrawable()

    init {
        orientation = VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        clipChildren = false
        clipToPadding = false
        val padH = dp(6f)
        val padV = dp(8f)
        setPadding(padH, padV, padH, padV)

        val cardW = dp(cfg.cardWidthDp.toFloat())
        val cardH = dp(cfg.cardHeightDp.toFloat())
        val rimPad = dp(4f)

        card.clipChildren = false
        card.clipToPadding = false
        card.isFocusable = true
        card.isClickable = true
        val cardLp = LayoutParams(cardW + rimPad * 2, cardH + rimPad * 2)
        addView(card, cardLp)

        // Outer luminous focus rim (never clips inside card)
        glowRim.alpha = 0f
        glowRim.background = rimBg
        card.addView(glowRim, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))

        // Inner plate holding icon or 16:9 banner
        val plateLp = FrameLayout.LayoutParams(cardW, cardH, Gravity.CENTER)
        card.addView(plate, plateLp)

        val iconSize = if (cfg.tileStyle == "banner") FrameLayout.LayoutParams.MATCH_PARENT else dp(minOf(cfg.cardWidthDp, cfg.cardHeightDp) * 0.68f)
        val iconLp = FrameLayout.LayoutParams(iconSize, if (cfg.tileStyle == "banner") FrameLayout.LayoutParams.MATCH_PARENT else iconSize, Gravity.CENTER)
        iconView.scaleType = if (cfg.tileStyle == "banner") ImageView.ScaleType.CENTER_CROP else ImageView.ScaleType.FIT_CENTER
        if (cfg.tileStyle != "banner" && cfg.tileStyle != "tinted") {
            val iconRadius = dp(if (cfg.shape == "sharp") 4f else 18f).toFloat()
            iconView.outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(v: View, o: Outline) {
                    val r = if (cfg.shape == "circle") minOf(v.width, v.height) / 2f else iconRadius
                    o.setRoundRect(0, 0, v.width, v.height, r)
                }
            }
            iconView.clipToOutline = true
            iconView.elevation = dp(3f).toFloat()
        }
        plate.addView(iconView, iconLp)

        // Fallback title for banner cards whose app has no Leanback banner
        fallbackTitle.setTextColor(Color.WHITE)
        fallbackTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f * cfg.fontScale)
        fallbackTitle.maxLines = 1
        fallbackTitle.ellipsize = TextUtils.TruncateAt.END
        fallbackTitle.gravity = Gravity.CENTER_HORIZONTAL
        fallbackTitle.visibility = GONE
        Flex.use(fallbackTitle, Flex.MEDIUM)
        val fbLp = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL)
        fbLp.setMargins(dp(10f), 0, dp(10f), dp(10f))
        plate.addView(fallbackTitle, fbLp)

        // Non-clipping label: WRAP_CONTENT height + includeFontPadding=true + comfortable vertical margins
        labelView.setTextColor(0xF2FFFFFF.toInt())
        labelView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f * cfg.fontScale)
        labelView.maxLines = 1
        labelView.ellipsize = TextUtils.TruncateAt.END
        labelView.gravity = Gravity.CENTER
        labelView.includeFontPadding = true
        Flex.use(labelView, Flex.MEDIUM)
        val lblLp = LayoutParams(maxOf(cardW + dp(16f), dp(104f)), LayoutParams.WRAP_CONTENT)
        lblLp.topMargin = dp(6f)
        labelView.setPadding(dp(2f), dp(1f), dp(2f), dp(2f))
        addView(labelView, lblLp)
        if (cfg.labels == "off") labelView.visibility = GONE

        dashedBg.setColor(0x16FFFFFF)
        dashedBg.setStroke(dp(1.5f), 0x55FFFFFF, dp(6f).toFloat(), dp(5f).toFloat())
        applyShapeGeometry(cardW, cardH)
    }

    private fun applyShapeGeometry(cardW: Int, cardH: Int) {
        val radius = cornerRadiusPx(cardW, cardH)
        plateBg.cornerRadius = radius
        rimBg.cornerRadius = radius + dp(4f)
        dashedBg.cornerRadius = radius
        plate.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(v: View, o: Outline) {
                o.setRoundRect(0, 0, v.width, v.height, radius)
            }
        }
        plate.clipToOutline = cfg.tileStyle == "banner" || cfg.shape != "flower" && cfg.shape != "mixed"
    }

    private fun cornerRadiusPx(cardW: Int, cardH: Int): Float {
        if (cfg.tileStyle == "banner") return dp(minOf(cfg.cornerRadiusDp, 18).toFloat()).toFloat()
        val half = minOf(cardW, cardH) / 2f
        return when (cfg.shape) {
            "circle", "pill" -> half
            "sharp" -> dp(6f).toFloat()
            "rounded" -> dp(minOf(cfg.cornerRadiusDp, 16).toFloat()).toFloat()
            else -> minOf(half * 0.56f, dp(cfg.cornerRadiusDp.toFloat()).toFloat()) // squircle
        }
    }

    fun bind(item: A2uiApps.AppItem, currentColors: A2uiColors) {
        boundPkg = item.pkg
        isAddTile = item.isAdd
        colors = currentColors
        hasBannerBitmap = false
        focused = card.isFocused
        appColor = apps.seedSync(item.pkg) ?: hashTint(item.pkg)

        labelView.text = if (item.isAdd) "" else item.label
        labelView.setTextColor(colors.onSurface)
        labelView.visibility = when {
            cfg.labels == "off" -> GONE
            item.isAdd -> INVISIBLE
            else -> VISIBLE
        }

        if (item.isAdd) {
            dashedBg.setColor(if (colors.isLight) 0x16000000 else 0x16FFFFFF)
            dashedBg.setStroke(dp(1.5f), if (colors.isLight) 0x55000000 else 0x55FFFFFF, dp(6f).toFloat(), dp(5f).toFloat())
            plate.background = dashedBg
            iconView.clearColorFilter()
            iconView.setImageResource(R.drawable.ic_add)
            iconView.setColorFilter(colors.onSurface, PorterDuff.Mode.SRC_IN)
            setIconSize(dp(36f), dp(36f), ImageView.ScaleType.FIT_CENTER)
            fallbackTitle.visibility = GONE
            renderState(animate = false)
            return
        }

        setupPlateBackground(item.pkg)
        fallbackTitle.visibility = GONE

        when (cfg.tileStyle) {
            "banner" -> {
                val cachedBanner = apps.bannerSync(item.pkg)
                if (cachedBanner != null) {
                    showBanner(cachedBanner)
                } else {
                    showBannerFallback(item)
                    apps.loadBanner(item) { bmp ->
                        if (boundPkg == item.pkg && bmp != null) showBanner(bmp)
                    }
                }
            }
            "tinted" -> {
                val glyph = IconPack.glyph(item.pkg)
                if (glyph != 0) {
                    setIconSize(dp(minOf(cfg.cardWidthDp, cfg.cardHeightDp) * 0.48f), dp(minOf(cfg.cardWidthDp, cfg.cardHeightDp) * 0.48f), ImageView.ScaleType.FIT_CENTER)
                    iconView.setImageResource(glyph)
                    iconView.setColorFilter(if (focused) colors.onAccent else colors.onAccentContainer, PorterDuff.Mode.SRC_IN)
                } else {
                    showFullColorIcon(item)
                }
            }
            else -> showFullColorIcon(item)
        }
        renderState(animate = false)
    }

    private fun setupPlateBackground(pkg: String) {
        val useCookie = cfg.tileStyle != "banner" && (cfg.shape == "flower" || cfg.shape == "mixed")
        if (useCookie) {
            val idx = if (cfg.shape == "flower") 3 else abs(pkg.hashCode() % CookieDrawable.SQUARE)
            val sd = CookieDrawable(colors.accentContainer, CookieDrawable.LOBES[idx], CookieDrawable.DEPTHS[idx])
            shapeDrawable = sd
            plate.background = sd
            plate.clipToOutline = false
        } else {
            shapeDrawable = null
            plate.background = if (cfg.tileStyle == "minimal") null else plateBg
            plate.clipToOutline = true
        }
    }

    private fun showFullColorIcon(item: A2uiApps.AppItem) {
        val sz = dp(minOf(cfg.cardWidthDp, cfg.cardHeightDp) * if (cfg.tileStyle == "minimal") 0.74f else 0.68f)
        setIconSize(sz, sz, ImageView.ScaleType.FIT_CENTER)
        iconView.clearColorFilter()
        val cached = apps.iconSync(item.pkg)
        if (cached != null) {
            iconView.setImageBitmap(cached)
        } else {
            iconView.setImageDrawable(null)
            apps.loadIcon(item) { bmp ->
                if (boundPkg == item.pkg && bmp != null) {
                    iconView.clearColorFilter()
                    iconView.setImageBitmap(bmp)
                }
            }
        }
    }

    private fun showBanner(bmp: Bitmap) {
        hasBannerBitmap = true
        fallbackTitle.visibility = GONE
        setIconSize(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT, ImageView.ScaleType.CENTER_CROP)
        iconView.clearColorFilter()
        iconView.setImageBitmap(bmp)
        renderState(animate = false)
    }

    private fun showBannerFallback(item: A2uiApps.AppItem) {
        hasBannerBitmap = false
        val sz = dp(48f)
        val lp = (iconView.layoutParams as FrameLayout.LayoutParams).apply {
            width = sz; height = sz; gravity = Gravity.CENTER; bottomMargin = dp(10f)
        }
        iconView.layoutParams = lp
        iconView.scaleType = ImageView.ScaleType.FIT_CENTER
        iconView.clearColorFilter()
        fallbackTitle.text = item.label
        fallbackTitle.visibility = VISIBLE
        val cached = apps.iconSync(item.pkg)
        if (cached != null) iconView.setImageBitmap(cached)
        else apps.loadIcon(item) { bmp -> if (boundPkg == item.pkg && !hasBannerBitmap && bmp != null) iconView.setImageBitmap(bmp) }
    }

    private fun setIconSize(w: Int, h: Int, scale: ImageView.ScaleType) {
        val lp = (iconView.layoutParams as FrameLayout.LayoutParams)
        if (lp.width != w || lp.height != h || lp.bottomMargin != 0) {
            lp.width = w; lp.height = h; lp.gravity = Gravity.CENTER; lp.bottomMargin = 0
            iconView.layoutParams = lp
        }
        if (iconView.scaleType != scale) iconView.scaleType = scale
    }

    fun setColors(c: A2uiColors) {
        colors = c
        labelView.setTextColor(c.onSurface)
        renderState(animate = false)
    }

    fun setFocusedState(isFocused: Boolean) {
        if (focused == isFocused) return
        focused = isFocused
        renderState(animate = true)
    }

    private fun renderState(animate: Boolean) {
        val targetScale = if (focused) (if (cfg.tileStyle == "banner") 1.07f else 1.09f) else 1f
        val targetRimAlpha = if (focused) 1f else 0f
        val targetLabelAlpha = when {
            isAddTile || cfg.labels == "off" -> 0f
            cfg.labels == "focus" -> if (focused) 1f else 0f
            else -> if (focused) 1f else 0.78f
        }

        // Update plate fill & stroke cleanly (no allocations)
        if (!isAddTile) {
            val accent = colors.accent
            val idleStroke = if (colors.isLight) 0x26000000 else 0x38FFFFFF
            when (cfg.tileStyle) {
                "glass" -> {
                    plateBg.orientation = GradientDrawable.Orientation.TOP_BOTTOM
                    plateBg.colors = intArrayOf(
                        colors.tileTop(appColor, focused, "glass"),
                        colors.tileBottom(appColor, focused, "glass"),
                    )
                    plateBg.setStroke(dp(1.2f), if (focused) A2uiBackdropView.withAlpha(accent, 0xE6) else idleStroke)
                }
                "color" -> {
                    plateBg.orientation = GradientDrawable.Orientation.TOP_BOTTOM
                    plateBg.colors = intArrayOf(
                        colors.tileTop(appColor, focused, "color"),
                        colors.tileBottom(appColor, focused, "color"),
                    )
                    plateBg.setStroke(dp(1.2f), if (focused) A2uiBackdropView.withAlpha(accent, 0xD8) else idleStroke)
                }
                "banner" -> {
                    if (!hasBannerBitmap) {
                        plateBg.orientation = GradientDrawable.Orientation.TL_BR
                        plateBg.colors = intArrayOf(
                            A2uiBackdropView.blend(0xFF1A1D28.toInt(), appColor, 0.55f),
                            A2uiBackdropView.blend(0xFF0D0F16.toInt(), appColor, 0.22f),
                        )
                    } else {
                        plateBg.setColor(0xFF12141C.toInt())
                    }
                    plateBg.setStroke(dp(1f), if (focused) accent else idleStroke)
                }
                "tinted" -> {
                    val fill = if (focused) colors.accent else colors.accentContainer
                    shapeDrawable?.setColor(fill)
                    plateBg.setColor(fill)
                    plateBg.setStroke(0, 0)
                    if (IconPack.glyph(boundPkg) != 0) {
                        iconView.setColorFilter(if (focused) colors.onAccent else colors.onAccentContainer, PorterDuff.Mode.SRC_IN)
                    }
                }
                "minimal" -> {
                    plate.background = null
                }
            }

            // Focus outer ring / glow style
            when (cfg.focusStyle) {
                "ring" -> {
                    rimBg.setColor(0)
                    rimBg.setStroke(dp(2.5f), accent)
                }
                "glass" -> {
                    rimBg.setColor(if (colors.isLight) 0x22000000 else 0x22FFFFFF)
                    rimBg.setStroke(dp(1.5f), if (colors.isLight) 0xB812141C.toInt() else 0xCCFFFFFF.toInt())
                }
                "elevate" -> {
                    rimBg.setColor(A2uiBackdropView.withAlpha(accent, 0x2A))
                    rimBg.setStroke(dp(2f), if (colors.isLight) accent else 0xE6FFFFFF.toInt())
                }
                else -> { // "glow"
                    rimBg.setColor(A2uiBackdropView.withAlpha(accent, 0x36))
                    rimBg.setStroke(dp(2.2f), accent)
                }
            }
        } else {
            rimBg.setColor(if (colors.isLight) 0x18000000 else 0x20FFFFFF)
            rimBg.setStroke(dp(2f), colors.accent)
        }

        if (animate) {
            card.animate().scaleX(targetScale).scaleY(targetScale)
                .setInterpolator(if (focused) Motion.FAST_SPATIAL else Motion.DEFAULT_EFFECTS)
                .setDuration(if (focused) Motion.FAST_SPATIAL_MS else Motion.DEFAULT_EFFECTS_MS)
                .start()
            glowRim.animate().alpha(targetRimAlpha).setDuration(Motion.FAST_EFFECTS_MS).start()
            labelView.animate().alpha(targetLabelAlpha)
                .translationY(if (focused) dp(3f).toFloat() else 0f)
                .setDuration(Motion.FAST_EFFECTS_MS).start()
        } else {
            card.animate().cancel()
            card.scaleX = targetScale
            card.scaleY = targetScale
            glowRim.alpha = targetRimAlpha
            labelView.alpha = targetLabelAlpha
            labelView.translationY = if (focused) dp(3f).toFloat() else 0f
        }
        card.elevation = if (focused) dp(10f).toFloat() else 0f
    }

    private fun dp(v: Float): Int = (v * density).roundToInt()

    private fun hashTint(pkg: String): Int = FALLBACK_TINTS[abs(pkg.hashCode() % FALLBACK_TINTS.size)]

    companion object {
        private val FALLBACK_TINTS = intArrayOf(
            0xFF5B8DEF.toInt(), 0xFFE86A5C.toInt(), 0xFF4CB782.toInt(),
            0xFFB57BE8.toInt(), 0xFFE8A84C.toInt(), 0xFF4CB8C4.toInt(),
        )
    }
}

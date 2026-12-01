package io.github.raghavsatyadev.tvfreedom.home

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextClock
import android.widget.TextView
import java.util.Calendar
import kotlin.math.roundToInt

/**
 * Dynamic oversized Clock Hero (`editorial`, `stacked`, `analog`, `compact`) with automatic viewport height clamping
 * and safe font padding so numbers NEVER clip on 720p, 1080p, or 4K TVs.
 */
class A2uiClockHeroView(
    ctx: Context,
    node: A2uiNode,
    spec: A2uiSurfaceSpec,
) : LinearLayout(ctx) {

    private val density = resources.displayMetrics.density
    private val screenHdp = resources.displayMetrics.heightPixels / density
    private val variant = node.str("variant", "editorial").lowercase()
    private val size = node.str("size", "lg").lowercase()
    private val align = node.str("align", "start").lowercase()
    private var ticker: Flex.Clock? = null
    private var analog: AnalogFace? = null
    private var accentBar: View? = null
    private val splitTileBgs = ArrayList<GradientDrawable>()
    private val splitTiles = ArrayList<SplitFlapTile>()
    private var splitColon: TextView? = null
    private val splitTexts = ArrayList<TextView>()
    private val primaryTexts = ArrayList<TextView>()
    private val mutedTexts = ArrayList<TextView>()

    init {
        orientation = VERTICAL
        clipChildren = false
        clipToPadding = false
        val grav = when (align) {
            "center" -> Gravity.CENTER_HORIZONTAL
            "end" -> Gravity.END
            else -> Gravity.START
        }
        gravity = grav
        val fs = spec.theme.fontScale
        val explicitLabel = spec.resolveString(node, "label", "").trim()
        val showGreeting = node.bool("showGreeting", false)

        if (showGreeting || explicitLabel.isNotEmpty()) {
            val g = TextView(ctx).apply {
                text = explicitLabel.ifEmpty { spec.dataModel.optString("customLabel", "").trim().ifEmpty { greetingText(ctx) } }
                setTextColor(0xA6FFFFFF.toInt())
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f * fs)
                letterSpacing = 0.2f
                isAllCaps = true
                includeFontPadding = true
                Flex.use(this, Flex.MEDIUM)
            }
            mutedTexts.add(g)
            addView(g, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(4f) })
        }

        when (variant) {
            "analog" -> {
                val dialDp = when (size) {
                    "sm" -> 96f
                    "md" -> 124f
                    "xl" -> minOf(172f, screenHdp * 0.30f)
                    else -> minOf(148f, screenHdp * 0.26f)
                }
                val row = LinearLayout(ctx).apply {
                    orientation = HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL or grav
                }
                val face = AnalogFace(ctx)
                analog = face
                row.addView(face, LayoutParams(dp(dialDp), dp(dialDp)))
                if (node.bool("showDate", true)) {
                    val col = LinearLayout(ctx).apply {
                        orientation = VERTICAL
                        setPadding(dp(20f), 0, 0, 0)
                    }
                    val day = TextClock(ctx).apply {
                        format12Hour = "EEEE"
                        format24Hour = "EEEE"
                        setTextColor(Color.WHITE)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 26f * fs)
                        includeFontPadding = true
                        Flex.use(this, Flex.LIGHT)
                    }
                    val date = TextClock(ctx).apply {
                        format12Hour = "d MMMM"
                        format24Hour = "d MMMM"
                        setTextColor(0x9EFFFFFF.toInt())
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f * fs)
                        includeFontPadding = true
                        Flex.use(this, Flex.REGULAR)
                    }
                    primaryTexts.add(day)
                    mutedTexts.add(date)
                    col.addView(day)
                    col.addView(date)
                    row.addView(col)
                }
                addView(row, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
            }
            "splitflap" -> {
                val baseSp = when (size) {
                    "sm" -> 36f
                    "md" -> 48f
                    "xl" -> minOf(70f, screenHdp * 0.135f)
                    else -> minOf(58f, screenHdp * 0.115f)
                }
                val padH = dp(when (size) { "sm" -> 10f; "md" -> 13f; "xl" -> 18f; else -> 15f })
                val padV = dp(when (size) { "sm" -> 6f; "md" -> 8f; "xl" -> 12f; else -> 10f })
                val row = LinearLayout(ctx).apply {
                    orientation = HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL or grav
                    clipChildren = false
                }
                fun makeTile(fmt12: String, fmt24: String): SplitFlapTile {
                    val bg = GradientDrawable().apply {
                        cornerRadius = dp(10f).toFloat()
                        setColor(0xEB151822.toInt())
                        setStroke(dp(1f), 0x8C9FB8FF.toInt())
                    }
                    splitTileBgs.add(bg)
                    val box = SplitFlapTile(ctx).apply { background = bg }
                    val tv = TextClock(ctx).apply {
                        format12Hour = fmt12
                        format24Hour = fmt24
                        setTextColor(Color.WHITE)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, baseSp * fs)
                        typeface = android.graphics.Typeface.MONOSPACE
                        includeFontPadding = true
                        setPadding(padH, padV, padH, padV)
                    }
                    splitTexts.add(tv)
                    splitTiles.add(box)
                    box.addView(tv, android.widget.FrameLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
                    return box
                }
                row.addView(makeTile("hh", "HH"), LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
                val colon = TextView(ctx).apply {
                    text = ":"
                    setTextColor(0xFF9FB8FF.toInt())
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, baseSp * 0.85f * fs)
                    setPadding(dp(8f), 0, dp(8f), 0)
                    includeFontPadding = true
                    Flex.use(this, Flex.SEMIBOLD)
                }
                splitColon = colon
                row.addView(colon, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
                row.addView(makeTile("mm", "mm"), LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
                addView(row, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
                if (node.bool("showDate", true)) addDateLine(ctx, fs)
            }
            "stacked" -> {
                val baseSp = when (size) {
                    "sm" -> 52f
                    "md" -> 64f
                    "xl" -> minOf(88f, screenHdp * 0.155f)
                    else -> minOf(74f, screenHdp * 0.135f)
                }
                val clk = TextView(ctx).apply {
                    setTextColor(Color.WHITE)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, baseSp * fs)
                    setLineSpacing(0f, 0.92f)
                    letterSpacing = -0.04f
                    includeFontPadding = true
                    gravity = grav
                }
                ticker = Flex.Clock(clk, stacked = true, weightOverride = Flex.SEMIBOLD)
                primaryTexts.add(clk)
                addView(clk, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
                val bar = View(ctx).apply { setBackgroundColor(0xFF9FB8FF.toInt()) }
                accentBar = bar
                addView(bar, LayoutParams(dp(44f), dp(3.5f)).apply { topMargin = dp(8f); bottomMargin = dp(8f) })
                if (node.bool("showDate", true)) addDateLine(ctx, fs)
            }
            else -> { // "editorial" or "compact"
                val baseSp = when {
                    variant == "compact" -> 42f
                    size == "sm" -> 56f
                    size == "md" -> 76f
                    size == "xl" -> minOf(108f, screenHdp * 0.195f)
                    else -> minOf(92f, screenHdp * 0.17f)
                }
                val row = LinearLayout(ctx).apply {
                    orientation = HORIZONTAL
                    gravity = Gravity.BOTTOM or grav
                    clipChildren = false
                }
                val clk = TextView(ctx).apply {
                    setTextColor(Color.WHITE)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, baseSp * fs)
                    letterSpacing = -0.035f
                    includeFontPadding = true
                    maxLines = 1
                }
                ticker = Flex.Clock(clk, stacked = false, weightOverride = Flex.LIGHT)
                primaryTexts.add(clk)
                row.addView(clk, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
                if (node.bool("showAmPm", true)) {
                    val ampm = TextClock(ctx).apply {
                        format12Hour = "a"
                        format24Hour = ""
                        setTextColor(0x9EFFFFFF.toInt())
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, (baseSp * 0.22f).coerceIn(14f, 22f) * fs)
                        isAllCaps = true
                        maxLines = 1
                        includeFontPadding = true
                        Flex.use(this, Flex.MEDIUM)
                    }
                    mutedTexts.add(ampm)
                    row.addView(ampm, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                        marginStart = dp(8f); bottomMargin = dp(baseSp * 0.14f)
                    })
                }
                addView(row, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
                if (node.bool("showDate", true)) addDateLine(ctx, fs)
            }
        }
    }

    private fun addDateLine(ctx: Context, fs: Float) {
        val dt = TextClock(ctx).apply {
            format12Hour = "EEEE, d MMMM"
            format24Hour = "EEEE, d MMMM"
            setTextColor(0xA6FFFFFF.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f * fs)
            letterSpacing = 0.06f
            includeFontPadding = true
            Flex.use(this, Flex.REGULAR)
        }
        mutedTexts.add(dt)
        addView(dt, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply { topMargin = dp(2f) })
    }

    fun setColors(c: A2uiColors) {
        analog?.setColors(c)
        accentBar?.setBackgroundColor(c.accent)
        splitColon?.setTextColor(c.accent)
        val tileFill = if (c.isLight) 0xE6FFFFFF.toInt() else 0xEB151822.toInt()
        val tileInk = if (c.isLight) 0xFF12141C.toInt() else Color.WHITE
        val tileStroke = A2uiBackdropView.withAlpha(c.accent, 0x8C)
        splitTileBgs.forEach { it.setColor(tileFill); it.setStroke(dp(1f), tileStroke) }
        splitTiles.forEach { it.setSeamColor(c.divider) }
        splitTexts.forEach { it.setTextColor(tileInk) }
        primaryTexts.forEach { it.setTextColor(c.onBg) }
        mutedTexts.forEach { it.setTextColor(c.onBgMuted) }
    }

    fun start() { ticker?.start() }
    fun stop() { ticker?.stop() }

    private fun dp(v: Float): Int = (v * density).roundToInt()

    private fun greetingText(ctx: Context): String {
        val h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return ctx.getString(
            when {
                h < 5 -> R.string.good_night
                h < 12 -> R.string.good_morning
                h < 17 -> R.string.good_afternoon
                h < 22 -> R.string.good_evening
                else -> R.string.good_night
            },
        )
    }

    private class SplitFlapTile(ctx: Context) : android.widget.FrameLayout(ctx) {
        private val seamPaint = android.graphics.Paint().apply {
            color = 0x28FFFFFF
            strokeWidth = resources.displayMetrics.density
        }
        fun setSeamColor(color: Int) { seamPaint.color = color; invalidate() }
        override fun dispatchDraw(canvas: android.graphics.Canvas) {
            super.dispatchDraw(canvas)
            val y = height / 2f
            canvas.drawLine(0f, y, width.toFloat(), y, seamPaint)
        }
    }
}

/**
 * Dynamic Focus Spotlight stage: reacts smoothly as the user navigates across apps, displaying crisp non-clipping
 * app title, dynamic accent indicator, and subtle action hint.
 */
class A2uiFocusSpotlightView(
    ctx: Context,
    node: A2uiNode,
    spec: A2uiSurfaceSpec,
) : LinearLayout(ctx) {

    private val density = resources.displayMetrics.density
    private val variant = node.str("variant", "stage").lowercase()
    private var overlineView: TextView? = null
    private val titleView = TextView(ctx)
    private val subRow = LinearLayout(ctx)
    private val accentDot = View(ctx)
    private val subView = TextView(ctx)
    private val dotBg = GradientDrawable().apply { shape = GradientDrawable.OVAL }

    init {
        orientation = VERTICAL
        clipChildren = false
        clipToPadding = false
        val fs = spec.theme.fontScale
        val grav = when (node.str("align", "start").lowercase()) {
            "center" -> Gravity.CENTER_HORIZONTAL
            "end" -> Gravity.END
            else -> Gravity.START
        }
        gravity = grav

        if (variant == "corner") {
            val ov = TextView(ctx).apply {
                text = "SELECTED"
                setTextColor(0x99FFFFFF.toInt())
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f * fs)
                letterSpacing = 0.22f
                includeFontPadding = true
                Flex.use(this, Flex.MEDIUM)
            }
            overlineView = ov
            addView(ov, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(2f) })
        }

        val titleSp = when (variant) {
            "stage" -> 48f
            "cinematic" -> 36f
            "corner" -> 28f
            "minimal" -> 24f
            else -> 19f
        }
        val titleWeight = when (variant) {
            "stage" -> Flex.LIGHT
            "cinematic", "corner" -> Flex.MEDIUM
            else -> Flex.REGULAR
        }
        titleView.setTextColor(Color.WHITE)
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, titleSp * fs)
        titleView.letterSpacing = -0.025f
        titleView.maxLines = 1
        titleView.ellipsize = TextUtils.TruncateAt.END
        titleView.includeFontPadding = true
        Flex.use(titleView, titleWeight)
        addView(titleView, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))

        if (node.bool("showHint", variant == "stage")) {
            subRow.orientation = HORIZONTAL
            subRow.gravity = Gravity.CENTER_VERTICAL or grav
            dotBg.setColor(0xFFB3C5FF.toInt())
            accentDot.background = dotBg
            subRow.addView(accentDot, LayoutParams(dp(6f), dp(6f)).apply { marginEnd = dp(8f) })

            subView.setTextColor(0x88FFFFFF.toInt())
            subView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f * fs)
            subView.maxLines = 1
            subView.ellipsize = TextUtils.TruncateAt.END
            subView.includeFontPadding = true
            Flex.use(subView, Flex.REGULAR)
            subRow.addView(subView, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
            addView(subRow, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply { topMargin = dp(4f) })
        }
    }

    fun showApp(item: A2uiApps.AppItem) {
        val nextTitle = if (item.isAdd) "Add app" else item.label
        if (!titleView.text.contentEquals(nextTitle)) {
            titleView.animate().cancel()
            titleView.alpha = 0.25f
            titleView.translationY = dp(4f).toFloat()
            titleView.text = nextTitle
            titleView.animate().alpha(1f).translationY(0f).setDuration(180L).start()
        }
        subView.text = when {
            item.isAdd -> "Pin an app to home"
            item.isFavourite -> "Pinned \u00B7 Press OK to open"
            else -> "Ready to launch"
        }
    }

    fun setColors(c: A2uiColors) {
        dotBg.setColor(c.accent)
        overlineView?.setTextColor(c.onBgMuted)
        titleView.setTextColor(c.onBg)
        subView.setTextColor(c.onBgMuted)
    }

    private fun dp(v: Float): Int = (v * density).roundToInt()
}

package io.github.raghavsatyadev.tvfreedom.home

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.roundToInt

/**
 * Editorial text-first vertical list row (`AppGrid.mode = "list"`), inspired by Niagara / Braun / B&O:
 * subtle accent dot + crisp small icon + large refined typography that glides gently right on focus.
 */
class A2uiListRowView(
    ctx: Context,
    private val apps: A2uiApps,
    private val fontScale: Float,
) : LinearLayout(ctx) {

    private val density = resources.displayMetrics.density
    val row = LinearLayout(ctx)
    private val dot = View(ctx)
    private val iconView = ImageView(ctx)
    private val titleView = TextView(ctx)
    private val rowBg = GradientDrawable()
    private val dotBg = GradientDrawable()

    private var boundPkg = ""
    private var focused = false
    private var colors = A2uiColors.resolve(A2uiThemeSpec(), Palette.of(Palette.DEFAULT_SEED), A2uiWallpaperInfo.EMPTY)

    init {
        orientation = HORIZONTAL
        clipChildren = false
        clipToPadding = false
        setPadding(dp(2f), dp(3f), dp(2f), dp(3f))

        rowBg.cornerRadius = dp(12f).toFloat()
        row.orientation = HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        row.isFocusable = true
        row.isClickable = true
        row.background = rowBg
        row.setPadding(dp(14f), dp(10f), dp(18f), dp(10f))

        dotBg.shape = GradientDrawable.OVAL
        dot.background = dotBg
        dot.alpha = 0f
        row.addView(dot, LayoutParams(dp(7f), dp(7f)).apply { marginEnd = dp(12f) })

        iconView.scaleType = ImageView.ScaleType.FIT_CENTER
        row.addView(iconView, LayoutParams(dp(28f), dp(28f)).apply { marginEnd = dp(14f) })

        titleView.setTextColor(Color.WHITE)
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 21f * fontScale)
        titleView.maxLines = 1
        titleView.ellipsize = TextUtils.TruncateAt.END
        titleView.includeFontPadding = true
        Flex.use(titleView, Flex.LIGHT)
        row.addView(titleView, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))

        addView(row, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
    }

    fun bind(item: A2uiApps.AppItem, currentColors: A2uiColors) {
        boundPkg = item.pkg
        colors = currentColors
        focused = row.isFocused
        titleView.text = if (item.isAdd) "All apps" else item.label
        if (item.isAdd) {
            iconView.setImageResource(R.drawable.ic_add)
            iconView.setColorFilter(colors.onBgMuted)
        } else {
            iconView.clearColorFilter()
            val cached = apps.iconSync(item.pkg)
            if (cached != null) {
                iconView.setImageBitmap(cached)
            } else {
                iconView.setImageDrawable(null)
                apps.loadIcon(item) { bmp ->
                    if (boundPkg == item.pkg && bmp != null) iconView.setImageBitmap(bmp)
                }
            }
        }
        render(animate = false)
    }

    fun setColors(c: A2uiColors) {
        colors = c
        render(animate = false)
    }

    fun setFocusedState(isFocused: Boolean) {
        if (focused == isFocused) return
        focused = isFocused
        render(animate = true)
    }

    private fun render(animate: Boolean) {
        dotBg.setColor(colors.accent)
        val fill = if (focused) A2uiBackdropView.withAlpha(colors.accent, if (colors.isLight) 0x24 else 0x2E) else 0x00000000
        rowBg.setColor(fill)
        titleView.setTextColor(if (focused) colors.onBg else A2uiBackdropView.withAlpha(colors.onBg, 0x94))
        Flex.use(titleView, if (focused) Flex.MEDIUM else Flex.LIGHT)
        val targetShift = if (focused) dp(8f).toFloat() else 0f
        val targetDot = if (focused) 1f else 0f
        val targetIconAlpha = if (focused) 1f else 0.72f
        if (animate) {
            row.animate().translationX(targetShift).setDuration(Motion.FAST_EFFECTS_MS).start()
            dot.animate().alpha(targetDot).setDuration(Motion.FAST_EFFECTS_MS).start()
            iconView.animate().alpha(targetIconAlpha).setDuration(Motion.FAST_EFFECTS_MS).start()
        } else {
            row.animate().cancel()
            row.translationX = targetShift
            dot.alpha = targetDot
            iconView.alpha = targetIconAlpha
        }
    }

    private fun dp(v: Float): Int = (v * density).roundToInt()
}

package io.github.raghavsatyadev.tvfreedom.home

import android.app.Activity
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.widget.FrameLayout
import kotlin.math.roundToInt

/** Card container builder and hex-color parser split out of [A2uiRenderer] to keep it concise. */
internal object A2uiCardHelper {

    fun parseNodeHex(raw: String): Int {
        val s = raw.trim()
        return if (s.matches(Regex("^#[0-9A-Fa-f]{6}$"))) 0xFF000000.toInt() or Color.parseColor(s) else 0
    }

    fun buildCard(
        act: Activity,
        spec: A2uiSurfaceSpec,
        density: Float,
        colorViews: MutableList<(A2uiColors) -> Unit>,
        node: A2uiNode,
        visited: MutableSet<String>,
        widthFrac: Float,
        depth: Int,
        buildChild: (id: String, visited: MutableSet<String>, widthFrac: Float, depth: Int) -> View?,
    ): FrameLayout {
        fun dp(v: Float): Int = (v * density).roundToInt()
        val pad = dp(node.int("padding", 18) * spec.padScale())
        val radius = dp(node.int("radius", spec.theme.cornerRadius).toFloat()).toFloat()
        val style = node.str("style", spec.theme.surfaceStyle).lowercase()
        val bg = GradientDrawable().apply { cornerRadius = radius }
        val card = FrameLayout(act).apply {
            clipChildren = false
            clipToPadding = false
            setPadding(pad, pad, pad, pad)
            background = bg
        }
        val nodeBg = parseNodeHex(node.str("bgColor", ""))
        colorViews.add { c ->
            val fill = when {
                nodeBg != 0 -> A2uiBackdropView.withAlpha(nodeBg, 0xCC)
                spec.theme.trueBlack && style == "outline" -> 0x00000000
                spec.theme.trueBlack -> 0xCC111218.toInt()
                style == "tonal" || style == "elevated" -> if (c.isLight) {
                    A2uiBackdropView.withAlpha(A2uiBackdropView.blend(c.surfaceFill, c.accent, 0.16f), 0xE6)
                } else {
                    A2uiBackdropView.withAlpha(c.accentContainer, 0xCC)
                }
                style == "outline" -> if (c.isLight) 0x18FFFFFF else 0x16000000
                style == "flat" -> A2uiBackdropView.withAlpha(c.surfaceFill, 0xC4)
                else -> c.dockFill
            }
            bg.setColor(fill)
            val stroke = when (style) {
                "flat" -> 0
                "outline" -> A2uiBackdropView.withAlpha(c.accent, 0x72)
                else -> c.border
            }
            bg.setStroke(if (stroke != 0) dp(1f) else 0, stroke)
        }
        val childId = node.str("child", "").ifEmpty { node.strList("children").firstOrNull().orEmpty() }
        if (childId.isNotEmpty()) {
            val childSpec = spec.components[childId]
            val fillH = childSpec?.component == "Column" || childSpec?.component == "Row" || childSpec?.component == "AppGrid"
            buildChild(childId, visited, widthFrac, depth + 1)?.let {
                card.addView(
                    it,
                    FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        if (fillH) FrameLayout.LayoutParams.MATCH_PARENT else FrameLayout.LayoutParams.WRAP_CONTENT,
                    ),
                )
            }
        }
        return card
    }
}

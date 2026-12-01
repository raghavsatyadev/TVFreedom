package io.github.raghavsatyadev.tvfreedom.home

import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import kotlin.math.roundToInt

/**
 * Clean, zero-clipping A2UI `AppGrid` widget for Android TV.
 * Supports `dock` (sleek floating favourites dock + Down-to-All-Apps drawer), `wall` (full multi-column grid),
 * `banner` (wide 16:9 cinema cards), and `rail` (minimal single horizontal strip + Down-to-All-Apps).
 */
class A2uiAppGridView(
    private val act: Activity,
    private val node: A2uiNode,
    private val spec: A2uiSurfaceSpec,
    private val apps: A2uiApps,
    private val onAppFocused: (A2uiApps.AppItem) -> Unit,
    private val onAppMenu: (A2uiApps.AppItem, View) -> Unit,
    private val onAddFavourite: (View) -> Unit,
    private val onOpenAllApps: () -> Unit,
) : LinearLayout(act) {

    private val density = resources.displayMetrics.density
    val mode: String = node.str("mode", "dock").lowercase().ifEmpty { "dock" }
    val columns: Int = node.int("columns", Config.columns(act)).coerceIn(2, 7)
    val tileStyle: String = when {
        mode == "banner" -> "banner"
        else -> node.str("tileStyle", "glass").lowercase().ifEmpty { "glass" }
    }
    private val shape: String = node.str("shape", "squircle").lowercase().ifEmpty { "squircle" }
    private val labels: String = node.str("labels", "always").lowercase().ifEmpty { "always" }
    private val focusStyle: String = node.str("focusStyle", "glow").lowercase().ifEmpty { "glow" }
    private val dockStyle: String = node.str("dockStyle", "floating").lowercase().ifEmpty { "floating" }

    private val recycler = RecyclerView(act)
    private val dockTray = FrameLayout(act)
    private val dockBg = GradientDrawable()
    private val hintText = TextView(act)
    private var adapter: TileAdapter
    private var colors = A2uiColors.resolve(spec.theme, Palette.of(Palette.DEFAULT_SEED), A2uiWallpaperInfo.EMPTY)
    private var tileCfg: A2uiTileConfig

    var topFocusTargetId: Int = View.NO_ID
    var lastFocusedKey: String? = null
        private set

    init {
        orientation = VERTICAL
        clipChildren = false
        clipToPadding = false
        id = R.id.grid

        tileCfg = computeTileConfig()
        adapter = TileAdapter()

        recycler.clipChildren = false
        recycler.clipToPadding = false
        recycler.overScrollMode = View.OVER_SCROLL_NEVER
        recycler.itemAnimator = null
        recycler.descendantFocusability = ViewGroup.FOCUS_AFTER_DESCENDANTS

        val horizontal = mode == "dock" || mode == "rail"
        if (horizontal) {
            recycler.layoutManager = LinearLayoutManager(act, LinearLayoutManager.HORIZONTAL, false)
            recycler.isHorizontalFadingEdgeEnabled = true
            recycler.setFadingEdgeLength(dp(32f))
            val padH = dp(18f)
            val padV = dp(14f)
            recycler.setPadding(padH, padV, padH, padV)

            dockTray.clipChildren = true
            dockTray.clipToPadding = false
            applyDockStyle()
            dockTray.addView(recycler, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT))
            val trayLp = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
            addView(dockTray, trayLp)

            // Subtle non-clipping hint below dock showing All Apps is one D-pad Down press away
            hintText.setTextColor(0x73FFFFFF)
            hintText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f * spec.theme.fontScale)
            hintText.gravity = Gravity.CENTER
            hintText.includeFontPadding = true
            Flex.use(hintText, Flex.MEDIUM)
            val hintLp = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
            hintLp.topMargin = dp(8f)
            addView(hintText, hintLp)
        } else {
            val cols = if (tileStyle == "banner") columns.coerceIn(2, 5) else columns
            recycler.layoutManager = GridLayoutManager(act, cols)
            recycler.setPadding(dp(8f), dp(14f), dp(8f), dp(24f))
            addView(recycler, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        }
        recycler.adapter = adapter
    }

    private var dockSlotWidthPx: Int = 0

    private fun computeTileConfig(): A2uiTileConfig {
        val screenWdp = resources.displayMetrics.widthPixels / density
        val horizontal = mode == "dock" || mode == "rail"
        val cols = if (tileStyle == "banner") columns.coerceIn(2, 5) else columns
        val estWidthDp = if (spec.components.values.any { it.component == "Row" }) screenWdp * 0.58f else screenWdp - 96f
        val innerDockDp = estWidthDp - 40f
        val cellDp = (innerDockDp / cols).coerceIn(88f, 240f)
        dockSlotWidthPx = if (horizontal) dp(cellDp) else 0
        val cardW: Int
        val cardH: Int
        if (tileStyle == "banner") {
            cardW = (cellDp - 16f).roundToInt().coerceIn(136, 224)
            cardH = (cardW * 9f / 16f).roundToInt()
        } else {
            val base = when {
                horizontal -> (cellDp * 0.68f).roundToInt().coerceIn(82, 114)
                else -> (cellDp * 0.68f).roundToInt().coerceIn(76, 114)
            }
            cardW = base
            cardH = base
        }
        return A2uiTileConfig(
            tileStyle = tileStyle,
            shape = shape,
            labels = labels,
            focusStyle = focusStyle,
            cardWidthDp = cardW,
            cardHeightDp = cardH,
            cornerRadiusDp = spec.theme.cornerRadius,
            fontScale = spec.theme.fontScale,
        )
    }

    private fun applyDockStyle() {
        val r = dp(spec.theme.cornerRadius.toFloat() + 6f).toFloat()
        val clipRadius = when {
            mode == "rail" || dockStyle == "none" -> 0f
            dockStyle == "pill" -> dp(48f).toFloat()
            else -> r
        }
        if (clipRadius > 0f) {
            dockTray.outlineProvider = object : android.view.ViewOutlineProvider() {
                override fun getOutline(v: View, o: android.graphics.Outline) {
                    o.setRoundRect(0, 0, v.width, v.height, clipRadius)
                }
            }
            dockTray.clipToOutline = true
        } else {
            dockTray.outlineProvider = null
            dockTray.clipToOutline = false
        }
        when {
            mode == "rail" || dockStyle == "none" -> {
                dockTray.background = null
                dockTray.setPadding(0, 0, 0, 0)
            }
            dockStyle == "pill" -> {
                dockBg.cornerRadius = dp(48f).toFloat()
                dockBg.setColor(colors.dockFill)
                dockBg.setStroke(dp(1f), colors.dockBorder)
                dockTray.background = dockBg
                dockTray.setPadding(dp(10f), dp(4f), dp(10f), dp(4f))
            }
            dockStyle == "edge" -> {
                dockBg.cornerRadius = r
                dockBg.setColor(0x00000000)
                dockBg.setStroke(dp(1.2f), colors.dockBorder)
                dockTray.background = dockBg
                dockTray.setPadding(dp(6f), dp(4f), dp(6f), dp(4f))
            }
            else -> { // "floating" glass tray
                dockBg.cornerRadius = r
                dockBg.setColor(colors.dockFill)
                dockBg.setStroke(dp(1f), colors.dockBorder)
                dockTray.background = dockBg
                dockTray.setPadding(dp(6f), dp(4f), dp(6f), dp(4f))
            }
        }
    }

    fun setColors(c: A2uiColors) {
        colors = c
        hintText.setTextColor(c.onBgMuted)
        if (mode == "dock") {
            when (dockStyle) {
                "none" -> {}
                "edge" -> dockBg.setStroke(dp(1.2f), c.dockBorder)
                else -> {
                    dockBg.setColor(c.dockFill)
                    dockBg.setStroke(dp(1f), c.dockBorder)
                }
            }
        }
        val tileColors = if (mode == "dock" && dockStyle != "none" && dockStyle != "edge") c else c.copy(onSurface = c.onBg)
        for (i in 0 until recycler.childCount) {
            (recycler.getChildAt(i) as? A2uiTileView)?.setColors(tileColors)
        }
    }

    fun reload() {
        val horizontal = mode == "dock" || mode == "rail"
        val items = if (horizontal) {
            val base = if (apps.favouriteApps.isNotEmpty()) apps.favouriteApps else apps.allApps.take(10)
            if (apps.otherApps.isNotEmpty()) base + apps.addItem() else base
        } else {
            apps.allApps
        }
        adapter.submit(items)
        if (horizontal) {
            val total = apps.allApps.size
            hintText.text = if (total > 0) "Press Down for all $total apps · Hold OK to pin or arrange" else ""
            hintText.visibility = if (total > 0 && spec.theme.density != "compact") VISIBLE else GONE
        }
    }

    fun requestInitialFocus(preferredKey: String? = lastFocusedKey) {
        recycler.post {
            if (adapter.itemCount == 0) return@post
            val idx = preferredKey?.let { k -> adapter.indexOfKey(k) }?.takeIf { it >= 0 } ?: 0
            val vh = recycler.findViewHolderForAdapterPosition(idx)
            if (vh != null) {
                (vh.itemView as? A2uiTileView)?.card?.requestFocus()
            } else {
                recycler.scrollToPosition(idx)
                recycler.post {
                    (recycler.findViewHolderForAdapterPosition(idx)?.itemView as? A2uiTileView)?.card?.requestFocus()
                }
            }
        }
    }

    private fun dp(v: Float): Int = (v * density).roundToInt()

    private inner class TileAdapter : RecyclerView.Adapter<TileHolder>() {
        private var items: List<A2uiApps.AppItem> = emptyList()

        init {
            setHasStableIds(true)
        }

        @android.annotation.SuppressLint("NotifyDataSetChanged")
        fun submit(next: List<A2uiApps.AppItem>) {
            items = next
            notifyDataSetChanged()
        }

        fun indexOfKey(key: String): Int = items.indexOfFirst { it.key == key }

        override fun getItemCount(): Int = items.size

        override fun getItemId(position: Int): Long = items[position].key.hashCode().toLong()

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TileHolder {
            val tile = A2uiTileView(parent.context, tileCfg, apps)
            val lp = if (mode == "dock" || mode == "rail") {
                val w = if (dockSlotWidthPx > 0) dockSlotWidthPx else RecyclerView.LayoutParams.WRAP_CONTENT
                RecyclerView.LayoutParams(w, RecyclerView.LayoutParams.WRAP_CONTENT)
            } else {
                RecyclerView.LayoutParams(RecyclerView.LayoutParams.MATCH_PARENT, RecyclerView.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = dp(6f)
                }
            }
            tile.layoutParams = lp
            return TileHolder(tile)
        }

        override fun onBindViewHolder(holder: TileHolder, position: Int) {
            val item = items[position]
            val tileColors = if (mode == "dock" && dockStyle != "none" && dockStyle != "edge") colors else colors.copy(onSurface = colors.onBg)
            holder.tile.bind(item, tileColors)
            holder.tile.card.setOnClickListener {
                if (item.isAdd) onAddFavourite(it) else apps.launch(item)
            }
            holder.tile.card.setOnLongClickListener {
                if (item.isAdd) onAddFavourite(it) else onAppMenu(item, it)
                true
            }
            holder.tile.card.setOnFocusChangeListener { _, hasFocus ->
                holder.tile.setFocusedState(hasFocus)
                if (hasFocus) {
                    lastFocusedKey = item.key
                    onAppFocused(item)
                }
            }
            val holdOk = HoldOkHelper(holder.tile.card) { v ->
                if (item.isAdd) onAddFavourite(v) else onAppMenu(item, v)
            }
            holder.tile.card.setOnKeyListener { view, keyCode, event ->
                if (holdOk.onKey(keyCode, event)) return@setOnKeyListener true
                if (event.action != KeyEvent.ACTION_DOWN) return@setOnKeyListener false
                when (keyCode) {
                    KeyEvent.KEYCODE_MENU -> {
                        view.performLongClick()
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_DOWN -> {
                        if (mode == "dock" || mode == "rail") {
                            onOpenAllApps()
                            true
                        } else false
                    }
                    KeyEvent.KEYCODE_DPAD_UP -> {
                        val isTopRow = mode == "dock" || mode == "rail" || holder.bindingAdapterPosition < columns
                        if (isTopRow && topFocusTargetId != View.NO_ID) {
                            act.findViewById<View>(topFocusTargetId)?.requestFocus()
                            true
                        } else false
                    }
                    else -> false
                }
            }
        }
    }

    private class TileHolder(val tile: A2uiTileView) : RecyclerView.ViewHolder(tile)
}

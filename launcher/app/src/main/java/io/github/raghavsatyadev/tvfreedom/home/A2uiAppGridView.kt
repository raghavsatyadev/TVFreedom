package io.github.raghavsatyadev.tvfreedom.home

import android.app.Activity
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
 * Zero-cutoff A2UI `AppGrid` widget for Android TV.
 * Supports: `dock` (full-width or compact corner/center island), `rail`, `vrail` (vertical edge rail),
 * `list` (editorial typographic vertical list), `wall`, and `banner`.
 */
class A2uiAppGridView(
    private val act: Activity,
    private val node: A2uiNode,
    private val spec: A2uiSurfaceSpec,
    private val apps: A2uiApps,
    private val widthFraction: Float,
    private val onAppFocused: (A2uiApps.AppItem) -> Unit,
    private val onAppMenu: (A2uiApps.AppItem, View) -> Unit,
    private val onAddFavourite: (View) -> Unit,
    private val onOpenAllApps: () -> Unit,
) : LinearLayout(act) {

    private val density = resources.displayMetrics.density
    val mode: String = node.str("mode", "dock").lowercase().ifEmpty { "dock" }
    val columns: Int = node.int("columns", Config.columns(act)).coerceIn(1, 7)
    val tileStyle: String = when {
        mode == "banner" -> "banner"
        else -> node.str("tileStyle", "glass").lowercase().ifEmpty { "glass" }
    }
    private val shape: String = node.str("shape", "squircle").lowercase().ifEmpty { "squircle" }
    private val labels: String = when {
        mode == "vrail" -> "off"
        else -> node.str("labels", "always").lowercase().ifEmpty { "always" }
    }
    private val focusStyle: String = node.str("focusStyle", "glow").lowercase().ifEmpty { "glow" }
    private val dockStyle: String = node.str("dockStyle", "floating").lowercase().ifEmpty { "floating" }
    private val dockAlign: String = node.str("dockAlign", "stretch").lowercase().ifEmpty { "stretch" }
    private val showHint: Boolean = node.bool("showHint", false)
    private val maxVisible: Int = node.int("maxVisible", 0)

    private val recycler = RecyclerView(act)
    private val dockTray = FrameLayout(act)
    private val dockBg = GradientDrawable()
    private val hintText = TextView(act)
    private var adapter: TileAdapter
    private var colors = A2uiColors.resolve(spec.theme, Palette.of(Palette.DEFAULT_SEED), A2uiWallpaperInfo.EMPTY)
    private var tileCfg: A2uiTileConfig
    private var dockSlotWidthPx: Int = 0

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
        when {
            horizontal -> {
                recycler.layoutManager = LinearLayoutManager(act, LinearLayoutManager.HORIZONTAL, false)
                val padH = dp(if (dockStyle == "none" || mode == "rail") 6f else 14f)
                val padV = dp(10f)
                recycler.setPadding(padH, padV, padH, padV)

                // Never clipToOutline on dockTray so 1.09x focused tiles & glow rims NEVER get cut off!
                dockTray.clipChildren = false
                dockTray.clipToPadding = false
                applyDockStyle()
                val compact = dockAlign != "stretch"
                val recW = if (compact) FrameLayout.LayoutParams.WRAP_CONTENT else FrameLayout.LayoutParams.MATCH_PARENT
                dockTray.addView(recycler, FrameLayout.LayoutParams(recW, FrameLayout.LayoutParams.WRAP_CONTENT))
                val trayW = if (compact) LayoutParams.WRAP_CONTENT else LayoutParams.MATCH_PARENT
                val trayLp = LayoutParams(trayW, LayoutParams.WRAP_CONTENT).apply {
                    gravity = when (dockAlign) {
                        "center" -> Gravity.CENTER_HORIZONTAL
                        "end", "right" -> Gravity.END
                        else -> Gravity.START
                    }
                }
                addView(dockTray, trayLp)

                if (showHint) {
                    hintText.setTextColor(0x73FFFFFF)
                    hintText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f * spec.theme.fontScale)
                    hintText.gravity = Gravity.CENTER
                    hintText.includeFontPadding = true
                    Flex.use(hintText, Flex.MEDIUM)
                    addView(hintText, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { topMargin = dp(6f) })
                }
            }
            mode == "vrail" -> {
                gravity = Gravity.CENTER_VERTICAL or Gravity.CENTER_HORIZONTAL
                recycler.layoutManager = LinearLayoutManager(act, LinearLayoutManager.VERTICAL, false)
                recycler.setPadding(dp(8f), dp(12f), dp(8f), dp(12f))
                dockTray.clipChildren = false
                dockTray.clipToPadding = false
                applyDockStyle()
                dockTray.addView(recycler, FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT))
                addView(dockTray, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
            }
            mode == "list" -> {
                gravity = Gravity.CENTER_VERTICAL
                recycler.layoutManager = LinearLayoutManager(act, LinearLayoutManager.VERTICAL, false)
                recycler.setPadding(dp(4f), dp(8f), dp(4f), dp(8f))
                addView(recycler, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
            }
            else -> {
                val cols = if (tileStyle == "banner") columns.coerceIn(2, 4) else columns.coerceIn(2, 6)
                recycler.layoutManager = GridLayoutManager(act, cols)
                recycler.setPadding(dp(8f), dp(10f), dp(8f), dp(14f))
                addView(recycler, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
            }
        }
        recycler.adapter = adapter
    }

    private fun computeTileConfig(): A2uiTileConfig {
        val screenWdp = resources.displayMetrics.widthPixels / density
        val screenHdp = resources.displayMetrics.heightPixels / density
        val horizontal = mode == "dock" || mode == "rail"
        val cols = if (tileStyle == "banner") columns.coerceIn(2, 4) else columns.coerceIn(2, 6)
        val availWdp = (screenWdp - 88f) * widthFraction.coerceIn(0.25f, 1f)
        val innerWdp = (availWdp - 32f).coerceAtLeast(180f)
        val cellDp = (innerWdp / cols).coerceIn(78f, 230f)

        val cardW: Int
        val cardH: Int
        when {
            mode == "vrail" -> {
                val count = maxVisible.takeIf { it > 0 }?.coerceIn(4, 6) ?: 5
                val maxH = ((screenHdp - 130f) / count - 20f).coerceIn(48f, 64f)
                cardW = maxH.roundToInt()
                cardH = cardW
                dockSlotWidthPx = 0
            }
            tileStyle == "banner" -> {
                // Keep 2 banner rows comfortably inside 540dp viewport without bottom cutoffs
                val maxBannerH = ((screenHdp - 160f) / 2f - 28f).coerceIn(90f, 132f)
                val wByCols = (cellDp - 16f).coerceIn(132f, 224f)
                val wByH = maxBannerH * (16f / 9f)
                cardW = minOf(wByCols, wByH).roundToInt()
                cardH = (cardW * 9f / 16f).roundToInt()
                dockSlotWidthPx = 0
            }
            horizontal -> {
                val compact = dockAlign != "stretch"
                val base = if (compact) 70 else (cellDp * 0.62f).roundToInt().coerceIn(72, 92)
                cardW = base
                cardH = base
                dockSlotWidthPx = if (compact) dp(base + 22f) else dp(cellDp)
            }
            else -> {
                val base = (cellDp * 0.64f).roundToInt().coerceIn(72, 96)
                cardW = base
                cardH = base
                dockSlotWidthPx = 0
            }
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
        val pillR = dp(if (mode == "vrail") 38f else 48f).toFloat()
        when {
            mode == "rail" || dockStyle == "none" -> {
                dockTray.background = null
                dockTray.setPadding(0, 0, 0, 0)
            }
            dockStyle == "pill" -> {
                dockBg.cornerRadius = pillR
                dockBg.setColor(colors.dockFill)
                dockBg.setStroke(dp(1f), colors.dockBorder)
                dockTray.background = dockBg
                dockTray.setPadding(dp(8f), dp(4f), dp(8f), dp(4f))
            }
            dockStyle == "edge" -> {
                dockBg.cornerRadius = r
                dockBg.setColor(0x00000000)
                dockBg.setStroke(dp(1f), colors.dockBorder)
                dockTray.background = dockBg
                dockTray.setPadding(dp(6f), dp(4f), dp(6f), dp(4f))
            }
            else -> {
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
        if (mode == "dock" || mode == "vrail") {
            when (dockStyle) {
                "none" -> {}
                "edge" -> dockBg.setStroke(dp(1f), c.dockBorder)
                else -> {
                    dockBg.setColor(c.dockFill)
                    dockBg.setStroke(dp(1f), c.dockBorder)
                }
            }
        }
        val tileColors = if ((mode == "dock" || mode == "vrail") && dockStyle != "none" && dockStyle != "edge") c else c.copy(onSurface = c.onBg)
        for (i in 0 until recycler.childCount) {
            when (val ch = recycler.getChildAt(i)) {
                is A2uiTileView -> ch.setColors(tileColors)
                is A2uiListRowView -> ch.setColors(c)
            }
        }
    }

    fun reload() {
        val curated = mode in setOf("dock", "rail", "vrail", "list")
        val items = if (curated) {
            val limit = when {
                maxVisible > 0 -> maxVisible
                mode == "vrail" -> 5
                mode == "list" -> 6
                dockAlign != "stretch" -> columns.coerceIn(4, 6)
                else -> 10
            }
            val base = (if (apps.favouriteApps.isNotEmpty()) apps.favouriteApps else apps.allApps).take(limit)
            if (apps.otherApps.isNotEmpty() && mode != "vrail") base + apps.addItem() else base
        } else {
            apps.allApps
        }
        adapter.submit(items)
        if (showHint && (mode == "dock" || mode == "rail")) {
            val total = apps.allApps.size
            hintText.text = when (total) {
                0 -> ""
                1 -> "Down for 1 app"
                else -> "Down for all $total apps"
            }
            hintText.visibility = if (total > 0) VISIBLE else GONE
        }
    }

    fun requestInitialFocus(preferredKey: String? = lastFocusedKey) {
        recycler.post {
            if (adapter.itemCount == 0) return@post
            val idx = preferredKey?.let { k -> adapter.indexOfKey(k) }?.takeIf { it >= 0 } ?: 0
            fun focusAt(vh: RecyclerView.ViewHolder?) {
                when (val v = vh?.itemView) {
                    is A2uiTileView -> v.card.requestFocus()
                    is A2uiListRowView -> v.row.requestFocus()
                }
            }
            val vh = recycler.findViewHolderForAdapterPosition(idx)
            if (vh != null) focusAt(vh) else {
                recycler.scrollToPosition(idx)
                recycler.post { focusAt(recycler.findViewHolderForAdapterPosition(idx)) }
            }
        }
    }

    private fun dp(v: Float): Int = (v * density).roundToInt()

    private inner class TileAdapter : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
        private var items: List<A2uiApps.AppItem> = emptyList()

        init { setHasStableIds(true) }

        @android.annotation.SuppressLint("NotifyDataSetChanged")
        fun submit(next: List<A2uiApps.AppItem>) { items = next; notifyDataSetChanged() }

        fun indexOfKey(key: String): Int = items.indexOfFirst { it.key == key }

        override fun getItemCount(): Int = items.size

        override fun getItemId(position: Int): Long = items[position].key.hashCode().toLong()

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
            if (mode == "list") {
                val row = A2uiListRowView(parent.context, apps, spec.theme.fontScale)
                row.layoutParams = RecyclerView.LayoutParams(RecyclerView.LayoutParams.MATCH_PARENT, RecyclerView.LayoutParams.WRAP_CONTENT)
                return object : RecyclerView.ViewHolder(row) {}
            }
            val tile = A2uiTileView(parent.context, tileCfg, apps)
            val lp = when {
                mode == "dock" || mode == "rail" -> {
                    val w = if (dockSlotWidthPx > 0) dockSlotWidthPx else RecyclerView.LayoutParams.WRAP_CONTENT
                    RecyclerView.LayoutParams(w, RecyclerView.LayoutParams.WRAP_CONTENT)
                }
                mode == "vrail" -> RecyclerView.LayoutParams(RecyclerView.LayoutParams.WRAP_CONTENT, RecyclerView.LayoutParams.WRAP_CONTENT)
                else -> RecyclerView.LayoutParams(RecyclerView.LayoutParams.MATCH_PARENT, RecyclerView.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(4f) }
            }
            tile.layoutParams = lp
            return object : RecyclerView.ViewHolder(tile) {}
        }

        override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
            val item = items[position]
            val target: View
            when (val v = holder.itemView) {
                is A2uiListRowView -> {
                    v.bind(item, colors)
                    target = v.row
                    target.setOnFocusChangeListener { _, hasFocus ->
                        v.setFocusedState(hasFocus)
                        if (hasFocus) { lastFocusedKey = item.key; onAppFocused(item) }
                    }
                }
                is A2uiTileView -> {
                    val tileColors = if ((mode == "dock" || mode == "vrail") && dockStyle != "none" && dockStyle != "edge") colors else colors.copy(onSurface = colors.onBg)
                    v.bind(item, tileColors)
                    target = v.card
                    target.setOnFocusChangeListener { _, hasFocus ->
                        v.setFocusedState(hasFocus)
                        if (hasFocus) { lastFocusedKey = item.key; onAppFocused(item) }
                    }
                }
                else -> return
            }
            target.setOnClickListener {
                if (item.isAdd) {
                    if (mode == "list") onOpenAllApps() else onAddFavourite(it)
                } else apps.launch(item)
            }
            target.setOnLongClickListener {
                if (item.isAdd) onAddFavourite(it) else onAppMenu(item, it)
                true
            }
            val holdOk = HoldOkHelper(target) { view ->
                if (item.isAdd) onAddFavourite(view) else onAppMenu(item, view)
            }
            target.setOnKeyListener { view, keyCode, event ->
                if (holdOk.onKey(keyCode, event)) return@setOnKeyListener true
                if (event.action != KeyEvent.ACTION_DOWN) return@setOnKeyListener false
                when (keyCode) {
                    KeyEvent.KEYCODE_MENU -> { view.performLongClick(); true }
                    KeyEvent.KEYCODE_DPAD_DOWN -> {
                        if (mode == "dock" || mode == "rail" || ((mode == "vrail" || mode == "list") && holder.bindingAdapterPosition == itemCount - 1)) {
                            onOpenAllApps(); true
                        } else false
                    }
                    KeyEvent.KEYCODE_DPAD_UP -> {
                        val effectiveCols = if (tileStyle == "banner") columns.coerceIn(2, 4) else columns.coerceIn(2, 6)
                        val isTop = mode == "dock" || mode == "rail" || ((mode == "vrail" || mode == "list") && holder.bindingAdapterPosition == 0) || holder.bindingAdapterPosition < effectiveCols
                        if (isTop && topFocusTargetId != View.NO_ID) {
                            act.findViewById<View>(topFocusTargetId)?.requestFocus(); true
                        } else false
                    }
                    else -> false
                }
            }
        }
    }
}

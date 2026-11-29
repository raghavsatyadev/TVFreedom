package io.github.raghavsatyadev.tvfreedom.home

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import kotlin.math.roundToInt

/**
 * Native-View A2UI v1.0 surface renderer for Android TV.
 * Walks [spec]'s flat adjacency component map from `rootId`, builds lightweight zero-clipping Android Views,
 * wires dynamic Material Color Utilities palettes, Continue Watching, Now Playing, and D-pad navigation.
 */
class A2uiRenderer(
    private val act: Activity,
    private val root: FrameLayout,
    val spec: A2uiSurfaceSpec,
    private val apps: A2uiApps,
    private val liveTvPkg: String,
    private val open: (Intent) -> Unit,
) {
    private val density = act.resources.displayMetrics.density
    private val backdrop = A2uiBackdropView(act)
    private val statusBars = ArrayList<A2uiStatusBarView>()
    private val clockHeroes = ArrayList<A2uiClockHeroView>()
    private val spotlights = ArrayList<A2uiFocusSpotlightView>()
    private val appGrids = ArrayList<A2uiAppGridView>()
    private val watchControllers = ArrayList<ContinueWatching>()
    private val accentViews = ArrayList<(Palette) -> Unit>()
    private var nowPlaying: NowPlaying? = null
    private var activePalette: Palette
    private val idleSeed: Int

    val drawer: A2uiAllAppsDrawer

    init {
        idleSeed = when {
            spec.theme.accentColor != 0 -> spec.theme.accentColor
            Config.brandColor(act) and 0x00FFFFFF != 0 -> Config.brandColor(act)
            else -> Palette.DEFAULT_SEED
        }
        activePalette = apps.paletteOf(idleSeed)
        drawer = A2uiAllAppsDrawer(
            act = act,
            root = root,
            apps = apps,
            spec = spec,
            onAppsChanged = { key ->
                reloadApps()
                appGrids.firstOrNull()?.requestInitialFocus(key)
            },
            onDismissed = { appGrids.firstOrNull()?.requestInitialFocus() },
        )
    }

    /** Mount the full A2UI surface into [root]. */
    fun mount() {
        root.removeAllViews()
        root.clipChildren = false
        root.clipToPadding = false
        backdrop.configure(spec.theme.backdrop, spec.theme.trueBlack, activePalette)
        root.addView(backdrop, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))

        val visited = HashSet<String>()
        val content = buildNode(spec.rootId, visited, parentHorizontal = false)
            ?: FrameLayout(act)
        root.addView(content, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))

        // Mount floating NowPlaying pill if surface opted in (automatically stays GONE while idle)
        val wantMedia = spec.dataModel.optJSONObject("sections")?.optBoolean("showNowPlaying", true) ?: true
        if (wantMedia) {
            nowPlaying = NowPlaying(root).also { it.setPalette(activePalette) }
        }

        // Link top StatusBar focus target for D-pad Up from AppGrid
        val topTarget = statusBars.firstOrNull()?.firstPillId ?: View.NO_ID
        appGrids.forEach { it.topFocusTargetId = topTarget }
        applyPalette(activePalette, immediate = true)
    }

    private fun buildNode(id: String, visited: MutableSet<String>, parentHorizontal: Boolean): View? {
        if (!visited.add(id)) return null
        val node = spec.components[id] ?: return null
        if (!spec.resolveBool(node, "visible", true)) return null

        val view: View = when (node.component) {
            "Column" -> buildContainer(node, vertical = true, visited)
            "Row" -> buildContainer(node, vertical = false, visited)
            "Card" -> buildCard(node, visited)
            "Spacer" -> View(act)
            "StatusBar" -> buildStatusBar(node)
            "ClockHero" -> buildClockHero(node)
            "FocusSpotlight" -> buildSpotlight(node)
            "ContinueWatching" -> buildContinueWatching()
            "AppGrid" -> buildAppGrid(node)
            "Text" -> buildText(node)
            "Badge" -> buildBadge(node)
            "Divider" -> buildDivider(node)
            "QuickActions" -> buildQuickActions(node)
            "NowPlaying" -> View(act).apply { visibility = View.GONE } // handled globally via NowPlaying overlay
            else -> return null
        }

        val weight = node.float("weight", 0f)
        val fixedH = node.int("height", 0)
        val fixedW = node.int("width", 0)
        val defaultFill = node.component == "AppGrid" &&
            (node.str("mode", "dock") == "wall" || node.str("mode", "dock") == "banner")

        val lp = when {
            parentHorizontal -> {
                val w = when {
                    weight > 0f -> 0
                    fixedW > 0 -> dp(fixedW.toFloat())
                    else -> LinearLayout.LayoutParams.WRAP_CONTENT
                }
                val h = if (fixedH > 0) dp(fixedH.toFloat()) else LinearLayout.LayoutParams.MATCH_PARENT
                LinearLayout.LayoutParams(w, h, weight)
            }
            else -> {
                val w = if (fixedW > 0) dp(fixedW.toFloat()) else LinearLayout.LayoutParams.MATCH_PARENT
                val effWeight = if (weight > 0f) weight else if (defaultFill) 1f else 0f
                val h = when {
                    effWeight > 0f -> 0
                    fixedH > 0 -> dp(fixedH.toFloat())
                    else -> LinearLayout.LayoutParams.WRAP_CONTENT
                }
                LinearLayout.LayoutParams(w, h, effWeight)
            }
        }
        view.layoutParams = lp
        return view
    }

    private fun buildContainer(node: A2uiNode, vertical: Boolean, visited: MutableSet<String>): LinearLayout {
        val ps = spec.padScale()
        val pad = dp(node.int("padding", 0) * ps)
        val padH = dp(node.int("paddingHorizontal", 0) * ps).takeIf { it > 0 } ?: pad
        val padV = dp(node.int("paddingVertical", 0) * ps).takeIf { it > 0 } ?: pad
        val gap = dp(node.int("gap", 12) * ps)

        return LinearLayout(act).apply {
            orientation = if (vertical) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL
            clipChildren = false
            clipToPadding = false
            setPadding(padH, padV, padH, padV)
            gravity = parseGravity(node.str("gravity", ""))
            val kids = node.strList("children")
            var added = 0
            for (cid in kids) {
                val child = buildNode(cid, visited, parentHorizontal = !vertical) ?: continue
                if (added > 0 && gap > 0) {
                    val clp = child.layoutParams as? LinearLayout.LayoutParams
                    if (clp != null) {
                        if (vertical) clp.topMargin += gap else clp.marginStart += gap
                    }
                }
                addView(child)
                added++
            }
        }
    }

    private fun buildCard(node: A2uiNode, visited: MutableSet<String>): FrameLayout {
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
        accentViews.add { p ->
            val fill = when {
                spec.theme.trueBlack && style == "outline" -> 0x00000000
                spec.theme.trueBlack -> 0xCC111218.toInt()
                style == "tonal" || style == "elevated" -> A2uiBackdropView.withAlpha(p.container, 0xCC)
                style == "outline" -> 0x16000000
                style == "flat" -> A2uiBackdropView.withAlpha(p.surface, 0xB8)
                else -> A2uiBackdropView.withAlpha(A2uiBackdropView.blend(0xFF14161F.toInt(), p.container, 0.38f), 0xB4)
            }
            bg.setColor(fill)
            val stroke = if (style == "flat") 0 else if (style == "outline") 0x3AFFFFFF else 0x22FFFFFF
            bg.setStroke(if (stroke != 0) dp(1f) else 0, stroke)
        }
        val childId = node.str("child", "").ifEmpty { node.strList("children").firstOrNull().orEmpty() }
        if (childId.isNotEmpty()) {
            buildNode(childId, visited, parentHorizontal = false)?.let {
                card.addView(it, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT))
            }
        }
        return card
    }

    private fun buildStatusBar(node: A2uiNode): A2uiStatusBarView {
        val bar = A2uiStatusBarView(act, root, node, spec, liveTvPkg, open) {
            drawer.open(appGrids.firstOrNull()?.columns ?: 5)
        }
        statusBars.add(bar)
        return bar
    }

    private fun buildClockHero(node: A2uiNode): A2uiClockHeroView {
        val hero = A2uiClockHeroView(act, node, spec)
        clockHeroes.add(hero)
        return hero
    }

    private fun buildSpotlight(node: A2uiNode): A2uiFocusSpotlightView {
        val spot = A2uiFocusSpotlightView(act, node, spec)
        spotlights.add(spot)
        return spot
    }

    private fun buildContinueWatching(): View {
        val wrap = LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false
            clipToPadding = false
            visibility = View.GONE
        }
        val title = TextView(act).apply {
            setText(R.string.continue_watching)
            setTextColor(0x96FFFFFF.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f * spec.theme.fontScale)
            letterSpacing = 0.2f
            isAllCaps = true
            includeFontPadding = true
            Flex.use(this, Flex.MEDIUM)
        }
        val list = RecyclerView(act).apply {
            id = R.id.watchList
            clipChildren = false
            clipToPadding = false
            overScrollMode = View.OVER_SCROLL_NEVER
            setPadding(dp(4f), dp(10f), dp(4f), dp(6f))
        }
        wrap.addView(title)
        wrap.addView(list, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        watchControllers.add(ContinueWatching(act, wrap, list, open))
        return wrap
    }

    private fun buildAppGrid(node: A2uiNode): A2uiAppGridView {
        val grid = A2uiAppGridView(
            act = act,
            node = node,
            spec = spec,
            apps = apps,
            onAppFocused = { item ->
                spotlights.forEach { it.showApp(item) }
                if (!item.isAdd && spec.theme.accentColor == 0) {
                    apps.loadPalette(item, 0) { p -> applyPalette(p, immediate = false) }
                }
            },
            onAppMenu = { item, anchor -> drawer.showAppMenu(item, anchor) },
            onAddFavourite = { anchor -> drawer.showAddFavourite(anchor) },
            onOpenAllApps = { drawer.open(node.int("columns", 5)) },
        )
        appGrids.add(grid)
        return grid
    }

    private fun buildText(node: A2uiNode): TextView {
        val text = spec.resolveString(node, "text", "")
        val variant = node.str("variant", "body").lowercase()
        val sp = when (variant) {
            "display" -> 34f
            "title" -> 22f
            "overline" -> 12f
            "caption" -> 13f
            else -> 15f
        }
        val weight = when (variant) {
            "display", "title" -> Flex.MEDIUM
            "overline" -> Flex.SEMIBOLD
            else -> Flex.REGULAR
        }
        return TextView(act).apply {
            this.text = text
            setTextColor(if (variant == "overline" || variant == "caption") 0x99FFFFFF.toInt() else Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, sp * spec.theme.fontScale)
            isAllCaps = variant == "overline"
            if (variant == "overline") letterSpacing = 0.2f
            includeFontPadding = true
            maxLines = node.int("maxLines", 2)
            ellipsize = TextUtils.TruncateAt.END
            gravity = parseGravity(node.str("align", ""))
            Flex.use(this, weight)
            if (text.isEmpty()) visibility = View.GONE
        }
    }

    private fun buildBadge(node: A2uiNode): TextView {
        val text = spec.resolveString(node, "text", "")
        val bg = GradientDrawable().apply { cornerRadius = dp(99f).toFloat() }
        val tv = TextView(act).apply {
            this.text = text
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f * spec.theme.fontScale)
            includeFontPadding = true
            setPadding(dp(12f), dp(5f), dp(12f), dp(5f))
            background = bg
            Flex.use(this, Flex.MEDIUM)
            if (text.isEmpty()) visibility = View.GONE
        }
        accentViews.add { p ->
            bg.setColor(A2uiBackdropView.withAlpha(p.primaryContainer, 0xCC))
            tv.setTextColor(p.onPrimaryContainer)
        }
        return tv
    }

    private fun buildDivider(node: A2uiNode): View {
        val vertical = node.str("orientation", "horizontal") == "vertical"
        return View(act).apply {
            setBackgroundColor(0x26FFFFFF)
            layoutParams = LinearLayout.LayoutParams(
                if (vertical) dp(1f) else LinearLayout.LayoutParams.MATCH_PARENT,
                if (vertical) LinearLayout.LayoutParams.MATCH_PARENT else dp(1f),
            )
        }
    }

    private fun buildQuickActions(node: A2uiNode): A2uiStatusBarView {
        val bar = A2uiStatusBarView(
            act, root,
            A2uiNode(node.id, "StatusBar", org.json.JSONObject(node.raw.toString())
                .put("showClock", false).put("showDate", false).put("showGreeting", false)),
            spec, liveTvPkg, open,
        ) { drawer.open(appGrids.firstOrNull()?.columns ?: 5) }
        statusBars.add(bar)
        return bar
    }

    private fun applyPalette(p: Palette, immediate: Boolean) {
        activePalette = p
        if (immediate) backdrop.applyImmediate(p) else backdrop.transitionTo(p)
        statusBars.forEach { it.setPalette(p) }
        clockHeroes.forEach { it.setPalette(p) }
        spotlights.forEach { it.setPalette(p) }
        appGrids.forEach { it.setPalette(p) }
        nowPlaying?.setPalette(p)
        drawer.setPalette(p)
        accentViews.forEach { it(p) }
    }

    fun reloadApps() {
        apps.reload()
        apps.warmTopSeeds(10)
        appGrids.forEach { it.reload() }
        val first = apps.favouriteApps.firstOrNull() ?: apps.allApps.firstOrNull()
        if (first != null) {
            spotlights.forEach { it.showApp(first) }
            if (spec.theme.accentColor == 0) {
                apps.loadPalette(first, 0) { p -> applyPalette(p, immediate = false) }
            }
        }
    }

    fun onResume() {
        reloadApps()
        statusBars.forEach { it.start() }
        clockHeroes.forEach { it.start() }
        nowPlaying?.start()
        watchControllers.forEach { it.refresh() }
        appGrids.firstOrNull()?.requestInitialFocus()
    }

    fun onPause() {
        backdrop.pause()
        statusBars.forEach { it.stop() }
        clockHeroes.forEach { it.stop() }
        nowPlaying?.stop()
    }

    fun onDestroy() {
        statusBars.forEach { it.release() }
    }

    fun onBackPressed(): Boolean = drawer.close()

    private fun parseGravity(name: String): Int = when (name.lowercase()) {
        "center" -> Gravity.CENTER
        "end", "right" -> Gravity.END
        "bottom" -> Gravity.BOTTOM
        "center_vertical" -> Gravity.CENTER_VERTICAL
        "center_horizontal" -> Gravity.CENTER_HORIZONTAL
        else -> Gravity.START or Gravity.TOP
    }

    private fun dp(v: Float): Int = (v * density).roundToInt()
}

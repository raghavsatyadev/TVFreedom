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
import android.widget.Space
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
    private val colorViews = ArrayList<(A2uiColors) -> Unit>()
    private var nowPlaying: NowPlaying? = null
    private var oledCare: OledCare? = null
    private val wallpaperInfo: A2uiWallpaperInfo =
        if (spec.theme.wallpaperMode == "custom") A2uiWallpaperInfo.load(act) else A2uiWallpaperInfo.EMPTY
    private var activePalette: Palette
    private var activeColors: A2uiColors
    private val idleSeed: Int

    val drawer: A2uiAllAppsDrawer
    val quickPanel: QuickPanel

    init {
        idleSeed = when {
            spec.theme.accentColor != 0 -> spec.theme.accentColor
            wallpaperInfo.hasBitmap && spec.theme.wallpaperPalette -> wallpaperInfo.seedColor
            Config.brandColor(act) and 0x00FFFFFF != 0 -> Config.brandColor(act)
            else -> Palette.DEFAULT_SEED
        }
        activePalette = apps.paletteOf(idleSeed)
        activeColors = A2uiColors.resolve(spec.theme, activePalette, wallpaperInfo)
        quickPanel = QuickPanel(act, root, apps, open) {
            oledCare?.start()
            reloadApps(force = true)
        }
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
        backdrop.configure(spec.theme.backdrop, spec.theme.trueBlack, activeColors, wallpaperInfo)
        root.addView(backdrop, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))

        val visited = HashSet<String>()
        val content = buildNode(spec.rootId, visited, parentHorizontal = false, widthFrac = 1f)
            ?: FrameLayout(act)
        root.addView(content, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        oledCare = OledCare(act, root, content)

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

    private fun buildNode(id: String, visited: MutableSet<String>, parentHorizontal: Boolean, widthFrac: Float = 1f, parentRowFillsH: Boolean = true): View? {
        if (!visited.add(id)) return null
        val node = spec.components[id] ?: return null
        if (!spec.resolveBool(node, "visible", true)) return null

        val view: View = when (node.component) {
            "Column" -> buildContainer(node, vertical = true, visited, widthFrac)
            "Row" -> buildContainer(node, vertical = false, visited, widthFrac)
            "Card" -> buildCard(node, visited, widthFrac)
            "Spacer" -> Space(act)
            "StatusBar" -> buildStatusBar(node)
            "ClockHero" -> buildClockHero(node)
            "FocusSpotlight" -> buildSpotlight(node)
            "ContinueWatching" -> buildContinueWatching()
            "AppGrid" -> buildAppGrid(node, widthFrac)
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
        val gridMode = node.str("mode", "dock")
        val defaultFill = node.component == "AppGrid" && gridMode in setOf("wall", "banner", "vrail", "list")

        val lp = when {
            node.component == "Divider" -> {
                val vertical = node.str("orientation", "horizontal") == "vertical"
                LinearLayout.LayoutParams(
                    if (vertical) dp(1f) else LinearLayout.LayoutParams.MATCH_PARENT,
                    if (vertical) LinearLayout.LayoutParams.MATCH_PARENT else dp(1f),
                )
            }
            parentHorizontal -> {
                val w = when {
                    weight > 0f -> 0
                    fixedW > 0 -> dp(fixedW.toFloat())
                    else -> LinearLayout.LayoutParams.WRAP_CONTENT
                }
                val h = when {
                    fixedH > 0 -> dp(fixedH.toFloat())
                    node.component == "Spacer" -> 0
                    parentRowFillsH -> LinearLayout.LayoutParams.MATCH_PARENT
                    else -> LinearLayout.LayoutParams.WRAP_CONTENT
                }
                LinearLayout.LayoutParams(w, h, weight)
            }
            else -> {
                val wrapW = node.component == "Badge" || node.component == "QuickActions"
                val w = when {
                    fixedW > 0 -> dp(fixedW.toFloat())
                    wrapW -> LinearLayout.LayoutParams.WRAP_CONTENT
                    else -> LinearLayout.LayoutParams.MATCH_PARENT
                }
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

    private fun buildContainer(node: A2uiNode, vertical: Boolean, visited: MutableSet<String>, widthFrac: Float): LinearLayout {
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
            val totalRowW = if (!vertical) kids.mapNotNull { spec.components[it]?.float("weight", 0f)?.takeIf { w -> w > 0f } }.sum().coerceAtLeast(1f) else 1f
            val rowFillsH = !vertical && (node.float("weight", 0f) > 0f || node.id == spec.rootId)
            var added = 0
            for (cid in kids) {
                val cWeight = spec.components[cid]?.float("weight", 0f) ?: 0f
                val childFrac = if (!vertical && cWeight > 0f) widthFrac * (cWeight / totalRowW) else widthFrac
                val child = buildNode(cid, visited, parentHorizontal = !vertical, widthFrac = childFrac, parentRowFillsH = rowFillsH) ?: continue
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

    private fun buildCard(node: A2uiNode, visited: MutableSet<String>, widthFrac: Float): FrameLayout {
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
            buildNode(childId, visited, parentHorizontal = false, widthFrac = widthFrac)?.let {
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
            setTextColor(activeColors.onBgMuted)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f * spec.theme.fontScale)
            letterSpacing = 0.2f
            isAllCaps = true
            includeFontPadding = true
            Flex.use(this, Flex.MEDIUM)
        }
        colorViews.add { c -> title.setTextColor(c.onBgMuted) }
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

    private fun buildAppGrid(node: A2uiNode, widthFrac: Float): A2uiAppGridView {
        val grid = A2uiAppGridView(
            act = act,
            node = node,
            spec = spec,
            apps = apps,
            widthFraction = widthFrac,
            onAppFocused = { item ->
                spotlights.forEach { it.showApp(item) }
                val keepWallpaperSeed = wallpaperInfo.hasBitmap && spec.theme.wallpaperPalette
                if (!item.isAdd && spec.theme.accentColor == 0 && !keepWallpaperSeed) {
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
        val nodeColor = parseNodeHex(node.str("textColor", ""))
        val tv = TextView(act).apply {
            this.text = text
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
        colorViews.add { c ->
            tv.setTextColor(when {
                nodeColor != 0 -> nodeColor
                variant == "overline" || variant == "caption" -> c.onBgMuted
                else -> c.onBg
            })
        }
        return tv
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
        colorViews.add { c ->
            bg.setColor(A2uiBackdropView.withAlpha(c.accentContainer, 0xD8))
            tv.setTextColor(c.onAccentContainer)
        }
        return tv
    }

    private fun buildDivider(node: A2uiNode): View {
        val vertical = node.str("orientation", "horizontal") == "vertical"
        val v = View(act).apply {
            layoutParams = LinearLayout.LayoutParams(
                if (vertical) dp(1f) else LinearLayout.LayoutParams.MATCH_PARENT,
                if (vertical) LinearLayout.LayoutParams.MATCH_PARENT else dp(1f),
            )
        }
        colorViews.add { c -> v.setBackgroundColor(c.divider) }
        return v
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
        val c = A2uiColors.resolve(spec.theme, p, wallpaperInfo)
        activeColors = c
        if (immediate) backdrop.applyImmediate(c) else backdrop.transitionTo(c)
        statusBars.forEach { it.setColors(c) }
        clockHeroes.forEach { it.setColors(c) }
        spotlights.forEach { it.setColors(c) }
        appGrids.forEach { it.setColors(c) }
        nowPlaying?.setPalette(p)
        drawer.setColors(c)
        colorViews.forEach { it(c) }
    }

    fun reloadApps(force: Boolean = true) {
        val changed = apps.reloadIfNeeded(force)
        if (!changed && !force) return
        apps.warmTopSeeds(10)
        appGrids.forEach { it.reload() }
        val first = apps.favouriteApps.firstOrNull() ?: apps.allApps.firstOrNull()
        if (first != null) {
            spotlights.forEach { it.showApp(first) }
            val keepWallpaperSeed = wallpaperInfo.hasBitmap && spec.theme.wallpaperPalette
            if (spec.theme.accentColor == 0 && !keepWallpaperSeed) {
                apps.loadPalette(first, 0) { p -> applyPalette(p, immediate = false) }
            }
        }
    }

    fun onResume() {
        reloadApps(force = false)
        backdrop.resume()
        oledCare?.start()
        statusBars.forEach { it.start() }
        clockHeroes.forEach { it.start() }
        nowPlaying?.start()
        watchControllers.forEach { it.refresh() }
        appGrids.firstOrNull()?.requestInitialFocus()
    }

    fun onPause() {
        backdrop.pause()
        oledCare?.stop()
        statusBars.forEach { it.stop() }
        clockHeroes.forEach { it.stop() }
        nowPlaying?.stop()
    }

    fun onUserActivity() {
        oledCare?.onUserActivity()
    }

    fun onStop() {
        drawer.closeImmediateIfLaunching()
    }

    fun onDestroy() {
        statusBars.forEach { it.release() }
        wallpaperInfo.recycle()
    }

    fun onBackPressed(): Boolean = quickPanel.close() || drawer.close()

    private fun parseNodeHex(raw: String): Int {
        val s = raw.trim()
        return if (s.matches(Regex("^#[0-9A-Fa-f]{6}$"))) 0xFF000000.toInt() or Color.parseColor(s) else 0
    }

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

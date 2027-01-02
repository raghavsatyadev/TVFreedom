package io.github.raghavsatyadev.tvfreedom.home

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import kotlin.math.roundToInt

/**
 * Full-screen frosted All Apps drawer overlay (triggered by pressing Down from a Dock/Rail or clicking Apps),
 * plus crisp GlassMenu actions for pinning/unpinning/reordering favourites and opening App Info.
 */
class A2uiAllAppsDrawer(
    private val act: Activity,
    private val root: FrameLayout,
    private val apps: A2uiApps,
    private val spec: A2uiSurfaceSpec,
    private val onAppsChanged: (String?) -> Unit,
    private val onDismissed: () -> Unit,
) {
    private val density = act.resources.displayMetrics.density
    private var overlay: FrameLayout? = null
    private var titleView: TextView? = null
    private var recyclerView: RecyclerView? = null
    private val drawerItems = ArrayList<A2uiApps.AppItem>()
    private var launchingActivity: Boolean = false
    private var colors = A2uiColors.resolve(spec.theme, Palette.of(Palette.DEFAULT_SEED), A2uiWallpaperInfo.EMPTY)

    val isOpen: Boolean get() = overlay != null

    fun setColors(c: A2uiColors) {
        colors = c
        GlassMenu.palette = c.palette
    }

    fun open(columns: Int = 5) {
        if (overlay != null) return
        val cols = columns.coerceIn(4, 6)
        val sc = FrameLayout(act).apply {
            setBackgroundColor(if (colors.isLight) 0xF5F4F6FB.toInt() else 0xF6090A10.toInt())
            alpha = 0f
            isClickable = true
            isFocusable = false
        }

        val box = LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL
            val padH = dp(48f)
            val padV = dp(32f)
            setPadding(padH, padV, padH, padV)
            clipChildren = false
            clipToPadding = false
        }

        val header = LinearLayout(act).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val title = TextView(act).apply {
            text = "All apps (${apps.allApps.size})"
            setTextColor(colors.onBg)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 28f * spec.theme.fontScale)
            includeFontPadding = true
            Flex.use(this, Flex.MEDIUM)
        }
        titleView = title
        val hint = TextView(act).apply {
            text = "Hold OK to pin \u00B7 Back to return home"
            setTextColor(colors.onBgMuted)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f * spec.theme.fontScale)
            includeFontPadding = true
            Flex.use(this, Flex.REGULAR)
        }
        header.addView(title, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        header.addView(hint)
        box.addView(header, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(16f)
        })

        val cfg = A2uiTileConfig(
            tileStyle = "glass",
            shape = "squircle",
            labels = "always",
            focusStyle = "glow",
            cardWidthDp = 96,
            cardHeightDp = 96,
            cornerRadiusDp = spec.theme.cornerRadius,
            fontScale = spec.theme.fontScale,
        )
        val rv = RecyclerView(act).apply {
            layoutManager = GridLayoutManager(act, cols)
            clipChildren = false
            clipToPadding = false
            overScrollMode = View.OVER_SCROLL_NEVER
            setPadding(dp(8f), dp(12f), dp(8f), dp(24f))
        }
        drawerItems.clear()
        drawerItems.addAll(apps.allApps)
        rv.adapter = object : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
            override fun getItemCount() = drawerItems.size
            override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
                val tile = A2uiTileView(parent.context, cfg, apps)
                tile.layoutParams = RecyclerView.LayoutParams(
                    RecyclerView.LayoutParams.MATCH_PARENT,
                    RecyclerView.LayoutParams.WRAP_CONTENT,
                ).apply { bottomMargin = dp(8f) }
                return object : RecyclerView.ViewHolder(tile) {}
            }

            override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
                val item = drawerItems[position]
                val tile = holder.itemView as A2uiTileView
                tile.bind(item, colors.copy(onSurface = colors.onBg))
                tile.card.setOnClickListener {
                    // Defer closing until onStop() so the Home grid never flashes during app launch.
                    launchingActivity = true
                    apps.launch(item)
                }
                tile.card.setOnLongClickListener {
                    showAppMenu(item, it)
                    true
                }
                tile.card.setOnFocusChangeListener { _, f -> tile.setFocusedState(f) }
                val holdOk = HoldOkHelper(tile.card) { v -> showAppMenu(item, v) }
                tile.card.setOnKeyListener { _, keyCode, event ->
                    if (holdOk.onKey(keyCode, event)) return@setOnKeyListener true
                    if (event.action != KeyEvent.ACTION_DOWN) return@setOnKeyListener false
                    when {
                        keyCode == KeyEvent.KEYCODE_BACK -> { close(); true }
                        keyCode == KeyEvent.KEYCODE_DPAD_UP && holder.bindingAdapterPosition < cols -> { close(); true }
                        keyCode == KeyEvent.KEYCODE_MENU -> { showAppMenu(item, tile.card); true }
                        else -> false
                    }
                }
            }
        }
        recyclerView = rv
        box.addView(rv, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        sc.addView(box, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        OnTvDialogs.blockHome()
        root.addView(sc, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        overlay = sc
        sc.animate().alpha(1f).setDuration(180L).start()
        rv.post { (rv.findViewHolderForAdapterPosition(0)?.itemView as? A2uiTileView)?.card?.requestFocus() }
    }

    fun refresh(preferredKey: String? = null) {
        if (overlay == null) return
        val rv = recyclerView ?: return
        drawerItems.clear()
        drawerItems.addAll(apps.allApps)
        titleView?.text = "All apps (${drawerItems.size})"
        rv.adapter?.notifyDataSetChanged()
        val idx = preferredKey?.let { k -> drawerItems.indexOfFirst { it.key == k } }?.takeIf { it >= 0 } ?: 0
        rv.post {
            val vh = rv.findViewHolderForAdapterPosition(idx)
            if (vh != null) {
                (vh.itemView as? A2uiTileView)?.card?.requestFocus()
            } else if (drawerItems.isNotEmpty()) {
                rv.scrollToPosition(idx)
                rv.post { (rv.findViewHolderForAdapterPosition(idx)?.itemView as? A2uiTileView)?.card?.requestFocus() }
            }
        }
    }

    fun closeImmediateIfLaunching() {
        if (!launchingActivity) return
        launchingActivity = false
        val sc = overlay ?: return
        overlay = null
        recyclerView = null
        titleView = null
        root.removeView(sc)
        OnTvDialogs.unblockHome()
    }

    fun close(): Boolean {
        launchingActivity = false
        val sc = overlay ?: return false
        overlay = null
        recyclerView = null
        titleView = null
        sc.animate().alpha(0f).setDuration(150L).withEndAction {
            root.removeView(sc)
            OnTvDialogs.unblockHome()
            onDismissed()
        }.start()
        return true
    }

    /** Long-press menu for an app tile: Pin/Unpin, Move left/right, App info. */
    fun showAppMenu(item: A2uiApps.AppItem, anchor: View) {
        val locked = AppOverrides.isKioskLocked(act) || AppOverrides.isKidsMode(act)
        val favs = apps.favourites
        val installedFavs = apps.favouriteApps.map { it.pkg }
        val favIdx = installedFavs.indexOf(item.pkg)
        val menu = GlassMenu(act, root, dp(260f))
        menu.addTitle(item.label)
        menu.addRow(R.drawable.ic_livetv, "Open ${item.label}", -1) {
            close()
            apps.launch(item)
        }
        if (!locked) {
            if (favIdx >= 0) {
                menu.addRow(R.drawable.ic_arrow_right, "Lift & Move", -1) {
                    close()
                    OnTvDialogs.startLiftMove(act, root, apps, item) { key -> onAppsChanged(key) }
                }
                if (favIdx > 0) {
                    menu.addRow(R.drawable.ic_arrow_left, act.getString(R.string.move_left), -1) {
                        favs.move(item.pkg, -1, installedFavs)
                        onAppsChanged(item.key)
                    }
                }
                if (favIdx < installedFavs.size - 1) {
                    menu.addRow(R.drawable.ic_arrow_right, act.getString(R.string.move_right), -1) {
                        favs.move(item.pkg, 1, installedFavs)
                        onAppsChanged(item.key)
                    }
                }
                menu.addRow(R.drawable.ic_star_off, act.getString(R.string.remove_favourite), -1) {
                    favs.remove(item.pkg)
                    onAppsChanged(null)
                }
            } else {
                menu.addRow(R.drawable.ic_star, act.getString(R.string.add_favourite), -1) {
                    favs.add(item.pkg)
                    onAppsChanged(item.key)
                }
            }
            menu.addRow(R.drawable.ic_settings, act.getString(R.string.app_info), -1) {
                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${item.pkg}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                val main = act as? MainActivity
                if (main != null) {
                    main.open(intent)
                } else {
                    try {
                        act.startActivity(intent)
                    } catch (_: Exception) {
                        android.widget.Toast.makeText(act, R.string.not_available, android.widget.Toast.LENGTH_SHORT).show()
                    }
                }
            }
            menu.addRow(R.drawable.ic_settings, "Rename", -1) {
                OnTvDialogs.showRenameDialog(act, item.pkg, item.label) { onAppsChanged(item.key) }
            }
            menu.addRow(R.drawable.ic_star_off, "Hide from Home", -1) {
                AppOverrides.setHidden(act, item.pkg, true)
                onAppsChanged(null)
            }
        }
        menu.showAbove(anchor)
    }

    /** Picker to pin an unpinned app to the dock favourites. */
    fun showAddFavourite(anchor: View) {
        if (AppOverrides.isKioskLocked(act) || AppOverrides.isKidsMode(act)) return
        val candidates = apps.otherApps
        if (candidates.isEmpty()) return
        val menu = GlassMenu(act, root, dp(280f))
        menu.addTitle(act.getString(R.string.add_favourite))
        for (app in candidates) {
            menu.addRow(R.drawable.ic_star, app.label, -1) {
                apps.favourites.add(app.pkg)
                onAppsChanged(app.key)
            }
        }
        menu.showAbove(anchor)
    }

    private fun dp(v: Float): Int = (v * density).roundToInt()
}

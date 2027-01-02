package io.github.raghavsatyadev.tvfreedom.home

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextClock
import android.widget.TextView
import java.util.Calendar
import kotlin.math.roundToInt

/**
 * Interactive A2UI TV widgets: `StatusBar`, `ClockHero`, `FocusSpotlight`, `QuickActions`, `Text`, `Badge`, `Divider`.
 * Every text view uses WRAP_CONTENT + includeFontPadding=true and safe screen-relative sizing so fonts NEVER clip.
 */
class A2uiStatusBarView(
    private val act: Activity,
    private val root: ViewGroup,
    node: A2uiNode,
    private val spec: A2uiSurfaceSpec,
    private val liveTvPkg: String,
    private val open: (Intent) -> Unit,
    private val onAllApps: () -> Unit,
) : LinearLayout(act) {

    private val density = resources.displayMetrics.density
    private val handler = Handler(Looper.getMainLooper())
    private val greetingView = TextView(act)
    private var clockView: TextView? = null
    private var ampmView: TextClock? = null
    private var dateView: TextClock? = null
    private var dateDivider: View? = null
    private var clockTicker: Flex.Clock? = null
    private var wifiBtn: View? = null
    private val pillViews = ArrayList<View>()
    private val pillBgs = ArrayList<GradientDrawable>()
    private val pillStyle = node.str("pillStyle", "bare").lowercase()
    private val verticalPills = node.str("orientation", "horizontal").lowercase() == "vertical"
    private var islandBg: GradientDrawable? = null
    private val customLabel = spec.resolveString(node, "label", spec.dataModel.optString("customLabel", "")).trim()
    private var colors = A2uiColors.resolve(spec.theme, Palette.of(Palette.DEFAULT_SEED), A2uiWallpaperInfo.EMPTY)

    private val netCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) { handler.post { updateWifi() } }
        override fun onLost(network: Network) { handler.post { updateWifi() } }
    }

    /** Down on a pill with no other pill under it; true when focus moved. */
    var onPillDown: (View) -> Boolean = { false }

    /** The view around the pills, or null when there are none (kids and kiosk mode). */
    val pillArea: View? get() = pillViews.firstOrNull()?.parent as? View

    fun focusFirstPill(): Boolean = pillViews.firstOrNull()?.requestFocus() == true

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        clipChildren = false
        clipToPadding = false
        val fs = spec.theme.fontScale
        if (pillStyle == "island") {
            gravity = Gravity.CENTER
            val bg = GradientDrawable().apply { cornerRadius = dp(24f).toFloat() }
            islandBg = bg
            val capsule = LinearLayout(act).apply {
                orientation = HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = bg
                setPadding(dp(18f), dp(6f), dp(14f), dp(6f))
            }
            if (node.bool("showClock", true)) {
                val clk = TextView(act).apply {
                    setTextColor(Color.WHITE)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f * fs)
                    includeFontPadding = true
                    maxLines = 1
                }
                clockView = clk
                clockTicker = Flex.Clock(clk, stacked = false, weightOverride = Flex.MEDIUM)
                capsule.addView(clk, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(12f) })
            }
            if (node.bool("showDate", false)) {
                val dt = TextClock(act).apply {
                    val fmt = act.getString(R.string.date_format)
                    format12Hour = fmt
                    format24Hour = fmt
                    setTextColor(0xA6FFFFFF.toInt())
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f * fs)
                    isAllCaps = true
                    includeFontPadding = true
                    Flex.use(this, Flex.REGULAR)
                }
                dateView = dt
                capsule.addView(dt, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(12f) })
            }
            val pills = node.strList("pills").filterNot { it.equals("bluetooth", ignoreCase = true) }.ifEmpty { listOf("inputs", "wifi", "settings") }
            for (p in pills) {
                val btn = makePill(p, iconsOnly = true, fs = fs) ?: continue
                capsule.addView(btn, LayoutParams(dp(48f), dp(48f)).apply { marginStart = dp(2f) })
            }
            addView(capsule, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
        } else {

        val left = LinearLayout(act).apply {
            orientation = VERTICAL
            clipChildren = false
            clipToPadding = false
        }

        // Optional company brand logo from LogoProvider
        val logoFile = LogoProvider.file(act)
        if (logoFile.isFile && logoFile.length() > 0L) {
            val img = ImageView(act).apply {
                adjustViewBounds = true
                maxHeight = dp(42f)
                maxWidth = dp(200f)
                scaleType = ImageView.ScaleType.FIT_START
            }
            val bmp = android.graphics.BitmapFactory.decodeFile(logoFile.path)
            if (bmp != null) {
                img.setImageBitmap(bmp)
                left.addView(img, LayoutParams(LayoutParams.WRAP_CONTENT, dp(38f)).apply { bottomMargin = dp(4f) })
            }
        }

        val showGreeting = node.bool("showGreeting", true)
        if (showGreeting || customLabel.isNotEmpty()) {
            greetingView.setTextColor(0x9EFFFFFF.toInt())
            greetingView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f * fs)
            greetingView.letterSpacing = 0.18f
            greetingView.isAllCaps = true
            greetingView.includeFontPadding = true
            Flex.use(greetingView, Flex.MEDIUM)
            left.addView(greetingView, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
        }

        val showClock = node.bool("showClock", true)
        val showDate = node.bool("showDate", true)
        if (showClock || showDate) {
            val metaRow = LinearLayout(act).apply {
                orientation = HORIZONTAL
                gravity = Gravity.BOTTOM
                clipChildren = false
            }
            if (showClock) {
                val clk = TextView(act).apply {
                    setTextColor(Color.WHITE)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 38f * fs)
                    letterSpacing = -0.02f
                    includeFontPadding = true
                    maxLines = 1
                }
                clockView = clk
                clockTicker = Flex.Clock(clk, stacked = false, weightOverride = Flex.LIGHT)
                metaRow.addView(clk, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))

                val ampm = TextClock(act).apply {
                    format12Hour = "a"
                    format24Hour = ""
                    setTextColor(0xB3FFFFFF.toInt())
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f * fs)
                    isAllCaps = true
                    includeFontPadding = true
                    Flex.use(this, Flex.MEDIUM)
                }
                ampmView = ampm
                metaRow.addView(ampm, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                    marginStart = dp(5f); bottomMargin = dp(6f)
                })
            }
            if (showDate) {
                if (showClock) {
                    val div = View(act).apply { setBackgroundColor(0x33FFFFFF) }
                    dateDivider = div
                    metaRow.addView(div, LayoutParams(dp(1f), dp(18f)).apply {
                        marginStart = dp(12f); marginEnd = dp(12f); bottomMargin = dp(8f)
                    })
                }
                val dt = TextClock(act).apply {
                    val fmt = act.getString(R.string.date_format)
                    format12Hour = fmt
                    format24Hour = fmt
                    setTextColor(0xA6FFFFFF.toInt())
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f * fs)
                    letterSpacing = 0.08f
                    isAllCaps = true
                    includeFontPadding = true
                    Flex.use(this, Flex.REGULAR)
                }
                dateView = dt
                metaRow.addView(dt, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = dp(6f)
                })
            }
            left.addView(metaRow, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
        }

        addView(left, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))

        // Action pills on the right (Inputs, Wi-Fi, Settings; Bluetooth shortcut removed per user feedback)
        val pills = node.strList("pills")
            .filterNot { it.equals("bluetooth", ignoreCase = true) }
            .ifEmpty { listOf("inputs", "wifi", "settings") }
        val pillRow = LinearLayout(act).apply {
            orientation = if (verticalPills) VERTICAL else HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = false
            clipToPadding = false
        }
        val iconsOnly = pillStyle == "icon" || pillStyle == "bare" || pillStyle == "island"
        for (p in pills) {
            val btn = makePill(p, iconsOnly, fs) ?: continue
            val sz = dp(48f)
            val w = if (iconsOnly) sz else LayoutParams.WRAP_CONTENT
            val gap = if (pillStyle == "bare") dp(2f) else dp(8f)
            pillRow.addView(btn, LayoutParams(w, sz).apply {
                if (verticalPills) topMargin = gap else marginStart = gap
            })
        }
        if (verticalPills) {
            removeAllViews()
            addView(pillRow, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
        } else {
            addView(pillRow, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
        }
        }
        try {
            act.getSystemService(ConnectivityManager::class.java)?.registerDefaultNetworkCallback(netCallback)
        } catch (_: Exception) {}
        update()
    }

    private fun makePill(kind: String, iconsOnly: Boolean, fs: Float): View? {
        val low = kind.lowercase()
        if ((AppOverrides.isKidsMode(act) || AppOverrides.isKioskLocked(act)) && low in setOf("inputs", "wifi", "settings")) return null
        val (idRes, iconRes, labelRes) = when (low) {
            "inputs" -> Triple(R.id.btnInputs, R.drawable.ic_input, R.string.inputs)
            "wifi" -> Triple(R.id.btnWifi, R.drawable.ic_wifi, R.string.wifi)
            "settings" -> Triple(R.id.btnSettings, R.drawable.ic_settings, R.string.settings)
            "apps" -> Triple(View.generateViewId(), R.drawable.ic_add, R.string.add_app)
            else -> return null
        }
        val labelStr = act.getString(labelRes)
        val bg = GradientDrawable().apply { cornerRadius = dp(24f).toFloat() }
        val pill: View = if (iconsOnly) {
            ImageView(act).apply {
                id = idRes
                contentDescription = labelStr
                setImageResource(iconRes)
                scaleType = ImageView.ScaleType.CENTER
                val inset = dp(6f)
                setPadding(inset, inset, inset, inset)
                isFocusable = true
                isClickable = true
                background = bg
            }
        } else {
            TextView(act).apply {
                id = idRes
                text = labelStr
                contentDescription = labelStr
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f * fs)
                includeFontPadding = true
                gravity = Gravity.CENTER
                isFocusable = true
                isClickable = true
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                maxWidth = dp(180f)
                background = bg
                setCompoundDrawablesRelativeWithIntrinsicBounds(iconRes, 0, 0, 0)
                compoundDrawablePadding = dp(7f)
                val hp = dp(15f)
                setPadding(hp, dp(4f), hp, dp(4f))
                Flex.use(this, Flex.MEDIUM)
            }
        }
        when (kind.lowercase()) {
            "inputs" -> pill.setOnClickListener { InputsPopup.show(act, it, root, liveTvPkg, open) }
            "wifi" -> {
                wifiBtn = pill
                pill.setOnClickListener { open(Intent(Settings.ACTION_WIFI_SETTINGS)) }
            }
            "settings" -> pill.setOnClickListener { open(Intent(Settings.ACTION_SETTINGS)) }
            "apps" -> pill.setOnClickListener { onAllApps() }
        }
        val idx = pillViews.size
        pillViews.add(pill)
        pillBgs.add(bg)
        pill.setOnFocusChangeListener { _, hasFocus -> stylePill(idx, hasFocus, animate = true) }
        pill.setOnKeyListener { v, code, e ->
            val stacked = verticalPills && pillStyle != "island"
            code == KeyEvent.KEYCODE_DPAD_DOWN && e.action == KeyEvent.ACTION_DOWN &&
                (!stacked || idx == pillViews.lastIndex) && onPillDown(v)
        }
        stylePill(idx, false, animate = false)
        return pill
    }

    fun setColors(c: A2uiColors) {
        colors = c
        islandBg?.let { it.setColor(c.dockFill); it.setStroke(dp(1f), c.dockBorder) }
        val textPrimary = if (pillStyle == "island") c.onSurface else c.onBg
        val textMuted = if (pillStyle == "island") A2uiBackdropView.withAlpha(c.onSurface, 0xA6) else c.onBgMuted
        greetingView.setTextColor(textMuted)
        clockView?.setTextColor(textPrimary)
        ampmView?.setTextColor(textMuted)
        dateView?.setTextColor(textMuted)
        dateDivider?.setBackgroundColor(c.divider)
        for (i in pillViews.indices) stylePill(i, pillViews[i].isFocused, animate = false)
    }

    private fun stylePill(idx: Int, focused: Boolean, animate: Boolean) {
        val tv = pillViews[idx]
        val bg = pillBgs[idx]
        val fill = when {
            focused -> colors.pillFocusedFill
            pillStyle == "bare" || pillStyle == "island" -> 0x00000000
            pillStyle == "minimal" -> if (colors.hasWallpaper) colors.pillFill else 0x00000000
            pillStyle == "tonal" -> A2uiBackdropView.withAlpha(colors.accentContainer, 0xD8)
            else -> colors.pillFill
        }
        val stroke = when {
            focused || pillStyle == "bare" || pillStyle == "island" -> 0
            pillStyle == "minimal" -> colors.border
            else -> colors.pillStroke
        }
        val ink = when {
            focused -> colors.pillFocusedInk
            pillStyle == "island" -> A2uiBackdropView.withAlpha(colors.onSurface, 0xD8)
            pillStyle == "bare" -> A2uiBackdropView.withAlpha(colors.onBg, 0xCC)
            pillStyle == "tonal" -> colors.onAccentContainer
            pillStyle == "minimal" && !colors.hasWallpaper -> colors.onBg
            else -> colors.pillInk
        }
        bg.setColor(fill)
        bg.setStroke(if (stroke != 0) dp(1f) else 0, stroke)
        bg.cornerRadius = dp(if (focused) 14f else 21f).toFloat()
        val tint = ColorStateList.valueOf(ink)
        when (tv) {
            is ImageView -> tv.imageTintList = tint
            is TextView -> {
                tv.setTextColor(ink)
                tv.compoundDrawableTintList = tint
            }
        }
        val sc = if (focused) 1.06f else 1f
        if (animate) tv.animate().scaleX(sc).scaleY(sc).setDuration(Motion.FAST_EFFECTS_MS).start()
        else { tv.scaleX = sc; tv.scaleY = sc }
    }

    fun start() {
        clockTicker?.start()
        update()
    }

    fun stop() {
        clockTicker?.stop()
    }

    fun release() {
        try {
            act.getSystemService(ConnectivityManager::class.java)?.unregisterNetworkCallback(netCallback)
        } catch (_: Exception) {}
    }

    fun update() {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val tod = act.getString(
            when {
                hour < 5 -> R.string.good_night
                hour < 12 -> R.string.good_morning
                hour < 17 -> R.string.good_afternoon
                hour < 22 -> R.string.good_evening
                else -> R.string.good_night
            },
        )
        greetingView.text = if (customLabel.isNotEmpty()) "$customLabel \u00B7 $tod" else tod
        updateWifi()
    }

    @Suppress("DEPRECATION")
    private fun updateWifi() {
        val btn = wifiBtn ?: return
        if (pillStyle == "icon" || pillStyle == "bare" || pillStyle == "island") return
        var label = act.getString(R.string.wifi)
        try {
            val cm = act.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager?
            val caps = cm?.activeNetwork?.let { cm.getNetworkCapabilities(it) }
            when {
                caps == null -> label = act.getString(R.string.offline)
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> label = act.getString(R.string.ethernet)
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> {
                    val wm = act.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager?
                    val ssid = wm?.connectionInfo?.ssid?.replace("\"", "")?.trim()
                    if (!ssid.isNullOrEmpty() && !ssid.contains("unknown") && ssid != "0x") label = ssid
                }
            }
        } catch (_: Exception) {}
        btn.contentDescription = label
        if (btn is TextView) btn.text = label
    }

    private fun dp(v: Float): Int = (v * density).roundToInt()
}

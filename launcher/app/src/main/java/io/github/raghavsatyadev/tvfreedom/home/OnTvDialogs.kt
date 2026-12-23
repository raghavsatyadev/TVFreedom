package io.github.raghavsatyadev.tvfreedom.home

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.text.InputType
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import kotlin.math.roundToInt

/**
 * On-TV interactive dialogs for `AppOverrides`:
 * - Rename Alias dialog (local display name without breaking package search)
 * - 4-digit D-pad PIN keypad dialog (Kids Mode & Lobby Kiosk lock, salted SHA-256 + brute-force lockout)
 * - Zero-bitmap 2x2 Mosaic Folder picker & viewer overlay
 * - Live Lift-to-Move banner overlay (Left/Right slides tile, OK saves, Back reverts)
 */
object OnTvDialogs {

    private var homeContent: ViewGroup? = null
    private var overlayDepth = 0
    private val backClosers = ArrayList<() -> Boolean>()

    val hasOpenOverlay: Boolean get() = overlayDepth > 0

    fun resetHome(content: ViewGroup?) {
        homeContent = content
        overlayDepth = 0
        backClosers.clear()
        content?.descendantFocusability = ViewGroup.FOCUS_AFTER_DESCENDANTS
    }

    fun blockHome() {
        overlayDepth++
        homeContent?.descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
    }

    fun unblockHome() {
        if (overlayDepth > 0) overlayDepth--
        if (overlayDepth == 0) homeContent?.descendantFocusability = ViewGroup.FOCUS_AFTER_DESCENDANTS
    }

    fun closeTopOverlay(): Boolean {
        val top = backClosers.lastOrNull() ?: return false
        return top()
    }

    /** Prompt user to rename an app's display label locally (blank resets to stock label). */
    fun showRenameDialog(act: Activity, pkg: String, currentLabel: String, onSaved: () -> Unit) {
        val input = EditText(act).apply {
            setText(AppOverrides.alias(act, pkg) ?: currentLabel)
            inputType = InputType.TYPE_CLASS_TEXT
            setSingleLine(true)
            setSelection(text.length)
        }
        AlertDialog.Builder(act, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Rename $currentLabel")
            .setView(input)
            .setPositiveButton("Save") { _, _ ->
                AppOverrides.setAlias(act, pkg, input.text.toString())
                onSaved()
            }
            .setNeutralButton("Reset") { _, _ ->
                AppOverrides.setAlias(act, pkg, "")
                onSaved()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    /** D-pad friendly 4-digit PIN dialog to set or verify a Kids/Kiosk PIN. */
    fun showPinDialog(act: Activity, root: FrameLayout, title: String, isSetup: Boolean, onResult: (Boolean) -> Unit) {
        val density = act.resources.displayMetrics.density
        fun dp(v: Float) = (v * density).roundToInt()

        val entered = StringBuilder()
        var firstPin: String? = null
        val sc = FrameLayout(act).apply {
            setBackgroundColor(0xCC0A0C12.toInt())
            isClickable = true
        }
        val box = LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(28f), dp(24f), dp(28f), dp(24f))
            background = GradientDrawable().apply {
                cornerRadius = dp(24f).toFloat()
                setColor(0xF0151924.toInt())
                setStroke(dp(1.5f), 0x44FFFFFF)
            }
        }
        val heading = TextView(act).apply {
            text = title
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
            Flex.use(this, Flex.MEDIUM)
        }
        val dots = TextView(act).apply {
            text = "\u25CB  \u25CB  \u25CB  \u25CB"
            setTextColor(0xFF38BDF8.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 26f)
            setPadding(0, dp(12f), 0, dp(16f))
        }
        fun updateDots() {
            dots.text = (0 until 4).joinToString("  ") { if (it < entered.length) "\u25CF" else "\u25CB" }
        }
        var closed = false
        lateinit var backCloser: () -> Boolean
        fun close(ok: Boolean) {
            if (closed) return
            closed = true
            backClosers.remove(backCloser)
            root.removeView(sc)
            unblockHome()
            onResult(ok)
        }
        backCloser = { close(false); true }
        fun submit() {
            val pin = entered.toString()
            if (isSetup) {
                val first = firstPin
                if (first == null) {
                    firstPin = pin
                    entered.clear()
                    updateDots()
                    heading.text = "Re-enter 4-digit PIN"
                } else if (pin == first) {
                    AppOverrides.setPin(act, pin)
                    Toast.makeText(act, "PIN saved", Toast.LENGTH_SHORT).show()
                    close(true)
                } else {
                    firstPin = null
                    entered.clear()
                    updateDots()
                    heading.text = title
                    Toast.makeText(act, "PINs did not match. Try again.", Toast.LENGTH_SHORT).show()
                }
            } else if (AppOverrides.verifyPin(act, pin)) {
                close(true)
            } else {
                entered.clear()
                updateDots()
                Toast.makeText(act, "Wrong PIN (or temporarily locked)", Toast.LENGTH_SHORT).show()
            }
        }

        val grid = GridLayout(act).apply { columnCount = 3; rowCount = 4 }
        val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "Clear", "0", "Cancel")
        var firstBtn: View? = null
        for (k in keys) {
            val bg = GradientDrawable().apply { cornerRadius = dp(12f).toFloat(); setColor(0x1EFFFFFF) }
            val btn = TextView(act).apply {
                text = k
                gravity = Gravity.CENTER
                setTextColor(Color.WHITE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
                isFocusable = true
                isClickable = true
                background = bg
                layoutParams = GridLayout.LayoutParams().apply {
                    width = dp(76f); height = dp(48f)
                    setMargins(dp(5f), dp(5f), dp(5f), dp(5f))
                }
                setOnFocusChangeListener { _, f ->
                    bg.setColor(if (f) 0xFF38BDF8.toInt() else 0x1EFFFFFF)
                    setTextColor(if (f) 0xFF0A0C12.toInt() else Color.WHITE)
                }
                setOnClickListener {
                    when (k) {
                        "Cancel" -> close(false)
                        "Clear" -> { entered.clear(); updateDots() }
                        else -> if (entered.length < 4) {
                            entered.append(k)
                            updateDots()
                            if (entered.length == 4) submit()
                        }
                    }
                }
                setOnKeyListener { _, code, e ->
                    if (e.action == KeyEvent.ACTION_DOWN && code == KeyEvent.KEYCODE_BACK) {
                        close(false); true
                    } else false
                }
            }
            if (firstBtn == null) firstBtn = btn
            grid.addView(btn)
        }
        box.addView(heading)
        box.addView(dots)
        box.addView(grid)
        sc.addView(box, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
        blockHome()
        backClosers.add(backCloser)
        root.addView(sc, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        firstBtn?.post { firstBtn?.requestFocus() }
    }

    /** Zero-bitmap 2x2 Mosaic Folders overlay: lists user folders & lets user launch apps or create a folder. */
    fun showFoldersOverlay(act: Activity, root: FrameLayout, apps: A2uiApps) {
        val density = act.resources.displayMetrics.density
        fun dp(v: Float) = (v * density).roundToInt()

        val folders = AppOverrides.folders(act)
        val menu = GlassMenu(act, root, dp(320f))
        menu.addTitle("App Folders (${folders.size})")
        for (folder in folders) {
            val count = folder.packages.count { p -> apps.allApps.any { it.pkg == p } }
            menu.addRow(R.drawable.ic_star, "${folder.name} ($count)", -1) {
                showFolderContents(act, root, apps, folder)
            }
        }
        menu.addSeparator()
        menu.addRow(R.drawable.ic_add, "New folder (Streaming)", -1) {
            val top = apps.favouriteApps.take(4).map { it.pkg }
            AppOverrides.saveFolder(act, AppOverrides.Folder("folder_${System.currentTimeMillis()}", "Streaming", top))
            Toast.makeText(act, "Folder created with ${top.size} ${if (top.size == 1) "app" else "apps"}", Toast.LENGTH_SHORT).show()
        }
        menu.showAbove(root)
    }

    private fun showFolderContents(act: Activity, root: FrameLayout, apps: A2uiApps, folder: AppOverrides.Folder) {
        val density = act.resources.displayMetrics.density
        val menu = GlassMenu(act, root, (300 * density).roundToInt())
        menu.addTitle(folder.name)
        val byPkg = apps.allApps.associateBy { it.pkg }
        for (pkg in folder.packages) {
            val item = byPkg[pkg] ?: continue
            menu.addRow(R.drawable.ic_livetv, item.label, -1) { apps.launch(item) }
        }
        menu.addSeparator()
        menu.addRow(R.drawable.ic_star_off, "Delete folder", -1) {
            AppOverrides.deleteFolder(act, folder.id)
            Toast.makeText(act, "Deleted ${folder.name}", Toast.LENGTH_SHORT).show()
        }
        menu.showAbove(root)
    }

    /** Interactive Lift-to-Move mode for a dock favourite: Left/Right slides live, OK saves, Back reverts. */
    fun startLiftMove(act: Activity, root: FrameLayout, apps: A2uiApps, item: A2uiApps.AppItem, onMoved: (String) -> Unit) {
        val original = apps.favourites.all()
        val density = act.resources.displayMetrics.density
        fun dp(v: Float) = (v * density).roundToInt()

        val banner = TextView(act).apply {
            text = "Moving ${item.label}  \u00B7  \u25C0 / \u25B6 slide  \u00B7  OK save  \u00B7  Back revert"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setPadding(dp(20f), dp(12f), dp(20f), dp(12f))
            background = GradientDrawable().apply {
                cornerRadius = dp(20f).toFloat()
                setColor(0xE6101622.toInt())
                setStroke(dp(1.5f), 0xFF38BDF8.toInt())
            }
            isFocusable = true
            isFocusableInTouchMode = true
        }
        val lp = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply {
            topMargin = dp(28f)
        }
        var closed = false
        lateinit var backCloser: () -> Boolean
        fun finishMove(revert: Boolean) {
            if (closed) return
            closed = true
            backClosers.remove(backCloser)
            if (revert) {
                Config.prefs(act).edit().putString(Favourites.KEY, original.joinToString(",")).commit()
                apps.favourites.reload()
            }
            root.removeView(banner)
            unblockHome()
            onMoved(item.key)
        }
        backCloser = { finishMove(revert = true); true }
        banner.setOnKeyListener { _, code, e ->
            if (e.action != KeyEvent.ACTION_DOWN) return@setOnKeyListener false
            when (code) {
                KeyEvent.KEYCODE_DPAD_LEFT -> {
                    apps.favourites.move(item.pkg, -1, apps.favouriteApps.map { it.pkg })
                    onMoved(item.key)
                    banner.post { banner.requestFocus() }
                    true
                }
                KeyEvent.KEYCODE_DPAD_RIGHT -> {
                    apps.favourites.move(item.pkg, 1, apps.favouriteApps.map { it.pkg })
                    onMoved(item.key)
                    banner.post { banner.requestFocus() }
                    true
                }
                KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN -> true
                KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                    finishMove(revert = false); true
                }
                KeyEvent.KEYCODE_BACK -> {
                    finishMove(revert = true); true
                }
                else -> false
            }
        }
        blockHome()
        backClosers.add(backCloser)
        root.addView(banner, lp)
        banner.post { banner.requestFocus() }
    }
}

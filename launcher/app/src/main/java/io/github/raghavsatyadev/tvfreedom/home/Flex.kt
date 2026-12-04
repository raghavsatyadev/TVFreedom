// Adapted from 0xRampey/material-tv-launcher (Apache-2.0); see launcher/NOTICE.
package io.github.raghavsatyadev.tvfreedom.home

import android.content.Context
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.text.format.DateFormat
import android.util.SparseArray
import android.widget.TextView
import java.util.Calendar
import java.util.Date

/**
 * Font manager using Google Sans Flex (`res/font/gflex_variable.ttf`) + static weight cache
 * so Android TV renders crisp M3 Expressive typography with zero per-frame allocations.
 */
object Flex {

    private const val TICK_MS = 15_000L
    private val cache = SparseArray<Typeface>(4)
    private var initialized = false

    const val LIGHT = 300
    const val REGULAR = 400
    const val MEDIUM = 500
    const val SEMIBOLD = 650

    /** Snap any requested CSS weight to one of our 4 pre-built static weights. */
    private fun bucket(weight: Int): Int = when {
        weight <= 340 -> LIGHT
        weight <= 450 -> REGULAR
        weight <= 580 -> MEDIUM
        else -> SEMIBOLD
    }

    /** Load and return a cached static Typeface for [weight]. Never calls fontVariationSettings per-frame. */
    fun typeface(ctx: Context, weight: Int): Typeface {
        val w = bucket(weight)
        cache.get(w)?.let { return it }
        if (!initialized) {
            initialized = true
            val app = ctx.applicationContext
            val base = try {
                app.resources.getFont(R.font.gflex_variable)
            } catch (_: Exception) {
                Typeface.SANS_SERIF
            }
            for (target in intArrayOf(LIGHT, REGULAR, MEDIUM, SEMIBOLD)) {
                val tf = if (android.os.Build.VERSION.SDK_INT >= 28) {
                    Typeface.create(base, target, false)
                } else {
                    when (target) {
                        LIGHT -> Typeface.create("sans-serif-light", Typeface.NORMAL)
                        MEDIUM -> Typeface.create("sans-serif-medium", Typeface.NORMAL)
                        SEMIBOLD -> Typeface.create(base, Typeface.BOLD)
                        else -> base
                    }
                }
                cache.put(target, tf)
            }
        }
        return cache.get(w) ?: Typeface.SANS_SERIF
    }

    /** Apply cached Google Sans Flex weight to [view] with safe padding so glyphs never clip. */
    fun use(view: TextView, weight: Int) {
        view.typeface = typeface(view.context, weight)
        view.includeFontPadding = true
    }

    /** Switch [view] to the nearest cached static weight (no native font cloning). */
    fun weight(view: TextView, weight: Int) {
        val tf = typeface(view.context, weight)
        if (view.typeface !== tf) view.typeface = tf
    }

    /** Time-of-day clock weight bucket: light at night, regular/medium in daytime. */
    fun clockWeight(): Int {
        val h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return when {
            h in 8..18 -> REGULAR
            else -> LIGHT
        }
    }

    /** Lightweight GPU-only focus settle (zero font allocations). */
    fun settle(name: TextView) {
        name.animate().cancel()
        name.scaleX = 0.96f
        name.scaleY = 0.96f
        name.animate().scaleX(1f).scaleY(1f)
            .setInterpolator(Motion.DEFAULT_EFFECTS)
            .setDuration(Motion.FAST_EFFECTS_MS)
            .start()
    }

    /** Lightweight live clock view ticker: cross-fades cleanly on minute boundary with zero native allocations. */
    class Clock(
        private val view: TextView,
        private val stacked: Boolean = false,
        private val weightOverride: Int = 0,
    ) {
        private val density = view.resources.displayMetrics.density
        private val handler = Handler(Looper.getMainLooper())
        private val tick = Runnable { tick() }

        init {
            use(view, if (weightOverride > 0) weightOverride else clockWeight())
            view.fontFeatureSettings = "tnum"
        }

        fun start() {
            handler.removeCallbacks(tick)
            tick()
        }

        fun stop() {
            handler.removeCallbacks(tick)
        }

        private fun formatTime(): String {
            val is24 = DateFormat.is24HourFormat(view.context)
            val pattern = when {
                stacked && is24 -> "HH\nmm"
                stacked -> "h\nmm"
                is24 -> "HH:mm"
                else -> "h:mm"
            }
            return DateFormat.format(pattern, Date()).toString()
        }

        private fun tick() {
            val time = formatTime()
            if (view.text.isEmpty()) {
                view.text = time
                if (weightOverride == 0) weight(view, clockWeight())
            } else if (!time.contentEquals(view.text)) {
                change(time)
            }
            handler.postDelayed(tick, TICK_MS)
        }

        private fun change(time: String) {
            view.animate().alpha(0f).translationY(-4 * density)
                .setInterpolator(Motion.FAST_EFFECTS).setDuration(Motion.FAST_EFFECTS_MS)
                .withEndAction {
                    view.text = time
                    if (weightOverride == 0) weight(view, clockWeight())
                    view.translationY = 6 * density
                    view.animate().alpha(1f).translationY(0f)
                        .setInterpolator(Motion.DEFAULT_SPATIAL)
                        .setDuration(Motion.DEFAULT_SPATIAL_MS)
                        .start()
                }.start()
        }
    }
}

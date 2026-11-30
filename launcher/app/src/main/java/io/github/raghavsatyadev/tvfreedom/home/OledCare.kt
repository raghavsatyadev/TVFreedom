package io.github.raghavsatyadev.tvfreedom.home

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import java.util.Calendar
import kotlin.math.cos
import kotlin.math.sin

/**
 * Opt-in OLED Burn-In Care suite:
 * - Micro Pixel-Shift Orbit on foreground HUD layer only (±6 px H / ±4 px V every 2 min, smooth 2s animation)
 * - Zero-layer Idle Dim & Night Shade (23:00-06:00) using a solid `0x38000000` overlay view
 */
class OledCare(
    private val ctx: Context,
    private val root: FrameLayout,
    private val hudLayer: View,
) {
    private val handler = Handler(Looper.getMainLooper())
    private val dimOverlay = View(ctx).apply {
        setBackgroundColor(0x38000000)
        visibility = View.GONE
        isClickable = false
        isFocusable = false
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
    }
    private var step = 0
    private var running = false

    private val shiftTick = object : Runnable {
        override fun run() {
            if (!running) return
            step = (step + 1) % 16
            val angle = step * (Math.PI * 2.0 / 16.0)
            val tx = (sin(angle) * 6.0).toFloat()
            val ty = (cos(angle * 2.0) * 4.0).toFloat()
            hudLayer.animate().translationX(tx).translationY(ty).setDuration(2_000L).start()
            updateNightShade()
            handler.postDelayed(this, SHIFT_INTERVAL_MS)
        }
    }

    private val idleDimTick = Runnable {
        if (running && Config.oledCare(ctx)) {
            dimOverlay.visibility = View.VISIBLE
        }
    }

    init {
        root.addView(
            dimOverlay,
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT),
        )
    }

    fun start() {
        if (!Config.oledCare(ctx)) {
            stop()
            return
        }
        running = true
        updateNightShade()
        scheduleIdleDim()
        handler.removeCallbacks(shiftTick)
        handler.postDelayed(shiftTick, SHIFT_INTERVAL_MS)
    }

    fun stop() {
        running = false
        handler.removeCallbacks(shiftTick)
        handler.removeCallbacks(idleDimTick)
        hudLayer.animate().cancel()
        hudLayer.translationX = 0f
        hudLayer.translationY = 0f
        dimOverlay.visibility = View.GONE
    }

    /** Called on any remote key press to wake from idle dim and reset the 3-minute timer. */
    fun onUserActivity() {
        if (!running) return
        if (!isNightHours()) dimOverlay.visibility = View.GONE
        scheduleIdleDim()
    }

    private fun scheduleIdleDim() {
        handler.removeCallbacks(idleDimTick)
        handler.postDelayed(idleDimTick, IDLE_DIM_MS)
    }

    private fun updateNightShade() {
        if (isNightHours()) dimOverlay.visibility = View.VISIBLE
    }

    private fun isNightHours(): Boolean {
        val hr = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return hr >= 23 || hr < 6
    }

    companion object {
        private const val SHIFT_INTERVAL_MS = 120_000L // 2 minutes
        private const val IDLE_DIM_MS = 180_000L       // 3 minutes
    }
}

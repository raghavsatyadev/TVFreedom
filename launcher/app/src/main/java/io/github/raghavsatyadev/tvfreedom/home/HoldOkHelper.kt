package io.github.raghavsatyadev.tvfreedom.home

import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.View

/**
 * Hybrid timer + repeat Hold-OK detector for budget IR remotes that never emit `repeatCount > 0`.
 * Starts a 550 ms timer on `KEY_DOWN` (`repeatCount == 0`) and fires the long-press action on `KEY_UP`
 * so the subsequent `KEY_UP` never bleeds into the newly opened menu dialog.
 */
class HoldOkHelper(
    private val view: View,
    private val onLongOk: (View) -> Unit,
) {
    private val handler = Handler(Looper.getMainLooper())
    private var armed = false
    private var triggered = false

    private val timer = Runnable {
        if (armed) {
            triggered = true
        }
    }

    fun onKey(keyCode: Int, event: KeyEvent): Boolean {
        if (keyCode != KeyEvent.KEYCODE_DPAD_CENTER && keyCode != KeyEvent.KEYCODE_ENTER) return false
        return when (event.action) {
            KeyEvent.ACTION_DOWN -> {
                if (event.repeatCount == 0) {
                    armed = true
                    triggered = false
                    handler.removeCallbacks(timer)
                    handler.postDelayed(timer, HOLD_MS)
                } else {
                    triggered = true
                }
                false
            }
            KeyEvent.ACTION_UP -> {
                handler.removeCallbacks(timer)
                val fire = triggered
                armed = false
                triggered = false
                if (fire) {
                    onLongOk(view)
                    true
                } else false
            }
            else -> false
        }
    }

    companion object {
        private const val HOLD_MS = 550L
    }
}

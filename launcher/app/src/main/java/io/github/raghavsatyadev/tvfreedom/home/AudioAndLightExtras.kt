package io.github.raghavsatyadev.tvfreedom.home

import android.content.Context
import android.media.audiofx.DynamicsProcessing
import android.os.Build
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

/**
 * Optional P3 audio & ambient lighting extras (all strictly opt-in, zero background daemon):
 * - Global `DynamicsProcessing` Night Voice-Lift EQ & Digital S/PDIF output attenuation (API 28+, session 0)
 * - Optional Philips WiZ local LAN UDP (port 38899) gentle ambient color sync (only when user configures bulb IP)
 */
object AudioAndLightExtras {

    private var dpFx: DynamicsProcessing? = null

    /** Apply Night Voice-Lift EQ (boosts 1k-4kHz dialogue, trims sub-bass rumble) or flat/off on session 0. */
    fun setNightVoiceLift(ctx: Context, enabled: Boolean): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
        return try {
            dpFx?.release()
            dpFx = null
            if (!enabled) return true
            val cfg = DynamicsProcessing.Config.Builder(
                DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                2,
                true, 5,
                false, 0,
                false, 0,
                true,
            ).build()
            val fx = DynamicsProcessing(0, 0, cfg)
            // 5-band Night Voice-Lift: attenuate bass rumble, lift vocal clarity 1k-4kHz.
            val gains = floatArrayOf(-5f, -2f, +3.5f, +4.0f, -1f)
            val freqs = floatArrayOf(120f, 350f, 1200f, 3200f, 8000f)
            for (i in gains.indices) {
                fx.setPreEqBandAllChannelsTo(i, DynamicsProcessing.EqBand(true, freqs[i], gains[i]))
            }
            fx.enabled = true
            dpFx = fx
            true
        } catch (_: Throwable) {
            false
        }
    }

    /** Digital S/PDIF mix attenuation in dB (0f..-30f) for fixed-volume optical-out TVs (API 28+). */
    fun setDigitalGainDb(gainDb: Float): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
        return try {
            val fx = dpFx ?: run {
                val cfg = DynamicsProcessing.Config.Builder(
                    DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION, 2,
                    false, 0, false, 0, false, 0, false,
                ).build()
                DynamicsProcessing(0, 0, cfg).also { dpFx = it }
            }
            fx.setInputGainAllChannelsTo(gainDb.coerceIn(-30f, 0f))
            fx.enabled = gainDb < -0.1f
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun release() {
        runCatching { dpFx?.release() }
        dpFx = null
    }

    /**
     * Send a single non-blocking local UDP color packet to a user-configured Philips WiZ bulb on port 38899.
     * Never turns on off bulbs unless the user explicitly triggers a scene.
     */
    fun sendWizAmbientRgb(bulbIp: String, r: Int, g: Int, b: Int, dimming: Int = 35) {
        if (bulbIp.isBlank()) return
        Thread({
            try {
                val payload = """{"method":"setPilot","params":{"r":${r.coerceIn(0, 255)},"g":${g.coerceIn(0, 255)},"b":${b.coerceIn(0, 255)},"dimming":${dimming.coerceIn(10, 100)}}}"""
                    .toByteArray(Charsets.UTF_8)
                DatagramSocket().use { sock ->
                    val pkt = DatagramPacket(payload, payload.size, InetAddress.getByName(bulbIp.trim()), 38899)
                    sock.send(pkt)
                }
            } catch (_: Throwable) {
            }
        }, "tvf-wiz").start()
    }
}

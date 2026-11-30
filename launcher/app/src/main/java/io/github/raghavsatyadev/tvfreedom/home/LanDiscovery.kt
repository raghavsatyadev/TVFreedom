package io.github.raghavsatyadev.tvfreedom.home

import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.security.MessageDigest

/**
 * Hashed-ID UDP Broadcast Beacon so the TVFreedom phone app can automatically rediscover
 * this TV after router DHCP IP changes without exposing raw device identifiers on the LAN.
 */
object LanDiscovery {

    private const val PORT = 53547

    /** Send a single lightweight UDP beacon containing truncated SHA-256 of the TV's model/id. */
    fun announceOnce(tvTag: String) {
        if (tvTag.isBlank()) return
        Thread({
            try {
                val hash = MessageDigest.getInstance("SHA-256")
                    .digest(tvTag.toByteArray(Charsets.UTF_8))
                    .take(8)
                    .joinToString("") { "%02x".format(it) }
                val payload = "TVF1:$hash".toByteArray(Charsets.UTF_8)
                DatagramSocket().use { sock ->
                    sock.broadcast = true
                    val pkt = DatagramPacket(payload, payload.size, InetAddress.getByName("255.255.255.255"), PORT)
                    sock.send(pkt)
                }
            } catch (_: Throwable) {
            }
        }, "tvf-udp").start()
    }
}

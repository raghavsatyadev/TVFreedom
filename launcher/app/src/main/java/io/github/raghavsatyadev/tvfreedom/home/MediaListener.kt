// Ported from 0xRampey/material-tv-launcher (Apache-2.0); see launcher/NOTICE.
package io.github.raghavsatyadev.tvfreedom.home

import android.service.notification.NotificationListenerService

/**
 * Exists only so Android lets the home screen see which app is playing media (for the Now Playing card).
 * Calls `requestUnbind()` immediately on connect so Android stops delivering personal notifications while
 * keeping `MediaSessionManager` access active.
 */
class MediaListener : NotificationListenerService() {
    override fun onListenerConnected() {
        super.onListenerConnected()
        try {
            requestUnbind()
        } catch (_: Exception) {
        }
    }
}

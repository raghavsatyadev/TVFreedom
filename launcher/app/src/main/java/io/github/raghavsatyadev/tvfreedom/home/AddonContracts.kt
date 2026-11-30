package io.github.raghavsatyadev.tvfreedom.home

import android.content.Context
import android.net.Uri

/**
 * Documented zero-permission read-only ContentProvider contracts for optional external add-ons:
 * - Weather add-on (`content://io.github.raghavsatyadev.tvfreedom.weather/now`)
 * - Poster/Wallpaper add-on (`content://io.github.raghavsatyadev.tvfreedom.posters/daily`)
 * - Self-hosted local media add-on (`content://io.github.raghavsatyadev.tvfreedom.media/continue`)
 *
 * Lets TVFreedom Home run in strictly-offline mode (`Config.offlineOnly`) while still displaying
 * rich weather or artwork supplied by user-installed add-ons.
 */
object AddonContracts {

    val WEATHER_NOW_URI: Uri = Uri.parse("content://io.github.raghavsatyadev.tvfreedom.weather/now")
    val POSTER_DAILY_URI: Uri = Uri.parse("content://io.github.raghavsatyadev.tvfreedom.posters/daily")
    val MEDIA_CONTINUE_URI: Uri = Uri.parse("content://io.github.raghavsatyadev.tvfreedom.media/continue")

    /** Query an optional Weather ContentProvider add-on for a single-line headline (e.g. "28° · Clear · City"). */
    fun queryWeatherHeadline(ctx: Context): String? = try {
        ctx.contentResolver.query(WEATHER_NOW_URI, arrayOf("headline"), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0)?.trim()?.ifEmpty { null } else null
        }
    } catch (_: Throwable) {
        null
    }
}

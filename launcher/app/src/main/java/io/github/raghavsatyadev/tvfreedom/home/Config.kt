package io.github.raghavsatyadev.tvfreedom.home

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Color

/**
 * Settings that the TVFreedom phone app (or adb) can change at runtime through [ConfigReceiver].
 * Each one falls back to the value built into the APK (res/values and local.properties) until it is set.
 */
object Config {

    const val PREFS = "home"
    const val COLUMNS = "columns"
    const val PLACE = "weather_place"
    const val LATITUDE = "weather_latitude"
    const val LONGITUDE = "weather_longitude"
    const val CALENDARS = "dream_calendars"
    const val BRAND_COLOR = "brand_color"
    const val TRUE_BLACK = "true_black"
    const val CONTINUE_WATCHING = "continue_watching"
    const val CAST_KEEP_ALIVE = "cast_keep_alive"
    const val OLED_CARE = "oled_care"
    const val DREAM_MODE = "dream_mode"
    const val ICAL_URL = "ical_url"
    const val OFFLINE_ONLY = "offline_only"

    private const val BLACK = 0xFF000000.toInt()

    fun columns(ctx: Context): Int =
        maxOf(1, prefs(ctx).getInt(COLUMNS, ctx.resources.getInteger(R.integer.columns)))

    fun place(ctx: Context): String = get(ctx, PLACE, R.string.weather_place)

    fun latitude(ctx: Context): String = get(ctx, LATITUDE, R.string.weather_latitude)

    fun longitude(ctx: Context): String = get(ctx, LONGITUDE, R.string.weather_longitude)

    /** Calendar display names separated by |. */
    fun calendars(ctx: Context): String = get(ctx, CALENDARS, R.string.dream_calendars)

    /** The home screen's background: the company colour as #RRGGBB, or black when none is set (or it doesn't parse). */
    fun brandColor(ctx: Context): Int {
        val v = prefs(ctx).getString(BRAND_COLOR, "").orEmpty()
        return try {
            if (v.isEmpty()) BLACK else BLACK or Color.parseColor(v)
        } catch (e: IllegalArgumentException) {
            BLACK
        }
    }

    /** A pure black background, for OLED TVs: "1" is on, anything else off. */
    fun trueBlack(ctx: Context): Boolean = prefs(ctx).getString(TRUE_BLACK, "") == "1"

    /** A row of what the user was watching (Android TV's Watch Next list): "1" is on, anything else off. */
    fun continueWatching(ctx: Context): Boolean = prefs(ctx).getString(CONTINUE_WATCHING, "") == "1"

    /** Android 14+ Chromecast keep-alive binding (default ON). Set to "0" to opt out. */
    fun castKeepAlive(ctx: Context): Boolean = prefs(ctx).getString(CAST_KEEP_ALIVE, "1") != "0"

    /** Opt-in OLED burn-in care (micro pixel-shift orbit + idle dim + night shade). */
    fun oledCare(ctx: Context): Boolean = prefs(ctx).getString(OLED_CARE, "") == "1" || trueBlack(ctx)

    /** ClockDream mode: classic | dots24 | museum | splitflap. */
    fun dreamMode(ctx: Context): String = prefs(ctx).getString(DREAM_MODE, "classic").orEmpty().ifEmpty { "classic" }

    /** Optional sign-in-free `.ics` iCal calendar URL for ClockDream events. */
    fun icalUrl(ctx: Context): String = prefs(ctx).getString(ICAL_URL, "").orEmpty().trim()

    /** Strictly offline mode: disables all outbound HTTP calls in ClockDream (uses ContentProvider add-ons or cache). */
    fun offlineOnly(ctx: Context): Boolean = prefs(ctx).getString(OFFLINE_ONLY, "") == "1"

    fun prefs(ctx: Context): SharedPreferences = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun get(ctx: Context, key: String, fallback: Int): String =
        prefs(ctx).getString(key, null) ?: ctx.getString(fallback)
}

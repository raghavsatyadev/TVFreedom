package io.github.raghavsatyadev.tvfreedom.home

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import java.net.URLEncoder

/**
 * Takes settings from adb, so the TVFreedom phone app can set up the home screen without rebuilding the APK.
 * Only extras that are present and valid are changed; an empty string clears a setting back to "none".
 * The result data is "ok " (or "error commit_failed ") followed by every setting now in effect as a URL query.
 * The manifest guards it with android.permission.DUMP, which the adb shell holds and normal apps can't get.
 */
class ConfigReceiver : BroadcastReceiver() {

    override fun onReceive(ctx: Context, intent: Intent) {
        val e = Config.prefs(ctx).edit()
        val changed = StringBuilder()
        val rejected = mutableListOf<String>()
        for (key in STRINGS) {
            val raw = intent.getStringExtra(key) ?: continue
            val v = raw.trim()
            if (!isValid(key, v)) {
                rejected += key
                continue
            }
            e.putString(key, v)
            changed.append(' ').append(key)
        }
        val columns = intent.getIntExtra(Config.COLUMNS, 0)
        if (columns > 0) {
            e.putInt(Config.COLUMNS, columns.coerceIn(1, 7))
            changed.append(' ').append(Config.COLUMNS)
        }
        val committed = e.commit()
        if (changed.isNotEmpty()) Log.i("tvfreedom", "config:$changed")
        if (rejected.isNotEmpty()) Log.w("tvfreedom", "config rejected: ${rejected.joinToString(",")}")
        val suffix = if (rejected.isEmpty()) "" else "&rejected=" + enc(rejected.joinToString(","))
        resultData = (if (committed) "ok " else "error commit_failed ") + current(ctx) + suffix
    }

    private companion object {
        val HEX_RX = Regex("^#[0-9A-Fa-f]{6}$")
        val BOOL_VALUES = setOf("", "0", "1", "true", "false")
        val DREAM_MODES = setOf("", "classic", "dots24", "museum", "splitflap")
        val SHAPES = setOf("", "circle", "square", "flower", "squircle", "rounded", "sharp", "mixed")
        val NAMES = setOf("", "always", "focus", "off")
        val LAYOUTS = setOf("", "wall", "banner", "dock", "rail", "vrail", "list")
        val CLOCKS = setOf("", "big", "analog", "editorial", "stacked", "splitflap", "compact")
        val BACKGROUNDS = setOf(
            "", "glow", "plain", "aurora", "aurora_live", "spotlight", "mesh", "horizon",
            "cinema", "sunset", "ocean", "forest", "graphite", "grid", "bicolor", "halo",
            "minimal", "oled", "wallpaper",
        )

        val STRINGS = arrayOf(
            Favourites.KEY, Config.PLACE, Config.LATITUDE, Config.LONGITUDE, Config.CALENDARS, Config.BRAND_COLOR,
            Config.TRUE_BLACK, Config.CONTINUE_WATCHING, Config.CAST_KEEP_ALIVE, Config.OLED_CARE,
            Config.DREAM_MODE, Config.ICAL_URL, Config.OFFLINE_ONLY, Look.SHAPE, Look.NAMES, Look.ACCENT,
            Look.LAYOUT, Look.CLOCK, Look.BACKGROUND,
        )

        fun isValid(key: String, v: String): Boolean = when (key) {
            Config.BRAND_COLOR, Look.ACCENT -> v.isEmpty() || HEX_RX.matches(v)
            Config.LATITUDE -> v.isEmpty() || (v.toDoubleOrNull()?.let { it in -90.0..90.0 } == true)
            Config.LONGITUDE -> v.isEmpty() || (v.toDoubleOrNull()?.let { it in -180.0..180.0 } == true)
            Config.TRUE_BLACK, Config.CONTINUE_WATCHING, Config.CAST_KEEP_ALIVE, Config.OLED_CARE, Config.OFFLINE_ONLY ->
                v.lowercase() in BOOL_VALUES
            Config.DREAM_MODE -> v.lowercase() in DREAM_MODES
            Look.SHAPE -> v.lowercase() in SHAPES
            Look.NAMES -> v.lowercase() in NAMES
            Look.LAYOUT -> v.lowercase() in LAYOUTS
            Look.CLOCK -> v.lowercase() in CLOCKS
            Look.BACKGROUND -> v.lowercase() in BACKGROUNDS
            else -> true
        }

        fun current(ctx: Context): String =
            "favourites=" + enc(Favourites(ctx).all().joinToString(",")) +
                "&columns=" + Config.columns(ctx) +
                "&" + Config.PLACE + "=" + enc(Config.place(ctx)) +
                "&" + Config.LATITUDE + "=" + enc(Config.latitude(ctx)) +
                "&" + Config.LONGITUDE + "=" + enc(Config.longitude(ctx)) +
                "&" + Config.CALENDARS + "=" + enc(Config.calendars(ctx)) +
                "&" + Config.BRAND_COLOR + "=" + enc(Config.prefs(ctx).getString(Config.BRAND_COLOR, "").orEmpty()) +
                "&" + Config.TRUE_BLACK + "=" + (if (Config.trueBlack(ctx)) "1" else "") +
                "&" + Config.CONTINUE_WATCHING + "=" + (if (Config.continueWatching(ctx)) "1" else "") +
                Look.report(ctx) +
                "&logo=" + LogoProvider.file(ctx).length() +
                "&a2ui=" + LogoProvider.a2uiFile(ctx).length() +
                "&wallpaper=" + LogoProvider.wallpaperFile(ctx).length()

        fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")
    }
}

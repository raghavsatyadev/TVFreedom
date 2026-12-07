package io.github.raghavsatyadev.tvfreedom.home

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Color
import android.os.UserManager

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

    /**
     * The settings file, in device-protected storage so the launcher can read it during Direct Boot
     * (before the user unlocks), where credential-encrypted SharedPreferences throw IllegalStateException.
     * Favourites and every other setting go through here.
     */
    fun prefs(ctx: Context): SharedPreferences =
        deviceStorage(ctx).getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Persisted in the device-protected file once the old credential-encrypted one has been dealt with. */
    private const val DE_MIGRATED = "_de_migrated"

    @Volatile
    private var migrated = false

    /** One device-protected context for the whole process, so prefs() doesn't build a new ContextImpl each call. */
    @Volatile
    private var deviceCtx: Context? = null

    /** API 24+ (minSdk is 26). Moves the old credential-encrypted file over once the user is unlocked. */
    private fun deviceStorage(ctx: Context): Context {
        val app = ctx.applicationContext ?: ctx
        val device = deviceCtx ?: synchronized(this) {
            deviceCtx ?: (if (app.isDeviceProtectedStorage) app else app.createDeviceProtectedStorageContext())
                .also { deviceCtx = it }
        }
        if (!migrated) migrateOnceUnlocked(app, device)
        return device
    }

    /**
     * Settings saved before this change live in credential-encrypted (CE) storage, which can only be read
     * after unlock. Until then the defaults show; the first call after unlock folds the CE file into the
     * device-protected (DE) one and persists [DE_MIGRATED], so later cold starts skip all of this. Anything
     * written to DE during Direct Boot wins: CE is only moved wholesale when DE has no keys yet, otherwise
     * just the keys DE lacks are copied over. Never throws: a failure leaves things as they are and retries.
     */
    private fun migrateOnceUnlocked(app: Context, device: Context) {
        // DE is readable during Direct Boot, so an already-migrated device skips the unlock lookup too.
        val done = runCatching {
            device.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(DE_MIGRATED, false)
        }.getOrDefault(false)
        if (done) {
            migrated = true
            return
        }
        val unlocked = runCatching {
            app.getSystemService(UserManager::class.java)?.isUserUnlocked == true
        }.getOrDefault(false)
        if (!unlocked) return
        synchronized(this) {
            if (migrated) return
            migrated = runCatching { migrate(app, device) }.getOrDefault(false)
        }
    }

    private fun migrate(app: Context, device: Context): Boolean {
        val de = device.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (de.getBoolean(DE_MIGRATED, false)) return true
        // Only a credential-encrypted context can see the old file; never mark DE migrated without checking it.
        if (app.isDeviceProtectedStorage) return false
        if (de.all.keys.none { it != DE_MIGRATED }) {
            // Fresh DE file: a plain move (a no-op when there is no CE file).
            if (!device.moveSharedPreferencesFrom(app, PREFS)) return false
        } else {
            // Direct Boot already wrote settings or favourites to DE: keep them, fill only what's missing.
            val ce = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).all
            if (ce.isNotEmpty()) {
                val e = de.edit()
                for ((key, value) in ce) if (!de.contains(key)) e.putAny(key, value)
                if (!e.commit()) return false
            }
            app.deleteSharedPreferences(PREFS)
        }
        // Re-fetch: a successful move evicts the cached DE instance so it reloads the moved file.
        return device.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(DE_MIGRATED, true).commit()
    }

    private fun SharedPreferences.Editor.putAny(key: String, value: Any?): SharedPreferences.Editor = when (value) {
        is String -> putString(key, value)
        is Int -> putInt(key, value)
        is Long -> putLong(key, value)
        is Float -> putFloat(key, value)
        is Boolean -> putBoolean(key, value)
        is Set<*> -> putStringSet(key, value.filterIsInstance<String>().toSet())
        else -> this
    }

    private fun get(ctx: Context, key: String, fallback: Int): String =
        prefs(ctx).getString(key, null) ?: ctx.getString(fallback)
}

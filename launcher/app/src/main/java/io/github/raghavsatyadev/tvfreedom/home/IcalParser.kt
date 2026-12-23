package io.github.raghavsatyadev.tvfreedom.home

import android.content.Context
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * Sign-in-free `.ics` iCal calendar URL parser + offline cache for ClockDream.
 * Lets users display holidays and family events on ClockDream without signing a Google Account into the TV.
 */
object IcalParser {

    private const val CACHE_FILE = "ical_cache.ics"
    private const val MAX_AGE_MS = 6L * 60 * 60 * 1000 // 6 hours
    private const val AHEAD_MS = 60L * 24 * 60 * 60 * 1000L

    fun upcomingEvents(ctx: Context, url: String, max: Int = 3): List<String> {
        if (url.isBlank() || (!url.startsWith("https://") && !url.startsWith("http://"))) return emptyList()
        val text = fetchOrCache(ctx, url) ?: return emptyList()
        return parseUpcoming(text, System.currentTimeMillis(), max)
    }

    private fun cacheFileFor(ctx: Context, url: String): File {
        val hash = MessageDigest.getInstance("SHA-256").digest(url.toByteArray(Charsets.UTF_8))
            .take(8).joinToString("") { "%02x".format(it) }
        return File(ctx.cacheDir, "ical_cache_$hash.ics")
    }

    private fun fetchOrCache(ctx: Context, url: String): String? {
        val cache = cacheFileFor(ctx, url)
        val now = System.currentTimeMillis()
        if (cache.isFile && now - cache.lastModified() < MAX_AGE_MS) {
            return runCatching { cache.readText() }.getOrNull()
        }
        var conn: HttpURLConnection? = null
        return try {
            conn = URL(url).openConnection() as HttpURLConnection
            conn.connectTimeout = 10_000
            conn.readTimeout = 10_000
            if (conn.responseCode == 200) {
                val body = conn.inputStream.use { it.readBytes().toString(Charsets.UTF_8) }
                runCatching { cache.writeText(body) }
                body
            } else {
                if (cache.isFile) runCatching { cache.readText() }.getOrNull() else null
            }
        } catch (_: Exception) {
            if (cache.isFile) runCatching { cache.readText() }.getOrNull() else null
        } finally {
            conn?.disconnect()
        }
    }

    fun parseUpcoming(ics: String, nowMs: Long, max: Int = 3): List<String> {
        val unfolded = ics.replace("\r\n ", "").replace("\r\n\t", "").replace("\n ", "").replace("\n\t", "")
        val events = ArrayList<Pair<Long, String>>()
        var inEvent = false
        var summary = ""
        var dtStart = ""
        for (rawLine in unfolded.lines()) {
            val line = rawLine.trim()
            when {
                line == "BEGIN:VEVENT" -> { inEvent = true; summary = ""; dtStart = "" }
                line == "END:VEVENT" -> {
                    if (inEvent && summary.isNotEmpty() && dtStart.isNotEmpty()) {
                        val ms = parseDate(dtStart)
                        if (ms != null && ms >= nowMs - 86_400_000L && ms <= nowMs + AHEAD_MS) {
                            val fmt = SimpleDateFormat("EEE d MMM", Locale.getDefault())
                            events += ms to "$summary  \u00B7  ${fmt.format(ms)}"
                        }
                    }
                    inEvent = false
                }
                inEvent && (line.startsWith("SUMMARY:") || line.startsWith("SUMMARY;")) ->
                    summary = line.substringAfter(':').replace("\\,", ",").trim()
                inEvent && line.startsWith("DTSTART") -> dtStart = line.substringAfter(':').trim()
            }
        }
        return events.sortedBy { it.first }.map { it.second }.distinct().take(max)
    }

    private fun parseDate(raw: String): Long? {
        val clean = raw.trim()
        val formats = listOf(
            "yyyyMMdd'T'HHmmss'Z'" to TimeZone.getTimeZone("UTC"),
            "yyyyMMdd'T'HHmmss" to TimeZone.getDefault(),
            "yyyyMMdd" to TimeZone.getDefault(),
        )
        for ((pat, tz) in formats) {
            try {
                val df = SimpleDateFormat(pat, Locale.US).apply { timeZone = tz; isLenient = false }
                val d = df.parse(clean)
                if (d != null) return d.time
            } catch (_: Exception) {
            }
        }
        return null
    }
}

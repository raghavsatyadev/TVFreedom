package io.github.raghavsatyadev.tvfreedom.home

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Lightweight 7-day Watch Next JSON snapshot + MediaSession playback history cache.
 * - Keeps Continue Watching resilient when `TvProvider` throws or CDN URLs expire.
 * - Captures recent titles from apps (like YouTube) that don't publish to Android TV Watch Next.
 */
object MediaHistory {

    data class Entry(
        val pkg: String,
        val title: String,
        val subtitle: String,
        val art: String?,
        val intentUri: String?,
        val progress: Float,
        val timestampMs: Long,
    )

    private const val WATCH_NEXT_FILE = "watch_next_snapshot.json"
    private const val SESSION_HISTORY_FILE = "media_session_history.json"
    private const val MAX_AGE_MS = 7L * 24 * 60 * 60 * 1000 // 7 days
    private const val MAX_ITEMS = 12

    fun saveWatchNextSnapshot(ctx: Context, items: List<Entry>) {
        writeEntries(File(ctx.cacheDir, WATCH_NEXT_FILE), items.take(MAX_ITEMS))
    }

    fun loadWatchNextSnapshot(ctx: Context): List<Entry> =
        readEntries(File(ctx.cacheDir, WATCH_NEXT_FILE))

    fun recordSession(ctx: Context, pkg: String, title: String, artist: String) {
        if (pkg.isBlank() || title.isBlank()) return
        val file = File(ctx.cacheDir, SESSION_HISTORY_FILE)
        val cur = readEntries(file).filterNot { it.pkg == pkg && it.title.equals(title, ignoreCase = true) }
        val next = listOf(Entry(pkg, title, artist, null, null, 0f, System.currentTimeMillis())) + cur
        writeEntries(file, next.take(MAX_ITEMS))
    }

    fun loadSessionHistory(ctx: Context): List<Entry> =
        readEntries(File(ctx.cacheDir, SESSION_HISTORY_FILE))

    private fun writeEntries(file: File, items: List<Entry>) {
        try {
            val arr = JSONArray()
            for (e in items) {
                arr.put(JSONObject().apply {
                    put("pkg", e.pkg)
                    put("title", e.title)
                    put("subtitle", e.subtitle)
                    if (e.art != null) put("art", e.art)
                    if (e.intentUri != null) put("intent", e.intentUri)
                    put("progress", e.progress.toDouble())
                    put("ts", e.timestampMs)
                })
            }
            val tmp = File(file.parentFile, "${file.name}.tmp")
            tmp.writeText(arr.toString())
            tmp.renameTo(file)
        } catch (_: Throwable) {
        }
    }

    private fun readEntries(file: File): List<Entry> {
        if (!file.isFile) return emptyList()
        val cutoff = System.currentTimeMillis() - MAX_AGE_MS
        return try {
            val arr = JSONArray(file.readText())
            val out = ArrayList<Entry>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val ts = o.optLong("ts", 0L)
                if (ts > 0L && ts < cutoff) continue
                val pkg = o.optString("pkg").trim()
                val title = o.optString("title").trim()
                if (pkg.isEmpty() || title.isEmpty()) continue
                out += Entry(
                    pkg = pkg,
                    title = title,
                    subtitle = o.optString("subtitle").trim(),
                    art = o.optString("art").trim().ifEmpty { null },
                    intentUri = o.optString("intent").trim().ifEmpty { null },
                    progress = o.optDouble("progress", 0.0).toFloat().coerceIn(0f, 1f),
                    timestampMs = ts,
                )
            }
            out
        } catch (_: Throwable) {
            emptyList()
        }
    }
}

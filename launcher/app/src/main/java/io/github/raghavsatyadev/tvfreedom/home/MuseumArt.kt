package io.github.raghavsatyadev.tvfreedom.home

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlin.random.Random

/**
 * Public-Domain CC0 Museum Art Frame fetcher for ClockDream:
 * Fetches curated CC0 paintings from the Art Institute of Chicago Open Access API (`is_public_domain=true`),
 * downscales & caches 92% JPEGs in a bounded LRU disk cache (`cacheDir/museum_art/`) so it works offline,
 * and returns title + artist + CC0 credit.
 */
object MuseumArt {

    data class Artwork(
        val id: String,
        val title: String,
        val artist: String,
        val credit: String,
        val bitmap: Bitmap,
    )

    private const val DIR_NAME = "museum_art"
    private const val MAX_CACHED = 20
    private val recentIds = ArrayDeque<String>()

    fun nextArtwork(ctx: Context): Artwork? {
        val dir = File(ctx.cacheDir, DIR_NAME).apply { mkdirs() }
        if (Config.offlineOnly(ctx)) return loadFromCache(dir)
        // Try fetching a fresh CC0 work from Art Institute of Chicago API; fall back to offline cache.
        val fetched = fetchAic(dir)
        if (fetched != null) return fetched
        return loadFromCache(dir)
    }

    private fun fetchAic(dir: File): Artwork? {
        val page = Random.nextInt(1, 25)
        val apiUrl = "https://api.artic.edu/api/v1/artworks/search?q=landscape+painting" +
            "&query[term][is_public_domain]=true&fields=id,title,artist_title,image_id&limit=10&page=$page"
        var conn: HttpURLConnection? = null
        return try {
            conn = URL(apiUrl).openConnection() as HttpURLConnection
            conn.connectTimeout = 10_000
            conn.readTimeout = 10_000
            conn.setRequestProperty("User-Agent", "TVFreedomHome/2.37 (CC0 Open Access)")
            if (conn.responseCode != 200) return null
            val root = JSONObject(conn.inputStream.use { it.readBytes().toString(Charsets.UTF_8) })
            val data = root.optJSONArray("data") ?: return null
            for (i in 0 until data.length()) {
                val o = data.optJSONObject(i) ?: continue
                val id = o.optString("id").trim()
                val imageId = o.optString("image_id").trim()
                val title = o.optString("title").trim()
                val artist = o.optString("artist_title").trim().ifEmpty { "Unknown artist" }
                if (id.isEmpty() || imageId.isEmpty() || title.isEmpty() || id in recentIds) continue
                val imgUrl = "https://www.artic.edu/iiif/2/$imageId/full/1280,/0/default.jpg"
                val bmp = downloadAndCache(dir, id, title, artist, imgUrl) ?: continue
                remember(id)
                return Artwork(id, title, artist, "Art Institute of Chicago (CC0)", bmp)
            }
            null
        } catch (_: Throwable) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun downloadAndCache(dir: File, id: String, title: String, artist: String, url: String): Bitmap? {
        var conn: HttpURLConnection? = null
        return try {
            conn = URL(url).openConnection() as HttpURLConnection
            conn.connectTimeout = 12_000
            conn.readTimeout = 12_000
            if (conn.responseCode != 200) return null
            val bytes = conn.inputStream.use { it.readBytes() }
            val opts = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.RGB_565 }
            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) ?: return null
            val jpg = File(dir, "art_$id.jpg")
            FileOutputStream(jpg).use { bmp.compress(Bitmap.CompressFormat.JPEG, 92, it) }
            File(dir, "art_$id.meta").writeText("$title\n$artist")
            pruneCache(dir)
            bmp
        } catch (_: Throwable) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun loadFromCache(dir: File): Artwork? {
        val files = dir.listFiles { f -> f.name.endsWith(".jpg") }?.toList().orEmpty()
        if (files.isEmpty()) return null
        val pick = files.shuffled().firstOrNull { it.nameWithoutExtension.removePrefix("art_") !in recentIds }
            ?: files.random()
        val id = pick.nameWithoutExtension.removePrefix("art_")
        val meta = File(dir, "art_$id.meta").takeIf { it.isFile }?.readLines().orEmpty()
        val title = meta.getOrNull(0)?.trim().orEmpty().ifEmpty { "Public Domain Artwork" }
        val artist = meta.getOrNull(1)?.trim().orEmpty().ifEmpty { "Museum Collection" }
        val opts = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.RGB_565 }
        val bmp = BitmapFactory.decodeFile(pick.path, opts) ?: return null
        remember(id)
        return Artwork(id, title, artist, "Art Institute of Chicago (CC0)", bmp)
    }

    private fun remember(id: String) {
        recentIds.addLast(id)
        while (recentIds.size > 80) recentIds.removeFirst()
    }

    private fun pruneCache(dir: File) {
        val jpgs = dir.listFiles { f -> f.name.endsWith(".jpg") }?.sortedByDescending { it.lastModified() }.orEmpty()
        for (old in jpgs.drop(MAX_CACHED)) {
            val id = old.nameWithoutExtension.removePrefix("art_")
            old.delete()
            File(dir, "art_$id.meta").delete()
        }
    }
}

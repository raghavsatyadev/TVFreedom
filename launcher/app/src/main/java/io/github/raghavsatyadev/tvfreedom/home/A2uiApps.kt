package io.github.raghavsatyadev.tvfreedom.home

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.LruCache
import android.widget.Toast
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

/**
 * Lightweight app catalog + bounded bitmap caches for the A2UI TV launcher.
 * Keeps total decoded artwork under ~4 MB even on TVs with 50+ apps, and trims on low memory.
 */
class A2uiApps(private val ctx: Context) {

    data class AppItem(
        val label: String,
        val component: ComponentName,
        val leanback: Boolean,
        val isFavourite: Boolean,
        val isAdd: Boolean = false,
        internal val resolveInfo: ResolveInfo? = null,
    ) {
        val pkg: String get() = component.packageName
        val key: String get() = if (isAdd) "__add__" else component.flattenToShortString()
    }

    val favourites = Favourites(ctx)
    val artCache = AppArtCache(ctx)
    private val hidden = ctx.resources.getStringArray(R.array.hidden_apps).toHashSet()
    private val worker = Executors.newSingleThreadExecutor { r ->
        Thread(r, "tvf-art").apply { priority = Thread.MIN_PRIORITY }
    }
    private val main = Handler(Looper.getMainLooper())
    private var lastPackageSeq: Int = -1
    private var loadedOnce: Boolean = false

    private val iconCache = object : LruCache<String, Bitmap>(artCache.iconCacheKb) {
        override fun sizeOf(key: String, value: Bitmap): Int = maxOf(1, value.byteCount / 1024)
    }
    private val bannerCache = object : LruCache<String, Bitmap>(artCache.bannerCacheKb) {
        override fun sizeOf(key: String, value: Bitmap): Int = maxOf(1, value.byteCount / 1024)
    }
    private val seedCache = ConcurrentHashMap<String, Int>()
    private val paletteCache = ConcurrentHashMap<Int, Palette>()

    var allApps: List<AppItem> = emptyList()
        private set
    var favouriteApps: List<AppItem> = emptyList()
        private set
    var otherApps: List<AppItem> = emptyList()
        private set

    init {
        ctx.packageManager.resolveActivity(Intent(Settings.ACTION_SETTINGS), 0)?.activityInfo
            ?.let { hidden.add(it.packageName) }
    }

    /** Skip full PackageManager query on resume when `getChangedPackages()` reports no changes. */
    fun reloadIfNeeded(force: Boolean = false): Boolean {
        val pm = ctx.packageManager
        val changed = try {
            pm.getChangedPackages(if (lastPackageSeq < 0) 0 else lastPackageSeq)
        } catch (_: Exception) {
            null
        }
        if (loadedOnce && !force && changed == null) return false
        if (changed != null) lastPackageSeq = changed.sequenceNumber
        reload()
        loadedOnce = true
        return true
    }

    fun reload() {
        favourites.reload()
        val pm = ctx.packageManager
        val byPkg = LinkedHashMap<String, AppItem>()
        collect(pm, Intent.CATEGORY_LEANBACK_LAUNCHER, byPkg)
        collect(pm, Intent.CATEGORY_LAUNCHER, byPkg)
        val sorted = byPkg.values.sortedWith { a, b ->
            val fa = favourites.indexOf(a.pkg)
            val fb = favourites.indexOf(b.pkg)
            when {
                fa >= 0 || fb >= 0 -> when {
                    fa < 0 -> 1
                    fb < 0 -> -1
                    else -> fa.compareTo(fb)
                }
                else -> a.label.compareTo(b.label, ignoreCase = true)
            }
        }
        val favs = ArrayList<AppItem>()
        val rest = ArrayList<AppItem>()
        for (item in sorted) {
            if (favourites.contains(item.pkg)) favs.add(item.copy(isFavourite = true))
            else rest.add(item.copy(isFavourite = false))
        }
        favouriteApps = favs
        otherApps = rest
        allApps = favs + rest
    }

    fun addItem(): AppItem = AppItem(
        label = ctx.getString(R.string.add_app),
        component = ComponentName(ctx, "add"),
        leanback = false,
        isFavourite = true,
        isAdd = true,
    )

    private fun collect(pm: PackageManager, category: String, out: MutableMap<String, AppItem>) {
        val leanback = category == Intent.CATEGORY_LEANBACK_LAUNCHER
        val list = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(category), 0)
        val userHidden = AppOverrides.hiddenSet(ctx)
        val kids = AppOverrides.isKidsMode(ctx)
        val kidsAllow = if (kids) AppOverrides.kidsAllowlist(ctx) else emptySet()
        for (ri in list) {
            val ai = ri.activityInfo ?: continue
            val pkg = ai.packageName
            if (out.containsKey(pkg) || pkg == ctx.packageName || hidden.contains(pkg) || pkg in userHidden) continue
            if (kids && pkg !in kidsAllow) continue
            if (!leanback && ai.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM != 0) continue
            val label = AppOverrides.alias(ctx, pkg)
                ?: ri.loadLabel(pm).toString().trim().ifEmpty { pkg.substringAfterLast('.') }
            out[pkg] = AppItem(label, ComponentName(pkg, ai.name), leanback, false, false, ri)
        }
    }

    fun iconSync(pkg: String): Bitmap? = iconCache.get(pkg)

    fun bannerSync(pkg: String): Bitmap? = bannerCache.get(pkg)

    fun loadIcon(item: AppItem, onReady: (Bitmap?) -> Unit) {
        if (item.isAdd) { onReady(null); return }
        iconCache.get(item.pkg)?.let { onReady(it); return }
        worker.execute {
            val cfg = artCache.iconConfig
            val stamp = artCache.packageUpdateTime(item.pkg)
            val bmp = artCache.readDisk("ic", item.pkg, stamp, cfg) ?: try {
                val pm = ctx.packageManager
                val d = item.resolveInfo?.loadIcon(pm) ?: pm.getApplicationIcon(item.pkg)
                artCache.shrink(d, ICON_PX, ICON_PX, cfg).also { artCache.writeDisk("ic", item.pkg, stamp, it) }
            } catch (_: Exception) {
                null
            }
            if (bmp != null) iconCache.put(item.pkg, bmp)
            main.post { onReady(bmp) }
        }
    }

    fun loadBanner(item: AppItem, onReady: (Bitmap?) -> Unit) {
        if (item.isAdd) { onReady(null); return }
        bannerCache.get(item.pkg)?.let { onReady(it); return }
        worker.execute {
            val cfg = artCache.bannerConfig
            val stamp = artCache.packageUpdateTime(item.pkg)
            val bmp = artCache.readDisk("bn", item.pkg, stamp, cfg) ?: try {
                val pm = ctx.packageManager
                val ai = item.resolveInfo?.activityInfo
                val d = ai?.loadBanner(pm) ?: ai?.applicationInfo?.loadBanner(pm) ?: pm.getApplicationBanner(item.pkg)
                d?.let { artCache.shrink(it, BANNER_W_PX, BANNER_H_PX, cfg).also { b -> artCache.writeDisk("bn", item.pkg, stamp, b) } }
            } catch (_: Exception) {
                null
            }
            if (bmp != null) bannerCache.put(item.pkg, bmp)
            main.post { onReady(bmp) }
        }
    }

    fun seedSync(pkg: String): Int? = seedCache[pkg]

    fun paletteOf(seed: Int): Palette = paletteCache.getOrPut(seed) { Palette.of(seed) }

    fun loadPalette(item: AppItem, fixedAccent: Int, onReady: (Palette) -> Unit) {
        if (fixedAccent != 0) { onReady(paletteOf(fixedAccent)); return }
        seedCache[item.pkg]?.let { onReady(paletteOf(it)); return }
        worker.execute {
            val seed = computeSeed(item)
            val p = paletteOf(seed)
            main.post { onReady(p) }
        }
    }

    fun warmTopSeeds(count: Int = 8) {
        val targets = allApps.take(count)
        worker.execute {
            for (item in targets) {
                if (!seedCache.containsKey(item.pkg)) computeSeed(item)
            }
        }
    }

    private fun computeSeed(item: AppItem): Int = seedCache.getOrPut(item.pkg) {
        try {
            val pm = ctx.packageManager
            val ai = item.resolveInfo?.activityInfo
            val d = ai?.loadBanner(pm) ?: ai?.applicationInfo?.loadBanner(pm) ?: item.resolveInfo?.loadIcon(pm)
            Palette.seedFrom(d)
        } catch (_: Exception) {
            Palette.DEFAULT_SEED
        }
    }

    fun launch(item: AppItem) {
        val i = Intent(Intent.ACTION_MAIN)
            .addCategory(if (item.leanback) Intent.CATEGORY_LEANBACK_LAUNCHER else Intent.CATEGORY_LAUNCHER)
            .setComponent(item.component)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        try {
            ctx.startActivity(i)
        } catch (_: Exception) {
            Toast.makeText(ctx, ctx.getString(R.string.cant_open, item.label), Toast.LENGTH_SHORT).show()
        }
    }

    fun trimMemory() {
        iconCache.evictAll()
        bannerCache.evictAll()
    }

    private fun rasterize(d: Drawable, w: Int, h: Int, cfg: Bitmap.Config): Bitmap {
        val copy = d.constantState?.newDrawable()?.mutate() ?: d
        val bmp = Bitmap.createBitmap(w, h, cfg)
        val c = Canvas(bmp)
        copy.setBounds(0, 0, w, h)
        copy.draw(c)
        return bmp
    }

    companion object {
        private const val ICON_PX = 128
        private const val BANNER_W_PX = 320
        private const val BANNER_H_PX = 180
    }
}

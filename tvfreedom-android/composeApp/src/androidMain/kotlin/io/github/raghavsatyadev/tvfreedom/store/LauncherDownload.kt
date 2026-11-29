package io.github.raghavsatyadev.tvfreedom.store

import android.content.Context
import androidx.core.content.pm.PackageInfoCompat
import io.github.raghavsatyadev.tvfreedom.flow.DesignFlow
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.bodyAsChannel
import io.ktor.utils.io.jvm.javaio.toInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/**
 * Provides the TVFreedom Home APK for the TV: prefers the bundled `assets/launcher/TVFreedomHome.apk` when
 * it is newer than any cached/downloaded copy (guarantees offline v23+ A2UI launcher delivery), and otherwise
 * refreshes from GitHub releases when older than [FRESH_MS] or than [DesignFlow.A2UI].
 */
class LauncherDownload(private val ctx: Context) {
    private val file get() = File(ctx.filesDir, "launcher/launcher.apk")

    /** The APK bytes and its versionCode. */
    suspend fun get(log: (String) -> Unit): Pair<ByteArray, Long> = withContext(Dispatchers.IO) {
        ensureBundledIfNewer(log)
        val have = file.takeIf { it.isFile }
        val haveVer = have?.let(::version) ?: 0L
        val stale = have == null || (haveVer < DesignFlow.A2UI && System.currentTimeMillis() - have.lastModified() > FRESH_MS)
        if (stale) {
            try {
                fetch()
                log("downloaded the home screen v${version(file)} from GitHub")
            } catch (e: IOException) {
                if (have == null) error("TVFreedom could not download the home screen for the TV. Check the phone's internet")
                log("could not download the home screen (${e.message}); using v$haveVer")
            }
        }
        file.readBytes() to version(file)
    }

    private fun ensureBundledIfNewer(log: (String) -> Unit) {
        val bundled = try {
            ctx.assets.open(BUNDLED_ASSET)
        } catch (_: IOException) {
            return
        }
        val tmp = File(file.parentFile, "bundled.apk").apply { parentFile?.mkdirs() }
        try {
            bundled.use { input -> tmp.outputStream().use { input.copyTo(it) } }
            val bundledVer = version(tmp)
            val haveVer = file.takeIf { it.isFile }?.let(::version) ?: 0L
            if (bundledVer > haveVer && bundledVer > 0L) {
                if (file.exists()) file.delete()
                if (tmp.renameTo(file)) log("using bundled A2UI home screen v$bundledVer")
            }
        } finally {
            if (tmp.exists()) tmp.delete()
        }
    }

    private suspend fun fetch() {
        val part = File(file.parentFile, "launcher.part").apply { parentFile?.mkdirs() }
        http.prepareGet(URL_APK).execute { r ->
            if (r.status.value != 200) throw IOException("GitHub answered ${r.status.value}")
            r.bodyAsChannel().toInputStream().use { input -> part.outputStream().use { input.copyTo(it) } }
        }
        val pkg = ctx.packageManager.getPackageArchiveInfo(part.path, 0)?.packageName
        if (pkg != PACKAGE) {
            part.delete()
            throw IOException("the download is not the home screen")
        }
        if (version(part) < (file.takeIf { it.isFile }?.let(::version) ?: 0L)) {
            part.delete()
            return
        }
        if (!part.renameTo(file)) {
            file.delete()
            part.renameTo(file)
        }
    }

    private fun version(apk: File): Long =
        ctx.packageManager.getPackageArchiveInfo(apk.path, 0)?.let { PackageInfoCompat.getLongVersionCode(it) } ?: 0L

    companion object {
        const val ASSET = "TVFreedomHome.apk"
        private const val BUNDLED_ASSET = "launcher/$ASSET"
        private const val URL_APK = "https://github.com/raghavsatyadev/TVFreedom/releases/latest/download/$ASSET"
        private const val PACKAGE = "io.github.raghavsatyadev.tvfreedom.home"
        private const val FRESH_MS = 6 * 60 * 60 * 1000L
    }
}

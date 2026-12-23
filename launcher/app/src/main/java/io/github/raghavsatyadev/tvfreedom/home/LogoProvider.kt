package io.github.raghavsatyadev.tvfreedom.home

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Binder
import android.os.Handler
import android.os.HandlerThread
import android.os.ParcelFileDescriptor
import android.os.Process
import java.io.File
import java.io.FileNotFoundException

/**
 * Shell-UID-gated ConfigProvider / file transfer endpoint over adb (`android.permission.DUMP` + UID 2000 / self):
 * - `content://io.github.raghavsatyadev.tvfreedom.home.logo/logo` -> company logo PNG
 * - `content://io.github.raghavsatyadev.tvfreedom.home.logo/a2ui` -> A2UI v1.0 surface JSON (validated on close)
 * - `content://io.github.raghavsatyadev.tvfreedom.home.logo/wallpaper` -> custom background wallpaper JPEG
 * - `content://io.github.raghavsatyadev.tvfreedom.home.logo/marker` -> TV-side JSON backup marker
 */
class LogoProvider : ContentProvider() {

    private var ioThread: HandlerThread? = null
    private var ioHandler: Handler? = null

    override fun onCreate(): Boolean = true

    @Synchronized
    private fun closeHandler(): Handler {
        ioHandler?.let { return it }
        val t = HandlerThread("tvfreedom-provider").apply { start() }
        ioThread = t
        return Handler(t.looper).also { ioHandler = it }
    }

    private fun enforceShellOrSelf() {
        val uid = Binder.getCallingUid()
        if (uid != Process.SHELL_UID && uid != Process.myUid() && uid != Process.ROOT_UID) {
            throw SecurityException("Only ADB shell or TVFreedom Home may access ConfigProvider (uid=$uid)")
        }
    }

    // context!!, not requireContext(): that one needs Android 11 and crashes the launcher on older TVs.
    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        enforceShellOrSelf()
        val ctx = context!!
        val target = targetFile(ctx, uri)
        val isWrite = mode.contains("w")
        val flags = if (isWrite) {
            ParcelFileDescriptor.MODE_WRITE_ONLY or ParcelFileDescriptor.MODE_CREATE or ParcelFileDescriptor.MODE_TRUNCATE
        } else {
            ParcelFileDescriptor.MODE_READ_ONLY
        }
        if (isWrite && uri.lastPathSegment == PATH_A2UI) {
            val tmp = File.createTempFile("a2ui-", ".tmp", ctx.filesDir)
            return ParcelFileDescriptor.open(tmp, flags, closeHandler()) { err ->
                try {
                    if (err == null && tmp.isFile && tmp.length() in 2L..262_144L) {
                        val parsed = A2uiSurfaceSpec.parse(tmp.readText(Charsets.UTF_8))
                        if (parsed != null && parsed.components.containsKey(parsed.rootId)) {
                            if (!tmp.renameTo(target)) {
                                target.delete()
                                if (!tmp.renameTo(target)) tmp.delete()
                            }
                            return@open
                        }
                    }
                } catch (_: Throwable) {
                    // Reject malformed or deeply nested layouts without touching the live file.
                }
                tmp.delete()
            }
        }
        return ParcelFileDescriptor.open(target, flags)
    }

    override fun delete(uri: Uri, selection: String?, args: Array<String>?): Int {
        enforceShellOrSelf()
        return if (targetFile(context!!, uri).delete()) 1 else 0
    }

    override fun query(
        uri: Uri, projection: Array<String>?, selection: String?, args: Array<String>?, sort: String?,
    ): Cursor? = null

    override fun getType(uri: Uri): String = when (uri.lastPathSegment) {
        PATH_A2UI, PATH_MARKER -> "application/json"
        PATH_WALLPAPER -> "image/jpeg"
        PATH_LOGO -> "image/png"
        else -> "application/octet-stream"
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun update(uri: Uri, values: ContentValues?, selection: String?, args: Array<String>?): Int = 0

    private fun targetFile(ctx: Context, uri: Uri): File = when (uri.lastPathSegment) {
        PATH_LOGO -> file(ctx)
        PATH_A2UI -> a2uiFile(ctx)
        PATH_WALLPAPER -> wallpaperFile(ctx)
        PATH_MARKER -> markerFile(ctx)
        else -> throw FileNotFoundException("Unknown provider path: ${uri.lastPathSegment}")
    }

    companion object {
        const val FILE = "logo.png"
        const val A2UI_FILE = "a2ui.json"
        const val WALLPAPER_FILE = "wallpaper.jpg"
        const val MARKER_FILE = "tvfreedom_marker.json"
        const val PATH_LOGO = "logo"
        const val PATH_A2UI = "a2ui"
        const val PATH_WALLPAPER = "wallpaper"
        const val PATH_MARKER = "marker"

        fun file(ctx: Context): File = File(ctx.filesDir, FILE)

        fun a2uiFile(ctx: Context): File = File(ctx.filesDir, A2UI_FILE)

        fun wallpaperFile(ctx: Context): File = File(ctx.filesDir, WALLPAPER_FILE)

        fun markerFile(ctx: Context): File = File(ctx.filesDir, MARKER_FILE)
    }
}

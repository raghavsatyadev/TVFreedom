package io.github.raghavsatyadev.tvfreedom.home

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import java.io.File

/**
 * Transfers files from the TVFreedom phone app over adb (`android.permission.DUMP`):
 * - `content://io.github.raghavsatyadev.tvfreedom.home.logo/logo` -> company logo PNG
 * - `content://io.github.raghavsatyadev.tvfreedom.home.logo/a2ui` -> A2UI v1.0 surface JSON
 * - `content://io.github.raghavsatyadev.tvfreedom.home.logo/wallpaper` -> custom background wallpaper JPEG
 */
class LogoProvider : ContentProvider() {

    override fun onCreate(): Boolean = true

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        val target = targetFile(requireContext(), uri)
        val flags = if (mode.contains("w")) {
            ParcelFileDescriptor.MODE_WRITE_ONLY or ParcelFileDescriptor.MODE_CREATE or ParcelFileDescriptor.MODE_TRUNCATE
        } else {
            ParcelFileDescriptor.MODE_READ_ONLY
        }
        return ParcelFileDescriptor.open(target, flags)
    }

    override fun delete(uri: Uri, selection: String?, args: Array<String>?): Int =
        if (targetFile(requireContext(), uri).delete()) 1 else 0

    override fun query(
        uri: Uri, projection: Array<String>?, selection: String?, args: Array<String>?, sort: String?,
    ): Cursor? = null

    override fun getType(uri: Uri): String = when (uri.lastPathSegment) {
        PATH_A2UI, PATH_MARKER -> "application/json"
        PATH_WALLPAPER -> "image/jpeg"
        else -> "image/png"
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun update(uri: Uri, values: ContentValues?, selection: String?, args: Array<String>?): Int = 0

    private fun targetFile(ctx: Context, uri: Uri): File = when (uri.lastPathSegment) {
        PATH_A2UI -> a2uiFile(ctx)
        PATH_WALLPAPER -> wallpaperFile(ctx)
        PATH_MARKER -> markerFile(ctx)
        else -> file(ctx)
    }

    companion object {
        const val FILE = "logo.png"
        const val A2UI_FILE = "a2ui.json"
        const val WALLPAPER_FILE = "wallpaper.jpg"
        const val MARKER_FILE = "tvfreedom_marker.json"
        const val PATH_A2UI = "a2ui"
        const val PATH_WALLPAPER = "wallpaper"
        const val PATH_MARKER = "marker"

        fun file(ctx: Context): File = File(ctx.filesDir, FILE)

        fun a2uiFile(ctx: Context): File = File(ctx.filesDir, A2UI_FILE)

        fun wallpaperFile(ctx: Context): File = File(ctx.filesDir, WALLPAPER_FILE)

        fun markerFile(ctx: Context): File = File(ctx.filesDir, MARKER_FILE)
    }
}

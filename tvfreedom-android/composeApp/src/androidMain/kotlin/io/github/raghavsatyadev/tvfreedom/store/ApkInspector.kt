package io.github.raghavsatyadev.tvfreedom.store

import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.core.content.pm.PackageInfoCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okio.Path
import okio.Path.Companion.toOkioPath
import java.io.File
import java.security.MessageDigest
import java.util.zip.ZipInputStream

/** Inspects picked APK, split APKs, or .apks/.xapk/.apkm bundles and verifies downloaded APK signatures. */
object ApkInspector {

    suspend fun inspect(ctx: Context, uris: List<Uri>): ApkInspectResult = withContext(Dispatchers.IO) {
        if (uris.isEmpty()) return@withContext ApkInspectResult.Failed("No files selected.")
        val stage = File(ctx.cacheDir, "apk-stage-${System.currentTimeMillis()}").apply { mkdirs() }
        try {
            val splits = mutableListOf<StagedApk>()
            val names = mutableListOf<String>()
            uris.forEachIndexed { i, uri ->
                val rawName = displayName(ctx, uri) ?: "file_$i.apk"
                names += rawName
                val lower = rawName.lowercase()
                when {
                    lower.endsWith(".apks") || lower.endsWith(".xapk") || lower.endsWith(".apkm") || lower.endsWith(".zip") -> {
                        extractBundleApks(ctx, uri, stage, splits)
                    }
                    else -> {
                        val safe = sanitizeName(rawName, "split_$i.apk")
                        val out = File(stage, safe)
                        ctx.contentResolver.openInputStream(uri)?.use { inp -> out.outputStream().use { inp.copyTo(it) } }
                            ?: error("Could not read $rawName")
                        splits += StagedApk(safe, out.toOkioPath(), out.length())
                    }
                }
            }
            if (splits.isEmpty()) {
                stage.deleteRecursively()
                return@withContext ApkInspectResult.Failed("No APK files found in the selected file(s).")
            }
            val pm = ctx.packageManager
            val baseInfo = pickBaseApkInfo(pm, splits)
            if (baseInfo == null) {
                stage.deleteRecursively()
                return@withContext ApkInspectResult.Failed("Could not read package info from the selected APK.")
            }
            val appInfo = baseInfo.applicationInfo
            val label = runCatching {
                if (appInfo != null) {
                    val baseSplit = splits.firstOrNull { pm.getPackageArchiveInfo(it.path.toString(), 0)?.packageName == baseInfo.packageName }
                        ?: splits.first()
                    appInfo.sourceDir = baseSplit.path.toString()
                    appInfo.publicSourceDir = baseSplit.path.toString()
                    pm.getApplicationLabel(appInfo).toString()
                } else baseInfo.packageName
            }.getOrDefault(baseInfo.packageName)
            ApkInspectResult.Ok(
                ApkMeta(
                    pkg = baseInfo.packageName,
                    label = label.ifBlank { baseInfo.packageName },
                    versionName = baseInfo.versionName.orEmpty(),
                    versionCode = PackageInfoCompat.getLongVersionCode(baseInfo),
                    totalBytes = splits.sumOf { it.sizeBytes },
                    splits = splits,
                    stagingDir = stage.toOkioPath(),
                    sourceName = if (names.size == 1) names.first() else "${names.size} files",
                )
            )
        } catch (e: Exception) {
            stage.deleteRecursively()
            ApkInspectResult.Failed(e.message ?: "Could not inspect APK.")
        }
    }

    suspend fun stageLocalFiles(ctx: Context, uris: List<Uri>): List<PickedLocalFile> = withContext(Dispatchers.IO) {
        if (uris.isEmpty()) return@withContext emptyList()
        val stage = File(ctx.cacheDir, "upload-stage-${System.currentTimeMillis()}").apply { mkdirs() }
        uris.mapIndexedNotNull { i, uri ->
            runCatching {
                val rawName = displayName(ctx, uri) ?: "file_$i"
                val safe = sanitizeName(rawName, "file_$i")
                val out = File(stage, safe)
                ctx.contentResolver.openInputStream(uri)?.use { inp -> out.outputStream().use { inp.copyTo(it) } }
                    ?: return@runCatching null
                PickedLocalFile(safe, out.toOkioPath(), out.length(), stage.toOkioPath())
            }.getOrNull()
        }
    }

    /** Verify a downloaded APK's package name and SHA-256 signing certificate fingerprint. */
    fun verifyApkSignature(ctx: Context, apkBytes: ByteArray, expectedPkg: String, allowedSha256: Set<String>): ApkSigCheck {
        val tmp = File(ctx.cacheDir, "verify-${System.currentTimeMillis()}.apk")
        try {
            tmp.writeBytes(apkBytes)
            val pm = ctx.packageManager
            val flags = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else @Suppress("DEPRECATION") PackageManager.GET_SIGNATURES
            val info = pm.getPackageArchiveInfo(tmp.path, flags) ?: error("Downloaded file is not a valid APK.")
            val sigBytes = if (Build.VERSION.SDK_INT >= 28) {
                info.signingInfo?.apkContentsSigners?.firstOrNull()?.toByteArray()
                    ?: info.signingInfo?.signingCertificateHistory?.firstOrNull()?.toByteArray()
            } else {
                @Suppress("DEPRECATION")
                info.signatures?.firstOrNull()?.toByteArray()
            } ?: error("Downloaded APK has no signature.")
            val sha = MessageDigest.getInstance("SHA-256").digest(sigBytes)
                .joinToString(":") { "%02X".format(it) }
            val normalizedAllowed = allowedSha256.map { it.uppercase().replace(":", "") }.toSet()
            val normSha = sha.replace(":", "")
            val pkgOk = expectedPkg.isEmpty() || info.packageName == expectedPkg
            val sigOk = normalizedAllowed.isEmpty() || normSha in normalizedAllowed
            return ApkSigCheck(
                pkg = info.packageName,
                versionName = info.versionName.orEmpty(),
                versionCode = PackageInfoCompat.getLongVersionCode(info),
                certSha256 = sha,
                trusted = pkgOk && sigOk,
            )
        } finally {
            tmp.delete()
        }
    }

    /** Save a pulled TV file or screenshot to the phone's Downloads or Pictures/TVFreedom folder. */
    suspend fun saveToPhone(ctx: Context, localFile: Path, fileName: String, mimeType: String, pictures: Boolean): String =
        withContext(Dispatchers.IO) {
            val src = localFile.toFile()
            if (Build.VERSION.SDK_INT >= 29) {
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                    put(
                        MediaStore.MediaColumns.RELATIVE_PATH,
                        if (pictures) "${Environment.DIRECTORY_PICTURES}/TVFreedom" else "${Environment.DIRECTORY_DOWNLOADS}/TVFreedom",
                    )
                }
                val collection = if (pictures) MediaStore.Images.Media.EXTERNAL_CONTENT_URI else MediaStore.Downloads.EXTERNAL_CONTENT_URI
                val uri = ctx.contentResolver.insert(collection, values) ?: error("Could not save $fileName")
                ctx.contentResolver.openOutputStream(uri)?.use { out -> src.inputStream().use { it.copyTo(out) } }
                    ?: error("Could not write $fileName")
                if (pictures) "Pictures/TVFreedom/$fileName" else "Downloads/TVFreedom/$fileName"
            } else {
                @Suppress("DEPRECATION")
                val dir = File(
                    Environment.getExternalStoragePublicDirectory(
                        if (pictures) Environment.DIRECTORY_PICTURES else Environment.DIRECTORY_DOWNLOADS
                    ),
                    "TVFreedom",
                ).apply { mkdirs() }
                val dest = File(dir, fileName)
                src.copyTo(dest, overwrite = true)
                dest.absolutePath
            }
        }

    private fun extractBundleApks(ctx: Context, uri: Uri, stage: File, splits: MutableList<StagedApk>) {
        var idx = 0
        ctx.contentResolver.openInputStream(uri)?.use { raw ->
            ZipInputStream(raw.buffered()).use { zis ->
                while (true) {
                    val entry = zis.nextEntry ?: break
                    if (!entry.isDirectory && entry.name.lowercase().endsWith(".apk")) {
                        val base = entry.name.substringAfterLast('/')
                        val safe = sanitizeName(base, "bundle_${idx++}.apk")
                        val out = File(stage, safe)
                        out.outputStream().use { zis.copyTo(it) }
                        splits += StagedApk(safe, out.toOkioPath(), out.length())
                    }
                    zis.closeEntry()
                }
            }
        } ?: error("Could not open bundle file")
    }

    private fun pickBaseApkInfo(pm: PackageManager, splits: List<StagedApk>): PackageInfo? {
        val sorted = splits.sortedBy {
            when {
                it.name.equals("base.apk", ignoreCase = true) -> 0
                !it.name.startsWith("split_config", ignoreCase = true) && !it.name.startsWith("config.", ignoreCase = true) -> 1
                else -> 2
            }
        }
        return sorted.firstNotNullOfOrNull { runCatching { pm.getPackageArchiveInfo(it.path.toString(), 0) }.getOrNull() }
    }

    private fun displayName(ctx: Context, uri: Uri): String? = runCatching {
        ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/')

    private fun sanitizeName(raw: String, fallback: String): String =
        raw.substringAfterLast('/').substringAfterLast('\\').replace(Regex("[^A-Za-z0-9._ -]"), "_").ifBlank { fallback }
}

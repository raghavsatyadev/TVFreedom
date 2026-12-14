package io.github.raghavsatyadev.tvfreedom.ai

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import io.github.raghavsatyadev.tvfreedom.store.ApkInstall
import io.github.raghavsatyadev.tvfreedom.store.httpBytes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

/**
 * Gets Termux from F-Droid without the F-Droid app: asks F-Droid's API for the suggested version, downloads that
 * APK, checks it is com.termux signed with F-Droid's Termux key ([CERT_SHA256]), then installs it with
 * PackageInstaller. Android shows its own "Install?" screen; Play Protect may ask too.
 */
class TermuxInstaller(private val ctx: Context) {

    sealed interface Result {
        data object Installed : Result
        /** Android needs "Install unknown apps" for TVFreedom first: send the user to [unknownSources]. */
        data object NeedsPermission : Result
        data class Failed(val why: String) : Result
    }

    fun canInstall() = ApkInstall.canInstall(ctx)

    /** The "Install unknown apps" switch for TVFreedom. */
    fun unknownSources(): Intent = ApkInstall.unknownSources(ctx)

    /** Download, check and install; [progress] gets 0..1 while downloading. */
    suspend fun install(progress: (Float) -> Unit): Result {
        if (!canInstall()) return Result.NeedsPermission
        val apk = runCatching { download(progress) }.getOrElse { return Result.Failed("Download failed: ${it.message ?: it.javaClass.simpleName}") }
        verify(apk)?.let { apk.delete(); return Result.Failed(it) }
        return try {
            ApkInstall.install(ctx, apk, TERMUX)?.let { Result.Failed(it) } ?: Result.Installed
        } finally {
            apk.delete()
        }
    }

    /** A part already downloaded stays in the cache for the next "Try again". */
    private suspend fun download(progress: (Float) -> Unit): File = withContext(Dispatchers.IO) {
        val api = ApkInstall.retrying { httpBytes(API).decodeToString() }
        val vc = Regex("\"suggestedVersionCode\"\\s*:\\s*(\\d+)").find(api)?.groupValues?.get(1)
            ?: error("F-Droid did not say which Termux to get")
        val file = File(ctx.cacheDir, "termux_$vc.apk")
        ctx.cacheDir.listFiles { f -> f.name.startsWith("termux") && f != file }?.forEach { it.delete() }
        ApkInstall.download("$REPO/com.termux_$vc.apk", file, "F-Droid", progress)
        file
    }

    /** Null when [apk] is com.termux signed with the pinned key; otherwise why not. */
    @Suppress("DEPRECATION")
    private fun verify(apk: File): String? {
        val pm = ctx.packageManager
        val flags = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES
        val info = pm.getPackageArchiveInfo(apk.path, flags) ?: return "The download is not an app"
        if (info.packageName != TERMUX) return "The download is ${info.packageName}, not Termux"
        val signers = if (Build.VERSION.SDK_INT >= 28) {
            val s = info.signingInfo ?: return "The download is not signed"
            if (s.hasMultipleSigners()) s.apkContentsSigners else s.signingCertificateHistory
        } else info.signatures
        val hashes = signers.orEmpty().map { sig ->
            MessageDigest.getInstance("SHA-256").digest(sig.toByteArray()).joinToString("") { "%02x".format(it) }
        }
        return if (CERT_SHA256 in hashes) null else "The download is not signed by F-Droid"
    }

    companion object {
        private const val TERMUX = "com.termux"
        private const val API = "https://f-droid.org/api/v1/packages/com.termux"
        private const val REPO = "https://f-droid.org/repo"
        /** F-Droid's signing key for com.termux (apksigner verify --print-certs on com.termux_1002.apk). */
        const val CERT_SHA256 = "228fb2cfe90831c1499ec3ccaf61e96e8e1ce70766b9474672ce427334d41c42"
    }
}

package io.github.raghavsatyadev.tvfreedom

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import io.github.raghavsatyadev.tvfreedom.ai.TermuxApkInstaller
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.security.MessageDigest
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/**
 * Dev & Git flavor-only F-Droid Termux APK downloader and PackageInstaller session runner.
 * Excluded completely from Play `ProdRelease` compilation and DEX.
 */
internal fun flavorTermuxInstaller(app: TvFreedomApp): TermuxApkInstaller =
    SelfInstallTermuxInstaller(app)

private class SelfInstallTermuxInstaller(private val ctx: Context) : TermuxApkInstaller {
    override val isSupported: Boolean
        get() = true

    override fun canInstall(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O || ctx.packageManager.canRequestPackageInstalls()

    override fun openUnknownSources() {
        val intent =
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${ctx.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ctx.startActivity(intent)
    }

    override suspend fun install(progress: (Float) -> Unit): TermuxApkInstaller.Result {
        if (!canInstall()) return TermuxApkInstaller.Result.NeedsPermission
        val apk = runCatching { download(progress) }.getOrElse {
            return TermuxApkInstaller.Result.Failed("Download failed: ${it.message ?: it.javaClass.simpleName}")
        }
        verify(apk)?.let {
            apk.delete()
            return TermuxApkInstaller.Result.Failed(it)
        }
        return try {
            installSession(apk)?.let { TermuxApkInstaller.Result.Failed(it) }
                ?: TermuxApkInstaller.Result.Installed
        } finally {
            apk.delete()
        }
    }

    private suspend fun download(progress: (Float) -> Unit): File = withContext(Dispatchers.IO) {
        val api = retrying { fetchText(API) }
        val vc = Regex("\"suggestedVersionCode\"\\s*:\\s*(\\d+)").find(api)?.groupValues?.get(1)
            ?: error("F-Droid did not say which Termux to get")
        val file = File(ctx.cacheDir, "termux_$vc.apk")
        ctx.cacheDir.listFiles { f -> f.name.startsWith("termux") && f != file }?.forEach { it.delete() }
        downloadRange("$REPO/com.termux_$vc.apk", file, "F-Droid", progress)
        file
    }

    private fun fetchText(url: String): String {
        val conn = openHttps(url)
        try {
            val code = conn.responseCode
            if (code !in 200..299) throw IOException("F-Droid answered $code")
            return conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private suspend fun downloadRange(url: String, file: File, server: String, progress: (Float) -> Unit) {
        retrying {
            val from = file.length()
            val conn = openHttps(url)
            if (from > 0) conn.setRequestProperty("Range", "bytes=$from-")
            try {
                val code = conn.responseCode
                if (code == 416) return@retrying
                if (code != 200 && code != 206) throw IOException("$server answered $code")
                val resumed = code == 206
                var done = if (resumed) from else 0L
                val contentLen = conn.contentLengthLong
                val total = if (contentLen > 0) done + contentLen else 0L
                conn.inputStream.use { input ->
                    FileOutputStream(file, resumed).use { out ->
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            val n = input.read(buf)
                            if (n < 0) break
                            out.write(buf, 0, n)
                            done += n
                            if (total > 0) progress(done.toFloat() / total)
                        }
                    }
                }
            } finally {
                conn.disconnect()
            }
        }
    }

    private fun openHttps(initialUrl: String): HttpURLConnection {
        var current = initialUrl
        repeat(5) {
            val parsed = URI(current)
            require(parsed.scheme.equals("https", ignoreCase = true)) { "HTTPS required: $current" }
            val conn = (parsed.toURL().openConnection() as HttpURLConnection).apply {
                connectTimeout = 20_000
                readTimeout = 30_000
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", "TVFreedom")
            }
            val code = conn.responseCode
            if (code in setOf(301, 302, 303, 307, 308)) {
                val loc = conn.getHeaderField("Location")
                conn.disconnect()
                if (loc.isNullOrBlank()) throw IOException("Redirect missing Location")
                current = parsed.resolve(loc).toString()
            } else {
                return conn
            }
        }
        throw IOException("Too many redirects")
    }

    private suspend fun <T> retrying(block: suspend () -> T): T {
        var last: IOException? = null
        repeat(TRIES) { n ->
            try {
                return block()
            } catch (e: IOException) {
                last = e
                delay(2_000L * (n + 1))
            }
        }
        throw last!!
    }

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

    private suspend fun installSession(apk: File): String? {
        val installer = ctx.packageManager.packageInstaller
        val params =
            PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
                setAppPackageName(TERMUX)
                if (Build.VERSION.SDK_INT >= 31) {
                    setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
                }
            }
        val id = installer.createSession(params)
        withContext(Dispatchers.IO) {
            installer.openSession(id).use { s ->
                s.openWrite("base.apk", 0, apk.length()).use { out ->
                    apk.inputStream().use { it.copyTo(out) }
                    s.fsync(out)
                }
            }
        }
        return suspendCancellableCoroutine { cont ->
            val action = "${ctx.packageName}.APK_INSTALL.$id"
            val receiver =
                object : BroadcastReceiver() {
                    override fun onReceive(c: Context, i: Intent) {
                        val status = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
                        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
                            @Suppress("DEPRECATION")
                            val confirm = i.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
                            confirm?.let { ctx.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                            return
                        }
                        runCatching { ctx.unregisterReceiver(this) }
                        val why =
                            if (status == PackageInstaller.STATUS_SUCCESS) null
                            else i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
                                ?: "Android did not install the app"
                        if (cont.isActive) cont.resume(why)
                    }
                }
            ContextCompat.registerReceiver(ctx, receiver, IntentFilter(action), ContextCompat.RECEIVER_NOT_EXPORTED)
            cont.invokeOnCancellation { runCatching { ctx.unregisterReceiver(receiver) } }
            val reply =
                PendingIntent.getBroadcast(
                    ctx,
                    id,
                    Intent(action).setPackage(ctx.packageName),
                    PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
            installer.openSession(id).use { it.commit(reply.intentSender) }
        }
    }

    private companion object {
        const val TRIES = 5
        const val TERMUX = "com.termux"
        const val API = "https://f-droid.org/api/v1/packages/com.termux"
        const val REPO = "https://f-droid.org/repo"
        const val CERT_SHA256 = "228fb2cfe90831c1499ec3ccaf61e96e8e1ce70766b9474672ce427334d41c42"
    }
}

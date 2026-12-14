package io.github.raghavsatyadev.tvfreedom.store

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import io.ktor.client.request.header
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.HttpHeaders
import io.ktor.http.contentLength
import io.ktor.utils.io.jvm.javaio.toInputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/** Downloads an APK and hands it to PackageInstaller, for Termux setup and the self-updater. */
internal object ApkInstall {
  private const val TRIES = 5

  fun canInstall(ctx: Context) =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.O || ctx.packageManager.canRequestPackageInstalls()

  /** The "Install unknown apps" switch for TVFreedom. */
  fun unknownSources(ctx: Context): Intent =
    Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${ctx.packageName}"))
      .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

  /**
   * A slow or broken connection does not start over: each try asks only for the bytes still missing,
   * and the part already in [file] stays for the next "Try again". [progress] gets 0..1.
   */
  suspend fun download(url: String, file: File, server: String, progress: (Float) -> Unit) {
    withContext(Dispatchers.IO) {
      retrying {
        val from = file.length()
        // from > 0 asks for the rest of the file (206); a server that ignores it answers 200 with
        // the whole file.
        http
          .prepareGet(url) { if (from > 0) header(HttpHeaders.Range, "bytes=$from-") }
          .execute { r ->
            val code = r.status.value
            if (code == 416) return@execute // the cached part is already the whole file
            if (code != 200 && code != 206) throw IOException("$server answered $code")
            val resumed = code == 206
            var done = if (resumed) from else 0L
            val total = r.contentLength()?.takeIf { it > 0 }?.let { done + it } ?: 0L
            r.bodyAsChannel().toInputStream().use { input ->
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
          }
      }
    }
  }

  /** Runs [block] up to [TRIES] times, waiting a little longer after each failed try. */
  suspend fun <T> retrying(block: suspend () -> T): T {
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

  /** Null once [apk] is installed as [packageName]; otherwise Android's reason. */
  suspend fun install(ctx: Context, apk: File, packageName: String): String? {
    val installer = ctx.packageManager.packageInstaller
    val params =
      PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
        setAppPackageName(packageName)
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
            val status =
              i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
            // Android's "Install?" screen: show it and wait for the next status.
            if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
              @Suppress("DEPRECATION")
              val confirm = i.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
              confirm?.let { ctx.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
              return
            }
            runCatching { ctx.unregisterReceiver(this) }
            val why =
              if (status == PackageInstaller.STATUS_SUCCESS) null
              else
                i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
                  ?: "Android did not install the app"
            if (cont.isActive) cont.resume(why)
          }
        }
      ContextCompat.registerReceiver(
        ctx,
        receiver,
        IntentFilter(action),
        ContextCompat.RECEIVER_NOT_EXPORTED,
      )
      cont.invokeOnCancellation { runCatching { ctx.unregisterReceiver(receiver) } }
      // Mutable so PackageInstaller can add its status extras; explicit so only TVFreedom gets it.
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
}

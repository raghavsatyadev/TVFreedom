package io.github.raghavsatyadev.tvfreedom.store

import android.content.Context
import io.github.raghavsatyadev.tvfreedom.ui.UpdateInstall
import java.io.File
import kotlin.coroutines.cancellation.CancellationException

/** Installs a newer TVFreedom APK from GitHub Releases. Only GitRelease and DevDebug call this. */
internal class SelfUpdater(private val ctx: Context) {

  suspend fun install(apkUrl: String, progress: (Float) -> Unit): UpdateInstall {
    if (!ApkInstall.canInstall(ctx)) {
      ctx.startActivity(ApkInstall.unknownSources(ctx))
      return UpdateInstall.NeedsPermission
    }
    val apk = File(ctx.cacheDir, "update_${apkUrl.hashCode()}.apk")
    ctx.cacheDir.listFiles { f -> f.name.startsWith("update_") && f != apk }?.forEach { it.delete() }
    return try {
      var percent = -1
      ApkInstall.download(apkUrl, apk, "GitHub") {
        val now = (it * 100).toInt()
        if (now != percent) {
          percent = now
          progress(it)
        }
      }
      installDownloaded(apk)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      UpdateInstall.Failed(e.message ?: e.javaClass.simpleName)
    }
  }

  private suspend fun installDownloaded(apk: File): UpdateInstall {
    val pkg = ctx.packageManager.getPackageArchiveInfo(apk.path, 0)?.packageName
    // A debug build (".debug" id) gets the release app installed next to it. For updates of the
    // same package Android itself refuses a different signing key.
    if (pkg == null || (pkg != ctx.packageName && pkg != ctx.packageName.removeSuffix(".debug"))) {
      apk.delete()
      return UpdateInstall.Failed("The download is not TVFreedom")
    }
    val why = ApkInstall.install(ctx, apk, pkg)
    apk.delete()
    return if (why == null) UpdateInstall.Installed else UpdateInstall.Failed(why)
  }
}

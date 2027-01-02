package io.github.raghavsatyadev.tvfreedom

import io.github.raghavsatyadev.appkit.updater.AppUpdates
import io.github.raghavsatyadev.tvfreedom.ai.TermuxApkInstaller

/** [TvFreedomApp] with what only the app module knows: which flavor this build is. */
class FlavoredApp : TvFreedomApp() {
  override val selfUpdate: Boolean
    get() = BuildConfig.SELF_UPDATE_ENABLED

  override fun createUpdates(): AppUpdates = flavorUpdates(this)

  override fun createTermuxInstaller(): TermuxApkInstaller = flavorTermuxInstaller(this)

  override val askDiagnostics: Boolean
    get() = listOf("benchmark", "nonMinified").none { BuildConfig.BUILD_TYPE.startsWith(it) }
}

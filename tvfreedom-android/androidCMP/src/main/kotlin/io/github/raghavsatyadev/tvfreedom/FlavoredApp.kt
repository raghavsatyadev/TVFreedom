package io.github.raghavsatyadev.tvfreedom

/** [TvFreedomApp] with what only the app module knows: which flavor this build is. */
class FlavoredApp : TvFreedomApp() {
  override val selfUpdate: Boolean
    get() = BuildConfig.SELF_UPDATE_ENABLED

  override val askDiagnostics: Boolean
    get() = listOf("benchmark", "nonMinified").none { BuildConfig.BUILD_TYPE.startsWith(it) }
}

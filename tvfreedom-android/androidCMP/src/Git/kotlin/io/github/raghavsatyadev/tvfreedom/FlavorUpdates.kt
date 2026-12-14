package io.github.raghavsatyadev.tvfreedom

import io.github.raghavsatyadev.appkit.updater.AppUpdates
import io.github.raghavsatyadev.appkit.updater.GitHubReleasesClient
import io.github.raghavsatyadev.appkit.updater.android.AndroidGitHubUpdater

/** GitHub Releases self-update (Dev and Git builds); the release carries `TVFreedom-<ver>.apk`. */
internal fun flavorUpdates(app: TvFreedomApp): AppUpdates {
  val version = app.platform.appVersionName
  val client =
    GitHubReleasesClient(
      owner = "raghavsatyadev",
      repo = "TVFreedom",
      userAgent = "TVFreedom/$version",
      assetSelector = { assets ->
        assets.firstOrNull { it.name.startsWith("TVFreedom-") && it.name.endsWith(".apk", ignoreCase = true) }
      },
    )
  return AndroidGitHubUpdater(app, client, version, currentActivity = { app.currentActivity })
}

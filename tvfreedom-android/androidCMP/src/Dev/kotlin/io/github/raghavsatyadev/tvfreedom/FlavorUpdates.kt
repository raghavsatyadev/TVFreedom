package io.github.raghavsatyadev.tvfreedom

import io.github.raghavsatyadev.appkit.updater.AppUpdates
import io.github.raghavsatyadev.appkit.updater.AssetSelectors
import io.github.raghavsatyadev.appkit.updater.GitHubReleasesClient
import io.github.raghavsatyadev.appkit.updater.android.AndroidGitHubUpdater

/**
 * GitHub Releases self-update (Dev and Git builds); the release carries `TVFreedom-<ver>-<abi>.apk`.
 */
internal fun flavorUpdates(app: TvFreedomApp): AppUpdates {
  val version = app.platform.appVersionName
  val client =
    GitHubReleasesClient(
      owner = "raghavsatyadev",
      repo = "TVFreedom",
      userAgent = "TVFreedom/$version",
      assetSelector =
        AssetSelectors.apkForAbis(
          nameFilter = {
            it.startsWith("TVFreedom-") &&
              !it.startsWith("TVFreedom-Launcher-") &&
              !it.equals("TVFreedomHome.apk", ignoreCase = true)
          }
        ),
    )
  return AndroidGitHubUpdater(app, client, version, currentActivity = { app.currentActivity })
}

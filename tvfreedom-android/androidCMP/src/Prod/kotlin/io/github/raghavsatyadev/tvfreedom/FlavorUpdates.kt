package io.github.raghavsatyadev.tvfreedom

import io.github.raghavsatyadev.appkit.updater.AppUpdates
import io.github.raghavsatyadev.appkit.updater.NoOpAppUpdates
import io.github.raghavsatyadev.tvfreedom.ai.NoOpTermuxApkInstaller
import io.github.raghavsatyadev.tvfreedom.ai.TermuxApkInstaller

/** Google Play build: Play updates the app, so no self-updater and zero self-installer DEX code. */
internal fun flavorUpdates(app: TvFreedomApp): AppUpdates = NoOpAppUpdates(app.platform.appVersionName)

internal fun flavorTermuxInstaller(@Suppress("UNUSED_PARAMETER") app: TvFreedomApp): TermuxApkInstaller =
    NoOpTermuxApkInstaller

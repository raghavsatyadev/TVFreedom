package io.github.raghavsatyadev.tvfreedom

import io.github.raghavsatyadev.appkit.updater.AppUpdates
import io.github.raghavsatyadev.appkit.updater.NoOpAppUpdates

/** Google Play build: Play updates the app, so no self-updater (and no install permission). */
internal fun flavorUpdates(app: TvFreedomApp): AppUpdates = NoOpAppUpdates(app.platform.appVersionName)

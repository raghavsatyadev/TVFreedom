package io.github.raghavsatyadev.tvfreedom

import android.app.Activity
import android.app.Application
import android.os.Bundle
import io.github.raghavsatyadev.appkit.diagnostics.AndroidDiagnosticsPlatform
import io.github.raghavsatyadev.appkit.diagnostics.DiagnosticsConfig
import io.github.raghavsatyadev.appkit.diagnostics.DiagnosticsManager
import io.github.raghavsatyadev.appkit.settings.AgentSettingsDrop
import io.github.raghavsatyadev.appkit.updater.AppUpdates
import io.github.raghavsatyadev.appkit.updater.NoOpAppUpdates
import io.github.raghavsatyadev.tvfreedom.ai.NoOpTermuxApkInstaller
import io.github.raghavsatyadev.tvfreedom.ai.TermuxApkInstaller
import io.github.raghavsatyadev.tvfreedom.store.SettingsTransfer
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

open class TvFreedomApp : Application() {
    /** True in builds that may install APKs; the app module's flavor decides. */
    protected open val selfUpdate: Boolean get() = false

    /** GitHub self-updater; the app module's Dev and Git flavors supply AppKit's installer. */
    protected open fun createUpdates(): AppUpdates = NoOpAppUpdates(platform.appVersionName)

    /** F-Droid Termux APK installer; bound only in Dev and Git flavors (NoOp in Play Prod). */
    protected open fun createTermuxInstaller(): TermuxApkInstaller = NoOpTermuxApkInstaller

    /** The resumed activity, which AppKit's updater starts the installer from. */
    @Volatile
    var currentActivity: Activity? = null
        private set

    /** False in the profile and benchmark builds, whose UI journeys the consent dialog would block. */
    protected open val askDiagnostics: Boolean get() = true

    lateinit var platform: AndroidPlatform
        private set

    private val started = MutableStateFlow(0)

    /** True while TVFreedom is on screen. Gemini Nano only answers then. */
    val open: StateFlow<Int> get() = started

    override fun onCreate() {
        super.onCreate()
        platform = AndroidPlatform(this, open, selfUpdate, { createUpdates() }, { createTermuxInstaller() })
        DiagnosticsManager.initialize(
            DiagnosticsConfig("TVFreedom", platform.appVersionName, "raghavsatyadev/TVFreedom"),
            AndroidDiagnosticsPlatform(this),
            promptOnFirstRun = askDiagnostics,
        )
        val transfer = SettingsTransfer(platform.storage)
        registerActivityLifecycleCallbacks(
            AgentSettingsDrop(this, MainScope(), { transfer.exportJson() }, { transfer.importJson(it) }),
        )
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityStarted(a: Activity) { started.value++ }
            override fun onActivityStopped(a: Activity) { started.value-- }
            override fun onActivityCreated(a: Activity, b: Bundle?) {}
            override fun onActivityResumed(a: Activity) { currentActivity = a }
            override fun onActivityPaused(a: Activity) { if (currentActivity === a) currentActivity = null }
            override fun onActivitySaveInstanceState(a: Activity, b: Bundle) {}
            override fun onActivityDestroyed(a: Activity) {}
        })
    }
}

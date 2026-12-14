package io.github.raghavsatyadev.tvfreedom

import android.app.Activity
import android.app.Application
import android.os.Bundle
import io.github.raghavsatyadev.tvfreedom.store.SettingsTransfer
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

open class TvFreedomApp : Application() {
    /** True in builds that may install APKs; the app module's flavor decides. */
    protected open val selfUpdate: Boolean get() = false

    lateinit var platform: AndroidPlatform
        private set

    private val started = MutableStateFlow(0)

    /** True while TVFreedom is on screen. Gemini Nano only answers then. */
    val open: StateFlow<Int> get() = started

    override fun onCreate() {
        super.onCreate()
        platform = AndroidPlatform(this, open, selfUpdate)
        val transfer = SettingsTransfer(platform.storage)
        registerActivityLifecycleCallbacks(
            AgentSettingsDrop(this, MainScope(), { transfer.exportJson() }, { transfer.importJson(it) }),
        )
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityStarted(a: Activity) { started.value++ }
            override fun onActivityStopped(a: Activity) { started.value-- }
            override fun onActivityCreated(a: Activity, b: Bundle?) {}
            override fun onActivityResumed(a: Activity) {}
            override fun onActivityPaused(a: Activity) {}
            override fun onActivitySaveInstanceState(a: Activity, b: Bundle) {}
            override fun onActivityDestroyed(a: Activity) {}
        })
    }
}

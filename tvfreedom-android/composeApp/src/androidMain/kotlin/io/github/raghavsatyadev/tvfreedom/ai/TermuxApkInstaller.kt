package io.github.raghavsatyadev.tvfreedom.ai

/**
 * Flavor-isolated F-Droid Termux APK installer contract.
 * Implemented only in `Dev` and `Git` flavors; `ProdRelease` binds [NoOpTermuxApkInstaller] so Play
 * builds carry zero self-installer bytecode in DEX.
 */
interface TermuxApkInstaller {
    sealed interface Result {
        data object Installed : Result
        data object NeedsPermission : Result
        data class Failed(val why: String) : Result
    }

    val isSupported: Boolean

    fun canInstall(): Boolean

    fun openUnknownSources()

    suspend fun install(progress: (Float) -> Unit): Result
}

object NoOpTermuxApkInstaller : TermuxApkInstaller {
    override val isSupported: Boolean
        get() = false

    override fun canInstall(): Boolean = false

    override fun openUnknownSources() = Unit

    override suspend fun install(progress: (Float) -> Unit): TermuxApkInstaller.Result =
        TermuxApkInstaller.Result.Failed("Self-install is disabled in Google Play builds.")
}

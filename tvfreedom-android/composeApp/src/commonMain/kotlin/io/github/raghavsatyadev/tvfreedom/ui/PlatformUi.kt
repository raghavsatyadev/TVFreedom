package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState

import io.github.raghavsatyadev.tvfreedom.store.ApkInspectResult
import io.github.raghavsatyadev.tvfreedom.store.PickedLocalFile

/** An image decoded at no more than [maxWidth] px wide (a 4K screenshot would be 33 MB), or null. */
expect fun decodeImage(bytes: ByteArray, maxWidth: Int = 1280): ImageBitmap?

/** Opens the platform's photo picker; [onPicked] gets the chosen image's bytes. */
@Composable
expect fun rememberImagePicker(onPicked: (ByteArray) -> Unit): () -> Unit

/** Pick one or more APKs or .apks/.xapk/.apkm bundles from the phone and inspect them off the UI thread. */
@Composable
expect fun rememberApkPicker(onPicked: (ApkInspectResult) -> Unit): () -> Unit

/** Pick one or more local files to send to the TV over Wi-Fi. */
@Composable
expect fun rememberFilesPicker(onPicked: (List<PickedLocalFile>) -> Unit): () -> Unit

/** Open an HTTPS URL in the phone's browser (GitHub releases, issue reports, etc.). */
@Composable
expect fun rememberOpenUrl(): (String) -> Unit

/** Copy [text] to the phone's clipboard. */
@Composable
expect fun rememberCopyText(): (String) -> Unit

/** A runtime permission: [granted] now, and [ask] shows the system prompt once. */
interface PermissionAsk {
    val granted: Boolean
    fun ask()
}

enum class Permission { LOCATION, LOCAL_NETWORK }

/** [onResult] gets the user's answer after [PermissionAsk.ask]. A permission the platform doesn't need is granted. */
@Composable
expect fun rememberPermission(p: Permission, onResult: (Boolean) -> Unit = {}): PermissionAsk

/** The phone's back button runs [onBack] while [enabled]. */
@Composable
fun SystemBack(enabled: Boolean, onBack: () -> Unit) = NavigationBackHandler(
    state = rememberNavigationEventState(NavigationEventInfo.None),
    isBackEnabled = enabled,
    onBackCompleted = onBack,
)

/** The steps that set up Claude in Termux (Android only). */
@Composable
expect fun TermuxSetup(vm: TvFreedomViewModel)

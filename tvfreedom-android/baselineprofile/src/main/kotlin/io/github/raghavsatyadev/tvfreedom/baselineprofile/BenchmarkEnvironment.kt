package io.github.raghavsatyadev.tvfreedom.baselineprofile

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.StaleObjectException
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import java.util.regex.Pattern

private const val DEFAULT_TARGET_APP_ID = "io.github.raghavsatyadev.tvfreedom"
private const val FIND_TIMEOUT_MS = 2_000L
private const val SETTLE_MS = 700L
private const val LAUNCH_TIMEOUT_MS = 5_000L

/** The tested app's id, injected by the `targetAppId` instrumentation argument. */
internal fun targetPackageName(): String =
    InstrumentationRegistry.getArguments().getString("targetAppId")?.takeIf { it.isNotBlank() }
        ?: DEFAULT_TARGET_APP_ID

private fun pattern(alternatives: String): Pattern =
    Pattern.compile(".*($alternatives).*", Pattern.CASE_INSENSITIVE)

/**
 * Waits for the app's first window to replace the system splash (it holds ~900 ms), so the first
 * journey step never races it.
 */
internal fun MacrobenchmarkScope.awaitAppWindow() {
    device.wait(Until.hasObject(By.pkg(packageName).depth(0)), LAUNCH_TIMEOUT_MS)
}

internal fun MacrobenchmarkScope.settle(delayMs: Long = SETTLE_MS) {
    device.waitForIdle(3_000L)
    Thread.sleep(delayMs)
}

private fun MacrobenchmarkScope.find(label: String, timeoutMs: Long = FIND_TIMEOUT_MS): UiObject2? {
    val p = pattern(label)
    return device.wait(Until.findObject(By.desc(p)), timeoutMs)
        ?: device.wait(Until.findObject(By.text(p)), timeoutMs)
}

/** Clicks the element whose text or description matches [label]; false if it never shows up. */
internal fun MacrobenchmarkScope.clickOptional(label: String): Boolean {
    val target = find(label) ?: return false
    try {
        target.click()
    } catch (_: StaleObjectException) {
        // A recomposition replaced the node between finding and clicking it: look it up once more.
        (find(label) ?: return false).click()
    }
    settle()
    return true
}

/**
 * Leaves the first-run guide and turns down the logs prompt that opens shortly after it; both cover
 * the app on a fresh install. Fails when the home screen still isn't there, so a blocked run never
 * ships a profile without the main screens.
 */
internal fun MacrobenchmarkScope.dismissFirstRun() {
    clickOptional("Skip")
    clickOptional("Not now")
    check(hasLabel("More options")) { "The home screen never appeared" }
}

internal fun MacrobenchmarkScope.hasLabel(label: String): Boolean = find(label) != null

internal fun MacrobenchmarkScope.pressBackAndSettle() {
    device.pressBack()
    settle()
}

internal fun MacrobenchmarkScope.scrollDownAndUp() {
    val x = device.displayWidth / 2
    val low = (device.displayHeight * 0.75).toInt()
    val high = (device.displayHeight * 0.25).toInt()
    device.swipe(x, low, x, high, 40)
    settle()
    device.swipe(x, high, x, low, 40)
    settle()
}

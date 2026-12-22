package io.github.raghavsatyadev.tvfreedom.baselineprofile

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Generates the profiles `:androidCMP` ships. Run through `:androidCMP:generateBaselineProfile`
 * (see .github/workflows/baseline-profile.yml); never in a normal build.
 *
 * No TV is attached on a managed device, so the journeys stay on what the phone shows alone:
 * finding a TV, the manual connect sheet, and Settings.
 */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {

    @get:Rule val rule = BaselineProfileRule()

    /** Cold start only: this is what goes into the startup profile (DEX layout optimisation). */
    @Test
    fun generateStartupProfile() =
        rule.collect(
            packageName = targetPackageName(),
            includeInStartupProfile = true,
            maxIterations = 1,
            stableIterations = 1,
        ) {
            pressHome()
            startActivityAndWait()
            awaitAppWindow()
            dismissFirstRun()
            settle()
        }

    /** Startup plus the three journeys a first-time user takes on the phone alone. */
    @Test
    fun generateBaselineProfile() =
        rule.collect(
            packageName = targetPackageName(),
            includeInStartupProfile = false,
            maxIterations = 1,
            stableIterations = 1,
        ) {
            pressHome()
            startActivityAndWait()
            awaitAppWindow()
            dismissFirstRun()
            settle()

            // CUJ 1: Home: rescan for TVs from the menu.
            scanJourney()

            // CUJ 2: the manual connect sheet, its pairing-code dialog and the brand guide.
            connectJourney()

            // CUJ 3: Settings and back.
            settingsJourney()
        }

    private fun MacrobenchmarkScope.scanJourney() {
        if (clickOptional("More options")) clickOptional("Rescan")
        scrollDownAndUp()
    }

    private fun MacrobenchmarkScope.connectJourney() {
        if (!clickOptional("Manual IP")) return
        if (clickOptional("Pair with a 6-digit")) clickOptional("Cancel")
        if (clickOptional("How to turn on debugging")) scrollDownAndUp()
        // The guide and the sheet may each take a back press.
        repeat(2) { if (!hasLabel("More options")) pressBackAndSettle() }
    }

    private fun MacrobenchmarkScope.settingsJourney() {
        if (!clickOptional("More options") || !clickOptional("Settings")) return
        scrollDownAndUp()
        pressBackAndSettle()
    }
}

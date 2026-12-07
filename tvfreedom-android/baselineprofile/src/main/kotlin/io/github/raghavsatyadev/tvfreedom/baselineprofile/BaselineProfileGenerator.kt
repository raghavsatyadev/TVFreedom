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
 * first-run setup, finding a TV, and Settings.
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
            maxIterations = 5,
            stableIterations = 3,
        ) {
            pressHome()
            startActivityAndWait()
            awaitAppWindow()
            settle()
        }

    /** Startup plus the three journeys a first-time user takes on the phone alone. */
    @Test
    fun generateBaselineProfile() =
        rule.collect(
            packageName = targetPackageName(),
            includeInStartupProfile = false,
            maxIterations = 5,
            stableIterations = 3,
        ) {
            pressHome()
            startActivityAndWait()
            awaitAppWindow()
            settle()

            // CUJ 1: first-run setup (only on the first launch after a data clear): scroll the
            // brand guide, then "Find my TV" leads on to the Connect screen.
            setupJourney()

            // CUJ 2: Connect screen: rescan for TVs, open and dismiss the pairing-code sheet.
            connectJourney()

            // CUJ 3: Settings and back.
            settingsJourney()
        }

    private fun MacrobenchmarkScope.setupJourney() {
        if (!clickOptional("Pick your TV brand")) return
        scrollDownAndUp()
        clickOptional("Find my TV")
    }

    private fun MacrobenchmarkScope.connectJourney() {
        clickOptional("Rescan")
        scrollDownAndUp()
        if (clickOptional("Pair with a code")) clickOptional("Cancel")
    }

    private fun MacrobenchmarkScope.settingsJourney() {
        if (!clickOptional("Settings")) return
        scrollDownAndUp()
        pressBackAndSettle()
    }
}

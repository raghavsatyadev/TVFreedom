package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.raghavsatyadev.appkit.energy.EnergyBar
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.LocalAppEnergyHue

/** Energy progress bar ([progress] 0..1) using the hue-shifting split meter. */
@Composable
internal fun WavyBar(
    progress: Float,
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") amplitude: (Float) -> Float = { 1f },
    hue: EnergyHue = LocalAppEnergyHue.current,
) {
    EnergyBar(
        progress = { progress.coerceIn(0f, 1f) },
        hue = hue,
        modifier = modifier,
    )
}

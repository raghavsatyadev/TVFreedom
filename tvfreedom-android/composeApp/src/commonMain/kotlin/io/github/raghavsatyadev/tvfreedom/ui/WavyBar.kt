@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.raghavsatyadev.appkit.motion.animationsEnabled

/** A wavy progress bar ([progress] 0..1) that turns into a flat, still line when animations are off. */
@Composable
internal fun WavyBar(progress: Float, modifier: Modifier = Modifier, amplitude: (Float) -> Float = { 1f }) {
    val animate = animationsEnabled()
    LinearWavyProgressIndicator(
        progress = { progress },
        modifier = modifier,
        amplitude = { if (animate) amplitude(it) else 0f },
    )
}

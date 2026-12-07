@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import io.github.raghavsatyadev.tvfreedom.store.Settings.ThemeMode

/** Shows [text] as a plain tooltip over an icon-only control: on hover, or on long-press on touch. */
@Composable
fun IconTooltip(text: String?, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
        tooltip = { if (!text.isNullOrBlank()) PlainTooltip { Text(text) } },
        state = rememberTooltipState(),
        modifier = modifier,
        enableUserInput = !text.isNullOrBlank(),
        content = content,
    )
}

/**
 * Top-bar sun/moon button: a sun while the screen is dark, a moon while it is light. One tap flips
 * Light <-> Dark, uncovering the new colours with a circle that grows from the button itself.
 */
@Composable
fun ThemeToggleButton(mode: ThemeMode, onPick: (ThemeMode) -> Unit) {
    val dark = mode.isDark(isSystemInDarkTheme())
    val reveal = rememberThemeRevealTrigger()
    val label = if (dark) "Switch to light theme" else "Switch to dark theme"
    IconTooltip(label) {
        IconButton(
            onClick = { reveal.run(!dark) { onPick(if (dark) ThemeMode.LIGHT else ThemeMode.DARK) } },
            modifier = reveal.modifier,
        ) { Icon(if (dark) Icons.LightMode else Icons.DarkMode, label) }
    }
}

@Preview
@Composable
private fun ThemeToggleButtonDarkPreview() {
    TvFreedomTheme(darkTheme = true) { Surface { ThemeToggleButton(ThemeMode.DARK) {} } }
}

@Preview
@Composable
private fun ThemeToggleButtonLightPreview() {
    TvFreedomTheme(darkTheme = false) { Surface { ThemeToggleButton(ThemeMode.LIGHT) {} } }
}

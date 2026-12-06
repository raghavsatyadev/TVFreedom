@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import io.github.raghavsatyadev.tvfreedom.store.Settings.ThemeMode

/** Whether [mode] shows dark colours, given the phone's own setting. */
fun ThemeMode.isDark(systemDark: Boolean) = when (this) {
    ThemeMode.SYSTEM -> systemDark
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

/**
 * Light, dark or follow phone, one row each. Picking a row that changes the colours uncovers them
 * with a circle from that row.
 */
@Composable
fun ThemePicker(selected: ThemeMode, onPick: (ThemeMode) -> Unit) {
    val systemDark = isSystemInDarkTheme()
    val modes = ThemeMode.entries
    Column(Modifier.selectableGroup()) {
        modes.forEachIndexed { i, mode ->
            val reveal = rememberThemeRevealTrigger()
            SegmentedListItem(
                onClick = { if (mode != selected) reveal.run(mode.isDark(systemDark)) { onPick(mode) } },
                modifier = reveal.modifier,
                shapes = seg(i, modes.size),
                colors = segColors(),
                trailingContent = { RadioButton(mode == selected, null) },
            ) { Text(mode.label) }
        }
    }
}

@Preview
@Composable
private fun ThemePickerDarkPreview() {
    TvFreedomTheme(darkTheme = true) {
        Surface { var mode by remember { mutableStateOf(ThemeMode.DARK) }; ThemePicker(mode) { mode = it } }
    }
}

@Preview
@Composable
private fun ThemePickerLightPreview() {
    TvFreedomTheme(darkTheme = false) {
        Surface { var mode by remember { mutableStateOf(ThemeMode.LIGHT) }; ThemePicker(mode) { mode = it } }
    }
}

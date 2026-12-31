package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.energy.EnergyDivider
import io.github.raghavsatyadev.appkit.energy.EnergyRadio
import io.github.raghavsatyadev.appkit.energy.GlassPanel

/**
 * Pick one of [options]: one quiet glass panel with a row per option and a luminous EnergyRadio.
 */
@Composable
fun <T> RadioGroup(
    options: List<T>,
    selected: T?,
    label: (T) -> String,
    hint: (T) -> String = { "" },
    enabled: Boolean = true,
    onPick: (T) -> Unit,
) {
    GlassPanel(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.selectableGroup()) {
            options.forEachIndexed { i, o ->
                if (i > 0) EnergyDivider(Modifier.padding(start = 60.dp, end = 16.dp))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 60.dp)
                        .selectable(o == selected, enabled, Role.RadioButton) { onPick(o) }
                        .padding(start = 16.dp, end = 20.dp, top = 10.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    EnergyRadio(
                        selected = o == selected,
                        onClick = null,
                        enabled = enabled,
                        modifier = Modifier.padding(end = 14.dp),
                    )
                    Column {
                        Text(label(o), style = MaterialTheme.typography.bodyLarge)
                        hint(o).takeIf { it.isNotEmpty() }?.let {
                            Text(
                                it,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

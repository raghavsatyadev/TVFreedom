package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.energy.EnergyCheckbox
import io.github.raghavsatyadev.appkit.energy.EnergyDivider
import io.github.raghavsatyadev.appkit.energy.EnergySegmentedRow
import io.github.raghavsatyadev.appkit.energy.GlassPanel
import io.github.raghavsatyadev.tvfreedom.flow.Change

/** "By run" / "By change" at the top of Restore. */
@Composable
fun RestoreTabs(tab: Int, enabled: Boolean, onPick: (Int) -> Unit) {
    EnergySegmentedRow(
        options = listOf("By run", "By change"),
        selectedIndex = tab.coerceIn(0, 1),
        onSelect = { if (enabled) onPick(it) },
        modifier = Modifier.fillMaxWidth(),
    )
}

/** Every single change still in effect, a card per run, newest first; tick the ones to undo. */
fun LazyListScope.changeTab(s: UiState, onPick: (String) -> Unit) {
    val groups = s.changes ?: return
    if (groups.isEmpty()) item(key = "nochanges") {
        Text(
            "Nothing TVFreedom changed is still in effect on this TV.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    groups.forEach { g ->
        val key = g.changes.first().id
        item(key = "glabel:$key") { GroupLabel(g.title) }
        item(key = "group:$key") { CheckGroup(g.changes, s.picked, enabled = !s.busy, onPick = onPick) }
    }
}

@Composable
private fun CheckGroup(changes: List<Change>, picked: Set<String>, enabled: Boolean, onPick: (String) -> Unit) {
    GlassPanel(modifier = Modifier.fillMaxWidth()) {
        Column {
            changes.forEachIndexed { i, c ->
                if (i > 0) EnergyDivider(Modifier.padding(start = 60.dp, end = 16.dp))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 60.dp)
                        .toggleable(c.id in picked, enabled, Role.Checkbox) { onPick(c.id) }
                        .padding(start = 16.dp, end = 20.dp, top = 10.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    EnergyCheckbox(
                        checked = c.id in picked,
                        onCheckedChange = null,
                        enabled = enabled,
                        modifier = Modifier.padding(end = 14.dp),
                    )
                    Column {
                        Text(c.title, style = MaterialTheme.typography.bodyLarge)
                        c.detail.takeIf { it.isNotEmpty() }?.let {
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

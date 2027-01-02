package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.GlassPanel

/**
 * One Termux setup step: how many are left, one sentence, one button. [progress] (0..1) shows a bar instead of the
 * button; [note] is a small line under the button; [second] is a quieter way out (text, action).
 */
@Composable
fun StepCard(
    step: TermuxStep,
    title: String,
    body: String,
    action: String,
    icon: ImageVector,
    progress: Float? = null,
    note: String? = null,
    second: Pair<String, () -> Unit>? = null,
    onClick: () -> Unit,
) {
    val left = TermuxStep.READY.ordinal - step.ordinal
    GlassPanel(
        modifier = Modifier.fillMaxWidth(),
        hue = EnergyHue.Cobalt,
        glow = { 0.45f },
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                if (left == 1) "Last step" else "Up to $left steps left",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Column(Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (progress != null) WavyBar(progress, Modifier.fillMaxWidth(), hue = EnergyHue.Cobalt)
                else MainAction(action, icon, onClick = onClick)
                note?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                second?.let { (text, go) -> SecondAction(text, null, onClick = go) }
            }
        }
    }
}

/** One line under the AI choice, the same for every AI: a tick and "… is ready", or what is happening now. */
@Composable
fun AiStatusLine(text: String, ready: Boolean = false) {
    Row(Modifier.padding(start = 4.dp).heightIn(min = 32.dp), verticalAlignment = Alignment.CenterVertically) {
        if (ready) {
            Icon(Icons.Done, null, tint = EnergyHue.Emerald.toneInk, modifier = Modifier.padding(end = 8.dp))
        }
        Text(
            text,
            style = MaterialTheme.typography.bodyLarge,
            color = if (ready) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

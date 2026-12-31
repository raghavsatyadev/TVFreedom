package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.GlassPanel
import io.github.raghavsatyadev.tvfreedom.core.Text as Fmt

/** Memory in use on the TV before the run and after its restart. */
@Composable
fun RamCard(before: Int?, after: Int) {
    val less = if (before != null) before - after else 0
    GlassPanel(
        modifier = Modifier.fillMaxWidth(),
        hue = if (less > 0) EnergyHue.Emerald else EnergyHue.Cobalt,
        glow = { if (less > 0) 0.55f else 0.30f },
    ) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                "Memory used on the TV",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                if (before != null) "${mb(before)}  →  ${mb(after)}" else mb(after),
                style = MaterialTheme.typography.headlineSmall,
            )
            Text(
                if (less > 0) "${mb(less)} less in use after the restart"
                else if (before != null) "Before the changes, and after the restart"
                else "After the restart",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun mb(v: Int) = if (v >= 1024) Fmt.oneDecimal(v / 1024.0) + " GB" else "$v MB"

/** What the TV showed after the restart. */
@Composable
fun TvScreenshot(png: ByteArray?) {
    // A 4K screenshot is 33 MB as a bitmap: decodeImage keeps it at about 1280 px wide.
    val bitmap = remember(png) { png?.let { runCatching { decodeImage(it) }.getOrNull() } } ?: return
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GroupLabel("The TV now")
        GlassPanel(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large) {
            Image(
                bitmap,
                "The TV's screen after the restart",
                Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large),
                contentScale = ContentScale.FillWidth,
            )
        }
    }
}

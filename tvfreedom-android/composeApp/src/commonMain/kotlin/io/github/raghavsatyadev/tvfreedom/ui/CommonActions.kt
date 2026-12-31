package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import io.github.raghavsatyadev.appkit.energy.EnergyButton
import io.github.raghavsatyadev.appkit.energy.EnergyDialog
import io.github.raghavsatyadev.appkit.energy.EnergyGhostButton
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergySecondaryButton
import io.github.raghavsatyadev.appkit.energy.EnergyTextField
import io.github.raghavsatyadev.appkit.energy.GlassPanel
import io.github.raghavsatyadev.appkit.energy.LocalAppEnergyHue

/** The one main action of a screen: a full-width luminous EnergyButton. */
@Composable
fun MainAction(
    text: String,
    icon: ImageVector?,
    enabled: Boolean = true,
    hue: EnergyHue = LocalAppEnergyHue.current,
    onClick: () -> Unit,
) {
    EnergyButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        enabled = enabled,
        hue = hue,
    ) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text)
    }
}

@Composable
fun SecondAction(
    text: String,
    icon: ImageVector?,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    EnergySecondaryButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        enabled = enabled,
    ) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text)
    }
}

/** The raw run log, folded away: only for when something needs explaining. */
fun LazyListScope.details(lines: List<String>, open: Boolean, toggle: () -> Unit) {
    if (lines.isEmpty()) return
    item(key = "details") {
        Column {
            EnergyGhostButton(onClick = toggle) {
                Text(if (open) "Hide details" else "Show details")
                Icon(Icons.Expand, null, Modifier.padding(start = 4.dp))
            }
            AnimatedVisibility(open) { LogView(lines) }
        }
    }
}

@Composable
private fun LogView(lines: List<String>) {
    val list = rememberLazyListState()
    LaunchedEffect(lines.size) { if (lines.isNotEmpty()) list.scrollToItem(lines.size - 1) }
    GlassPanel(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large) {
        LazyColumn(Modifier.heightIn(max = 320.dp).padding(12.dp), state = list) {
            items(lines) { Text(it, fontFamily = FontFamily.Monospace, fontSize = 11.sp) }
        }
    }
}

/**
 * The human confirmation: the action runs only after the user types [word] exactly. Nothing else in
 * the app can press this for them.
 */
@Composable
fun TypedConfirm(
    title: String,
    body: String,
    word: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    var typed by remember { mutableStateOf("") }
    EnergyDialog(
        modifier = Modifier.padding(horizontal = 16.dp).widthIn(max = 520.dp).fillMaxWidth(),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        onDismissRequest = onDismiss,
        hue = EnergyHue.Coral,
        icon = { Icon(Icons.Shield, null) },
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(body)
                EnergyTextField(
                    value = typed,
                    onValueChange = { typed = it },
                    label = "Type $word to confirm",
                    singleLine = true,
                    hue = EnergyHue.Coral,
                )
            }
        },
        confirmButton = {
            EnergyButton(
                onClick = onConfirm,
                enabled = typed.trim().equals(word, ignoreCase = true),
                hue = EnergyHue.Coral,
            ) {
                Text(word)
            }
        },
        dismissButton = { EnergyGhostButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

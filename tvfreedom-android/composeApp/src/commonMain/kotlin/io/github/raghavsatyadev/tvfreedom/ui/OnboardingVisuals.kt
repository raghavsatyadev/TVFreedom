package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.onboarding.DeviceLinkGraphic

/**
 * Phone to Wi-Fi to Android TV connection diagram powered by AppKit's [DeviceLinkGraphic],
 * with a live connection status pill. Used on the Connect home screen.
 */
@Composable
fun TvWirelessLinkGraphic(
    connected: Boolean,
    connectedLabel: String? = null,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        DeviceLinkGraphic(
            modifier = Modifier.fillMaxSize().padding(bottom = 26.dp),
            accentColor = if (connected) colors.primary else colors.secondary,
            secondaryColor = if (connected) colors.tertiary else colors.outline,
        )
        Surface(
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp),
            shape = CircleShape,
            color = if (connected) colors.primaryContainer else colors.surfaceContainerHigh,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = if (connected) Icons.Done else Icons.Wifi,
                    contentDescription = null,
                    tint = if (connected) colors.onPrimaryContainer else colors.onSurfaceVariant,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = if (connected && !connectedLabel.isNullOrBlank()) {
                        "Connected · $connectedLabel"
                    } else if (connected) {
                        "TV connected over Wi-Fi"
                    } else {
                        "Phone · Wi-Fi · Android TV"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (connected) colors.onPrimaryContainer else colors.onSurfaceVariant,
                )
            }
        }
    }
}

@Preview(name = "TV wireless link light", showBackground = true)
@Composable
private fun TvWirelessLinkLightPreview() {
    TvFreedomTheme(darkTheme = false) {
        Box(Modifier.fillMaxWidth().height(190.dp)) {
            TvWirelessLinkGraphic(connected = true, connectedLabel = "Living Room TV")
        }
    }
}

@Preview(name = "TV wireless link dark", showBackground = true)
@Composable
private fun TvWirelessLinkDarkPreview() {
    TvFreedomTheme(darkTheme = true) {
        Box(Modifier.fillMaxWidth().height(190.dp)) {
            TvWirelessLinkGraphic(connected = false)
        }
    }
}

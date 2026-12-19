@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

/** Exact TV menu steps per brand so non-technical users don't hunt for Developer options. */
data class BrandGuide(val name: String, val steps: List<Pair<String, String>>)

val BRAND_GUIDES: List<BrandGuide> = listOf(
    BrandGuide("Google / Android TV", listOf(
        "Turn on Developer options" to "Settings > System > About: press OK on Android TV OS build 7 times.",
        "Turn on debugging" to "Settings > System > Developer options: turn on USB debugging and Wireless or Network debugging.",
        "Same Wi-Fi" to "Keep this phone and the TV on the same Wi-Fi.",
        "Allow debugging" to "Check the key matches, tick Always allow and press OK (or enter the 6-digit pairing code).",
    )),
    BrandGuide("Xiaomi / Mi TV", listOf(
        "Turn on Developer options" to "Settings > Device Preferences > About (or System > About): press OK on Build 7 times.",
        "Turn on USB & Network debugging" to "Developer options: turn on USB debugging (and Network/Wireless debugging if listed).",
        "Same Wi-Fi" to "Keep this phone and the Mi TV / Mi Box on the same Wi-Fi.",
        "Allow debugging" to "When the TV asks Allow USB debugging?, tick Always allow from this computer and press OK.",
    )),
    BrandGuide("Fire TV", listOf(
        "Turn on Developer options" to "Settings > My Fire TV > About: select your Fire TV device name and press Select 7 times.",
        "Turn on ADB debugging" to "Go back to My Fire TV > Developer options: turn ADB debugging ON.",
        "Same Wi-Fi" to "Keep this phone and the Fire TV Stick/Cube on the same Wi-Fi.",
        "Allow debugging" to "When Allow USB debugging? appears on the TV, tick Always allow and press OK.",
    )),
    BrandGuide("Sony Bravia", listOf(
        "Turn on Developer options" to "Settings > System > About (or Device Preferences > About): press OK on Android TV OS build 7 times.",
        "Turn on debugging" to "System > Developer options: turn on USB debugging and Wireless debugging (if available).",
        "Same Wi-Fi" to "Connect both the phone and Bravia TV to the same Wi-Fi or router.",
        "Allow debugging" to "Compare the key shown here, tick Always allow and press OK.",
    )),
    BrandGuide("TCL / Hisense", listOf(
        "Turn on Developer options" to "Settings > System > About (or Device Preferences > About): press OK on Build 7 times.",
        "Turn on USB debugging" to "Developer options: turn on USB debugging and Network/Wireless debugging.",
        "Same Wi-Fi" to "Keep this phone and the TV on the same Wi-Fi.",
        "Allow debugging" to "Check the key matches, tick Always allow and press OK.",
    )),
    BrandGuide("Philips", listOf(
        "Turn on Developer options" to "Settings > System > About (or Android Settings > Device Preferences > About): press OK on Build 7 times.",
        "Turn on USB debugging" to "Developer options: enable USB debugging (and Wireless debugging on Android 11+).",
        "Same Wi-Fi" to "Keep this phone and the TV on the same Wi-Fi.",
        "Allow debugging" to "Tick Always allow from this computer and press OK.",
    )),
    BrandGuide("NVIDIA Shield", listOf(
        "Turn on Developer options" to "Settings > Device Preferences > About: press OK on Build 7 times.",
        "Turn on Network debugging" to "Device Preferences > Developer options: turn on Network debugging (port 5555).",
        "Same Wi-Fi" to "Keep this phone and the Shield on the same network.",
        "Allow debugging" to "Tick Always allow from this computer and press OK.",
    )),
)

@Composable
fun BrandSetupGuide(fingerprint: String = "") {
    var picked by rememberSaveable { mutableStateOf(0) }
    BrandSetupGuideContent(
        picked = picked,
        onPick = { picked = it },
        fingerprint = fingerprint,
    )
}

/** Stateless TV brand debugging steps so onboarding can store the selected brand in OnboardingAnswers. */
@Composable
fun BrandSetupGuideContent(
    picked: Int,
    onPick: (Int) -> Unit,
    fingerprint: String = "",
    modifier: Modifier = Modifier,
) {
    val safeIndex = picked.coerceIn(0, BRAND_GUIDES.lastIndex)
    val guide = BRAND_GUIDES[safeIndex]
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            BRAND_GUIDES.forEachIndexed { i, b ->
                // The chip names itself: one cut off at the screen edge has no visible label for
                // TalkBack to read, and would otherwise be announced as just "Button".
                val description = "${b.name} setup steps"
                FilterChip(
                    selected = i == safeIndex,
                    onClick = { onPick(i) },
                    label = { Text(b.name) },
                    modifier = Modifier.semantics { contentDescription = description },
                )
            }
        }
        Column {
            guide.steps.forEachIndexed { i, (title, body) ->
                SegmentedListItem(
                    onClick = {},
                    shapes = seg(i, guide.steps.size),
                    colors = segColors(),
                    leadingContent = {
                        Box(
                            Modifier.size(32.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("${i + 1}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                    },
                    supportingContent = { Text(body) },
                ) { Text(title) }
            }
        }
        if (fingerprint.isNotEmpty()) {
            Text(
                "If the TV shows a key, it should be $fingerprint",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, top = 2.dp),
            )
        }
    }
}

@Preview(name = "Brand setup light", showBackground = true)
@Composable
private fun BrandSetupGuideLightPreview() {
    TvFreedomTheme(darkTheme = false) {
        BrandSetupGuideContent(
            picked = 0,
            onPick = {},
            fingerprint = "A1:B2:C3:D4",
            modifier = Modifier.padding(16.dp),
        )
    }
}

@Preview(name = "Brand setup dark", showBackground = true)
@Composable
private fun BrandSetupGuideDarkPreview() {
    TvFreedomTheme(darkTheme = true) {
        BrandSetupGuideContent(
            picked = 1,
            onPick = {},
            fingerprint = "A1:B2:C3:D4",
            modifier = Modifier.padding(16.dp),
        )
    }
}

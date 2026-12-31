package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergyTextField
import io.github.raghavsatyadev.tvfreedom.flow.ExtrasChoice
import io.github.raghavsatyadev.tvfreedom.flow.ExtrasDraft
import io.github.raghavsatyadev.tvfreedom.tv.ExtraOps
import io.github.raghavsatyadev.tvfreedom.tv.Parse
import io.github.raghavsatyadev.tvfreedom.tv.hostname

/** Why Private DNS starts off, shown under its switch. */
const val DNS_WARNING = "Not recommended. Ads in YouTube and streaming apps come from the same servers as the video, so " +
    "it barely changes what you see. Blocked update or licence servers can stop apps or updates from working. Every " +
    "name the TV looks up goes to a third party. If that server is down, the TV has no internet at all. A blocker on " +
    "your router covers every device without touching the TV."

/** Phase 6: a switch for the phase, then one for each extra and what it would do on this TV. */
fun LazyListScope.extrasPhase(vm: TvFreedomViewModel, d: ExtrasDraft) {
    val s = vm.state
    val c = s.extras
    val on = 6 in s.phases
    val edit = { f: (ExtrasChoice) -> ExtrasChoice -> vm.setExtras(f(c)) }
    item(key = "label:6") { GroupLabel(groupTitle(6)) }
    item(key = "phase:6") {
        TvToggleRow(
            index = 0,
            count = 1,
            checked = on,
            onCheckedChange = { vm.togglePhase(6) },
            enabled = !s.busy,
            supportingContent = {
                Text(
                    if (c.due(d)) extrasParts(d to c).joinToString("; ").replaceFirstChar { it.uppercase() }
                    else "Nothing to do with these switches",
                )
            },
        ) { Text(if (on) "Included" else "Skipped") }
    }

    val apps = d.lockApps.keys.sortedBy { appName(it).lowercase() }
    toggle(
        "lock",
        "Stop kept apps running in the background",
        "They still open and play when started on the TV; once closed they don't sit in memory. Casting or remote " +
            "play into a closed app, and background sync, may stop working. Keyboards, VPNs, cast and voice apps are never touched. ${apps.size} app${if (apps.size == 1) "" else "s"}.",
        c.lockdown,
        !s.busy,
        apps.size + 1,
    ) { edit { it.copy(lockdown = !it.lockdown) } }
    apps.forEachIndexed { i, pkg ->
        val already = d.lockApps[pkg] == "ignore"
        val mine = pkg !in c.lockSkip
        item(key = "extra:lock:$pkg") {
            TvToggleRow(
                index = i + 1,
                count = apps.size + 1,
                checked = mine || already,
                onCheckedChange = {
                    edit { it.copy(lockSkip = if (mine) it.lockSkip + pkg else it.lockSkip - pkg) }
                },
                enabled = c.lockdown && !s.busy && !already,
                supportingContent = if (already) ({ Text("Already stopped") }) else null,
            ) { Text(appName(pkg), style = MaterialTheme.typography.bodyMedium) }
        }
    }

    val changes = ExtraOps.SETTINGS.filter { (_, k, v) -> d.settings[k] != v }
    toggle(
        "settings",
        "Faster and quieter",
        if (changes.isEmpty()) "Already set on this TV."
        else "Animations at half length, no crash reports to Google, no location scans while Wi-Fi is off. Restore puts the old values back.",
        c.settings,
        !s.busy,
        changes.size + 1,
    ) { edit { it.copy(settings = !it.settings) } }
    changes.forEachIndexed { i, (_, k, v) ->
        item(key = "extra:set:$k") {
            TvGlassRow(index = i + 1, count = changes.size + 1, enabled = c.settings) {
                Text("$k: ${d.settings[k]} → $v", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }

    toggle(
        "dns",
        "Block ads with Private DNS",
        if (!d.privateDns) "Needs Android 9 or later." else DNS_WARNING,
        c.dns && d.privateDns,
        !s.busy && d.privateDns,
        if (c.dns && d.privateDns) 2 else 1,
    ) { edit { it.copy(dns = !it.dns) } }
    if (c.dns && d.privateDns) item(key = "extra:dns:host") {
        val bad = runCatching { Parse.hostname(c.dnsHost) }.isFailure
        EnergyTextField(
            value = c.dnsHost,
            onValueChange = { v -> edit { it.copy(dnsHost = v.trim()) } },
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            label = "DNS server (hostname)",
            singleLine = true,
            isError = bad,
            enabled = !s.busy,
            hue = if (bad) EnergyHue.Coral else EnergyHue.Cobalt,
            supportingText = if (bad) "Not a hostname"
            else "Now: ${if (d.dnsMode == "hostname") d.dnsHost else "the TV's default"}. TVFreedom checks the TV can still look names up, or turns it off again.",
        )
    }

    val tubeDone = d.smartTube && !d.youtubeOn
    val tubeRows = if (c.smartTube && !tubeDone && d.youtubeOn) 2 else 1
    toggle(
        "tube",
        "SmartTube instead of YouTube",
        if (tubeDone) "Already done on this TV."
        else "SmartTube plays YouTube without ads. " + (if (c.keepYoutube) "It's added next to YouTube. "
        else "It replaces the YouTube app: YouTube is turned off (not removed) and SmartTube takes its place on the " +
            "home screen. ") + "You sign in again inside SmartTube. " +
            "Free and open source, ${ExtraOps.SMARTTUBE_MB} MB.",
        c.smartTube,
        !s.busy,
        tubeRows,
    ) { edit { it.copy(smartTube = !it.smartTube) } }
    if (tubeRows == 2) item(key = "extra:tube:keep") {
        TvToggleRow(
            index = 1,
            count = 2,
            checked = c.keepYoutube,
            onCheckedChange = { edit { it.copy(keepYoutube = !it.keepYoutube) } },
            enabled = !s.busy,
            supportingContent = { Text("Both apps stay on the TV.") },
        ) { Text("Keep YouTube too", style = MaterialTheme.typography.bodyMedium) }
    }
}

/** One extra's switch, the first row of a group of [n]. */
private fun LazyListScope.toggle(
    key: String,
    title: String,
    detail: String,
    checked: Boolean,
    enabled: Boolean,
    n: Int,
    flip: () -> Unit,
) {
    item(key = "extra:$key") {
        TvToggleRow(
            index = 0,
            count = n,
            checked = checked,
            onCheckedChange = { flip() },
            enabled = enabled,
            supportingContent = { Text(detail) },
        ) { Text(title) }
    }
}

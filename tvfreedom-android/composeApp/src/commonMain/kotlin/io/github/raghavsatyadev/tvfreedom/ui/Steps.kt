package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergyOpenRing
import io.github.raghavsatyadev.tvfreedom.core.Plan
import io.github.raghavsatyadev.tvfreedom.core.UNINSTALL
import io.github.raghavsatyadev.tvfreedom.flow.ExtrasChoice
import io.github.raghavsatyadev.tvfreedom.flow.ExtrasDraft
import io.github.raghavsatyadev.tvfreedom.flow.HomeDraft
import io.github.raghavsatyadev.tvfreedom.flow.PhaseRun

/** One phase of a debloat in everyday words: what it does to the TV, and what happens after. */
data class PlainStep(val phase: Int, val title: String, val detail: String)

/** The chosen [phases], in order, as the user should hear them. */
fun plainSteps(
    plan: Plan,
    draft: HomeDraft?,
    phases: List<Int>,
    hasLogo: Boolean,
    extras: Pair<ExtrasDraft, ExtrasChoice>? = null,
): List<PlainStep> = phases.map { p ->
    val rows = plan.remove.filter { it.phase == p }
    val gone = rows.count { it.action == UNINSTALL }
    val apps = "${rows.size} app${if (rows.size == 1) "" else "s"}" + if (gone > 0) " ($gone of them uninstalled)" else ""
    when (p) {
        1 -> PlainStep(p, "Stop tracking and ads", "Turns off $apps that report what you watch or show ads.")
        2 -> PlainStep(p, "Remove apps you don't use", "Turns off $apps nobody picked: demos, games, streaming apps.")
        3 -> PlainStep(p, "Clear out the maker's extras", "Turns off $apps the TV maker added: galleries, tips, cleaners.")
        4 -> PlainStep(
            p,
            "A simpler home screen",
            (if (draft?.installed == null) "Puts a simple home screen on the TV" else "Updates the TV's simple home screen") +
                " with your favourite apps first" + (if (hasLogo) ", your logo and colour" else "") +
                ", and turns off the old one.",
        )
        5 -> PlainStep(
            p,
            "A clock screensaver",
            "Makes a clock with the weather and holidays" + (if (hasLogo) " and your logo" else "") + " the screensaver, and turns off the old one.",
        )
        6 -> PlainStep(
            p,
            "Extras",
            extrasParts(extras).joinToString("; ").replaceFirstChar { it.uppercase() } + ".",
        )
        else -> PlainStep(p, "Phase $p", "Turns off $apps.")
    }
} + PlainStep(
    PhaseRun.RESTART,
    "Restart and check",
    "The TV restarts once and TVFreedom checks its home screen opens. If it doesn't, the home screen, screensaver " +
        "and extras are put back at once; apps come back from Restore.",
)

/** What phase 6 will do, one short part per switched-on extra that has something to do. */
fun extrasParts(extras: Pair<ExtrasDraft, ExtrasChoice>?): List<String> {
    val (d, c) = extras ?: return listOf("nothing")
    return listOfNotNull(
        c.lockTargets(d).size.takeIf { it > 0 }?.let { "stops $it kept app${if (it == 1) "" else "s"} running in the background" },
        "speeds up animations and stops crash reports and background scans".takeIf { c.settingsDue(d) },
        "sends the TV's lookups to ${c.dnsHost} (Private DNS)".takeIf { c.dnsDue(d) },
        (if (c.keepYoutube) "adds SmartTube next to YouTube" else "puts SmartTube in place of YouTube (YouTube is turned off, not removed)").takeIf { c.tubeDue(d) },
    ).ifEmpty { listOf("nothing") }
}

/**
 * The steps as a numbered list. While a run goes, [now] is the phase being done and [done] the ones that checked out;
 * [failed] marks the one that stopped the run. Before the run all three are empty, and every step shows its number.
 */
fun LazyListScope.stepList(
    steps: List<PlainStep>,
    now: Int? = null,
    done: List<Int> = emptyList(),
    failed: Int? = null,
) {
    steps.forEachIndexed { i, step ->
        item(key = "step:${step.phase}") {
            val state = when (step.phase) {
                failed -> "Stopped here"
                in done -> "Done"
                now -> "Doing this now"
                else -> null
            }
            val rowHue = when (step.phase) {
                failed -> EnergyHue.Coral
                in done -> EnergyHue.Emerald
                now -> EnergyHue.Cobalt
                else -> null
            }
            TvGlassRow(
                index = i,
                count = steps.size,
                hue = rowHue,
                glow = if (step.phase == now) 0.55f else 0.30f,
                leadingContent = {
                    when (step.phase) {
                        failed -> Icon(Icons.Close, null, tint = EnergyHue.Coral.toneInk)
                        in done -> Icon(Icons.Done, null, tint = EnergyHue.Emerald.toneInk)
                        now -> EnergyOpenRing(size = 24.dp, strokeWidth = 3.dp, hue = EnergyHue.Cobalt)
                        else -> Text("${i + 1}", style = MaterialTheme.typography.titleMedium)
                    }
                },
                supportingContent = { Text(if (state == null) step.detail else "$state. ${step.detail}") },
            ) { Text(step.title) }
        }
    }
}

/** The apps someone installed on the TV, always shown on the plan: which stay, and which a phase takes off. */
fun LazyListScope.userApps(plan: Plan) {
    val apps = plan.userApps.filterNot { it.startsWith(OWN) }.sortedBy { appName(it).lowercase() }
    item(key = "user:label") { GroupLabel("Apps someone installed (${apps.size})") }
    if (apps.isEmpty()) item(key = "user:none") {
        Text(
            "None: every app on this TV came with it.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    apps.forEachIndexed { i, pkg ->
        val row = plan.remove.firstOrNull { it.pkg == pkg }
        item(key = "user:$pkg") {
            TvGlassRow(
                index = i,
                count = apps.size,
                leadingContent = {
                    Icon(
                        if (row == null) Icons.Done else Icons.Close,
                        null,
                        tint = if (row == null) EnergyHue.Emerald.toneInk else EnergyHue.Coral.toneInk,
                    )
                },
                supportingContent = {
                    Text(
                        when {
                            row == null -> if (plan.kept[pkg] == "your keep list") "Stays: you picked it" else "Stays"
                            row.action == UNINSTALL -> "Will be removed"
                            else -> "Will be turned off"
                        },
                    )
                },
            ) { Text(appName(pkg)) }
        }
    }
}

private const val OWN = "io.github.raghavsatyadev.tvfreedom"

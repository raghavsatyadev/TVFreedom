package io.github.raghavsatyadev.tvfreedom.ui

import io.github.raghavsatyadev.tvfreedom.core.TvInfo
import io.github.raghavsatyadev.tvfreedom.design.A2uiCodec
import io.github.raghavsatyadev.tvfreedom.design.A2uiDocument
import io.github.raghavsatyadev.tvfreedom.design.A2uiEditor
import io.github.raghavsatyadev.tvfreedom.design.A2uiTemplates
import io.github.raghavsatyadev.tvfreedom.design.Design
import io.github.raghavsatyadev.tvfreedom.design.Looks
import io.github.raghavsatyadev.tvfreedom.flow.DesignFlow
import io.github.raghavsatyadev.tvfreedom.store.Settings
import io.github.raghavsatyadev.tvfreedom.store.Take
import io.github.raghavsatyadev.tvfreedom.store.stampNow
import io.github.raghavsatyadev.tvfreedom.tv.HomeOps
import io.github.raghavsatyadev.tvfreedom.tv.look

// The designs & A2UI customizer screen actions.

private fun TvFreedomViewModel.flow() = DesignFlow(storage, ::log)

private fun TvFreedomViewModel.setDesigns(f: DesignsUi.() -> DesignsUi) = update { copy(designs = designs.f()) }

/** The AI picked in Settings can write A2UI designs: Claude in Termux or via Claude API key. */
fun TvFreedomViewModel.aiWritesDesigns() =
    settings.ai == Settings.Ai.TERMUX || settings.ai == Settings.Ai.CLAUDE && settings.claudeKey.isNotBlank()

/** Read the TV's apps, active A2UI surface, and saved presets. Changes nothing on the TV. */
fun TvFreedomViewModel.openDesigns() = job("Reading the TV's apps") {
    val t = tv ?: return@job
    val info = state.info ?: return@job
    val savedPresets = storage.designs.presets()
    update {
        copy(
            screen = Screen.DESIGNS,
            designs = DesignsUi(takes = storage.designs.takes(info), presets = savedPresets),
        )
    }
    val home = HomeOps(t)
    val apps = home.tvApps().filter { it != HomeOps.LAUNCHER }
    val config = runCatching { home.config() }.getOrNull()
    val favourites = config?.favourites.orEmpty()
    val liveA2ui = runCatching { home.readA2ui() }.getOrNull()?.let { A2uiCodec.parse(it).getOrNull() }
    val now = config?.look()
    val matched = when {
        liveA2ui != null -> (savedPresets + Looks.ALL).firstOrNull {
            A2uiCodec.toJson(it.a2ui) == A2uiCodec.toJson(liveA2ui)
        } ?: Design(
            name = liveA2ui.dataStr("title", "Current TV Home"),
            about = liveA2ui.dataStr("tagline", "Active A2UI surface on this TV"),
            look = liveA2ui.toLegacyLook(),
            a2ui = liveA2ui,
            badge = "On TV",
            custom = true,
        )
        now != null -> Looks.ALL.firstOrNull { it.look.copy(columns = it.look.columns ?: now.columns) == now }
        else -> Looks.DEFAULT
    }
    setDesigns {
        copy(
            apps = (favourites.filter { it in apps } + apps).distinct(),
            columns = config?.columns ?: columns,
            picked = matched ?: Looks.DEFAULT,
        )
    }
}

fun TvFreedomViewModel.pickDesign(d: Design) = setDesigns { copy(picked = d) }

/** Open the interactive A2UI Customizer Studio for [d]. */
fun TvFreedomViewModel.openCustomizer(d: Design) {
    update {
        copy(
            screen = Screen.CUSTOMIZE_DESIGN,
            notice = "",
            designs = designs.copy(picked = d, draft = d),
        )
    }
}

/** Apply an interactive customization edit to the active A2UI draft in real time. */
fun TvFreedomViewModel.updateDraftA2ui(doc: A2uiDocument) = setDesigns {
    val cur = draft ?: picked ?: Looks.DEFAULT
    val next = cur.copy(
        name = doc.dataStr("title", cur.name).ifEmpty { cur.name },
        about = doc.dataStr("tagline", cur.about).ifEmpty { cur.about },
        look = doc.toLegacyLook(),
        a2ui = doc,
    )
    copy(draft = next, picked = next)
}

/** Save the current A2UI draft to the user's persistent custom launcher presets library. */
fun TvFreedomViewModel.saveCustomPreset(name: String) {
    val cur = state.designs.draft ?: state.designs.picked ?: return
    val doc = A2uiEditor.setTitle(cur.a2ui, name)
    val saved = cur.copy(name = name, look = doc.toLegacyLook(), a2ui = doc, badge = "Custom", custom = true)
    storage.designs.savePreset(saved)
    setDesigns { copy(presets = storage.designs.presets(), draft = saved, picked = saved) }
    tell("Saved \"$name\" to your custom A2UI launchers.")
}

fun TvFreedomViewModel.deleteCustomPreset(name: String) {
    storage.designs.deletePreset(name)
    setDesigns { copy(presets = storage.designs.presets()) }
}

/** Send the picked design's full A2UI v1.0 surface to the TV. */
fun TvFreedomViewModel.sendDesign() = job("Sending A2UI home screen to TV") {
    val d = state.designs.picked ?: return@job
    put("The TV did not take the A2UI design:") { home, info ->
        flow().send(home, info, Take(d.name, stampNow(), A2uiCodec.toJson(d.a2ui)))
    }
}

/** Send the actively customized A2UI draft from the Studio straight to the TV and return to Designs with screenshot. */
fun TvFreedomViewModel.sendDraftDesign() = job("Sending customized A2UI home screen to TV") {
    val d = state.designs.draft ?: state.designs.picked ?: return@job
    val ok = put("The TV did not take the A2UI design:") { home, info ->
        flow().send(home, info, Take(d.name, stampNow(), A2uiCodec.toJson(d.a2ui)))
    }
    if (ok) update { copy(screen = Screen.DESIGNS) }
}

fun TvFreedomViewModel.undoDesign() = job("Restoring previous home screen") {
    put("Could not go back:") { home, info -> flow().undo(home, info) }
}

/** Ask the AI to generate a brand-new customizable A2UI v1.0 home screen. */
fun TvFreedomViewModel.writeDesign(request: String) = job("Generating A2UI home screen with AI") {
    if (request.isBlank()) return@job
    if (!aiWritesDesigns()) return@job tell(NEEDS_CLAUDE)
    val ai = classifier()?.takeIf { it.writes } ?: return@job tell(NEEDS_CLAUDE)
    val base = state.pickedA2ui()
    try {
        flow().write(ai, request, base)
            .onSuccess { d ->
                setDesigns { copy(ai = d, picked = d, draft = d) }
            }
            .onFailure { tell("No valid A2UI layout after ${DesignFlow.TRIES} tries. Last error: ${it.message}") }
    } finally {
        ai.close()
    }
}

/** Ask the AI to iteratively tweak the currently open A2UI Studio draft in place. */
fun TvFreedomViewModel.tweakDraftWithAi(request: String) = job("Refining A2UI layout with AI") {
    if (request.isBlank()) return@job
    if (!aiWritesDesigns()) return@job tell(NEEDS_CLAUDE)
    val ai = classifier()?.takeIf { it.writes } ?: return@job tell(NEEDS_CLAUDE)
    val base = state.designs.draft?.a2ui ?: state.pickedA2ui()
    try {
        flow().write(ai, request, base)
            .onSuccess { d ->
                setDesigns { copy(ai = d, draft = d, picked = d) }
                tell("Updated layout with AI. You can keep tweaking or send to TV.")
            }
            .onFailure { tell("AI tweak failed after ${DesignFlow.TRIES} tries: ${it.message}") }
    } finally {
        ai.close()
    }
}

private fun UiState.pickedA2ui(): A2uiDocument =
    designs.picked?.a2ui ?: designs.takes.lastOrNull()?.a2ui ?: A2uiTemplates.AURORA_GLASS

/** Update the home screen if older than v23 A2UI, apply [step], and capture a live TV screenshot. */
private suspend fun TvFreedomViewModel.put(failed: String, step: suspend (HomeOps, TvInfo) -> String): Boolean {
    val t = tv ?: return false
    val info = state.info ?: return false
    val f = flow()
    val home = runCatching { f.ready(t) { launcher() } }.getOrElse { tell("$failed ${it.message}"); return false }
    val r = step(home, info)
    setDesigns { copy(takes = storage.designs.takes(info)) }
    if (r != DesignFlow.OK) {
        tell("$failed $r")
        return false
    }
    update { copy(headline = "Taking a picture of the TV") }
    val shot = f.show(home)
    setDesigns { copy(shot = shot) }
    return true
}

private const val NEEDS_CLAUDE = "AI A2UI looks need Claude. Pick Claude in Termux or the Claude API in Settings."

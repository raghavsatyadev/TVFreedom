package io.github.raghavsatyadev.tvfreedom.design

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Flagship A2UI v1.0 TV home screen templates (12 distinct core archetypes + 26 addons + 8 showcase).
 * Covers light & dark palettes, split sidebars, Bento cards, top-dock command decks, wide banners,
 * split-flap & analog clocks, full walls, retro grids, and pure OLED minimalist canvases.
 */
object A2uiTemplates {

    private fun j(v: String) = JsonPrimitive(v)
    private fun j(v: Int) = JsonPrimitive(v)
    private fun j(v: Float) = JsonPrimitive(v)
    private fun j(v: Boolean) = JsonPrimitive(v)
    private fun list(vararg s: String) = JsonArray(s.map { JsonPrimitive(it) })
    private fun data(title: String, tagline: String, badge: String, label: String = "", nowPlaying: Boolean = true): Map<String, JsonElement> = mapOf(
        "title" to j(title),
        "tagline" to j(tagline),
        "badge" to j(badge),
        "customLabel" to j(label),
        "sections" to buildJsonObject { put("showNowPlaying", nowPlaying) },
    )

    /** 1. Aurora Glass (Default): Dynamic app-reactive aurora pools, Continue Watching strip, frosted floating dock. */
    val AURORA_GLASS = A2uiDocument(
        theme = A2uiTheme(backdrop = "aurora", accent = "", trueBlack = false, surfaceStyle = "glass", density = "balanced", fontScale = 1f, cornerRadius = 22),
        components = listOf(
            A2uiComponent("root", "Column", mapOf("padding" to j(38), "gap" to j(12), "children" to list("top", "spacerTop", "spotlight", "watch", "apps"))),
            A2uiComponent("top", "StatusBar", mapOf("showClock" to j(true), "showGreeting" to j(true), "showDate" to j(true), "pillStyle" to j("glass"), "pills" to list("inputs", "wifi", "settings"))),
            A2uiComponent("spacerTop", "Spacer", mapOf("weight" to j(1f))),
            A2uiComponent("spotlight", "FocusSpotlight", mapOf("variant" to j("cinematic"), "showHint" to j(true))),
            A2uiComponent("watch", "ContinueWatching", mapOf("variant" to j("wide"))),
            A2uiComponent("apps", "AppGrid", mapOf("mode" to j("dock"), "columns" to j(5), "tileStyle" to j("glass"), "shape" to j("squircle"), "labels" to j("always"), "focusStyle" to j("glow"), "dockStyle" to j("floating"))),
        ),
        dataModel = data("Aurora Glass", "Dynamic app-reactive aurora with Watch Next strip and floating dock", "Dynamic"),
    )

    /** 2. Editorial Split: Bold two-tone architectural canvas — stacked clock & spotlight left, 3-col app wall right. */
    val EDITORIAL_SPLIT = A2uiDocument(
        theme = A2uiTheme(backdrop = "bicolor", accent = "#7CA8F0", bgColor = "#101420", trueBlack = false, surfaceStyle = "glass", density = "balanced", fontScale = 1f, cornerRadius = 20),
        components = listOf(
            A2uiComponent("root", "Column", mapOf("padding" to j(36), "gap" to j(14), "children" to list("top", "split"))),
            A2uiComponent("top", "StatusBar", mapOf("showClock" to j(false), "showGreeting" to j(true), "showDate" to j(false), "pillStyle" to j("glass"), "pills" to list("inputs", "wifi", "settings"))),
            A2uiComponent("split", "Row", mapOf("weight" to j(1f), "gap" to j(28), "children" to list("leftPane", "rightPane"))),
            A2uiComponent("leftPane", "Column", mapOf("weight" to j(0.38f), "gap" to j(14), "children" to list("heroClock", "spacerLeft", "spotlightCard"))),
            A2uiComponent("heroClock", "ClockHero", mapOf("variant" to j("stacked"), "size" to j("lg"), "align" to j("start"), "showDate" to j(true))),
            A2uiComponent("spacerLeft", "Spacer", mapOf("weight" to j(1f))),
            A2uiComponent("spotlightCard", "Card", mapOf("style" to j("glass"), "padding" to j(16), "child" to j("spotlight"))),
            A2uiComponent("spotlight", "FocusSpotlight", mapOf("variant" to j("minimal"), "showHint" to j(true))),
            A2uiComponent("rightPane", "Column", mapOf("weight" to j(0.62f), "gap" to j(12), "children" to list("apps"))),
            A2uiComponent("apps", "AppGrid", mapOf("weight" to j(1f), "mode" to j("wall"), "columns" to j(3), "tileStyle" to j("glass"), "shape" to j("squircle"), "labels" to j("always"), "focusStyle" to j("glow"))),
        ),
        dataModel = data("Editorial Split", "Two-tone architectural split with giant stacked clock left and app wall right", "Split"),
    )

    /** 3. Daylight Paper: Crisp warm alabaster light theme with Bento 2-card dashboard above an elevated white pill dock. */
    val DAYLIGHT_PAPER = A2uiDocument(
        theme = A2uiTheme(backdrop = "minimal", accent = "#C85A32", bgColor = "#F3EFE6", surfaceColor = "#FFFFFF", themeMode = "light", trueBlack = false, surfaceStyle = "elevated", density = "balanced", fontScale = 1f, cornerRadius = 24),
        components = listOf(
            A2uiComponent("root", "Column", mapOf("padding" to j(36), "gap" to j(14), "children" to list("top", "bento", "spacer", "apps"))),
            A2uiComponent("top", "StatusBar", mapOf("showClock" to j(false), "showGreeting" to j(true), "showDate" to j(false), "pillStyle" to j("tonal"), "pills" to list("inputs", "wifi", "settings"))),
            A2uiComponent("bento", "Row", mapOf("gap" to j(16), "children" to list("clockCard", "spotCard"))),
            A2uiComponent("clockCard", "Card", mapOf("weight" to j(0.42f), "style" to j("glass"), "bgColor" to j("#FFFFFF"), "padding" to j(20), "child" to j("heroClock"))),
            A2uiComponent("heroClock", "ClockHero", mapOf("variant" to j("editorial"), "size" to j("md"), "align" to j("start"), "showDate" to j(true))),
            A2uiComponent("spotCard", "Card", mapOf("weight" to j(0.58f), "style" to j("tonal"), "padding" to j(20), "child" to j("spotCol"))),
            A2uiComponent("spotCol", "Column", mapOf("gap" to j(10), "children" to list("badge", "spotlight", "note"))),
            A2uiComponent("badge", "Badge", mapOf("text" to j("DAYLIGHT STUDIO"))),
            A2uiComponent("spotlight", "FocusSpotlight", mapOf("variant" to j("cinematic"), "showHint" to j(true))),
            A2uiComponent("note", "Text", mapOf("text" to j("Warm alabaster canvas tuned for sunny living rooms"), "variant" to j("caption"))),
            A2uiComponent("spacer", "Spacer", mapOf("weight" to j(1f))),
            A2uiComponent("apps", "AppGrid", mapOf("mode" to j("dock"), "columns" to j(5), "tileStyle" to j("color"), "shape" to j("squircle"), "labels" to j("always"), "focusStyle" to j("ring"), "dockStyle" to j("pill"))),
        ),
        dataModel = data("Daylight Paper", "Warm alabaster light mode with Bento cards and elevated white pill dock", "Light"),
    )

    /** 4. Command Deck: Inverted top-dock layout — apps pinned at top, split-flap clock and spotlight stage below. */
    val COMMAND_DECK = A2uiDocument(
        theme = A2uiTheme(backdrop = "halo", accent = "#58C4D8", bgColor = "#0B1320", trueBlack = false, surfaceStyle = "outline", density = "balanced", fontScale = 1f, cornerRadius = 18),
        components = listOf(
            A2uiComponent("root", "Column", mapOf("padding" to j(34), "gap" to j(14), "children" to list("top", "apps", "line", "stage"))),
            A2uiComponent("top", "StatusBar", mapOf("showClock" to j(false), "showGreeting" to j(false), "showDate" to j(false), "pillStyle" to j("icon"), "pills" to list("inputs", "wifi", "settings"))),
            A2uiComponent("apps", "AppGrid", mapOf("mode" to j("dock"), "columns" to j(6), "tileStyle" to j("glass"), "shape" to j("rounded"), "labels" to j("always"), "focusStyle" to j("ring"), "dockStyle" to j("pill"))),
            A2uiComponent("line", "Divider", mapOf("orientation" to j("horizontal"))),
            A2uiComponent("stage", "Row", mapOf("weight" to j(1f), "gap" to j(24), "gravity" to j("center_vertical"), "children" to list("clockCol", "spotCard"))),
            A2uiComponent("clockCol", "Column", mapOf("weight" to j(0.46f), "gap" to j(8), "children" to list("badge", "heroClock"))),
            A2uiComponent("badge", "Badge", mapOf("text" to j("TOP DOCK"))),
            A2uiComponent("heroClock", "ClockHero", mapOf("variant" to j("splitflap"), "size" to j("lg"), "align" to j("start"), "showDate" to j(true))),
            A2uiComponent("spotCard", "Card", mapOf("weight" to j(0.54f), "style" to j("outline"), "padding" to j(22), "child" to j("spotlight"))),
            A2uiComponent("spotlight", "FocusSpotlight", mapOf("variant" to j("cinematic"), "showHint" to j(true))),
        ),
        dataModel = data("Command Deck", "Inverted top-dock layout with split-flap clock and stage card below", "Top Dock"),
    )

    /** 5. Cinema Marquee: Theatrical burgundy-obsidian canvas, tonal header strip, Watch Next, and wide 16:9 banners. */
    val CINEMA_BANNERS = A2uiDocument(
        theme = A2uiTheme(backdrop = "cinema", accent = "#E5484D", bgColor = "#140A0D", trueBlack = false, surfaceStyle = "glass", density = "balanced", fontScale = 1f, cornerRadius = 14),
        components = listOf(
            A2uiComponent("root", "Column", mapOf("padding" to j(36), "gap" to j(12), "children" to list("top", "strip", "watch", "apps"))),
            A2uiComponent("top", "StatusBar", mapOf("showClock" to j(false), "showGreeting" to j(false), "showDate" to j(false), "pillStyle" to j("minimal"), "pills" to list("inputs", "wifi", "settings"))),
            A2uiComponent("strip", "Card", mapOf("style" to j("tonal"), "padding" to j(14), "child" to j("stripRow"))),
            A2uiComponent("stripRow", "Row", mapOf("gap" to j(18), "gravity" to j("center_vertical"), "children" to list("miniClock", "vdiv", "spotlight"))),
            A2uiComponent("miniClock", "ClockHero", mapOf("variant" to j("compact"), "size" to j("sm"), "showDate" to j(false))),
            A2uiComponent("vdiv", "Divider", mapOf("orientation" to j("vertical"))),
            A2uiComponent("spotlight", "FocusSpotlight", mapOf("weight" to j(1f), "variant" to j("ticker"), "showHint" to j(false))),
            A2uiComponent("watch", "ContinueWatching", mapOf("variant" to j("wide"))),
            A2uiComponent("apps", "AppGrid", mapOf("weight" to j(1f), "mode" to j("banner"), "columns" to j(3), "tileStyle" to j("banner"), "shape" to j("rounded"), "labels" to j("focus"), "focusStyle" to j("elevate"))),
        ),
        dataModel = data("Cinema Marquee", "Wide 3-column 16:9 theater banners with crimson marquee bar", "Banners"),
    )

    /** 6. Right Studio: Reversed split — wide 2-column cinema banners on left, analog watch sidebar card on right. */
    val RIGHT_STUDIO = A2uiDocument(
        theme = A2uiTheme(backdrop = "graphite", accent = "#E8A45C", bgColor = "#161922", trueBlack = false, surfaceStyle = "glass", density = "balanced", fontScale = 1f, cornerRadius = 18),
        components = listOf(
            A2uiComponent("root", "Row", mapOf("padding" to j(34), "gap" to j(22), "children" to list("leftMain", "rightCard"))),
            A2uiComponent("leftMain", "Column", mapOf("weight" to j(0.65f), "gap" to j(12), "children" to list("spotlight", "apps"))),
            A2uiComponent("spotlight", "FocusSpotlight", mapOf("variant" to j("minimal"), "showHint" to j(true))),
            A2uiComponent("apps", "AppGrid", mapOf("weight" to j(1f), "mode" to j("banner"), "columns" to j(2), "tileStyle" to j("banner"), "shape" to j("rounded"), "labels" to j("off"), "focusStyle" to j("ring"))),
            A2uiComponent("rightCard", "Card", mapOf("weight" to j(0.35f), "style" to j("glass"), "bgColor" to j("#1E2433"), "padding" to j(20), "child" to j("sideCol"))),
            A2uiComponent("sideCol", "Column", mapOf("gap" to j(14), "gravity" to j("center_horizontal"), "children" to list("badge", "heroClock", "div", "spacer", "qa"))),
            A2uiComponent("badge", "Badge", mapOf("text" to j("STUDIO"))),
            A2uiComponent("heroClock", "ClockHero", mapOf("variant" to j("analog"), "size" to j("md"), "align" to j("center"), "showDate" to j(true))),
            A2uiComponent("div", "Divider", mapOf("orientation" to j("horizontal"))),
            A2uiComponent("spacer", "Spacer", mapOf("weight" to j(1f))),
            A2uiComponent("qa", "QuickActions", mapOf("pillStyle" to j("icon"), "pills" to list("inputs", "wifi", "settings"))),
        ),
        dataModel = data("Right Studio", "Cinema banners on the left with a frosted analog watch sidebar on the right", "Sidebar"),
    )

    /** 7. Horology OLED: Pure #000000 OLED canvas, centered oversized analog watch dial, bandless circular icon rail. */
    val HOROLOGY_OLED = A2uiDocument(
        theme = A2uiTheme(backdrop = "oled", accent = "#E8C678", trueBlack = true, surfaceStyle = "outline", density = "airy", fontScale = 1f, cornerRadius = 26),
        components = listOf(
            A2uiComponent("root", "Column", mapOf("padding" to j(42), "gap" to j(14), "children" to list("top", "spacer1", "watchClock", "spacer2", "apps"))),
            A2uiComponent("top", "StatusBar", mapOf("showClock" to j(false), "showGreeting" to j(false), "showDate" to j(false), "pillStyle" to j("minimal"), "pills" to list("inputs", "wifi", "settings"))),
            A2uiComponent("spacer1", "Spacer", mapOf("weight" to j(0.55f))),
            A2uiComponent("watchClock", "ClockHero", mapOf("variant" to j("analog"), "size" to j("xl"), "align" to j("center"), "showDate" to j(true))),
            A2uiComponent("spacer2", "Spacer", mapOf("weight" to j(1f))),
            A2uiComponent("apps", "AppGrid", mapOf("mode" to j("rail"), "columns" to j(6), "tileStyle" to j("color"), "shape" to j("circle"), "labels" to j("focus"), "focusStyle" to j("ring"), "dockStyle" to j("none"))),
        ),
        dataModel = data("Horology OLED", "Pure black OLED canvas with centered champagne watch dial and circular rail", "OLED"),
    )

    /** 8. Swiss Poster: Crisp Nordic light-blue bicolor grid, giant stacked clock left, sharp rectangular 3-col wall right. */
    val SWISS_POSTER = A2uiDocument(
        theme = A2uiTheme(backdrop = "bicolor", accent = "#2454D4", bgColor = "#EEF2F8", surfaceColor = "#FFFFFF", themeMode = "light", trueBlack = false, surfaceStyle = "outline", density = "balanced", fontScale = 1f, cornerRadius = 8),
        components = listOf(
            A2uiComponent("root", "Row", mapOf("padding" to j(36), "gap" to j(28), "children" to list("leftCol", "rightCol"))),
            A2uiComponent("leftCol", "Column", mapOf("weight" to j(0.38f), "gap" to j(12), "children" to list("badge", "heroClock", "spacer", "titleTxt", "qa"))),
            A2uiComponent("badge", "Badge", mapOf("text" to j("SWISS GRID"))),
            A2uiComponent("heroClock", "ClockHero", mapOf("variant" to j("stacked"), "size" to j("xl"), "align" to j("start"), "showDate" to j(true))),
            A2uiComponent("spacer", "Spacer", mapOf("weight" to j(1f))),
            A2uiComponent("titleTxt", "Text", mapOf("text" to j("Clean Swiss typography and sharp architectural tiles"), "variant" to j("caption"))),
            A2uiComponent("qa", "QuickActions", mapOf("pillStyle" to j("tonal"), "pills" to list("inputs", "wifi", "settings"))),
            A2uiComponent("rightCol", "Column", mapOf("weight" to j(0.62f), "gap" to j(12), "children" to list("spotlight", "apps"))),
            A2uiComponent("spotlight", "FocusSpotlight", mapOf("variant" to j("ticker"), "showHint" to j(false))),
            A2uiComponent("apps", "AppGrid", mapOf("weight" to j(1f), "mode" to j("wall"), "columns" to j(3), "tileStyle" to j("tinted"), "shape" to j("sharp"), "labels" to j("always"), "focusStyle" to j("ring"))),
        ),
        dataModel = data("Swiss Poster", "Nordic daylight two-tone poster with sharp geometric tiles and giant clock", "Light"),
    )

    /** 9. Retro Synth Grid: Blueprint neon grid backdrop, split-flap clock, sharp magenta outlines and edge dock. */
    val RETRO_SYNTH = A2uiDocument(
        theme = A2uiTheme(backdrop = "grid", accent = "#FF4D94", bgColor = "#0C071B", trueBlack = false, surfaceStyle = "outline", density = "balanced", fontScale = 1f, cornerRadius = 10),
        components = listOf(
            A2uiComponent("root", "Column", mapOf("padding" to j(36), "gap" to j(12), "children" to list("top", "heroRow", "spacer", "apps"))),
            A2uiComponent("top", "StatusBar", mapOf("showClock" to j(false), "showGreeting" to j(false), "showDate" to j(false), "pillStyle" to j("minimal"), "pills" to list("inputs", "wifi", "settings"))),
            A2uiComponent("heroRow", "Row", mapOf("gap" to j(20), "gravity" to j("center_vertical"), "children" to list("heroClock", "spotCard"))),
            A2uiComponent("heroClock", "ClockHero", mapOf("variant" to j("splitflap"), "size" to j("md"), "align" to j("start"), "showDate" to j(true))),
            A2uiComponent("spotCard", "Card", mapOf("weight" to j(1f), "style" to j("outline"), "padding" to j(16), "child" to j("spotlight"))),
            A2uiComponent("spotlight", "FocusSpotlight", mapOf("variant" to j("minimal"), "showHint" to j(true))),
            A2uiComponent("spacer", "Spacer", mapOf("weight" to j(1f))),
            A2uiComponent("apps", "AppGrid", mapOf("mode" to j("dock"), "columns" to j(5), "tileStyle" to j("glass"), "shape" to j("sharp"), "labels" to j("always"), "focusStyle" to j("ring"), "dockStyle" to j("edge"))),
        ),
        dataModel = data("Retro Synth Grid", "Cyberpunk grid canvas, split-flap flip clock, sharp tiles and neon outline dock", "Arcade"),
    )

    /** 10. Living Gallery: Full 3-row 6-column app wall on vibrant mesh wash — every app immediately visible. */
    val LIVING_GALLERY = A2uiDocument(
        theme = A2uiTheme(backdrop = "mesh", accent = "#4CC29B", bgColor = "#0B161A", trueBlack = false, surfaceStyle = "glass", density = "compact", fontScale = 1f, cornerRadius = 20),
        components = listOf(
            A2uiComponent("root", "Column", mapOf("padding" to j(34), "gap" to j(12), "children" to list("top", "apps"))),
            A2uiComponent("top", "StatusBar", mapOf("showClock" to j(true), "showGreeting" to j(true), "showDate" to j(true), "pillStyle" to j("glass"), "pills" to list("inputs", "wifi", "settings"))),
            A2uiComponent("apps", "AppGrid", mapOf("weight" to j(1f), "mode" to j("wall"), "columns" to j(6), "tileStyle" to j("color"), "shape" to j("squircle"), "labels" to j("always"), "focusStyle" to j("glow"))),
        ),
        dataModel = data("Living Gallery", "Every app at once in a dense 6-column wall on emerald-teal mesh", "Wall"),
    )

    /** 11. Studio Warm: Cozy espresso-amber palette, expressive M3E scalloped flower badges and floating dock. */
    val STUDIO_WARM = A2uiDocument(
        theme = A2uiTheme(backdrop = "horizon", accent = "#E8A45C", bgColor = "#1B120D", trueBlack = false, surfaceStyle = "elevated", density = "balanced", fontScale = 1f, cornerRadius = 24),
        components = listOf(
            A2uiComponent("root", "Column", mapOf("padding" to j(36), "gap" to j(12), "children" to list("top", "heroClock", "spacer", "spotlight", "apps"))),
            A2uiComponent("top", "StatusBar", mapOf("showClock" to j(false), "showGreeting" to j(true), "showDate" to j(false), "pillStyle" to j("tonal"), "pills" to list("inputs", "wifi", "settings"))),
            A2uiComponent("heroClock", "ClockHero", mapOf("variant" to j("editorial"), "size" to j("md"), "align" to j("start"), "showDate" to j(true))),
            A2uiComponent("spacer", "Spacer", mapOf("weight" to j(1f))),
            A2uiComponent("spotlight", "FocusSpotlight", mapOf("variant" to j("minimal"), "showHint" to j(true))),
            A2uiComponent("apps", "AppGrid", mapOf("mode" to j("dock"), "columns" to j(5), "tileStyle" to j("tinted"), "shape" to j("flower"), "labels" to j("always"), "focusStyle" to j("ring"), "dockStyle" to j("floating"))),
        ),
        dataModel = data("Studio Warm", "Warm espresso-amber horizon with expressive M3E flower badges", "Warm"),
    )

    /** 12. Monolith Clock: Dramatic centered editorial clock inside concentric studio halo + circular pill dock. */
    val MONOLITH_CLOCK = A2uiDocument(
        theme = A2uiTheme(backdrop = "halo", accent = "#B594F5", bgColor = "#0C0A18", trueBlack = false, surfaceStyle = "glass", density = "balanced", fontScale = 1f, cornerRadius = 26),
        components = listOf(
            A2uiComponent("root", "Column", mapOf("padding" to j(34), "gap" to j(10), "children" to list("top", "spacer1", "heroClock", "spacer2", "spotlight", "apps"))),
            A2uiComponent("top", "StatusBar", mapOf("showClock" to j(false), "showGreeting" to j(false), "showDate" to j(false), "pillStyle" to j("icon"), "pills" to list("inputs", "wifi", "settings"))),
            A2uiComponent("spacer1", "Spacer", mapOf("weight" to j(0.35f))),
            A2uiComponent("heroClock", "ClockHero", mapOf("variant" to j("editorial"), "size" to j("xl"), "align" to j("center"), "showDate" to j(true), "showAmPm" to j(true))),
            A2uiComponent("spacer2", "Spacer", mapOf("weight" to j(1f))),
            A2uiComponent("spotlight", "FocusSpotlight", mapOf("variant" to j("ticker"), "align" to j("center"), "showHint" to j(false))),
            A2uiComponent("apps", "AppGrid", mapOf("mode" to j("dock"), "columns" to j(6), "tileStyle" to j("color"), "shape" to j("circle"), "labels" to j("focus"), "focusStyle" to j("glow"), "dockStyle" to j("pill"))),
        ),
        dataModel = data("Monolith Clock", "Giant centered editorial clock in concentric violet halo over a pill dock", "Clock"),
    )

    val CORE: List<A2uiDocument> = listOf(
        AURORA_GLASS,
        EDITORIAL_SPLIT,
        DAYLIGHT_PAPER,
        COMMAND_DECK,
        CINEMA_BANNERS,
        RIGHT_STUDIO,
        HOROLOGY_OLED,
        SWISS_POSTER,
        RETRO_SYNTH,
        LIVING_GALLERY,
        STUDIO_WARM,
        MONOLITH_CLOCK,
    )

    val ALL: List<A2uiDocument> = CORE + A2uiShowcaseTemplates.ALL + A2uiAddonTemplates.ALL

    /** Composition presets offered in the interactive A2UI Studio customizer. */
    val COMPOSITIONS: List<Pair<String, A2uiDocument>> = listOf(
        "Floating Dock" to AURORA_GLASS,
        "Editorial Split" to EDITORIAL_SPLIT,
        "Bento Daylight" to DAYLIGHT_PAPER,
        "Top Command Deck" to COMMAND_DECK,
        "Cinema Marquee" to CINEMA_BANNERS,
        "Right Sidebar" to RIGHT_STUDIO,
        "Swiss Poster" to SWISS_POSTER,
        "Full Wall" to LIVING_GALLERY,
        "Monolith Clock" to MONOLITH_CLOCK,
        "OLED Rail" to HOROLOGY_OLED,
    )

    /** Convert a legacy 8-field [TvLook] into a clean modern A2UI v1.0 document. */
    fun fromLegacyLook(look: TvLook): A2uiDocument {
        val base = when {
            look.layout == "banner" -> CINEMA_BANNERS
            look.layout == "wall" -> LIVING_GALLERY
            look.clock == "analog" -> HOROLOGY_OLED
            look.clock == "big" -> MONOLITH_CLOCK
            else -> AURORA_GLASS
        }
        val backdrop = when {
            look.trueBlack -> "oled"
            look.background == "glow" -> "horizon"
            look.background == "plain" -> "minimal"
            else -> base.theme.backdrop
        }
        val shape = when (look.shape) {
            "circle" -> "circle"
            "square" -> "squircle"
            "flower" -> "flower"
            else -> "squircle"
        }
        val labels = when (look.names) {
            "focus" -> "focus"
            "off" -> "off"
            else -> "always"
        }
        var doc = base.copy(theme = base.theme.copy(backdrop = backdrop, accent = look.accent, trueBlack = look.trueBlack))
        doc = A2uiEditor.updateFirst(doc, "AppGrid") {
            var c = withStr("shape", shape).withStr("labels", labels)
            if (look.columns != null) c = c.withInt("columns", look.columns)
            c
        }
        return doc
    }
}

package io.github.raghavsatyadev.tvfreedom.design

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Complete collection of lightweight A2UI v1.0 home screen templates for Android TV (12 core + 26 addon themes).
 * Every template is a valid A2UI v1.0 document rendered natively on the TV AND live-previewed/customized on the phone.
 */
object A2uiTemplates {

    private fun j(v: String) = JsonPrimitive(v)
    private fun j(v: Int) = JsonPrimitive(v)
    private fun j(v: Float) = JsonPrimitive(v)
    private fun j(v: Boolean) = JsonPrimitive(v)
    private fun list(vararg s: String) = JsonArray(s.map { JsonPrimitive(it) })
    private fun data(title: String, tagline: String, badge: String, nowPlaying: Boolean = true): Map<String, JsonElement> = mapOf(
        "title" to j(title),
        "tagline" to j(tagline),
        "badge" to j(badge),
        "customLabel" to j(""),
        "sections" to buildJsonObject { put("showNowPlaying", nowPlaying) },
    )

    /** 1. Aurora Glass (Default): Dynamic app-reactive aurora pools, crisp header, spotlight, floating frosted dock. */
    val AURORA_GLASS = A2uiDocument(
        theme = A2uiTheme(backdrop = "aurora", accent = "", trueBlack = false, surfaceStyle = "glass", density = "balanced", fontScale = 1f, cornerRadius = 22),
        components = listOf(
            A2uiComponent("root", "Column", mapOf("padding" to j(42), "gap" to j(14), "children" to list("top", "spacerTop", "spotlight", "watch", "apps"))),
            A2uiComponent("top", "StatusBar", mapOf("showClock" to j(true), "showGreeting" to j(true), "showDate" to j(true), "pillStyle" to j("glass"), "pills" to list("inputs", "wifi", "settings"))),
            A2uiComponent("spacerTop", "Spacer", mapOf("weight" to j(1f))),
            A2uiComponent("spotlight", "FocusSpotlight", mapOf("variant" to j("cinematic"), "showHint" to j(true))),
            A2uiComponent("watch", "ContinueWatching", mapOf("variant" to j("wide"))),
            A2uiComponent("apps", "AppGrid", mapOf("mode" to j("dock"), "columns" to j(5), "tileStyle" to j("glass"), "shape" to j("squircle"), "labels" to j("always"), "focusStyle" to j("glow"), "dockStyle" to j("floating"))),
        ),
        dataModel = data("Aurora Glass", "Dynamic app-reactive aurora with frosted floating dock", "Dynamic"),
    )

    /** 2. Editorial Split: Asymmetric 2-column A2UI Row layout — giant stacked clock & spotlight left, crisp app grid right. */
    val EDITORIAL_SPLIT = A2uiDocument(
        theme = A2uiTheme(backdrop = "spotlight", accent = "", trueBlack = false, surfaceStyle = "glass", density = "balanced", fontScale = 1f, cornerRadius = 20),
        components = listOf(
            A2uiComponent("root", "Column", mapOf("padding" to j(40), "gap" to j(16), "children" to list("top", "split"))),
            A2uiComponent("top", "StatusBar", mapOf("showClock" to j(false), "showGreeting" to j(true), "showDate" to j(false), "pillStyle" to j("glass"), "pills" to list("inputs", "wifi", "settings"))),
            A2uiComponent("split", "Row", mapOf("weight" to j(1f), "gap" to j(28), "children" to list("leftPane", "rightPane"))),
            A2uiComponent("leftPane", "Column", mapOf("weight" to j(0.38f), "gap" to j(16), "children" to list("heroClock", "spacerLeft", "spotlightCard"))),
            A2uiComponent("heroClock", "ClockHero", mapOf("variant" to j("stacked"), "size" to j("lg"), "align" to j("start"), "showDate" to j(true))),
            A2uiComponent("spacerLeft", "Spacer", mapOf("weight" to j(1f))),
            A2uiComponent("spotlightCard", "Card", mapOf("style" to j("glass"), "padding" to j(18), "child" to j("spotlight"))),
            A2uiComponent("spotlight", "FocusSpotlight", mapOf("variant" to j("minimal"), "showHint" to j(true))),
            A2uiComponent("rightPane", "Column", mapOf("weight" to j(0.62f), "gap" to j(12), "children" to list("apps"))),
            A2uiComponent("apps", "AppGrid", mapOf("weight" to j(1f), "mode" to j("wall"), "columns" to j(4), "tileStyle" to j("glass"), "shape" to j("squircle"), "labels" to j("always"), "focusStyle" to j("glow"))),
        ),
        dataModel = data("Editorial Split", "Stacked clock and spotlight on the left, clean app grid on the right", "Split"),
    )

    /** 3. Cinema Banners: Theater vignette with rich 16:9 TV artwork banners and clean top bar. */
    val CINEMA_BANNERS = A2uiDocument(
        theme = A2uiTheme(backdrop = "cinema", accent = "", trueBlack = false, surfaceStyle = "glass", density = "balanced", fontScale = 1f, cornerRadius = 16),
        components = listOf(
            A2uiComponent("root", "Column", mapOf("padding" to j(40), "gap" to j(16), "children" to list("top", "spotlight", "watch", "apps"))),
            A2uiComponent("top", "StatusBar", mapOf("showClock" to j(true), "showGreeting" to j(true), "showDate" to j(true), "pillStyle" to j("glass"), "pills" to list("inputs", "wifi", "settings"))),
            A2uiComponent("spotlight", "FocusSpotlight", mapOf("variant" to j("ticker"), "showHint" to j(false))),
            A2uiComponent("watch", "ContinueWatching", mapOf("variant" to j("wide"))),
            A2uiComponent("apps", "AppGrid", mapOf("weight" to j(1f), "mode" to j("banner"), "columns" to j(4), "tileStyle" to j("banner"), "shape" to j("rounded"), "labels" to j("focus"), "focusStyle" to j("elevate"))),
        ),
        dataModel = data("Cinema Banners", "Wide 16:9 TV artwork cards over a subtle theater glow", "Banners"),
    )

    /** 4. Horology OLED: Pure #000000 OLED canvas, minimalist analog watch face + day/date, floating minimal app rail. */
    val HOROLOGY_OLED = A2uiDocument(
        theme = A2uiTheme(backdrop = "oled", accent = "", trueBlack = true, surfaceStyle = "outline", density = "airy", fontScale = 1f, cornerRadius = 26),
        components = listOf(
            A2uiComponent("root", "Column", mapOf("padding" to j(44), "gap" to j(16), "children" to list("top", "spacer1", "watchClock", "spacer2", "apps"))),
            A2uiComponent("top", "StatusBar", mapOf("showClock" to j(false), "showGreeting" to j(true), "showDate" to j(false), "pillStyle" to j("minimal"), "pills" to list("inputs", "wifi", "settings"))),
            A2uiComponent("spacer1", "Spacer", mapOf("weight" to j(0.45f))),
            A2uiComponent("watchClock", "ClockHero", mapOf("variant" to j("analog"), "size" to j("lg"), "align" to j("start"), "showDate" to j(true))),
            A2uiComponent("spacer2", "Spacer", mapOf("weight" to j(1f))),
            A2uiComponent("apps", "AppGrid", mapOf("mode" to j("rail"), "columns" to j(6), "tileStyle" to j("color"), "shape" to j("circle"), "labels" to j("focus"), "focusStyle" to j("ring"), "dockStyle" to j("none"))),
        ),
        dataModel = data("Horology OLED", "Pure black OLED canvas with minimalist watch dial and sleek app rail", "OLED"),
    )

    /** 5. Monolith Clock: Dramatic centered editorial clock over a top horizon glow + pill dock at the bottom. */
    val MONOLITH_CLOCK = A2uiDocument(
        theme = A2uiTheme(backdrop = "horizon", accent = "", trueBlack = false, surfaceStyle = "glass", density = "balanced", fontScale = 1f, cornerRadius = 26),
        components = listOf(
            A2uiComponent("root", "Column", mapOf("padding" to j(34), "gap" to j(10), "children" to list("top", "spacer1", "heroClock", "spacer2", "spotlight", "apps"))),
            A2uiComponent("top", "StatusBar", mapOf("showClock" to j(false), "showGreeting" to j(true), "showDate" to j(false), "pillStyle" to j("glass"), "pills" to list("inputs", "wifi", "settings"))),
            A2uiComponent("spacer1", "Spacer", mapOf("weight" to j(0.35f))),
            A2uiComponent("heroClock", "ClockHero", mapOf("variant" to j("editorial"), "size" to j("lg"), "align" to j("center"), "showDate" to j(true), "showAmPm" to j(true))),
            A2uiComponent("spacer2", "Spacer", mapOf("weight" to j(1f))),
            A2uiComponent("spotlight", "FocusSpotlight", mapOf("variant" to j("ticker"), "align" to j("center"), "showHint" to j(false))),
            A2uiComponent("apps", "AppGrid", mapOf("mode" to j("dock"), "columns" to j(6), "tileStyle" to j("color"), "shape" to j("circle"), "labels" to j("focus"), "focusStyle" to j("glow"), "dockStyle" to j("pill"))),
        ),
        dataModel = data("Monolith Clock", "Dramatic centered editorial clock above a pill favourites dock", "Clock"),
    )

    /** 6. Living Gallery: Full multi-column app wall with mesh ambient wash and clean glass tiles. */
    val LIVING_GALLERY = A2uiDocument(
        theme = A2uiTheme(backdrop = "mesh", accent = "", trueBlack = false, surfaceStyle = "glass", density = "balanced", fontScale = 1f, cornerRadius = 20),
        components = listOf(
            A2uiComponent("root", "Column", mapOf("padding" to j(40), "gap" to j(14), "children" to list("top", "watch", "apps"))),
            A2uiComponent("top", "StatusBar", mapOf("showClock" to j(true), "showGreeting" to j(true), "showDate" to j(true), "pillStyle" to j("glass"), "pills" to list("inputs", "wifi", "settings"))),
            A2uiComponent("watch", "ContinueWatching", mapOf("variant" to j("wide"))),
            A2uiComponent("apps", "AppGrid", mapOf("weight" to j(1f), "mode" to j("wall"), "columns" to j(6), "tileStyle" to j("color"), "shape" to j("squircle"), "labels" to j("always"), "focusStyle" to j("glow"))),
        ),
        dataModel = data("Living Gallery", "Every app at once on a smooth ambient mesh backdrop", "Wall"),
    )

    /** 7. Studio Warm: Cozy amber-gold fixed palette, expressive M3E tonal shapes, editorial clock and floating dock. */
    val STUDIO_WARM = A2uiDocument(
        theme = A2uiTheme(backdrop = "horizon", accent = "#E8A45C", trueBlack = false, surfaceStyle = "elevated", density = "balanced", fontScale = 1f, cornerRadius = 24),
        components = listOf(
            A2uiComponent("root", "Column", mapOf("padding" to j(34), "gap" to j(10), "children" to list("top", "heroClock", "spacer", "spotlight", "apps"))),
            A2uiComponent("top", "StatusBar", mapOf("showClock" to j(false), "showGreeting" to j(true), "showDate" to j(false), "pillStyle" to j("tonal"), "pills" to list("inputs", "wifi", "settings"))),
            A2uiComponent("heroClock", "ClockHero", mapOf("variant" to j("editorial"), "size" to j("md"), "align" to j("start"), "showDate" to j(true))),
            A2uiComponent("spacer", "Spacer", mapOf("weight" to j(1f))),
            A2uiComponent("spotlight", "FocusSpotlight", mapOf("variant" to j("minimal"), "showHint" to j(true))),
            A2uiComponent("apps", "AppGrid", mapOf("mode" to j("dock"), "columns" to j(5), "tileStyle" to j("tinted"), "shape" to j("flower"), "labels" to j("always"), "focusStyle" to j("ring"), "dockStyle" to j("floating"))),
        ),
        dataModel = data("Studio Warm", "Warm amber horizon, expressive M3E flower badges and editorial clock", "Warm"),
    )

    /** 8. Midnight Focus: Quiet cobalt-slate fixed accent, minimal borderless icons with luminous focus rings. */
    val MIDNIGHT_FOCUS = A2uiDocument(
        theme = A2uiTheme(backdrop = "minimal", accent = "#7CA8F0", trueBlack = false, surfaceStyle = "flat", density = "airy", fontScale = 1f, cornerRadius = 22),
        components = listOf(
            A2uiComponent("root", "Column", mapOf("padding" to j(44), "gap" to j(16), "children" to list("top", "spacer", "spotlight", "apps"))),
            A2uiComponent("top", "StatusBar", mapOf("showClock" to j(true), "showGreeting" to j(true), "showDate" to j(true), "pillStyle" to j("minimal"), "pills" to list("inputs", "wifi", "settings"))),
            A2uiComponent("spacer", "Spacer", mapOf("weight" to j(1f))),
            A2uiComponent("spotlight", "FocusSpotlight", mapOf("variant" to j("minimal"), "showHint" to j(false))),
            A2uiComponent("apps", "AppGrid", mapOf("mode" to j("dock"), "columns" to j(5), "tileStyle" to j("minimal"), "shape" to j("squircle"), "labels" to j("focus"), "focusStyle" to j("glass"), "dockStyle" to j("edge"))),
        ),
        dataModel = data("Midnight Focus", "Quiet cobalt minimalism with clean borderless app icons", "Calm"),
    )

    /** 9. Onyx Rim: Stealth obsidian theater with crisp silver focus rim and circular icon-only controls. */
    val ONYX_RIM = A2uiDocument(
        theme = A2uiTheme(backdrop = "cinema", accent = "#D6DAE5", trueBlack = false, surfaceStyle = "outline", density = "balanced", fontScale = 1f, cornerRadius = 18),
        components = listOf(
            A2uiComponent("root", "Column", mapOf("padding" to j(40), "gap" to j(14), "children" to list("top", "spacer", "spotlight", "apps"))),
            A2uiComponent("top", "StatusBar", mapOf("showClock" to j(true), "showGreeting" to j(false), "showDate" to j(true), "pillStyle" to j("icon"), "pills" to list("inputs", "wifi", "settings"))),
            A2uiComponent("spacer", "Spacer", mapOf("weight" to j(1f))),
            A2uiComponent("spotlight", "FocusSpotlight", mapOf("variant" to j("minimal"), "showHint" to j(false))),
            A2uiComponent("apps", "AppGrid", mapOf("mode" to j("dock"), "columns" to j(5), "tileStyle" to j("glass"), "shape" to j("squircle"), "labels" to j("focus"), "focusStyle" to j("ring"), "dockStyle" to j("edge"))),
        ),
        dataModel = data("Onyx Rim", "Stealth obsidian canvas, silver focus rings and circular icon controls", "Onyx"),
    )

    /** 10. Midnight Glass: Deep violet-indigo spotlight, cinematic focus hero and wide frosted pill dock. */
    val MIDNIGHT_GLASS = A2uiDocument(
        theme = A2uiTheme(backdrop = "spotlight", accent = "#9D8DF5", trueBlack = false, surfaceStyle = "glass", density = "balanced", fontScale = 1f, cornerRadius = 24),
        components = listOf(
            A2uiComponent("root", "Column", mapOf("padding" to j(38), "gap" to j(14), "children" to list("top", "spacer", "spotlight", "watch", "apps"))),
            A2uiComponent("top", "StatusBar", mapOf("showClock" to j(true), "showGreeting" to j(false), "showDate" to j(true), "pillStyle" to j("icon"), "pills" to list("inputs", "wifi", "settings"))),
            A2uiComponent("spacer", "Spacer", mapOf("weight" to j(1f))),
            A2uiComponent("spotlight", "FocusSpotlight", mapOf("variant" to j("cinematic"), "showHint" to j(true))),
            A2uiComponent("watch", "ContinueWatching", mapOf("variant" to j("wide"))),
            A2uiComponent("apps", "AppGrid", mapOf("mode" to j("dock"), "columns" to j(6), "tileStyle" to j("glass"), "shape" to j("rounded"), "labels" to j("always"), "focusStyle" to j("glow"), "dockStyle" to j("pill"))),
        ),
        dataModel = data("Midnight Glass", "Deep indigo spotlight with cinematic hero and wide frosted pill dock", "Glass"),
    )

    /** 11. Glass Gallery: Pure #000000 OLED canvas showcasing every app in luminous Liquid Glass tiles. */
    val GLASS_GALLERY = A2uiDocument(
        theme = A2uiTheme(backdrop = "oled", accent = "", trueBlack = true, surfaceStyle = "glass", density = "balanced", fontScale = 1f, cornerRadius = 22),
        components = listOf(
            A2uiComponent("root", "Column", mapOf("padding" to j(40), "gap" to j(14), "children" to list("top", "apps"))),
            A2uiComponent("top", "StatusBar", mapOf("showClock" to j(true), "showGreeting" to j(false), "showDate" to j(true), "pillStyle" to j("icon"), "pills" to list("inputs", "wifi", "settings"))),
            A2uiComponent("apps", "AppGrid", mapOf("weight" to j(1f), "mode" to j("wall"), "columns" to j(6), "tileStyle" to j("glass"), "shape" to j("squircle"), "labels" to j("always"), "focusStyle" to j("glass"))),
        ),
        dataModel = data("Glass Gallery", "Pure OLED black gallery with luminous Liquid Glass tiles and zero clutter", "Gallery"),
    )

    /** 12. Nordic Fjord: Serene cobalt aurora, calm editorial clock and floating circular glass dock. */
    val NORDIC_FJORD = A2uiDocument(
        theme = A2uiTheme(backdrop = "aurora", accent = "#5B8CF5", trueBlack = false, surfaceStyle = "glass", density = "airy", fontScale = 1f, cornerRadius = 26),
        components = listOf(
            A2uiComponent("root", "Column", mapOf("padding" to j(36), "gap" to j(12), "children" to list("top", "heroClock", "spacer", "apps"))),
            A2uiComponent("top", "StatusBar", mapOf("showClock" to j(false), "showGreeting" to j(false), "showDate" to j(false), "pillStyle" to j("icon"), "pills" to list("inputs", "wifi", "settings"))),
            A2uiComponent("heroClock", "ClockHero", mapOf("variant" to j("editorial"), "size" to j("md"), "align" to j("start"), "showDate" to j(true))),
            A2uiComponent("spacer", "Spacer", mapOf("weight" to j(1f))),
            A2uiComponent("apps", "AppGrid", mapOf("mode" to j("dock"), "columns" to j(5), "tileStyle" to j("glass"), "shape" to j("circle"), "labels" to j("focus"), "focusStyle" to j("glow"), "dockStyle" to j("floating"))),
        ),
        dataModel = data("Nordic Fjord", "Serene Nordic blue aurora, editorial clock and circular glass dock", "Nordic"),
    )

    val CORE: List<A2uiDocument> = listOf(
        AURORA_GLASS,
        EDITORIAL_SPLIT,
        CINEMA_BANNERS,
        HOROLOGY_OLED,
        MONOLITH_CLOCK,
        LIVING_GALLERY,
        STUDIO_WARM,
        MIDNIGHT_FOCUS,
        ONYX_RIM,
        MIDNIGHT_GLASS,
        GLASS_GALLERY,
        NORDIC_FJORD,
    )

    val ALL: List<A2uiDocument> = CORE + A2uiAddonTemplates.ALL + A2uiShowcaseTemplates.ALL

    /** Composition presets offered in the interactive A2UI Studio customizer. */
    val COMPOSITIONS: List<Pair<String, A2uiDocument>> = listOf(
        "Floating Dock" to AURORA_GLASS,
        "Editorial Split" to EDITORIAL_SPLIT,
        "Cinema Banners" to CINEMA_BANNERS,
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

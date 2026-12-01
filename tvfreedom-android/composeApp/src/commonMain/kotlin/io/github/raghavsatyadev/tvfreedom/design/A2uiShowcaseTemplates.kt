package io.github.raghavsatyadev.tvfreedom.design

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Showcase A2UI v1.0 templates (8 distinct architectures):
 * Live Aurora Sunset, Ocean Bento, Forest Split, Mac Magnifying Dock, Ultra-Low Daylight Peek,
 * Spotlight Banner Rail, High-Contrast Architectural Frame, and OLED Care Rim.
 */
object A2uiShowcaseTemplates {

    private fun j(v: String) = JsonPrimitive(v)
    private fun j(v: Int) = JsonPrimitive(v)
    private fun j(v: Float) = JsonPrimitive(v)
    private fun j(v: Boolean) = JsonPrimitive(v)
    private fun list(vararg s: String) = JsonArray(s.map { JsonPrimitive(it) })
    private val ICON_PILLS = list("inputs", "wifi", "settings")

    private fun data(title: String, tagline: String, badge: String): Map<String, JsonElement> = mapOf(
        "title" to j(title),
        "tagline" to j(tagline),
        "badge" to j(badge),
        "customLabel" to j(""),
        "sections" to buildJsonObject { put("showNowPlaying", true) },
    )

    /** 1. Aurora Sunset: Warm dusk procedural aurora, centered editorial clock, floating coral glass dock. */
    val AURORA_LIVE_SUNSET = A2uiDocument(
        theme = A2uiTheme(backdrop = "sunset", accent = "#FF7A59", bgColor = "#1B0D16", surfaceStyle = "glass", density = "balanced", cornerRadius = 22),
        components = listOf(
            A2uiComponent("root", "Column", mapOf("padding" to j(36), "gap" to j(12), "children" to list("top", "heroClock", "spacer", "watch", "apps"))),
            A2uiComponent("top", "StatusBar", mapOf("showClock" to j(false), "showGreeting" to j(true), "showDate" to j(false), "pillStyle" to j("tonal"), "pills" to ICON_PILLS)),
            A2uiComponent("heroClock", "ClockHero", mapOf("variant" to j("editorial"), "size" to j("lg"), "align" to j("start"), "showDate" to j(true))),
            A2uiComponent("spacer", "Spacer", mapOf("weight" to j(1f))),
            A2uiComponent("watch", "ContinueWatching", mapOf("variant" to j("wide"))),
            A2uiComponent("apps", "AppGrid", mapOf("mode" to j("dock"), "columns" to j(5), "tileStyle" to j("glass"), "shape" to j("squircle"), "labels" to j("always"), "focusStyle" to j("glow"), "dockStyle" to j("floating"))),
        ),
        dataModel = data("Aurora Sunset", "30fps procedural sunset aurora with Watch Next and warm coral dock", "Live Aurora"),
    )

    /** 2. Aurora Ocean: Deep sea Bento layout — analog clock card + spotlight card over circular pill dock. */
    val AURORA_LIVE_OCEAN = A2uiDocument(
        theme = A2uiTheme(backdrop = "ocean", accent = "#38BDF8", bgColor = "#071A29", surfaceStyle = "glass", density = "balanced", cornerRadius = 24),
        components = listOf(
            A2uiComponent("root", "Column", mapOf("padding" to j(34), "gap" to j(14), "children" to list("top", "bento", "spacer", "apps"))),
            A2uiComponent("top", "StatusBar", mapOf("showClock" to j(false), "showGreeting" to j(false), "showDate" to j(false), "pillStyle" to j("icon"), "pills" to ICON_PILLS)),
            A2uiComponent("bento", "Row", mapOf("gap" to j(18), "children" to list("clockCard", "spotCard"))),
            A2uiComponent("clockCard", "Card", mapOf("weight" to j(0.45f), "style" to j("glass"), "padding" to j(18), "child" to j("heroClock"))),
            A2uiComponent("heroClock", "ClockHero", mapOf("variant" to j("analog"), "size" to j("md"), "align" to j("start"), "showDate" to j(true))),
            A2uiComponent("spotCard", "Card", mapOf("weight" to j(0.55f), "style" to j("outline"), "padding" to j(18), "child" to j("spotCol"))),
            A2uiComponent("spotCol", "Column", mapOf("gap" to j(8), "children" to list("badge", "spotlight"))),
            A2uiComponent("badge", "Badge", mapOf("text" to j("LIVE OCEAN"))),
            A2uiComponent("spotlight", "FocusSpotlight", mapOf("variant" to j("cinematic"), "showHint" to j(true))),
            A2uiComponent("spacer", "Spacer", mapOf("weight" to j(1f))),
            A2uiComponent("apps", "AppGrid", mapOf("mode" to j("dock"), "columns" to j(6), "tileStyle" to j("glass"), "shape" to j("circle"), "labels" to j("focus"), "focusStyle" to j("glow"), "dockStyle" to j("pill"))),
        ),
        dataModel = data("Aurora Ocean", "Deep sea Bento cards with analog dial and circular cyan pill dock", "Live Aurora"),
    )

    /** 3. Aurora Forest: Left-sidebar emerald canopy with stacked clock left and M3E flower wall right. */
    val AURORA_LIVE_FOREST = A2uiDocument(
        theme = A2uiTheme(backdrop = "forest", accent = "#34D399", bgColor = "#091812", surfaceStyle = "glass", density = "balanced", cornerRadius = 22),
        components = listOf(
            A2uiComponent("root", "Row", mapOf("padding" to j(34), "gap" to j(22), "children" to list("sideCard", "gridCol"))),
            A2uiComponent("sideCard", "Card", mapOf("weight" to j(0.34f), "style" to j("glass"), "padding" to j(18), "child" to j("sideCol"))),
            A2uiComponent("sideCol", "Column", mapOf("gap" to j(12), "children" to list("badge", "heroClock", "spacer", "qa"))),
            A2uiComponent("badge", "Badge", mapOf("text" to j("CANOPY"))),
            A2uiComponent("heroClock", "ClockHero", mapOf("variant" to j("stacked"), "size" to j("lg"), "align" to j("start"), "showDate" to j(true))),
            A2uiComponent("spacer", "Spacer", mapOf("weight" to j(1f))),
            A2uiComponent("qa", "QuickActions", mapOf("pillStyle" to j("icon"), "pills" to ICON_PILLS)),
            A2uiComponent("gridCol", "Column", mapOf("weight" to j(0.66f), "gap" to j(12), "children" to list("spotlight", "apps"))),
            A2uiComponent("spotlight", "FocusSpotlight", mapOf("variant" to j("minimal"), "showHint" to j(false))),
            A2uiComponent("apps", "AppGrid", mapOf("weight" to j(1f), "mode" to j("wall"), "columns" to j(4), "tileStyle" to j("tinted"), "shape" to j("flower"), "labels" to j("always"), "focusStyle" to j("ring"))),
        ),
        dataModel = data("Aurora Forest", "Emerald canopy sidebar with stacked clock and expressive flower grid", "Live Aurora"),
    )

    /** 4. Mac Dock: Wide-open tri-color live aurora canvas with ultra-wide 7-icon floating magnifying pill dock. */
    val MAC_DOCK = A2uiDocument(
        theme = A2uiTheme(backdrop = "aurora_live", accent = "#A78BFA", surfaceStyle = "glass", density = "airy", cornerRadius = 26),
        components = listOf(
            A2uiComponent("root", "Column", mapOf("padding" to j(32), "gap" to j(10), "children" to list("top", "spacer", "apps"))),
            A2uiComponent("top", "StatusBar", mapOf("showClock" to j(true), "showGreeting" to j(false), "showDate" to j(true), "pillStyle" to j("icon"), "pills" to ICON_PILLS)),
            A2uiComponent("spacer", "Spacer", mapOf("weight" to j(1f))),
            A2uiComponent("apps", "AppGrid", mapOf("mode" to j("dock"), "columns" to j(7), "tileStyle" to j("glass"), "shape" to j("squircle"), "labels" to j("focus"), "focusStyle" to j("elevate"), "dockStyle" to j("pill"))),
        ),
        dataModel = data("Mac Dock", "Open tri-color aurora canvas with wide 7-icon floating glass dock", "Glass"),
    )

    /** 5. Ultra-Low Peek: Crisp minimalist light-mode canvas with borderless icons hugging the bottom bezel. */
    val PEEK_DOCK = A2uiDocument(
        theme = A2uiTheme(backdrop = "minimal", accent = "#475569", bgColor = "#F4F6FA", surfaceColor = "#FFFFFF", themeMode = "light", surfaceStyle = "flat", density = "airy", cornerRadius = 20),
        components = listOf(
            A2uiComponent("root", "Column", mapOf("padding" to j(38), "gap" to j(10), "children" to list("top", "spacer", "spotlight", "apps"))),
            A2uiComponent("top", "StatusBar", mapOf("showClock" to j(true), "showGreeting" to j(false), "showDate" to j(true), "pillStyle" to j("minimal"), "pills" to ICON_PILLS)),
            A2uiComponent("spacer", "Spacer", mapOf("weight" to j(1f))),
            A2uiComponent("spotlight", "FocusSpotlight", mapOf("variant" to j("ticker"), "align" to j("center"), "showHint" to j(false))),
            A2uiComponent("apps", "AppGrid", mapOf("mode" to j("rail"), "columns" to j(6), "tileStyle" to j("minimal"), "shape" to j("squircle"), "labels" to j("focus"), "focusStyle" to j("glass"), "dockStyle" to j("none"))),
        ),
        dataModel = data("Ultra-Low Peek", "Minimalist daylight white canvas with borderless bottom icon rail", "Light"),
    )

    /** 6. Spotlight Rail: Bold amber stage spotlight with wide 4-column 16:9 banner grid and Continue Watching. */
    val SPOTLIGHT_PICKER = A2uiDocument(
        theme = A2uiTheme(backdrop = "spotlight", accent = "#FBBF24", bgColor = "#14110B", surfaceStyle = "glass", density = "balanced", cornerRadius = 14),
        components = listOf(
            A2uiComponent("root", "Column", mapOf("padding" to j(34), "gap" to j(12), "children" to list("top", "spotlight", "apps"))),
            A2uiComponent("top", "StatusBar", mapOf("showClock" to j(true), "showGreeting" to j(false), "showDate" to j(true), "pillStyle" to j("tonal"), "pills" to ICON_PILLS)),
            A2uiComponent("spotlight", "FocusSpotlight", mapOf("variant" to j("cinematic"), "showHint" to j(true))),
            A2uiComponent("apps", "AppGrid", mapOf("weight" to j(1f), "mode" to j("banner"), "columns" to j(4), "tileStyle" to j("banner"), "shape" to j("rounded"), "labels" to j("always"), "focusStyle" to j("ring"))),
        ),
        dataModel = data("Spotlight Rail", "Wide 4-column 16:9 artwork banners under a golden stage spotlight", "Banners"),
    )

    /** 7. High-Contrast Frame: Matte graphite architecture, split-flap clock header, sharp white-ring 5-col wall. */
    val DOUBLE_FRAME = A2uiDocument(
        theme = A2uiTheme(backdrop = "graphite", accent = "#FFFFFF", bgColor = "#14161C", surfaceStyle = "outline", density = "compact", cornerRadius = 10),
        components = listOf(
            A2uiComponent("root", "Column", mapOf("padding" to j(32), "gap" to j(12), "children" to list("header", "div", "apps"))),
            A2uiComponent("header", "Row", mapOf("gap" to j(16), "gravity" to j("center_vertical"), "children" to list("heroClock", "spacer", "qa"))),
            A2uiComponent("heroClock", "ClockHero", mapOf("variant" to j("splitflap"), "size" to j("sm"), "align" to j("start"), "showDate" to j(false))),
            A2uiComponent("spacer", "Spacer", mapOf("weight" to j(1f))),
            A2uiComponent("qa", "QuickActions", mapOf("pillStyle" to j("minimal"), "pills" to ICON_PILLS)),
            A2uiComponent("div", "Divider", mapOf("orientation" to j("horizontal"))),
            A2uiComponent("apps", "AppGrid", mapOf("weight" to j(1f), "mode" to j("wall"), "columns" to j(5), "tileStyle" to j("color"), "shape" to j("sharp"), "labels" to j("always"), "focusStyle" to j("ring"))),
        ),
        dataModel = data("High-Contrast Frame", "Graphite architectural wall with flip clock and razor-sharp white focus rings", "Wall"),
    )

    /** 8. OLED Care Rim: Pure #000000 OLED with right-aligned analog watch and ultra-thin cyan edge dock. */
    val OLED_CARE_RIM = A2uiDocument(
        theme = A2uiTheme(backdrop = "oled", accent = "#38BDF8", trueBlack = true, surfaceStyle = "outline", density = "airy", cornerRadius = 18),
        components = listOf(
            A2uiComponent("root", "Column", mapOf("padding" to j(38), "gap" to j(12), "children" to list("top", "heroClock", "spacer", "apps"))),
            A2uiComponent("top", "StatusBar", mapOf("showClock" to j(false), "showGreeting" to j(false), "showDate" to j(false), "pillStyle" to j("icon"), "pills" to ICON_PILLS)),
            A2uiComponent("heroClock", "ClockHero", mapOf("variant" to j("analog"), "size" to j("md"), "align" to j("end"), "showDate" to j(true))),
            A2uiComponent("spacer", "Spacer", mapOf("weight" to j(1f))),
            A2uiComponent("apps", "AppGrid", mapOf("mode" to j("dock"), "columns" to j(5), "tileStyle" to j("minimal"), "shape" to j("circle"), "labels" to j("focus"), "focusStyle" to j("ring"), "dockStyle" to j("edge"))),
        ),
        dataModel = data("OLED Care Rim", "Pure black OLED with right-aligned dial and cyan-bordered edge dock", "OLED"),
    )

    val ALL: List<A2uiDocument> = listOf(
        AURORA_LIVE_SUNSET,
        AURORA_LIVE_OCEAN,
        AURORA_LIVE_FOREST,
        MAC_DOCK,
        PEEK_DOCK,
        SPOTLIGHT_PICKER,
        DOUBLE_FRAME,
        OLED_CARE_RIM,
    )
}

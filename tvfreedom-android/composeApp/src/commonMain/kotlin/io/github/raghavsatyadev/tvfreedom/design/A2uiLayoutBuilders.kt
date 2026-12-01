package io.github.raghavsatyadev.tvfreedom.design

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Reusable A2UI v1.0 layout architecture builders shared across template collections. */
internal object A2uiLayoutBuilders {

    private fun j(v: String) = JsonPrimitive(v)
    private fun j(v: Int) = JsonPrimitive(v)
    private fun j(v: Float) = JsonPrimitive(v)
    private fun j(v: Boolean) = JsonPrimitive(v)
    private fun list(vararg s: String) = JsonArray(s.map { JsonPrimitive(it) })
    private val ICON_PILLS = list("inputs", "wifi", "settings")

    private fun data(title: String, tagline: String, badge: String, customLabel: String = ""): Map<String, JsonElement> = mapOf(
        "title" to j(title),
        "tagline" to j(tagline),
        "badge" to j(badge),
        "customLabel" to j(customLabel),
        "sections" to buildJsonObject { put("showNowPlaying", true) },
    )

    fun dockDoc(
        title: String, tagline: String, badge: String, backdrop: String,
        accent: String = "", bgColor: String = "", surfaceColor: String = "",
        themeMode: String = "auto", trueBlack: Boolean = false, surfaceStyle: String = "glass",
        density: String = "balanced", cornerRadius: Int = 22, columns: Int = 5,
        tileStyle: String = "glass", shape: String = "squircle", labels: String = "always",
        focusStyle: String = "glow", dockStyle: String = "floating", pillStyle: String = "icon",
        showGreeting: Boolean = false, heroClock: String? = null, heroClockSize: String = "md",
        heroClockAlign: String = "start", spotlight: String? = "minimal", customLabel: String = "",
    ): A2uiDocument {
        val children = mutableListOf("top")
        val comps = mutableListOf(
            A2uiComponent("top", "StatusBar", mapOf(
                "showClock" to j(heroClock == null), "showGreeting" to j(showGreeting),
                "showDate" to j(heroClock == null), "pillStyle" to j(pillStyle), "pills" to ICON_PILLS,
            )),
        )
        if (heroClock != null) {
            children += "heroClock"
            comps += A2uiComponent("heroClock", "ClockHero", mapOf(
                "variant" to j(heroClock), "size" to j(heroClockSize), "align" to j(heroClockAlign), "showDate" to j(true),
            ))
        }
        children += "spacer"
        comps += A2uiComponent("spacer", "Spacer", mapOf("weight" to j(1f)))
        if (spotlight != null) {
            children += "spotlight"
            comps += A2uiComponent("spotlight", "FocusSpotlight", mapOf(
                "variant" to j(spotlight), "align" to j(heroClockAlign), "showHint" to j(spotlight == "cinematic"),
            ))
        }
        children += "apps"
        comps += A2uiComponent("apps", "AppGrid", mapOf(
            "mode" to j("dock"), "columns" to j(columns), "tileStyle" to j(tileStyle), "shape" to j(shape),
            "labels" to j(labels), "focusStyle" to j(focusStyle), "dockStyle" to j(dockStyle),
        ))
        val root = A2uiComponent("root", "Column", mapOf("padding" to j(36), "gap" to j(12), "children" to JsonArray(children.map { j(it) })))
        return A2uiDocument(
            theme = A2uiTheme(backdrop, accent, trueBlack, surfaceStyle, density, 1f, cornerRadius, bgColor, surfaceColor, themeMode = themeMode),
            components = listOf(root) + comps,
            dataModel = data(title, tagline, badge, customLabel),
        )
    }

    fun splitDoc(
        title: String, tagline: String, badge: String, backdrop: String, accent: String,
        bgColor: String = "", surfaceColor: String = "", themeMode: String = "auto", trueBlack: Boolean = false,
        rightSide: Boolean = false, clockVariant: String = "stacked", gridMode: String = "wall",
        columns: Int = 3, tileStyle: String = "glass", shape: String = "squircle",
        focusStyle: String = "glow", cornerRadius: Int = 20, cardStyle: String = "glass", customLabel: String = "",
    ): A2uiDocument {
        val sideOrder = if (rightSide) list("gridCol", "sideCard") else list("sideCard", "gridCol")
        val comps = listOf(
            A2uiComponent("root", "Row", mapOf("padding" to j(34), "gap" to j(22), "children" to sideOrder)),
            A2uiComponent("sideCard", "Card", mapOf("weight" to j(0.35f), "style" to j(cardStyle), "padding" to j(18), "child" to j("sideCol"))),
            A2uiComponent("sideCol", "Column", mapOf("gap" to j(12), "children" to list("badge", "heroClock", "spacer", "qa"))),
            A2uiComponent("badge", "Badge", mapOf("text" to j(customLabel.ifEmpty { badge.uppercase() }))),
            A2uiComponent("heroClock", "ClockHero", mapOf("variant" to j(clockVariant), "size" to j("md"), "align" to j("start"), "showDate" to j(true))),
            A2uiComponent("spacer", "Spacer", mapOf("weight" to j(1f))),
            A2uiComponent("qa", "QuickActions", mapOf("pillStyle" to j("icon"), "pills" to ICON_PILLS)),
            A2uiComponent("gridCol", "Column", mapOf("weight" to j(0.65f), "gap" to j(12), "children" to list("spotlight", "apps"))),
            A2uiComponent("spotlight", "FocusSpotlight", mapOf("variant" to j("minimal"), "showHint" to j(false))),
            A2uiComponent("apps", "AppGrid", mapOf(
                "weight" to j(1f), "mode" to j(gridMode), "columns" to j(columns), "tileStyle" to j(tileStyle),
                "shape" to j(shape), "labels" to j("always"), "focusStyle" to j(focusStyle),
            )),
        )
        return A2uiDocument(
            theme = A2uiTheme(backdrop, accent, trueBlack, cardStyle, "balanced", 1f, cornerRadius, bgColor, surfaceColor, themeMode = themeMode),
            components = comps,
            dataModel = data(title, tagline, badge, customLabel),
        )
    }

    fun bentoDoc(
        title: String, tagline: String, badge: String, backdrop: String, accent: String,
        bgColor: String = "", surfaceColor: String = "", themeMode: String = "auto", trueBlack: Boolean = false,
        clockVariant: String = "splitflap", columns: Int = 5, tileStyle: String = "glass",
        shape: String = "squircle", dockStyle: String = "floating", focusStyle: String = "glow",
        cornerRadius: Int = 22, customLabel: String = "",
    ): A2uiDocument = A2uiDocument(
        theme = A2uiTheme(backdrop, accent, trueBlack, "glass", "balanced", 1f, cornerRadius, bgColor, surfaceColor, themeMode = themeMode),
        components = listOf(
            A2uiComponent("root", "Column", mapOf("padding" to j(34), "gap" to j(14), "children" to list("top", "bento", "spacer", "apps"))),
            A2uiComponent("top", "StatusBar", mapOf("showClock" to j(false), "showGreeting" to j(customLabel.isNotEmpty()), "showDate" to j(false), "pillStyle" to j("tonal"), "pills" to ICON_PILLS)),
            A2uiComponent("bento", "Row", mapOf("gap" to j(16), "children" to list("c1", "c2"))),
            A2uiComponent("c1", "Card", mapOf("weight" to j(0.46f), "style" to j("glass"), "padding" to j(18), "child" to j("heroClock"))),
            A2uiComponent("heroClock", "ClockHero", mapOf("variant" to j(clockVariant), "size" to j("md"), "align" to j("start"), "showDate" to j(true))),
            A2uiComponent("c2", "Card", mapOf("weight" to j(0.54f), "style" to j("tonal"), "padding" to j(18), "child" to j("c2Col"))),
            A2uiComponent("c2Col", "Column", mapOf("gap" to j(8), "children" to list("badge", "spotlight"))),
            A2uiComponent("badge", "Badge", mapOf("text" to j(customLabel.ifEmpty { title.uppercase() }))),
            A2uiComponent("spotlight", "FocusSpotlight", mapOf("variant" to j("cinematic"), "showHint" to j(true))),
            A2uiComponent("spacer", "Spacer", mapOf("weight" to j(1f))),
            A2uiComponent("apps", "AppGrid", mapOf(
                "mode" to j("dock"), "columns" to j(columns), "tileStyle" to j(tileStyle), "shape" to j(shape),
                "labels" to j("always"), "focusStyle" to j(focusStyle), "dockStyle" to j(dockStyle),
            )),
        ),
        dataModel = data(title, tagline, badge, customLabel),
    )

    fun topDockDoc(
        title: String, tagline: String, badge: String, backdrop: String, accent: String,
        bgColor: String = "", trueBlack: Boolean = false, clockVariant: String = "editorial",
        columns: Int = 6, shape: String = "circle", dockStyle: String = "pill", customLabel: String = "",
    ): A2uiDocument = A2uiDocument(
        theme = A2uiTheme(backdrop, accent, trueBlack, "outline", "balanced", 1f, 20, bgColor),
        components = listOf(
            A2uiComponent("root", "Column", mapOf("padding" to j(34), "gap" to j(14), "children" to list("top", "apps", "div", "spacer", "heroClock", "spotlight"))),
            A2uiComponent("top", "StatusBar", mapOf("showClock" to j(false), "showGreeting" to j(customLabel.isNotEmpty()), "showDate" to j(false), "pillStyle" to j("icon"), "pills" to ICON_PILLS)),
            A2uiComponent("apps", "AppGrid", mapOf("mode" to j("dock"), "columns" to j(columns), "tileStyle" to j("glass"), "shape" to j(shape), "labels" to j("focus"), "focusStyle" to j("ring"), "dockStyle" to j(dockStyle))),
            A2uiComponent("div", "Divider", mapOf("orientation" to j("horizontal"))),
            A2uiComponent("spacer", "Spacer", mapOf("weight" to j(1f))),
            A2uiComponent("heroClock", "ClockHero", mapOf("variant" to j(clockVariant), "size" to j("lg"), "align" to j("center"), "showDate" to j(true))),
            A2uiComponent("spotlight", "FocusSpotlight", mapOf("variant" to j("ticker"), "align" to j("center"), "showHint" to j(false))),
        ),
        dataModel = data(title, tagline, badge, customLabel),
    )

    fun wallDoc(
        title: String, tagline: String, badge: String, backdrop: String, accent: String = "",
        bgColor: String = "", surfaceColor: String = "", themeMode: String = "auto", trueBlack: Boolean = false,
        density: String = "compact", cornerRadius: Int = 18, columns: Int = 6,
        tileStyle: String = "glass", shape: String = "squircle", focusStyle: String = "glow",
        gridMode: String = "wall",
    ): A2uiDocument = A2uiDocument(
        theme = A2uiTheme(backdrop, accent, trueBlack, "glass", density, 1f, cornerRadius, bgColor, surfaceColor, themeMode = themeMode),
        components = listOf(
            A2uiComponent("root", "Column", mapOf("padding" to j(34), "gap" to j(12), "children" to list("top", "apps"))),
            A2uiComponent("top", "StatusBar", mapOf("showClock" to j(true), "showGreeting" to j(false), "showDate" to j(true), "pillStyle" to j("icon"), "pills" to ICON_PILLS)),
            A2uiComponent("apps", "AppGrid", mapOf(
                "weight" to j(1f), "mode" to j(gridMode), "columns" to j(columns), "tileStyle" to j(tileStyle),
                "shape" to j(shape), "labels" to j("always"), "focusStyle" to j(focusStyle),
            )),
        ),
        dataModel = data(title, tagline, badge),
    )
}

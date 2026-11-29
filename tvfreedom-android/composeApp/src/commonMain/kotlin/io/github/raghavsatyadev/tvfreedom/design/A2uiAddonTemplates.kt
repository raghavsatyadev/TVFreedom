package io.github.raghavsatyadev.tvfreedom.design

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Full collection of cleanyour.tv/addons-inspired lightweight A2UI v1.0 TV home screen templates.
 * Pure declarative A2UI JSON with zero bundled bitmaps — ultra-low RAM (~48 MB PSS) and 100% customizable.
 */
object A2uiAddonTemplates {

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

    private fun dockTemplate(
        title: String,
        tagline: String,
        badge: String,
        backdrop: String,
        accent: String = "",
        trueBlack: Boolean = false,
        surfaceStyle: String = "glass",
        density: String = "balanced",
        cornerRadius: Int = 22,
        columns: Int = 5,
        tileStyle: String = "glass",
        shape: String = "squircle",
        labels: String = "always",
        focusStyle: String = "glow",
        dockStyle: String = "floating",
        showGreeting: Boolean = false,
        showClockInBar: Boolean = true,
        heroClock: String? = null,
        heroClockSize: String = "md",
        heroClockAlign: String = "start",
        spotlight: String? = "minimal",
        customLabel: String = "",
    ): A2uiDocument {
        val children = mutableListOf("top")
        val comps = mutableListOf(
            A2uiComponent(
                "top", "StatusBar",
                mapOf(
                    "showClock" to j(showClockInBar && heroClock == null),
                    "showGreeting" to j(showGreeting),
                    "showDate" to j(showClockInBar && heroClock == null),
                    "pillStyle" to j("icon"),
                    "pills" to ICON_PILLS,
                ),
            ),
        )
        if (heroClock != null) {
            children += "heroClock"
            comps += A2uiComponent(
                "heroClock", "ClockHero",
                mapOf(
                    "variant" to j(heroClock),
                    "size" to j(heroClockSize),
                    "align" to j(heroClockAlign),
                    "showDate" to j(true),
                ),
            )
        }
        children += "spacer"
        comps += A2uiComponent("spacer", "Spacer", mapOf("weight" to j(1f)))
        if (spotlight != null) {
            children += "spotlight"
            comps += A2uiComponent(
                "spotlight", "FocusSpotlight",
                mapOf("variant" to j(spotlight), "align" to j(heroClockAlign), "showHint" to j(spotlight == "cinematic")),
            )
        }
        children += "apps"
        comps += A2uiComponent(
            "apps", "AppGrid",
            mapOf(
                "mode" to j("dock"),
                "columns" to j(columns),
                "tileStyle" to j(tileStyle),
                "shape" to j(shape),
                "labels" to j(labels),
                "focusStyle" to j(focusStyle),
                "dockStyle" to j(dockStyle),
            ),
        )
        val rootPad = if (heroClock != null) 34 else 40
        val rootGap = if (heroClock != null) 10 else 14
        val root = A2uiComponent("root", "Column", mapOf("padding" to j(rootPad), "gap" to j(rootGap), "children" to JsonArray(children.map { j(it) })))
        return A2uiDocument(
            theme = A2uiTheme(backdrop, accent, trueBlack, surfaceStyle, density, 1f, cornerRadius),
            components = listOf(root) + comps,
            dataModel = data(title, tagline, badge, customLabel),
        )
    }

    private fun wallTemplate(
        title: String,
        tagline: String,
        badge: String,
        backdrop: String,
        accent: String = "",
        trueBlack: Boolean = false,
        density: String = "balanced",
        cornerRadius: Int = 20,
        columns: Int = 6,
        tileStyle: String = "glass",
        shape: String = "squircle",
        focusStyle: String = "glow",
    ): A2uiDocument = A2uiDocument(
        theme = A2uiTheme(backdrop, accent, trueBlack, "glass", density, 1f, cornerRadius),
        components = listOf(
            A2uiComponent("root", "Column", mapOf("padding" to j(38), "gap" to j(12), "children" to list("top", "apps"))),
            A2uiComponent("top", "StatusBar", mapOf("showClock" to j(true), "showGreeting" to j(false), "showDate" to j(true), "pillStyle" to j("icon"), "pills" to ICON_PILLS)),
            A2uiComponent("apps", "AppGrid", mapOf("weight" to j(1f), "mode" to j("wall"), "columns" to j(columns), "tileStyle" to j(tileStyle), "shape" to j(shape), "labels" to j("always"), "focusStyle" to j(focusStyle))),
        ),
        dataModel = data(title, tagline, badge),
    )

    val ALL: List<A2uiDocument> = listOf(
        // --- Glass & Dock ---
        dockTemplate(
            title = "Dock Glass",
            tagline = "Six-column frosted glass dock, app-color glow over near-black sky",
            badge = "Glass",
            backdrop = "cinema",
            columns = 6,
            spotlight = "minimal",
            labels = "focus",
        ),
        dockTemplate(
            title = "Ambient Glass",
            tagline = "Alpine teal horizon, five-column frosted dock and circular icons",
            badge = "Glass",
            backdrop = "horizon",
            accent = "#4CA8B8",
            columns = 5,
            density = "airy",
            spotlight = null,
        ),
        dockTemplate(
            title = "Orba Waves",
            tagline = "OLED-friendly cyan-violet glow, five floating tiles with no dock band",
            badge = "Glass",
            backdrop = "aurora",
            accent = "#3FD2E8",
            columns = 5,
            dockStyle = "none",
            spotlight = null,
            labels = "focus",
        ),
        dockTemplate(
            title = "Cinematic OLED",
            tagline = "Pure OLED cinema theater with six-column frosted glass dock",
            badge = "OLED",
            backdrop = "oled",
            accent = "#C8CEDB",
            trueBlack = true,
            columns = 6,
            spotlight = "ticker",
            focusStyle = "glass",
        ),
        // --- Minimal & OLED ---
        dockTemplate(
            title = "Retro OLED",
            tagline = "Pure black OLED, bandless dock and sharp amber rim-only highlight",
            badge = "OLED",
            backdrop = "oled",
            accent = "#F2B84B",
            trueBlack = true,
            surfaceStyle = "outline",
            cornerRadius = 14,
            columns = 5,
            dockStyle = "none",
            focusStyle = "ring",
            labels = "focus",
            spotlight = null,
        ),
        dockTemplate(
            title = "Red Rain",
            tagline = "Pure black OLED with crimson matrix accent and frosted glass dock",
            badge = "OLED",
            backdrop = "oled",
            accent = "#E03E4E",
            trueBlack = true,
            columns = 5,
            focusStyle = "ring",
            spotlight = "ticker",
        ),
        dockTemplate(
            title = "Aerial Orbit",
            tagline = "Apple TV inspired pure black orbital canvas with sleek pill dock",
            badge = "OLED",
            backdrop = "oled",
            accent = "#7AB4F5",
            trueBlack = true,
            columns = 6,
            dockStyle = "pill",
            shape = "rounded",
            labels = "focus",
            heroClock = "editorial",
            heroClockSize = "md",
            spotlight = null,
        ),
        dockTemplate(
            title = "Minimal Graphite",
            tagline = "Quiet flat graphite canvas, bandless floating tiles and zero clutter",
            badge = "Minimal",
            backdrop = "minimal",
            accent = "#9BA3B4",
            surfaceStyle = "flat",
            columns = 5,
            tileStyle = "glass",
            dockStyle = "none",
            focusStyle = "glass",
            labels = "focus",
            spotlight = null,
        ),
        dockTemplate(
            title = "Weeb Neon",
            tagline = "Pure OLED black with cyberpunk neon magenta focus rim and glass dock",
            badge = "OLED",
            backdrop = "oled",
            accent = "#FF4D94",
            trueBlack = true,
            columns = 5,
            focusStyle = "ring",
            spotlight = "ticker",
        ),
        dockTemplate(
            title = "Family Warm",
            tagline = "Warm pearl-peach accents on pure black OLED with minimalist watch dial",
            badge = "OLED",
            backdrop = "oled",
            accent = "#F2C4A2",
            trueBlack = true,
            columns = 5,
            shape = "rounded",
            heroClock = "analog",
            heroClockSize = "md",
            spotlight = null,
            showGreeting = true,
        ),
        // --- Grids & Walls ---
        wallTemplate(
            title = "Six Columns",
            tagline = "Dense six-column app wall with crisp glass tiles and dynamic glow",
            badge = "Wall",
            backdrop = "spotlight",
            density = "compact",
            cornerRadius = 16,
            columns = 6,
            tileStyle = "glass",
        ),
        wallTemplate(
            title = "Blocky Pixel",
            tagline = "Playful meadow emerald grid with crisp low-radius square tiles",
            badge = "Wall",
            backdrop = "mesh",
            accent = "#52C46E",
            density = "compact",
            cornerRadius = 10,
            columns = 6,
            tileStyle = "color",
            shape = "rounded",
        ),
        // --- Scenic & Atmospheric ---
        dockTemplate(
            title = "Stockholm Dusk",
            tagline = "Nordic blue-hour horizon, clean top controls and frosted glass dock",
            badge = "Scenic",
            backdrop = "horizon",
            accent = "#6E93D6",
            columns = 5,
            spotlight = null,
        ),
        dockTemplate(
            title = "Sweden Abisko",
            tagline = "Northern lights emerald aurora with wide six-column glass dock",
            badge = "Scenic",
            backdrop = "aurora",
            accent = "#3DD6A4",
            columns = 6,
            shape = "rounded",
            spotlight = null,
        ),
        dockTemplate(
            title = "Twilight Silk",
            tagline = "Soft twilight indigo-rose horizon with calm six-column glass dock",
            badge = "Scenic",
            backdrop = "horizon",
            accent = "#C77DBA",
            columns = 6,
            labels = "focus",
            spotlight = "ticker",
        ),
        dockTemplate(
            title = "Ruska Autumn",
            tagline = "Finnish autumn copper dusk over dark lake with translucent glass dock",
            badge = "Scenic",
            backdrop = "horizon",
            accent = "#D97848",
            columns = 5,
            spotlight = "minimal",
        ),
        dockTemplate(
            title = "Ridgelines Dusk",
            tagline = "Layered mountain mist violet horizon with calm editorial clock",
            badge = "Scenic",
            backdrop = "horizon",
            accent = "#8B9CD6",
            columns = 5,
            heroClock = "editorial",
            heroClockSize = "md",
            spotlight = null,
        ),
        dockTemplate(
            title = "Nature Calm",
            tagline = "Forest sage-emerald ambient wash with six rounded glass dock tiles",
            badge = "Scenic",
            backdrop = "mesh",
            accent = "#58B886",
            columns = 6,
            shape = "rounded",
            spotlight = null,
        ),
        dockTemplate(
            title = "Storm Bolt",
            tagline = "Electric cobalt lightning spotlight with high-contrast glass dock",
            badge = "Scenic",
            backdrop = "spotlight",
            accent = "#6BA8FF",
            columns = 5,
            focusStyle = "ring",
            spotlight = "ticker",
        ),
        dockTemplate(
            title = "Istanbul Night",
            tagline = "Bosphorus gold-on-indigo twilight with editorial clock and glass dock",
            badge = "Scenic",
            backdrop = "spotlight",
            accent = "#E6B85C",
            columns = 5,
            shape = "rounded",
            heroClock = "editorial",
            heroClockSize = "md",
            spotlight = null,
        ),
        dockTemplate(
            title = "Scenes Gallery",
            tagline = "Atmospheric teal-slate wash with six-column floating glass dock",
            badge = "Scenic",
            backdrop = "mesh",
            accent = "#54B2C4",
            columns = 6,
            spotlight = "ticker",
        ),
        // --- Festive & Seasonal ---
        dockTemplate(
            title = "Diwali Glow",
            tagline = "Festive marigold-gold aurora glow with warm frosted glass dock",
            badge = "Festive",
            backdrop = "aurora",
            accent = "#F5A623",
            columns = 5,
            showGreeting = true,
            customLabel = "Happy Diwali",
            spotlight = "minimal",
        ),
        dockTemplate(
            title = "Dussehra Gold",
            tagline = "Warm saffron-gold horizon with celebratory greeting and glass dock",
            badge = "Festive",
            backdrop = "horizon",
            accent = "#F09030",
            columns = 5,
            showGreeting = true,
            customLabel = "Happy Dussehra",
            spotlight = "minimal",
        ),
        dockTemplate(
            title = "Halloween Night",
            tagline = "Spooky pumpkin-orange cinema vignette with dark frosted glass dock",
            badge = "Festive",
            backdrop = "cinema",
            accent = "#F27430",
            columns = 5,
            showGreeting = true,
            customLabel = "Happy Halloween",
            focusStyle = "ring",
            spotlight = "ticker",
        ),
        dockTemplate(
            title = "Christmas Cozy",
            tagline = "Cozy festive crimson spotlight, editorial clock and warm glass dock",
            badge = "Festive",
            backdrop = "spotlight",
            accent = "#E05A5A",
            columns = 5,
            heroClock = "editorial",
            heroClockSize = "md",
            showGreeting = true,
            customLabel = "Merry Christmas",
            spotlight = null,
        ),
        dockTemplate(
            title = "New Year Spark",
            tagline = "Champagne-gold midnight spotlight, big clock and wide pill dock",
            badge = "Festive",
            backdrop = "spotlight",
            accent = "#F0CE78",
            columns = 6,
            dockStyle = "pill",
            heroClock = "editorial",
            heroClockSize = "md",
            heroClockAlign = "center",
            showGreeting = true,
            customLabel = "Happy New Year",
            spotlight = null,
        ),
    )
}

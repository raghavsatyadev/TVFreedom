package io.github.raghavsatyadev.tvfreedom.design

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Showcase-derived A2UI v1.0 templates (Milestone 2):
 * zero-bitmap 30fps live Aurora palettes, Mac Magnifying Dock, Ultra-Low Peek Dock,
 * Spotlight Rail, Double-Frame High Contrast, and OLED Care Rim.
 */
object A2uiShowcaseTemplates {

    private fun j(v: String) = JsonPrimitive(v)
    private fun j(v: Int) = JsonPrimitive(v)
    private fun j(v: Float) = JsonPrimitive(v)
    private fun j(v: Boolean) = JsonPrimitive(v)
    private val ICON_PILLS = JsonArray(listOf(j("inputs"), j("wifi"), j("settings")))

    private fun data(title: String, tagline: String, badge: String): Map<String, JsonElement> = mapOf(
        "title" to j(title),
        "tagline" to j(tagline),
        "badge" to j(badge),
        "sections" to buildJsonObject { put("showNowPlaying", true) },
    )

    private fun dockDoc(
        title: String,
        tagline: String,
        badge: String,
        backdrop: String,
        accent: String,
        trueBlack: Boolean = false,
        tileStyle: String = "glass",
        shape: String = "squircle",
        focusStyle: String = "glow",
        labels: String = "focus",
        columns: Int = 6,
    ): A2uiDocument {
        val children = listOf("top", "heroClock", "spacer", "apps")
        val comps = listOf(
            A2uiComponent("root", "Column", mapOf("padding" to j(36), "gap" to j(12), "children" to JsonArray(children.map { j(it) }))),
            A2uiComponent("top", "StatusBar", mapOf("showClock" to j(false), "showGreeting" to j(false), "showDate" to j(false), "pillStyle" to j("icon"), "pills" to ICON_PILLS)),
            A2uiComponent("heroClock", "ClockHero", mapOf("variant" to j("editorial"), "size" to j("md"), "align" to j("start"), "showDate" to j(true))),
            A2uiComponent("spacer", "Spacer", mapOf("weight" to j(1f))),
            A2uiComponent(
                "apps", "AppGrid",
                mapOf(
                    "mode" to j("dock"),
                    "columns" to j(columns),
                    "tileStyle" to j(tileStyle),
                    "shape" to j(shape),
                    "labels" to j(labels),
                    "focusStyle" to j(focusStyle),
                    "dockStyle" to j("floating"),
                ),
            ),
        )
        return A2uiDocument(
            theme = A2uiTheme(backdrop, accent, trueBlack, "glass", "balanced", 1f, 22),
            components = comps,
            dataModel = data(title, tagline, badge),
        )
    }

    val AURORA_LIVE_SUNSET = dockDoc(
        title = "Aurora Sunset",
        tagline = "Zero-bitmap 30fps procedural sunset aurora with frosted dock",
        badge = "Live Aurora",
        backdrop = "sunset",
        accent = "#FF7A59",
    )

    val AURORA_LIVE_OCEAN = dockDoc(
        title = "Aurora Ocean",
        tagline = "Deep sea 30fps live gradient waves with crisp glass tiles",
        badge = "Live Aurora",
        backdrop = "ocean",
        accent = "#38BDF8",
    )

    val AURORA_LIVE_FOREST = dockDoc(
        title = "Aurora Forest",
        tagline = "Emerald twilight procedural aurora with calm focus glow",
        badge = "Live Aurora",
        backdrop = "forest",
        accent = "#34D399",
    )

    val MAC_DOCK = dockDoc(
        title = "Mac Dock",
        tagline = "Floating 7-icon glass dock with spring scale focus",
        badge = "Showcase",
        backdrop = "aurora_live",
        accent = "#A78BFA",
        shape = "squircle",
        columns = 7,
    )

    val PEEK_DOCK = dockDoc(
        title = "Ultra-Low Peek",
        tagline = "Minimalist bezel-hugging dock keeping the canvas open",
        badge = "Minimal",
        backdrop = "minimal",
        accent = "#94A3B8",
        labels = "focus",
        columns = 6,
    )

    val SPOTLIGHT_PICKER = dockDoc(
        title = "Spotlight Rail",
        tagline = "High-speed horizontal rail inspired by pre-rasterized Spotlight",
        badge = "Fast",
        backdrop = "spotlight",
        accent = "#FBBF24",
        tileStyle = "banner",
        columns = 4,
        labels = "always",
    )

    val DOUBLE_FRAME = dockDoc(
        title = "High-Contrast Frame",
        tagline = "Crisp double-bordered focus tiles for bright and dark banners",
        badge = "Contrast",
        backdrop = "graphite",
        accent = "#FFFFFF",
        focusStyle = "ring",
        labels = "always",
        columns = 5,
    )

    val OLED_CARE_RIM = dockDoc(
        title = "OLED Care Rim",
        tagline = "Pure black canvas with burn-in-safe pixel shift and rim focus",
        badge = "OLED Care",
        backdrop = "oled",
        accent = "#38BDF8",
        trueBlack = true,
        focusStyle = "ring",
        labels = "focus",
        columns = 5,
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

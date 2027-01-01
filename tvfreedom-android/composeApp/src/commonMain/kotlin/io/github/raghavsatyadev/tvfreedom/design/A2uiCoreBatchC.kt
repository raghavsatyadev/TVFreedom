package io.github.raghavsatyadev.tvfreedom.design

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal object A2uiCoreBatchC {
  private fun j(v: String) = JsonPrimitive(v)
  private fun j(v: Int) = JsonPrimitive(v)
  private fun j(v: Float) = JsonPrimitive(v)
  private fun j(v: Boolean) = JsonPrimitive(v)
  private fun list(vararg s: String) = JsonArray(s.map { JsonPrimitive(it) })
  private val PILLS = list("inputs", "wifi", "settings")

  private fun data(title: String, tagline: String, badge: String, label: String = "", nowPlaying: Boolean = true): Map<String, JsonElement> =
    mapOf(
      "title" to j(title),
      "tagline" to j(tagline),
      "badge" to j(badge),
      "customLabel" to j(label),
      "sections" to buildJsonObject { put("showNowPlaying", nowPlaying) },
    )

  val TOKYO_SPLITFLAP =
    A2uiDocument(
      theme = A2uiTheme(backdrop = "halo", accent = "#E8B05C", bgColor = "#111319", surfaceStyle = "glass", density = "balanced", cornerRadius = 22),
      components = listOf(
        A2uiComponent("root", "Column", mapOf("padding" to j(36), "gap" to j(14), "children" to list("top", "apps", "line", "sp1", "heroClock", "sp2", "spotlight"))),
        A2uiComponent("top", "StatusBar", mapOf("showClock" to j(false), "showGreeting" to j(false), "showDate" to j(false), "pillStyle" to j("bare"), "pills" to PILLS)),
        A2uiComponent("apps", "AppGrid", mapOf("mode" to j("dock"), "columns" to j(5), "maxVisible" to j(5), "tileStyle" to j("glass"), "shape" to j("rounded"), "labels" to j("focus"), "focusStyle" to j("ring"), "dockStyle" to j("pill"), "dockAlign" to j("center"))),
        A2uiComponent("line", "Divider", mapOf("orientation" to j("horizontal"))),
        A2uiComponent("sp1", "Spacer", mapOf("weight" to j(0.7f))),
        A2uiComponent("heroClock", "ClockHero", mapOf("variant" to j("splitflap"), "size" to j("lg"), "align" to j("center"), "showDate" to j(true))),
        A2uiComponent("sp2", "Spacer", mapOf("weight" to j(1f))),
        A2uiComponent("spotlight", "FocusSpotlight", mapOf("variant" to j("ticker"), "align" to j("center"), "showHint" to j(false))),
      ),
      dataModel = data("Departure Board", "Compact top-center dock above a centered mechanical split-flap timepiece", "Spatial"),
    )

  val NORDIC_STUDIO =
    A2uiDocument(
      theme = A2uiTheme(backdrop = "bicolor", accent = "#2C58B8", bgColor = "#F1F4F8", surfaceColor = "#FFFFFF", themeMode = "light", surfaceStyle = "flat", density = "balanced", cornerRadius = 18),
      components = listOf(
        A2uiComponent("root", "Row", mapOf("padding" to j(36), "gap" to j(30), "children" to list("leftCol", "rightCol"))),
        A2uiComponent("leftCol", "Column", mapOf("weight" to j(0.35f), "gap" to j(12), "children" to list("heroClock", "spacer", "qa"))),
        A2uiComponent("heroClock", "ClockHero", mapOf("variant" to j("stacked"), "size" to j("lg"), "align" to j("start"), "showDate" to j(true))),
        A2uiComponent("spacer", "Spacer", mapOf("weight" to j(1f))),
        A2uiComponent("qa", "QuickActions", mapOf("pillStyle" to j("bare"), "pills" to PILLS)),
        A2uiComponent("rightCol", "Column", mapOf("weight" to j(0.65f), "gap" to j(12), "children" to list("spotlight", "apps"))),
        A2uiComponent("spotlight", "FocusSpotlight", mapOf("variant" to j("corner"), "showHint" to j(false))),
        A2uiComponent("apps", "AppGrid", mapOf("weight" to j(1f), "mode" to j("wall"), "columns" to j(3), "tileStyle" to j("color"), "shape" to j("squircle"), "labels" to j("always"), "focusStyle" to j("ring"))),
      ),
      dataModel = data("Nordic Studio", "Calm two-tone daylight architecture with stacked typography and airy app wall", "Light"),
    )

  val HOROLOGY_OLED =
    A2uiDocument(
      theme = A2uiTheme(backdrop = "oled", accent = "#E5C687", trueBlack = true, surfaceStyle = "outline", density = "airy", cornerRadius = 26),
      components = listOf(
        A2uiComponent("root", "Column", mapOf("padding" to j(40), "gap" to j(12), "children" to list("top", "sp1", "watchClock", "sp2", "apps"))),
        A2uiComponent("top", "StatusBar", mapOf("showClock" to j(false), "showGreeting" to j(false), "showDate" to j(false), "pillStyle" to j("bare"), "pills" to PILLS)),
        A2uiComponent("sp1", "Spacer", mapOf("weight" to j(0.6f))),
        A2uiComponent("watchClock", "ClockHero", mapOf("variant" to j("analog"), "size" to j("xl"), "align" to j("center"), "showDate" to j(true))),
        A2uiComponent("sp2", "Spacer", mapOf("weight" to j(1f))),
        A2uiComponent("apps", "AppGrid", mapOf("mode" to j("rail"), "columns" to j(5), "maxVisible" to j(5), "tileStyle" to j("color"), "shape" to j("circle"), "labels" to j("focus"), "focusStyle" to j("ring"), "dockStyle" to j("none"), "dockAlign" to j("center"))),
      ),
      dataModel = data("Onyx Horology", "Pure black OLED canvas, centered champagne watch dial, and bandless circular rail", "OLED"),
    )

  val DRAFTING_BOARD =
    A2uiDocument(
      theme = A2uiTheme(backdrop = "grid", accent = "#E03E2D", bgColor = "#F3F2EE", surfaceColor = "#FFFFFF", themeMode = "light", surfaceStyle = "outline", density = "balanced", cornerRadius = 8),
      components = listOf(
        A2uiComponent("root", "Column", mapOf("padding" to j(38), "gap" to j(12), "children" to list("top", "heroClock", "spacer", "apps"))),
        A2uiComponent("top", "StatusBar", mapOf("showClock" to j(false), "showGreeting" to j(false), "showDate" to j(false), "pillStyle" to j("bare"), "pills" to PILLS)),
        A2uiComponent("heroClock", "ClockHero", mapOf("variant" to j("splitflap"), "size" to j("md"), "align" to j("start"), "showDate" to j(true))),
        A2uiComponent("spacer", "Spacer", mapOf("weight" to j(1f))),
        A2uiComponent("apps", "AppGrid", mapOf("mode" to j("dock"), "columns" to j(5), "maxVisible" to j(5), "tileStyle" to j("color"), "shape" to j("sharp"), "labels" to j("focus"), "focusStyle" to j("ring"), "dockStyle" to j("floating"), "dockAlign" to j("end"))),
      ),
      dataModel = data("Drafting Board", "Off-white millimeter grid, flip clock top-left, sharp vermilion dock bottom-right", "Light"),
    )
}

package io.github.raghavsatyadev.tvfreedom.design

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal object A2uiCoreBatchB {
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

  val PS5_STAGE =
    A2uiDocument(
      theme = A2uiTheme(backdrop = "midnight", accent = "#CFE8F5", bgColor = "#0D1A3D", surfaceStyle = "glass", density = "balanced", cornerRadius = 22),
      components = listOf(
        A2uiComponent("root", "Column", mapOf("padding" to j(36), "gap" to j(12), "children" to list("top", "spacer", "spotlight", "watch", "apps"))),
        A2uiComponent("top", "StatusBar", mapOf("showClock" to j(true), "showGreeting" to j(false), "showDate" to j(true), "pillStyle" to j("island"), "pills" to PILLS)),
        A2uiComponent("spacer", "Spacer", mapOf("weight" to j(1f))),
        A2uiComponent("spotlight", "FocusSpotlight", mapOf("variant" to j("stage"), "align" to j("start"), "showHint" to j(true))),
        A2uiComponent("watch", "ContinueWatching", mapOf("variant" to j("wide"))),
        A2uiComponent("apps", "AppGrid", mapOf("mode" to j("dock"), "columns" to j(5), "maxVisible" to j(5), "tileStyle" to j("glass"), "shape" to j("rounded"), "labels" to j("focus"), "focusStyle" to j("elevate"), "dockStyle" to j("floating"), "dockAlign" to j("start"))),
      ),
      dataModel = data("Cinematic Stage", "Top floating island bar, bold PS5-inspired focus stage, Watch Next, and corner dock", "Cinema"),
    )

  val BRAUN_DIAL =
    A2uiDocument(
      theme = A2uiTheme(backdrop = "graphite", accent = "#D94E24", bgColor = "#EAE8E2", surfaceColor = "#F7F6F2", themeMode = "light", surfaceStyle = "flat", density = "balanced", cornerRadius = 12),
      components = listOf(
        A2uiComponent("root", "Row", mapOf("padding" to j(40), "gap" to j(28), "gravity" to j("center_vertical"), "children" to list("leftPane", "rule", "rightPane"))),
        A2uiComponent("leftPane", "Column", mapOf("weight" to j(0.46f), "gap" to j(16), "children" to list("sp1", "heroClock", "sp2", "qa"))),
        A2uiComponent("sp1", "Spacer", mapOf("weight" to j(1f))),
        A2uiComponent("heroClock", "ClockHero", mapOf("variant" to j("analog"), "size" to j("lg"), "align" to j("start"), "showDate" to j(true))),
        A2uiComponent("sp2", "Spacer", mapOf("weight" to j(1f))),
        A2uiComponent("qa", "QuickActions", mapOf("pillStyle" to j("bare"), "pills" to PILLS)),
        A2uiComponent("rule", "Divider", mapOf("orientation" to j("vertical"))),
        A2uiComponent("rightPane", "Column", mapOf("weight" to j(0.54f), "children" to list("apps"))),
        A2uiComponent("apps", "AppGrid", mapOf("weight" to j(1f), "mode" to j("list"), "columns" to j(1), "maxVisible" to j(6), "labels" to j("always"))),
      ),
      dataModel = data("Braun Dial", "Dieter Rams stone-gray matte, precision analog dial, hairline rule, and text list", "Light"),
    )

  val MUBI_CINEMA =
    A2uiDocument(
      theme = A2uiTheme(backdrop = "minimal", accent = "#E5E7EB", bgColor = "#0A0B0E", surfaceStyle = "flat", density = "balanced", cornerRadius = 12),
      components = listOf(
        A2uiComponent("root", "Column", mapOf("padding" to j(36), "gap" to j(16), "children" to list("top", "apps"))),
        A2uiComponent("top", "StatusBar", mapOf("showClock" to j(true), "showGreeting" to j(false), "showDate" to j(true), "pillStyle" to j("bare"), "pills" to PILLS)),
        A2uiComponent("apps", "AppGrid", mapOf("weight" to j(1f), "mode" to j("banner"), "columns" to j(3), "tileStyle" to j("banner"), "shape" to j("rounded"), "labels" to j("focus"), "focusStyle" to j("elevate"))),
      ),
      dataModel = data("MUBI Cinema", "Distraction-free theater canvas showcasing crisp 16:9 artwork posters", "Cinema"),
    )

  val RIGHT_RAIL =
    A2uiDocument(
      theme = A2uiTheme(backdrop = "forest", accent = "#A0E27E", bgColor = "#062817", surfaceStyle = "glass", density = "balanced", cornerRadius = 24),
      components = listOf(
        A2uiComponent("root", "Row", mapOf("padding" to j(36), "gap" to j(32), "children" to list("stage", "rail"))),
        A2uiComponent("stage", "Column", mapOf("weight" to j(1f), "gap" to j(12), "children" to list("top", "spacer", "bottomRow"))),
        A2uiComponent("top", "StatusBar", mapOf("showClock" to j(false), "showGreeting" to j(false), "showDate" to j(false), "pillStyle" to j("bare"), "pills" to PILLS)),
        A2uiComponent("spacer", "Spacer", mapOf("weight" to j(1f))),
        A2uiComponent("bottomRow", "Row", mapOf("gap" to j(28), "gravity" to j("bottom"), "children" to list("heroClock", "spotlight"))),
        A2uiComponent("heroClock", "ClockHero", mapOf("variant" to j("stacked"), "size" to j("lg"), "align" to j("start"), "showDate" to j(true))),
        A2uiComponent("spotlight", "FocusSpotlight", mapOf("weight" to j(1f), "variant" to j("corner"), "align" to j("start"), "showHint" to j(false))),
        A2uiComponent("rail", "AppGrid", mapOf("mode" to j("vrail"), "columns" to j(1), "maxVisible" to j(5), "tileStyle" to j("glass"), "shape" to j("squircle"), "labels" to j("off"), "focusStyle" to j("ring"), "dockStyle" to j("pill"))),
      ),
      dataModel = data("Right Edge Rail", "Far-right vertical frosted rail paired with stacked clock on calm spruce", "Spatial"),
    )
}

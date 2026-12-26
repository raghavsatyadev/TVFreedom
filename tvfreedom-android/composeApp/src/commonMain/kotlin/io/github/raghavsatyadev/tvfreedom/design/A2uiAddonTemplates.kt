package io.github.raghavsatyadev.tvfreedom.design

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Tasteful seasonal & festive A2UI v1.0 editions (2 restrained designs, zero kitsch clutter). */
object A2uiAddonTemplates {

  private fun j(v: String) = JsonPrimitive(v)

  private fun j(v: Int) = JsonPrimitive(v)

  private fun j(v: Float) = JsonPrimitive(v)

  private fun j(v: Boolean) = JsonPrimitive(v)

  private fun list(vararg s: String) = JsonArray(s.map { JsonPrimitive(it) })

  private val PILLS = list("inputs", "wifi", "settings")

  private fun data(
    title: String,
    tagline: String,
    badge: String,
    customLabel: String,
  ): Map<String, JsonElement> =
    mapOf(
      "title" to j(title),
      "tagline" to j(tagline),
      "badge" to j(badge),
      "customLabel" to j(customLabel),
      "sections" to buildJsonObject { put("showNowPlaying", true) },
    )

  /**
   * 1. Diwali Evening: Deep ultraviolet with a warm candlelit marigold glow and centered scalloped
   *    dock.
   */
  val DIWALI_EVENING =
    A2uiDocument(
      theme =
        A2uiTheme(
          backdrop = "ultraviolet",
          accent = "#F0A83C",
          bgColor = "#1B076A",
          surfaceStyle = "glass",
          density = "airy",
          cornerRadius = 24,
        ),
      components =
        listOf(
          A2uiComponent(
            "root",
            "Column",
            mapOf(
              "padding" to j(40),
              "gap" to j(12),
              "children" to list("top", "heroClock", "spacer", "apps"),
            ),
          ),
          A2uiComponent(
            "top",
            "StatusBar",
            mapOf(
              "showClock" to j(false),
              "showGreeting" to j(true),
              "showDate" to j(false),
              "pillStyle" to j("bare"),
              "pills" to PILLS,
            ),
          ),
          A2uiComponent(
            "heroClock",
            "ClockHero",
            mapOf(
              "variant" to j("editorial"),
              "size" to j("lg"),
              "align" to j("center"),
              "showDate" to j(true),
            ),
          ),
          A2uiComponent("spacer", "Spacer", mapOf("weight" to j(1f))),
          A2uiComponent(
            "apps",
            "AppGrid",
            mapOf(
              "mode" to j("dock"),
              "columns" to j(5),
              "maxVisible" to j(5),
              "tileStyle" to j("glass"),
              "shape" to j("flower"),
              "labels" to j("focus"),
              "focusStyle" to j("ring"),
              "dockStyle" to j("pill"),
              "dockAlign" to j("center"),
            ),
          ),
        ),
      dataModel =
        data(
          "Diwali Evening",
          "Candlelit marigold glow over deep ultraviolet with scalloped gold-ring dock",
          "Festive",
          "Happy Diwali",
        ),
    )

  /**
   * 2. Winter Hearth: Deep Nordic spruce, muted crimson-berry accent, watch dial left, far-right
   *    vertical rail.
   */
  val WINTER_HEARTH =
    A2uiDocument(
      theme =
        A2uiTheme(
          backdrop = "minimal",
          accent = "#D9535A",
          bgColor = "#0C1513",
          surfaceStyle = "glass",
          density = "balanced",
          cornerRadius = 24,
        ),
      components =
        listOf(
          A2uiComponent(
            "root",
            "Row",
            mapOf("padding" to j(38), "gap" to j(30), "children" to list("stage", "rail")),
          ),
          A2uiComponent(
            "stage",
            "Column",
            mapOf(
              "weight" to j(1f),
              "gap" to j(12),
              "children" to list("top", "sp1", "heroClock", "sp2", "spotlight"),
            ),
          ),
          A2uiComponent(
            "top",
            "StatusBar",
            mapOf(
              "showClock" to j(false),
              "showGreeting" to j(true),
              "showDate" to j(false),
              "pillStyle" to j("bare"),
              "pills" to PILLS,
            ),
          ),
          A2uiComponent("sp1", "Spacer", mapOf("weight" to j(0.7f))),
          A2uiComponent(
            "heroClock",
            "ClockHero",
            mapOf(
              "variant" to j("analog"),
              "size" to j("lg"),
              "align" to j("start"),
              "showDate" to j(true),
            ),
          ),
          A2uiComponent("sp2", "Spacer", mapOf("weight" to j(1f))),
          A2uiComponent(
            "spotlight",
            "FocusSpotlight",
            mapOf("variant" to j("corner"), "showHint" to j(false)),
          ),
          A2uiComponent(
            "rail",
            "AppGrid",
            mapOf(
              "mode" to j("vrail"),
              "columns" to j(1),
              "maxVisible" to j(5),
              "tileStyle" to j("glass"),
              "shape" to j("circle"),
              "labels" to j("off"),
              "focusStyle" to j("ring"),
              "dockStyle" to j("pill"),
            ),
          ),
        ),
      dataModel =
        data(
          "Winter Hearth",
          "Deep spruce canvas, analog watch dial, and far-right circular glass rail",
          "Festive",
          "Season's Greetings",
        ),
    )

  val ALL: List<A2uiDocument> =
    listOf(
      DIWALI_EVENING,
      WINTER_HEARTH,
    )
}

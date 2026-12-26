package io.github.raghavsatyadev.tvfreedom.design

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Curated live-atmosphere, wall, and OLED specialty A2UI v1.0 templates (6 distinct architectures):
 * Corner-to-corner asymmetric Sunset, Deep Sea List, Emerald M3E Canopy, Pure OLED Text List, Crisp
 * 5-Column Gallery Wall, and Terracotta Dusk Cinema Banners.
 */
object A2uiShowcaseTemplates {

  private fun j(v: String) = JsonPrimitive(v)

  private fun j(v: Int) = JsonPrimitive(v)

  private fun j(v: Float) = JsonPrimitive(v)

  private fun j(v: Boolean) = JsonPrimitive(v)

  private fun list(vararg s: String) = JsonArray(s.map { JsonPrimitive(it) })

  private val PILLS = list("inputs", "wifi", "settings")

  private fun data(title: String, tagline: String, badge: String): Map<String, JsonElement> =
    mapOf(
      "title" to j(title),
      "tagline" to j(tagline),
      "badge" to j(badge),
      "customLabel" to j(""),
      "sections" to buildJsonObject { put("showNowPlaying", true) },
    )

  /**
   * 1. Sunset Corner: Corner-to-corner asymmetric balance — vast twilight sky, clock bottom-left,
   *    compact dock bottom-right.
   */
  val SUNSET_CORNER =
    A2uiDocument(
      theme =
        A2uiTheme(
          backdrop = "sunset",
          accent = "#F6AF57",
          bgColor = "#150128",
          surfaceStyle = "glass",
          density = "airy",
          cornerRadius = 24,
        ),
      components =
        listOf(
          A2uiComponent(
            "root",
            "Column",
            mapOf("padding" to j(40), "gap" to j(12), "children" to list("top", "spacer", "footer")),
          ),
          A2uiComponent(
            "top",
            "StatusBar",
            mapOf(
              "showClock" to j(false),
              "showGreeting" to j(false),
              "showDate" to j(false),
              "pillStyle" to j("bare"),
              "pills" to PILLS,
            ),
          ),
          A2uiComponent("spacer", "Spacer", mapOf("weight" to j(1f))),
          A2uiComponent(
            "footer",
            "Row",
            mapOf("gap" to j(24), "gravity" to j("bottom"), "children" to list("heroClock", "apps")),
          ),
          A2uiComponent(
            "heroClock",
            "ClockHero",
            mapOf(
              "weight" to j(0.38f),
              "variant" to j("editorial"),
              "size" to j("lg"),
              "align" to j("start"),
              "showDate" to j(true),
            ),
          ),
          A2uiComponent(
            "apps",
            "AppGrid",
            mapOf(
              "weight" to j(0.62f),
              "mode" to j("dock"),
              "columns" to j(4),
              "maxVisible" to j(4),
              "tileStyle" to j("glass"),
              "shape" to j("squircle"),
              "labels" to j("focus"),
              "focusStyle" to j("glow"),
              "dockStyle" to j("pill"),
              "dockAlign" to j("end"),
            ),
          ),
        ),
      dataModel =
        data(
          "Sunset Corner",
          "Vast open twilight sky with clock bottom-left and compact pill dock bottom-right",
          "Live",
        ),
    )

  /**
   * 2. Abyssal Ocean: Calm deep-sea live aurora, analog dial anchored bottom-left, typographic app
   *    list on right.
   */
  val ABYSSAL_LIST =
    A2uiDocument(
      theme =
        A2uiTheme(
          backdrop = "ocean",
          accent = "#87D3F2",
          bgColor = "#0B203B",
          surfaceStyle = "glass",
          density = "balanced",
          cornerRadius = 22,
        ),
      components =
        listOf(
          A2uiComponent(
            "root",
            "Row",
            mapOf(
              "padding" to j(40),
              "gap" to j(32),
              "gravity" to j("center_vertical"),
              "children" to list("leftCol", "apps"),
            ),
          ),
          A2uiComponent(
            "leftCol",
            "Column",
            mapOf(
              "weight" to j(0.50f),
              "gap" to j(12),
              "children" to list("qa", "spacer", "heroClock"),
            ),
          ),
          A2uiComponent("qa", "QuickActions", mapOf("pillStyle" to j("bare"), "pills" to PILLS)),
          A2uiComponent("spacer", "Spacer", mapOf("weight" to j(1f))),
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
          A2uiComponent(
            "apps",
            "AppGrid",
            mapOf(
              "weight" to j(0.50f),
              "mode" to j("list"),
              "columns" to j(1),
              "maxVisible" to j(6),
              "labels" to j("always"),
            ),
          ),
        ),
      dataModel =
        data(
          "Abyssal Ocean",
          "Live deep-sea horizon with analog watch left and clean vertical app list right",
          "List",
        ),
    )

  /**
   * 3. Emerald Canopy: Calm pine live aurora, top Dynamic Island bar, centered clock, scalloped M3E
   *    flower dock.
   */
  val CANOPY_FLOWERS =
    A2uiDocument(
      theme =
        A2uiTheme(
          backdrop = "forest",
          accent = "#D8FB95",
          bgColor = "#062817",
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
              "padding" to j(38),
              "gap" to j(12),
              "children" to list("top", "sp1", "heroClock", "sp2", "apps"),
            ),
          ),
          A2uiComponent(
            "top",
            "StatusBar",
            mapOf(
              "showClock" to j(false),
              "showGreeting" to j(false),
              "showDate" to j(false),
              "pillStyle" to j("island"),
              "pills" to PILLS,
            ),
          ),
          A2uiComponent("sp1", "Spacer", mapOf("weight" to j(0.5f))),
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
          A2uiComponent("sp2", "Spacer", mapOf("weight" to j(1f))),
          A2uiComponent(
            "apps",
            "AppGrid",
            mapOf(
              "mode" to j("dock"),
              "columns" to j(5),
              "maxVisible" to j(5),
              "tileStyle" to j("tinted"),
              "shape" to j("flower"),
              "labels" to j("focus"),
              "focusStyle" to j("ring"),
              "dockStyle" to j("none"),
              "dockAlign" to j("center"),
            ),
          ),
        ),
      dataModel =
        data(
          "Emerald Canopy",
          "Live forest twilight, top island bar, and bandless M3E scalloped flower tiles",
          "Live",
        ),
    )

  /**
   * 4. Obsidian List: Pure #000000 OLED text-only minimalist — vertical list left, flip clock
   *    center, vertical bare icons far-right.
   */
  val OBSIDIAN_LIST =
    A2uiDocument(
      theme =
        A2uiTheme(
          backdrop = "oled",
          accent = "#94A3B8",
          trueBlack = true,
          surfaceStyle = "flat",
          density = "balanced",
          cornerRadius = 14,
        ),
      components =
        listOf(
          A2uiComponent(
            "root",
            "Row",
            mapOf(
              "padding" to j(40),
              "gap" to j(28),
              "gravity" to j("center_vertical"),
              "children" to list("apps", "clockCol", "qa"),
            ),
          ),
          A2uiComponent(
            "apps",
            "AppGrid",
            mapOf(
              "weight" to j(0.46f),
              "mode" to j("list"),
              "columns" to j(1),
              "maxVisible" to j(6),
              "labels" to j("always"),
            ),
          ),
          A2uiComponent(
            "clockCol",
            "Column",
            mapOf(
              "weight" to j(0.54f),
              "gravity" to j("center_horizontal"),
              "children" to list("sp1", "heroClock", "sp2"),
            ),
          ),
          A2uiComponent("sp1", "Spacer", mapOf("weight" to j(1f))),
          A2uiComponent(
            "heroClock",
            "ClockHero",
            mapOf(
              "variant" to j("splitflap"),
              "size" to j("md"),
              "align" to j("center"),
              "showDate" to j(true),
            ),
          ),
          A2uiComponent("sp2", "Spacer", mapOf("weight" to j(1f))),
          A2uiComponent(
            "qa",
            "QuickActions",
            mapOf("pillStyle" to j("bare"), "orientation" to j("vertical"), "pills" to PILLS),
          ),
        ),
      dataModel =
        data(
          "Obsidian List",
          "Pure OLED black text list with centered split-flap clock and vertical edge icons",
          "OLED",
        ),
    )

  /**
   * 5. Gallery Wall: Every app at once in a crisp zero-cutoff 5-column wall beneath a compact top
   *    island bar.
   */
  val GALLERY_WALL =
    A2uiDocument(
      theme =
        A2uiTheme(
          backdrop = "mesh",
          accent = "#5BB5A2",
          bgColor = "#0C1216",
          surfaceStyle = "glass",
          density = "balanced",
          cornerRadius = 20,
        ),
      components =
        listOf(
          A2uiComponent(
            "root",
            "Column",
            mapOf("padding" to j(34), "gap" to j(14), "children" to list("top", "apps")),
          ),
          A2uiComponent(
            "top",
            "StatusBar",
            mapOf(
              "showClock" to j(true),
              "showGreeting" to j(false),
              "showDate" to j(true),
              "pillStyle" to j("island"),
              "pills" to PILLS,
            ),
          ),
          A2uiComponent(
            "apps",
            "AppGrid",
            mapOf(
              "weight" to j(1f),
              "mode" to j("wall"),
              "columns" to j(5),
              "tileStyle" to j("color"),
              "shape" to j("squircle"),
              "labels" to j("always"),
              "focusStyle" to j("glow"),
            ),
          ),
        ),
      dataModel =
        data(
          "Gallery Wall",
          "Balanced 5-column full app wall beneath a floating top island bar",
          "Cinema",
        ),
    )

  /**
   * 6. Amber Lounge: Terracotta dusk theater with editorial clock top-left and crisp 4-column
   *    cinema banners.
   */
  val AMBER_LOUNGE =
    A2uiDocument(
      theme =
        A2uiTheme(
          backdrop = "terracotta",
          accent = "#EBAE39",
          bgColor = "#130B3C",
          surfaceStyle = "glass",
          density = "balanced",
          cornerRadius = 14,
        ),
      components =
        listOf(
          A2uiComponent(
            "root",
            "Column",
            mapOf(
              "padding" to j(36),
              "gap" to j(14),
              "children" to list("top", "heroClock", "apps"),
            ),
          ),
          A2uiComponent(
            "top",
            "StatusBar",
            mapOf(
              "showClock" to j(false),
              "showGreeting" to j(false),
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
              "size" to j("sm"),
              "align" to j("start"),
              "showDate" to j(true),
            ),
          ),
          A2uiComponent(
            "apps",
            "AppGrid",
            mapOf(
              "weight" to j(1f),
              "mode" to j("banner"),
              "columns" to j(4),
              "tileStyle" to j("banner"),
              "shape" to j("rounded"),
              "labels" to j("focus"),
              "focusStyle" to j("ring"),
            ),
          ),
        ),
      dataModel =
        data(
          "Amber Lounge",
          "Warm terracotta dusk with wide 4-column cinema artwork cards",
          "Cinema",
        ),
    )

  val ALL: List<A2uiDocument> =
    listOf(
      SUNSET_CORNER,
      ABYSSAL_LIST,
      CANOPY_FLOWERS,
      OBSIDIAN_LIST,
      GALLERY_WALL,
      AMBER_LOUNGE,
    )
}

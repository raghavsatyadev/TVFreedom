package io.github.raghavsatyadev.tvfreedom.design

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Curated flagship A2UI v1.0 TV home screens (12 core archetypes + 8 showcase/editorial editions =
 * 20 iconic designs). Guided by 10-foot restraint: zero decorative badges, zero card-in-card
 * clutter, genuine spatial variety (vertical edge rails, text-first lists, corner docks, top
 * islands, daylight paper, OLED horology, cinema walls).
 */
object A2uiTemplates {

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
    label: String = "",
    nowPlaying: Boolean = true,
  ): Map<String, JsonElement> =
    mapOf(
      "title" to j(title),
      "tagline" to j(tagline),
      "badge" to j(badge),
      "customLabel" to j(label),
      "sections" to buildJsonObject { put("showNowPlaying", nowPlaying) },
    )

  /**
   * 1. Atelier Glass (Default): Calm obsidian aurora, bare top icons, editorial clock + compact
   *    centered floating pill dock.
   */
  val AURORA_GLASS =
    A2uiDocument(
      theme =
        A2uiTheme(
          backdrop = "aurora",
          accent = "",
          bgColor = "#0D0F16",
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
              "gap" to j(14),
              "children" to list("top", "spacer", "heroRow", "apps"),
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
          A2uiComponent("spacer", "Spacer", mapOf("weight" to j(1f))),
          A2uiComponent(
            "heroRow",
            "Row",
            mapOf(
              "gap" to j(24),
              "gravity" to j("bottom"),
              "children" to list("heroClock", "midSp", "spotlight"),
            ),
          ),
          A2uiComponent(
            "heroClock",
            "ClockHero",
            mapOf(
              "variant" to j("editorial"),
              "size" to j("lg"),
              "align" to j("start"),
              "showDate" to j(true),
            ),
          ),
          A2uiComponent("midSp", "Spacer", mapOf("weight" to j(1f))),
          A2uiComponent(
            "spotlight",
            "FocusSpotlight",
            mapOf("variant" to j("corner"), "align" to j("end"), "showHint" to j(false)),
          ),
          A2uiComponent(
            "apps",
            "AppGrid",
            mapOf(
              "mode" to j("dock"),
              "columns" to j(5),
              "maxVisible" to j(5),
              "tileStyle" to j("glass"),
              "shape" to j("squircle"),
              "labels" to j("focus"),
              "focusStyle" to j("glow"),
              "dockStyle" to j("pill"),
              "dockAlign" to j("center"),
            ),
          ),
        ),
      dataModel =
        data(
          "Atelier Glass",
          "Sculptural clock, open night canvas, and a compact centered floating dock",
          "Spatial",
        ),
    )

  /**
   * 2. Vision Rail: Far-left vertical frosted glass edge rail leaving 84% of the screen calm open
   *    spatial canvas.
   */
  val VISION_RAIL =
    A2uiDocument(
      theme =
        A2uiTheme(
          backdrop = "periwinkle",
          accent = "#B8DDFA",
          bgColor = "#1B1D38",
          surfaceStyle = "glass",
          density = "balanced",
          cornerRadius = 26,
        ),
      components =
        listOf(
          A2uiComponent(
            "root",
            "Row",
            mapOf("padding" to j(36), "gap" to j(32), "children" to list("rail", "stage")),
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
              "focusStyle" to j("glow"),
              "dockStyle" to j("pill"),
            ),
          ),
          A2uiComponent(
            "stage",
            "Column",
            mapOf(
              "weight" to j(1f),
              "gap" to j(12),
              "children" to list("top", "spacer", "spotlight"),
            ),
          ),
          A2uiComponent(
            "top",
            "StatusBar",
            mapOf(
              "showClock" to j(true),
              "showGreeting" to j(false),
              "showDate" to j(true),
              "pillStyle" to j("bare"),
              "pills" to PILLS,
            ),
          ),
          A2uiComponent("spacer", "Spacer", mapOf("weight" to j(1f))),
          A2uiComponent(
            "spotlight",
            "FocusSpotlight",
            mapOf("variant" to j("stage"), "align" to j("start"), "showHint" to j(true)),
          ),
        ),
      dataModel =
        data(
          "Vision Rail",
          "Vertical frosted edge rail on the left with wide open cinematic focus stage",
          "Spatial",
        ),
    )

  /**
   * 3. Monograph: Editorial text-first vertical app list (Niagara / B&O Hi-Fi style) — zero clunky
   *    icon boxes.
   */
  val MONOGRAPH =
    A2uiDocument(
      theme =
        A2uiTheme(
          backdrop = "minimal",
          accent = "#D8B982",
          bgColor = "#101012",
          surfaceStyle = "flat",
          density = "airy",
          cornerRadius = 16,
        ),
      components =
        listOf(
          A2uiComponent(
            "root",
            "Column",
            mapOf("padding" to j(42), "gap" to j(14), "children" to list("top", "body")),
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
            "body",
            "Row",
            mapOf(
              "weight" to j(1f),
              "gap" to j(36),
              "gravity" to j("center_vertical"),
              "children" to list("apps", "clockPane"),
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
            "clockPane",
            "Column",
            mapOf(
              "weight" to j(0.54f),
              "gravity" to j("end"),
              "children" to list("sp", "heroClock"),
            ),
          ),
          A2uiComponent("sp", "Spacer", mapOf("weight" to j(1f))),
          A2uiComponent(
            "heroClock",
            "ClockHero",
            mapOf(
              "variant" to j("editorial"),
              "size" to j("xl"),
              "align" to j("end"),
              "showDate" to j(true),
            ),
          ),
        ),
      dataModel =
        data(
          "Monograph",
          "Zero-box typographic vertical app list paired with sculptural ivory clock",
          "List",
        ),
    )

  /**
   * 4. Kinfolk Paper: Warm Muji/Kinfolk cream linen daylight gallery with compact bottom-left
   *    floating white dock.
   */
  val KINFOLK_PAPER =
    A2uiDocument(
      theme =
        A2uiTheme(
          backdrop = "minimal",
          accent = "#B55D3C",
          bgColor = "#F4F0E8",
          surfaceColor = "#FFFFFF",
          themeMode = "light",
          surfaceStyle = "elevated",
          density = "airy",
          cornerRadius = 24,
        ),
      components =
        listOf(
          A2uiComponent(
            "root",
            "Column",
            mapOf(
              "padding" to j(42),
              "gap" to j(12),
              "children" to list("top", "heroClock", "spacer", "apps"),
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
              "size" to j("lg"),
              "align" to j("start"),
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
              "tileStyle" to j("color"),
              "shape" to j("squircle"),
              "labels" to j("focus"),
              "focusStyle" to j("ring"),
              "dockStyle" to j("pill"),
              "dockAlign" to j("start"),
            ),
          ),
        ),
      dataModel =
        data(
          "Kinfolk Paper",
          "Warm cream linen daylight canvas with vast negative space and white corner pill",
          "Light",
        ),
    )

  /**
   * 5. Cinematic Stage: Dynamic Island top bar, giant 48sp focused-app stage, Watch Next, and sleek
   *    bottom-left dock.
   */
  val PS5_STAGE =
    A2uiDocument(
      theme =
        A2uiTheme(
          backdrop = "midnight",
          accent = "#CFE8F5",
          bgColor = "#0D1A3D",
          surfaceStyle = "glass",
          density = "balanced",
          cornerRadius = 22,
        ),
      components =
        listOf(
          A2uiComponent(
            "root",
            "Column",
            mapOf(
              "padding" to j(36),
              "gap" to j(12),
              "children" to list("top", "spacer", "spotlight", "watch", "apps"),
            ),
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
          A2uiComponent("spacer", "Spacer", mapOf("weight" to j(1f))),
          A2uiComponent(
            "spotlight",
            "FocusSpotlight",
            mapOf("variant" to j("stage"), "align" to j("start"), "showHint" to j(true)),
          ),
          A2uiComponent("watch", "ContinueWatching", mapOf("variant" to j("wide"))),
          A2uiComponent(
            "apps",
            "AppGrid",
            mapOf(
              "mode" to j("dock"),
              "columns" to j(5),
              "maxVisible" to j(5),
              "tileStyle" to j("glass"),
              "shape" to j("rounded"),
              "labels" to j("focus"),
              "focusStyle" to j("elevate"),
              "dockStyle" to j("floating"),
              "dockAlign" to j("start"),
            ),
          ),
        ),
      dataModel =
        data(
          "Cinematic Stage",
          "Top floating island bar, bold PS5-inspired focus stage, Watch Next, and corner dock",
          "Cinema",
        ),
    )

  /**
   * 6. Braun Dial: Dieter Rams warm stone-gray industrial matte, analog watch left, hairline rule,
   *    text list right.
   */
  val BRAUN_DIAL =
    A2uiDocument(
      theme =
        A2uiTheme(
          backdrop = "graphite",
          accent = "#D94E24",
          bgColor = "#EAE8E2",
          surfaceColor = "#F7F6F2",
          themeMode = "light",
          surfaceStyle = "flat",
          density = "balanced",
          cornerRadius = 12,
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
              "children" to list("leftPane", "rule", "rightPane"),
            ),
          ),
          A2uiComponent(
            "leftPane",
            "Column",
            mapOf(
              "weight" to j(0.46f),
              "gap" to j(16),
              "children" to list("sp1", "heroClock", "sp2", "qa"),
            ),
          ),
          A2uiComponent("sp1", "Spacer", mapOf("weight" to j(1f))),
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
          A2uiComponent("qa", "QuickActions", mapOf("pillStyle" to j("bare"), "pills" to PILLS)),
          A2uiComponent("rule", "Divider", mapOf("orientation" to j("vertical"))),
          A2uiComponent(
            "rightPane",
            "Column",
            mapOf("weight" to j(0.54f), "children" to list("apps")),
          ),
          A2uiComponent(
            "apps",
            "AppGrid",
            mapOf(
              "weight" to j(1f),
              "mode" to j("list"),
              "columns" to j(1),
              "maxVisible" to j(6),
              "labels" to j("always"),
            ),
          ),
        ),
      dataModel =
        data(
          "Braun Dial",
          "Dieter Rams stone-gray matte, precision analog dial, hairline rule, and text list",
          "Light",
        ),
    )

  /**
   * 7. MUBI Cinema: Pure dark theater with razor-thin header and clean 3-column 16:9 artwork
   *    posters.
   */
  val MUBI_CINEMA =
    A2uiDocument(
      theme =
        A2uiTheme(
          backdrop = "minimal",
          accent = "#E5E7EB",
          bgColor = "#0A0B0E",
          surfaceStyle = "flat",
          density = "balanced",
          cornerRadius = 12,
        ),
      components =
        listOf(
          A2uiComponent(
            "root",
            "Column",
            mapOf("padding" to j(36), "gap" to j(16), "children" to list("top", "apps")),
          ),
          A2uiComponent(
            "top",
            "StatusBar",
            mapOf(
              "showClock" to j(true),
              "showGreeting" to j(false),
              "showDate" to j(true),
              "pillStyle" to j("bare"),
              "pills" to PILLS,
            ),
          ),
          A2uiComponent(
            "apps",
            "AppGrid",
            mapOf(
              "weight" to j(1f),
              "mode" to j("banner"),
              "columns" to j(3),
              "tileStyle" to j("banner"),
              "shape" to j("rounded"),
              "labels" to j("focus"),
              "focusStyle" to j("elevate"),
            ),
          ),
        ),
      dataModel =
        data(
          "MUBI Cinema",
          "Distraction-free theater canvas showcasing crisp 16:9 artwork posters",
          "Cinema",
        ),
    )

  /**
   * 8. Right Edge Rail: Reversed spatial flow — stacked sculptural clock bottom-left, vertical rail
   *    far-right.
   */
  val RIGHT_RAIL =
    A2uiDocument(
      theme =
        A2uiTheme(
          backdrop = "forest",
          accent = "#A0E27E",
          bgColor = "#062817",
          surfaceStyle = "glass",
          density = "balanced",
          cornerRadius = 24,
        ),
      components =
        listOf(
          A2uiComponent(
            "root",
            "Row",
            mapOf("padding" to j(36), "gap" to j(32), "children" to list("stage", "rail")),
          ),
          A2uiComponent(
            "stage",
            "Column",
            mapOf(
              "weight" to j(1f),
              "gap" to j(12),
              "children" to list("top", "spacer", "bottomRow"),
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
          A2uiComponent("spacer", "Spacer", mapOf("weight" to j(1f))),
          A2uiComponent(
            "bottomRow",
            "Row",
            mapOf(
              "gap" to j(28),
              "gravity" to j("bottom"),
              "children" to list("heroClock", "spotlight"),
            ),
          ),
          A2uiComponent(
            "heroClock",
            "ClockHero",
            mapOf(
              "variant" to j("stacked"),
              "size" to j("lg"),
              "align" to j("start"),
              "showDate" to j(true),
            ),
          ),
          A2uiComponent(
            "spotlight",
            "FocusSpotlight",
            mapOf(
              "weight" to j(1f),
              "variant" to j("corner"),
              "align" to j("start"),
              "showHint" to j(false),
            ),
          ),
          A2uiComponent(
            "rail",
            "AppGrid",
            mapOf(
              "mode" to j("vrail"),
              "columns" to j(1),
              "maxVisible" to j(5),
              "tileStyle" to j("glass"),
              "shape" to j("squircle"),
              "labels" to j("off"),
              "focusStyle" to j("ring"),
              "dockStyle" to j("pill"),
            ),
          ),
        ),
      dataModel =
        data(
          "Right Edge Rail",
          "Far-right vertical frosted rail paired with stacked clock on calm spruce",
          "Spatial",
        ),
    )

  /**
   * 9. Departure Board: Inverted top-center floating pill dock above a centered mechanical
   *    split-flap clock.
   */
  val TOKYO_SPLITFLAP =
    A2uiDocument(
      theme =
        A2uiTheme(
          backdrop = "halo",
          accent = "#E8B05C",
          bgColor = "#111319",
          surfaceStyle = "glass",
          density = "balanced",
          cornerRadius = 22,
        ),
      components =
        listOf(
          A2uiComponent(
            "root",
            "Column",
            mapOf(
              "padding" to j(36),
              "gap" to j(14),
              "children" to list("top", "apps", "line", "sp1", "heroClock", "sp2", "spotlight"),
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
            "apps",
            "AppGrid",
            mapOf(
              "mode" to j("dock"),
              "columns" to j(5),
              "maxVisible" to j(5),
              "tileStyle" to j("glass"),
              "shape" to j("rounded"),
              "labels" to j("focus"),
              "focusStyle" to j("ring"),
              "dockStyle" to j("pill"),
              "dockAlign" to j("center"),
            ),
          ),
          A2uiComponent("line", "Divider", mapOf("orientation" to j("horizontal"))),
          A2uiComponent("sp1", "Spacer", mapOf("weight" to j(0.7f))),
          A2uiComponent(
            "heroClock",
            "ClockHero",
            mapOf(
              "variant" to j("splitflap"),
              "size" to j("lg"),
              "align" to j("center"),
              "showDate" to j(true),
            ),
          ),
          A2uiComponent("sp2", "Spacer", mapOf("weight" to j(1f))),
          A2uiComponent(
            "spotlight",
            "FocusSpotlight",
            mapOf("variant" to j("ticker"), "align" to j("center"), "showHint" to j(false)),
          ),
        ),
      dataModel =
        data(
          "Departure Board",
          "Compact top-center dock above a centered mechanical split-flap timepiece",
          "Spatial",
        ),
    )

  /**
   * 10. Nordic Studio: Two-tone Scandinavian daylight bicolor plane — stacked clock left, clean
   *     3-col wall right.
   */
  val NORDIC_STUDIO =
    A2uiDocument(
      theme =
        A2uiTheme(
          backdrop = "bicolor",
          accent = "#2C58B8",
          bgColor = "#F1F4F8",
          surfaceColor = "#FFFFFF",
          themeMode = "light",
          surfaceStyle = "flat",
          density = "balanced",
          cornerRadius = 18,
        ),
      components =
        listOf(
          A2uiComponent(
            "root",
            "Row",
            mapOf("padding" to j(36), "gap" to j(30), "children" to list("leftCol", "rightCol")),
          ),
          A2uiComponent(
            "leftCol",
            "Column",
            mapOf(
              "weight" to j(0.35f),
              "gap" to j(12),
              "children" to list("heroClock", "spacer", "qa"),
            ),
          ),
          A2uiComponent(
            "heroClock",
            "ClockHero",
            mapOf(
              "variant" to j("stacked"),
              "size" to j("lg"),
              "align" to j("start"),
              "showDate" to j(true),
            ),
          ),
          A2uiComponent("spacer", "Spacer", mapOf("weight" to j(1f))),
          A2uiComponent("qa", "QuickActions", mapOf("pillStyle" to j("bare"), "pills" to PILLS)),
          A2uiComponent(
            "rightCol",
            "Column",
            mapOf("weight" to j(0.65f), "gap" to j(12), "children" to list("spotlight", "apps")),
          ),
          A2uiComponent(
            "spotlight",
            "FocusSpotlight",
            mapOf("variant" to j("corner"), "showHint" to j(false)),
          ),
          A2uiComponent(
            "apps",
            "AppGrid",
            mapOf(
              "weight" to j(1f),
              "mode" to j("wall"),
              "columns" to j(3),
              "tileStyle" to j("color"),
              "shape" to j("squircle"),
              "labels" to j("always"),
              "focusStyle" to j("ring"),
            ),
          ),
        ),
      dataModel =
        data(
          "Nordic Studio",
          "Calm two-tone daylight architecture with stacked typography and airy app wall",
          "Light",
        ),
    )

  /**
   * 11. Onyx Horology: Pure #000000 OLED canvas, oversized analog watch dial, bandless centered
   *     circular rail.
   */
  val HOROLOGY_OLED =
    A2uiDocument(
      theme =
        A2uiTheme(
          backdrop = "oled",
          accent = "#E5C687",
          trueBlack = true,
          surfaceStyle = "outline",
          density = "airy",
          cornerRadius = 26,
        ),
      components =
        listOf(
          A2uiComponent(
            "root",
            "Column",
            mapOf(
              "padding" to j(40),
              "gap" to j(12),
              "children" to list("top", "sp1", "watchClock", "sp2", "apps"),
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
          A2uiComponent("sp1", "Spacer", mapOf("weight" to j(0.6f))),
          A2uiComponent(
            "watchClock",
            "ClockHero",
            mapOf(
              "variant" to j("analog"),
              "size" to j("xl"),
              "align" to j("center"),
              "showDate" to j(true),
            ),
          ),
          A2uiComponent("sp2", "Spacer", mapOf("weight" to j(1f))),
          A2uiComponent(
            "apps",
            "AppGrid",
            mapOf(
              "mode" to j("rail"),
              "columns" to j(5),
              "maxVisible" to j(5),
              "tileStyle" to j("color"),
              "shape" to j("circle"),
              "labels" to j("focus"),
              "focusStyle" to j("ring"),
              "dockStyle" to j("none"),
              "dockAlign" to j("center"),
            ),
          ),
        ),
      dataModel =
        data(
          "Onyx Horology",
          "Pure black OLED canvas, centered champagne watch dial, and bandless circular rail",
          "OLED",
        ),
    )

  /**
   * 12. Drafting Board: Teenage Engineering inspired off-white technical grid, flip clock top-left,
   *     sharp corner dock bottom-right.
   */
  val DRAFTING_BOARD =
    A2uiDocument(
      theme =
        A2uiTheme(
          backdrop = "grid",
          accent = "#E03E2D",
          bgColor = "#F3F2EE",
          surfaceColor = "#FFFFFF",
          themeMode = "light",
          surfaceStyle = "outline",
          density = "balanced",
          cornerRadius = 8,
        ),
      components =
        listOf(
          A2uiComponent(
            "root",
            "Column",
            mapOf(
              "padding" to j(38),
              "gap" to j(12),
              "children" to list("top", "heroClock", "spacer", "apps"),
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
              "variant" to j("splitflap"),
              "size" to j("md"),
              "align" to j("start"),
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
              "tileStyle" to j("color"),
              "shape" to j("sharp"),
              "labels" to j("focus"),
              "focusStyle" to j("ring"),
              "dockStyle" to j("floating"),
              "dockAlign" to j("end"),
            ),
          ),
        ),
      dataModel =
        data(
          "Drafting Board",
          "Off-white millimeter grid, flip clock top-left, sharp vermilion dock bottom-right",
          "Light",
        ),
    )

  val CORE: List<A2uiDocument> =
    listOf(
      AURORA_GLASS,
      VISION_RAIL,
      MONOGRAPH,
      KINFOLK_PAPER,
      PS5_STAGE,
      BRAUN_DIAL,
      MUBI_CINEMA,
      RIGHT_RAIL,
      TOKYO_SPLITFLAP,
      NORDIC_STUDIO,
      HOROLOGY_OLED,
      DRAFTING_BOARD,
    )

  val ALL: List<A2uiDocument> = CORE + A2uiShowcaseTemplates.ALL + A2uiAddonTemplates.ALL

  /** Composition presets offered in the interactive A2UI Studio customizer. */
  val COMPOSITIONS: List<Pair<String, A2uiDocument>> =
    listOf(
      "Floating Island" to AURORA_GLASS,
      "Left Edge Rail" to VISION_RAIL,
      "Right Edge Rail" to RIGHT_RAIL,
      "Editorial List" to MONOGRAPH,
      "Braun Split List" to BRAUN_DIAL,
      "Cinematic Stage" to PS5_STAGE,
      "Top Dock Flip" to TOKYO_SPLITFLAP,
      "Poster Wall" to MUBI_CINEMA,
      "Nordic Split" to NORDIC_STUDIO,
      "OLED Horology" to HOROLOGY_OLED,
    )

  /** Convert a legacy 8-field [TvLook] into a clean modern A2UI v1.0 document. */
  fun fromLegacyLook(look: TvLook): A2uiDocument {
    val base =
      when {
        look.layout == "banner" -> MUBI_CINEMA
        look.layout == "wall" -> A2uiShowcaseTemplates.GALLERY_WALL
        look.clock == "analog" -> HOROLOGY_OLED
        look.clock == "big" -> TOKYO_SPLITFLAP
        else -> AURORA_GLASS
      }
    val backdrop =
      when {
        look.trueBlack -> "oled"
        look.background == "glow" -> "horizon"
        look.background == "plain" -> "minimal"
        else -> base.theme.backdrop
      }
    val shape =
      when (look.shape) {
        "circle" -> "circle"
        "square" -> "squircle"
        "flower" -> "flower"
        else -> "squircle"
      }
    val labels =
      when (look.names) {
        "focus" -> "focus"
        "off" -> "off"
        else -> "always"
      }
    var doc =
      base.copy(
        theme =
          base.theme.copy(backdrop = backdrop, accent = look.accent, trueBlack = look.trueBlack)
      )
    doc =
      A2uiEditor.updateFirst(doc, "AppGrid") {
        var c = withStr("shape", shape).withStr("labels", labels)
        if (look.columns != null) c = c.withInt("columns", look.columns)
        c
      }
    return doc
  }
}

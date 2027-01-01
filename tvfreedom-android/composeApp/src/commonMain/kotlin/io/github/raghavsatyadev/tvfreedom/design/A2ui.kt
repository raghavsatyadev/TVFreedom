package io.github.raghavsatyadev.tvfreedom.design

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put

/** Theme settings inside A2UI v1.0 `createSurface.theme`. */
data class A2uiTheme(
  val backdrop: String =
    "aurora", // aurora | spotlight | mesh | horizon | cinema | minimal | oled | wallpaper
  val accent: String = "", // "" dynamic (focused app or wallpaper) or #RRGGBB
  val trueBlack: Boolean = false,
  val surfaceStyle: String = "glass", // glass | elevated | outline | flat
  val density: String = "balanced", // airy | balanced | compact
  val fontScale: Float = 1.0f, // 0.85..1.20
  val cornerRadius: Int = 22, // 8..32
  val bgColor: String = "", // "" auto or #RRGGBB custom background / scrim tint
  val surfaceColor: String = "", // "" auto or #RRGGBB custom dock / card / pill surface
  val textColor: String = "", // "" auto WCAG-safe ink or #RRGGBB custom primary text/icon color
  val secondaryTextColor: String = "", // "" auto 72% textColor or #RRGGBB custom muted text color
  val themeMode: String = "auto", // auto | dark | light
  val wallpaperMode: String = "none", // none | custom
  val wallpaperDim: Int = 32, // 0..80 (% readability scrim over wallpaper)
  val wallpaperPalette: Boolean = true, // auto-extract palette & light/dark contrast from wallpaper
)

/** One flat component node inside A2UI v1.0 `updateComponents.components`. */
data class A2uiComponent(
  val id: String,
  val component: String,
  val props: Map<String, JsonElement> = emptyMap(),
) {
  fun str(key: String, def: String = ""): String =
    (props[key] as? JsonPrimitive)?.takeIf { it.isString }?.content?.trim() ?: def

  fun int(key: String, def: Int): Int = (props[key] as? JsonPrimitive)?.intOrNull ?: def

  fun float(key: String, def: Float): Float =
    (props[key] as? JsonPrimitive)?.doubleOrNull?.toFloat() ?: def

  fun bool(key: String, def: Boolean): Boolean =
    (props[key] as? JsonPrimitive)?.booleanOrNull ?: def

  fun strList(key: String): List<String> =
    (props[key] as? JsonArray)
      ?.mapNotNull { (it as? JsonPrimitive)?.content?.trim()?.takeIf(String::isNotEmpty) }
      .orEmpty()

  fun withProp(key: String, value: JsonElement): A2uiComponent =
    copy(props = props + (key to value))

  fun withStr(key: String, value: String): A2uiComponent = withProp(key, JsonPrimitive(value))

  fun withInt(key: String, value: Int): A2uiComponent = withProp(key, JsonPrimitive(value))

  fun withFloat(key: String, value: Float): A2uiComponent = withProp(key, JsonPrimitive(value))

  fun withBool(key: String, value: Boolean): A2uiComponent = withProp(key, JsonPrimitive(value))

  fun withList(key: String, values: List<String>): A2uiComponent =
    withProp(key, JsonArray(values.map { JsonPrimitive(it) }))
}

/** Complete A2UI v1.0 TV home screen surface document. */
data class A2uiDocument(
  val version: String = "1.0",
  val surfaceId: String = "tv-home",
  val catalogId: String = A2uiCatalog.CATALOG_V1,
  val theme: A2uiTheme = A2uiTheme(),
  val rootId: String = "root",
  val components: List<A2uiComponent> = emptyList(),
  val dataModel: Map<String, JsonElement> = emptyMap(),
) {
  fun node(id: String): A2uiComponent? = components.firstOrNull { it.id == id }

  fun firstOf(type: String): A2uiComponent? = components.firstOrNull { it.component == type }

  fun dataStr(key: String, def: String = ""): String =
    (dataModel[key] as? JsonPrimitive)?.takeIf { it.isString }?.content ?: def

  fun showNowPlaying(): Boolean {
    val sections = dataModel["sections"] as? JsonObject ?: return true
    return (sections["showNowPlaying"] as? JsonPrimitive)?.booleanOrNull ?: true
  }

  /** Project to a legacy [TvLook] summary so older launchers & ConfigReceiver stay synchronized. */
  fun toLegacyLook(): TvLook {
    val grid = firstOf("AppGrid")
    val clockHero = firstOf("ClockHero")
    val cols = grid?.int("columns", 5)?.coerceIn(3, 6)
    val shape =
      when (grid?.str("shape", "squircle")) {
        "circle",
        "pill" -> "circle"
        "flower" -> "flower"
        "squircle",
        "rounded",
        "sharp" -> "square"
        else -> ""
      }
    val names =
      when (grid?.str("labels", "always")) {
        "focus" -> "focus"
        "off" -> "off"
        else -> ""
      }
    val layout =
      when (grid?.str("mode", "dock")) {
        "wall" -> "wall"
        "banner" -> "banner"
        else -> ""
      }
    val clock =
      when (clockHero?.str("variant", "")) {
        "analog" -> "analog"
        "editorial",
        "stacked",
        "splitflap" -> "big"
        else -> ""
      }
    val bg =
      when (theme.backdrop) {
        "horizon",
        "spotlight",
        "mesh",
        "sunset",
        "ocean",
        "forest",
        "aurora_live",
        "bicolor",
        "halo",
        "midnight",
        "terracotta",
        "ultraviolet",
        "periwinkle" -> "glow"
        "minimal",
        "oled",
        "cinema",
        "graphite",
        "grid" -> "plain"
        else -> ""
      }
    return TvLook(cols, theme.trueBlack, shape, names, theme.accent, layout, clock, bg)
  }
}

/** Allowlisted TVFreedom A2UI v1.0 catalog vocabulary and safe bounds. */
object A2uiCatalog {
  const val CATALOG_V1 = "https://tvfreedom.dev/catalogs/tv-home/v1"
  val COMPONENTS =
    setOf(
      "Column",
      "Row",
      "Card",
      "Spacer",
      "StatusBar",
      "ClockHero",
      "FocusSpotlight",
      "ContinueWatching",
      "NowPlaying",
      "AppGrid",
      "Text",
      "Badge",
      "Divider",
      "QuickActions",
    )
  val BACKDROPS =
    listOf(
      "aurora",
      "aurora_live",
      "spotlight",
      "mesh",
      "horizon",
      "cinema",
      "sunset",
      "ocean",
      "forest",
      "graphite",
      "grid",
      "bicolor",
      "halo",
      "midnight",
      "terracotta",
      "ultraviolet",
      "periwinkle",
      "minimal",
      "oled",
      "wallpaper",
    )
  val THEME_MODES = listOf("auto", "dark", "light")
  val SURFACES = listOf("glass", "elevated", "outline", "flat")
  val DENSITIES = listOf("airy", "balanced", "compact")
  val GRID_MODES = listOf("dock", "wall", "banner", "rail", "vrail", "list")
  val TILE_STYLES = listOf("glass", "color", "banner", "tinted", "minimal")
  val TILE_SHAPES = listOf("squircle", "rounded", "sharp", "circle", "flower", "mixed")
  val LABEL_MODES = listOf("always", "focus", "off")
  val FOCUS_STYLES = listOf("glow", "ring", "elevate", "glass")
  val DOCK_STYLES = listOf("floating", "pill", "edge", "none")
  val DOCK_ALIGNS = listOf("stretch", "center", "start", "end")
  val CLOCK_VARIANTS = listOf("editorial", "stacked", "splitflap", "analog", "compact")
  val CLOCK_SIZES = listOf("sm", "md", "lg", "xl")
  val PILL_STYLES = listOf("glass", "tonal", "minimal", "icon", "bare", "island")
  val SPOTLIGHT_VARIANTS = listOf("stage", "cinematic", "corner", "minimal", "ticker")
  val PILLS = listOf("inputs", "wifi", "settings", "apps")
  val ACCENT_SWATCHES =
    listOf(
      "" to "Auto",
      "#7CA8F0" to "Cobalt",
      "#B594F5" to "Violet",
      "#E8A45C" to "Amber",
      "#4CC29B" to "Emerald",
      "#EF788B" to "Coral",
      "#58C4D8" to "Cyan",
      "#D6DAE5" to "Silver",
    )
  val BG_SWATCHES =
    listOf(
      "" to "Auto",
      "#000000" to "OLED",
      "#0C0E16" to "Obsidian",
      "#121829" to "Midnight",
      "#1A1412" to "Espresso",
      "#F4F6FA" to "Paper",
      "#FFFFFF" to "White",
    )
  val SURFACE_SWATCHES =
    listOf(
      "" to "Auto",
      "#141724" to "Dark Glass",
      "#1F1D2B" to "Plum",
      "#152229" to "Teal",
      "#F5F7FC" to "Light Glass",
      "#FFFFFF" to "Pure Frost",
    )
  val TEXT_SWATCHES =
    listOf(
      "" to "Auto",
      "#FFFFFF" to "White",
      "#E2E6F2" to "Silver",
      "#FFE8C2" to "Warm",
      "#12141C" to "Dark Ink",
      "#1B263B" to "Navy Ink",
    )
}

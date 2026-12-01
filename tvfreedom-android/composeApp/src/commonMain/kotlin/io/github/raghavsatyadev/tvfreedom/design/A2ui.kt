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
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/** Theme settings inside A2UI v1.0 `createSurface.theme`. */
data class A2uiTheme(
    val backdrop: String = "aurora",          // aurora | spotlight | mesh | horizon | cinema | minimal | oled | wallpaper
    val accent: String = "",                  // "" dynamic (focused app or wallpaper) or #RRGGBB
    val trueBlack: Boolean = false,
    val surfaceStyle: String = "glass",       // glass | elevated | outline | flat
    val density: String = "balanced",         // airy | balanced | compact
    val fontScale: Float = 1.0f,              // 0.85..1.20
    val cornerRadius: Int = 22,               // 8..32
    val bgColor: String = "",                 // "" auto or #RRGGBB custom background / scrim tint
    val surfaceColor: String = "",            // "" auto or #RRGGBB custom dock / card / pill surface
    val textColor: String = "",               // "" auto WCAG-safe ink or #RRGGBB custom primary text/icon color
    val secondaryTextColor: String = "",      // "" auto 72% textColor or #RRGGBB custom muted text color
    val themeMode: String = "auto",           // auto | dark | light
    val wallpaperMode: String = "none",       // none | custom
    val wallpaperDim: Int = 32,               // 0..80 (% readability scrim over wallpaper)
    val wallpaperPalette: Boolean = true,     // auto-extract palette & light/dark contrast from wallpaper
)

/** One flat component node inside A2UI v1.0 `updateComponents.components`. */
data class A2uiComponent(
    val id: String,
    val component: String,
    val props: Map<String, JsonElement> = emptyMap(),
) {
    fun str(key: String, def: String = ""): String =
        (props[key] as? JsonPrimitive)?.takeIf { it.isString }?.content?.trim() ?: def

    fun int(key: String, def: Int): Int =
        (props[key] as? JsonPrimitive)?.intOrNull ?: def

    fun float(key: String, def: Float): Float =
        (props[key] as? JsonPrimitive)?.doubleOrNull?.toFloat() ?: def

    fun bool(key: String, def: Boolean): Boolean =
        (props[key] as? JsonPrimitive)?.booleanOrNull ?: def

    fun strList(key: String): List<String> =
        (props[key] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.content?.trim()?.takeIf(String::isNotEmpty) }.orEmpty()

    fun withProp(key: String, value: JsonElement): A2uiComponent = copy(props = props + (key to value))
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
        val shape = when (grid?.str("shape", "squircle")) {
            "circle", "pill" -> "circle"
            "flower" -> "flower"
            "squircle", "rounded", "sharp" -> "square"
            else -> ""
        }
        val names = when (grid?.str("labels", "always")) {
            "focus" -> "focus"
            "off" -> "off"
            else -> ""
        }
        val layout = when (grid?.str("mode", "dock")) {
            "wall" -> "wall"
            "banner" -> "banner"
            else -> ""
        }
        val clock = when (clockHero?.str("variant", "")) {
            "analog" -> "analog"
            "editorial", "stacked", "splitflap" -> "big"
            else -> ""
        }
        val bg = when (theme.backdrop) {
            "horizon", "spotlight", "mesh", "sunset", "ocean", "forest", "aurora_live", "bicolor", "halo" -> "glow"
            "minimal", "oled", "cinema", "graphite", "grid" -> "plain"
            else -> ""
        }
        return TvLook(cols, theme.trueBlack, shape, names, theme.accent, layout, clock, bg)
    }
}

/** Allowlisted TVFreedom A2UI v1.0 catalog vocabulary and safe bounds. */
object A2uiCatalog {
    const val CATALOG_V1 = "https://tvfreedom.dev/catalogs/tv-home/v1"
    val COMPONENTS = setOf(
        "Column", "Row", "Card", "Spacer", "StatusBar", "ClockHero",
        "FocusSpotlight", "ContinueWatching", "NowPlaying", "AppGrid",
        "Text", "Badge", "Divider", "QuickActions",
    )
    val BACKDROPS = listOf(
        "aurora", "aurora_live", "spotlight", "mesh", "horizon", "cinema",
        "sunset", "ocean", "forest", "graphite", "grid", "bicolor", "halo",
        "minimal", "oled", "wallpaper",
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
    val ACCENT_SWATCHES = listOf(
        "" to "Auto",
        "#7CA8F0" to "Cobalt",
        "#B594F5" to "Violet",
        "#E8A45C" to "Amber",
        "#4CC29B" to "Emerald",
        "#EF788B" to "Coral",
        "#58C4D8" to "Cyan",
        "#D6DAE5" to "Silver",
    )
    val BG_SWATCHES = listOf(
        "" to "Auto",
        "#000000" to "OLED",
        "#0C0E16" to "Obsidian",
        "#121829" to "Midnight",
        "#1A1412" to "Espresso",
        "#F4F6FA" to "Paper",
        "#FFFFFF" to "White",
    )
    val SURFACE_SWATCHES = listOf(
        "" to "Auto",
        "#141724" to "Dark Glass",
        "#1F1D2B" to "Plum",
        "#152229" to "Teal",
        "#F5F7FC" to "Light Glass",
        "#FFFFFF" to "Pure Frost",
    )
    val TEXT_SWATCHES = listOf(
        "" to "Auto",
        "#FFFFFF" to "White",
        "#E2E6F2" to "Silver",
        "#FFE8C2" to "Warm",
        "#12141C" to "Dark Ink",
        "#1B263B" to "Navy Ink",
    )
}

/** Strict A2UI v1.0 serializer, parser, and validator (safe for both templates and AI-generated JSON). */
object A2uiCodec {
    private val prettyJson = Json { prettyPrint = true }
    private val compactJson = Json { prettyPrint = false }
    private val hexRx = Regex("^#[0-9A-Fa-f]{6}$")

    fun toJson(doc: A2uiDocument, pretty: Boolean = false): String {
        val obj = buildJsonObject {
            put("version", doc.version)
            put("createSurface", buildJsonObject {
                put("surfaceId", doc.surfaceId)
                put("catalogId", doc.catalogId)
                put("root", doc.rootId)
                put("theme", buildJsonObject {
                    put("backdrop", doc.theme.backdrop)
                    put("accent", doc.theme.accent)
                    put("trueBlack", doc.theme.trueBlack)
                    put("surfaceStyle", doc.theme.surfaceStyle)
                    put("density", doc.theme.density)
                    put("fontScale", doc.theme.fontScale)
                    put("cornerRadius", doc.theme.cornerRadius)
                    if (doc.theme.bgColor.isNotEmpty()) put("bgColor", doc.theme.bgColor)
                    if (doc.theme.surfaceColor.isNotEmpty()) put("surfaceColor", doc.theme.surfaceColor)
                    if (doc.theme.textColor.isNotEmpty()) put("textColor", doc.theme.textColor)
                    if (doc.theme.secondaryTextColor.isNotEmpty()) put("secondaryTextColor", doc.theme.secondaryTextColor)
                    if (doc.theme.themeMode != "auto") put("themeMode", doc.theme.themeMode)
                    if (doc.theme.wallpaperMode != "none") put("wallpaperMode", doc.theme.wallpaperMode)
                    if (doc.theme.wallpaperDim != 32) put("wallpaperDim", doc.theme.wallpaperDim)
                    if (!doc.theme.wallpaperPalette) put("wallpaperPalette", false)
                })
            })
            put("updateComponents", buildJsonObject {
                put("surfaceId", doc.surfaceId)
                put("root", doc.rootId)
                put("components", buildJsonArray {
                    doc.components.forEach { c ->
                        add(buildJsonObject {
                            put("id", c.id)
                            put("component", c.component)
                            c.props.forEach { (k, v) -> if (k != "id" && k != "component") put(k, v) }
                        })
                    }
                })
            })
            put("updateDataModel", buildJsonObject {
                put("surfaceId", doc.surfaceId)
                put("path", "/")
                put("contents", JsonObject(doc.dataModel))
            })
        }
        return (if (pretty) prettyJson else compactJson).encodeToString(JsonObject.serializer(), obj)
    }

    /** Parse either an A2UI v1.0 object envelope or an array of A2UI messages, returning actionable errors. */
    fun parse(raw: String): Result<A2uiDocument> = runCatching {
        val elem = runCatching { Json.parseToJsonElement(raw.trim()) }.getOrNull()
            ?: throw IllegalArgumentException("not valid JSON")
        val msgs: List<JsonObject> = when (elem) {
            is JsonObject -> listOf(elem)
            is JsonArray -> elem.mapNotNull { it as? JsonObject }
            else -> throw IllegalArgumentException("A2UI payload must be a JSON object or array of messages")
        }
        require(msgs.isNotEmpty()) { "empty A2UI message list" }

        var surfaceId = "tv-home"
        var catalogId = A2uiCatalog.CATALOG_V1
        var theme = A2uiTheme()
        var rootId = "root"
        val compMap = linkedMapOf<String, A2uiComponent>()
        val data = linkedMapOf<String, JsonElement>()

        for (m in msgs) {
            (m["createSurface"] as? JsonObject)?.let { cs ->
                cs.strOrNull("surfaceId")?.let { surfaceId = it }
                cs.strOrNull("catalogId")?.let { catalogId = it }
                cs.strOrNull("root")?.let { rootId = it }
                (cs["theme"] as? JsonObject)?.let { theme = parseTheme(it) }
                (cs["components"] as? JsonArray)?.let { collectComponents(it, compMap) }
                (cs["dataModel"] as? JsonObject)?.forEach { (k, v) -> data[k] = v }
            }
            (m["updateComponents"] as? JsonObject)?.let { uc ->
                uc.strOrNull("root")?.let { rootId = it }
                (uc["components"] as? JsonArray)?.let { collectComponents(it, compMap) }
            }
            (m["updateDataModel"] as? JsonObject)?.let { ud ->
                val contents = (ud["contents"] as? JsonObject) ?: (ud["value"] as? JsonObject)
                contents?.forEach { (k, v) -> data[k] = v }
            }
        }

        require(compMap.isNotEmpty()) { "updateComponents.components must include at least root and AppGrid" }
        require(rootId in compMap) { "root component \"$rootId\" is missing from updateComponents.components" }
        val reachable = collectReachable(rootId, compMap)
        require(reachable.any { compMap[it]?.component == "AppGrid" }) {
            "the component tree from \"$rootId\" must include an AppGrid so the user can open TV apps"
        }

        A2uiDocument(
            version = "1.0",
            surfaceId = surfaceId,
            catalogId = catalogId,
            theme = theme,
            rootId = rootId,
            components = compMap.values.toList(),
            dataModel = data,
        )
    }

    /** Extract A2UI JSON object or message array from AI output (strips markdown code fences / prose). */
    fun extract(answer: String): Result<A2uiDocument> {
        val s = answer.trim()
        val objStart = s.indexOf('{')
        val arrStart = s.indexOf('[')
        val pickArray = arrStart >= 0 && (objStart < 0 || arrStart < objStart)
        val body = if (pickArray) {
            val end = s.lastIndexOf(']')
            if (end <= arrStart) return Result.failure(IllegalArgumentException("the answer has no A2UI JSON array"))
            s.substring(arrStart, end + 1)
        } else {
            val end = s.lastIndexOf('}')
            if (objStart !in 0..<end) return Result.failure(IllegalArgumentException("the answer has no A2UI JSON object"))
            s.substring(objStart, end + 1)
        }
        return parse(body)
    }

    private fun parseOptionalHex(o: JsonObject, key: String): String {
        val v = o.strOrNull(key).orEmpty().uppercase()
        require(v.isEmpty() || hexRx.matches(v)) { "theme.$key must be \"\" or #RRGGBB" }
        return v
    }

    private fun parseTheme(o: JsonObject): A2uiTheme {
        val backdrop = o.strOrNull("backdrop")?.lowercase() ?: "aurora"
        require(backdrop in A2uiCatalog.BACKDROPS) { "theme.backdrop must be one of ${A2uiCatalog.BACKDROPS.joinToString()}" }
        val accent = parseOptionalHex(o, "accent")
        val bgColor = parseOptionalHex(o, "bgColor")
        val surfaceColor = parseOptionalHex(o, "surfaceColor")
        val textColor = parseOptionalHex(o, "textColor")
        val secondaryTextColor = parseOptionalHex(o, "secondaryTextColor")
        val themeMode = o.strOrNull("themeMode")?.lowercase() ?: "auto"
        require(themeMode in A2uiCatalog.THEME_MODES) { "theme.themeMode must be auto, dark or light" }
        val wallpaperMode = o.strOrNull("wallpaperMode")?.lowercase() ?: "none"
        require(wallpaperMode in setOf("none", "custom")) { "theme.wallpaperMode must be none or custom" }
        val wallpaperDim = ((o["wallpaperDim"] as? JsonPrimitive)?.intOrNull ?: 32).coerceIn(0, 80)
        val wallpaperPalette = (o["wallpaperPalette"] as? JsonPrimitive)?.booleanOrNull ?: true
        val surface = o.strOrNull("surfaceStyle")?.lowercase() ?: "glass"
        require(surface in A2uiCatalog.SURFACES) { "theme.surfaceStyle must be one of ${A2uiCatalog.SURFACES.joinToString()}" }
        val density = o.strOrNull("density")?.lowercase() ?: "balanced"
        require(density in A2uiCatalog.DENSITIES) { "theme.density must be one of ${A2uiCatalog.DENSITIES.joinToString()}" }
        val trueBlack = (o["trueBlack"] as? JsonPrimitive)?.booleanOrNull ?: (backdrop == "oled")
        val fontScale = ((o["fontScale"] as? JsonPrimitive)?.doubleOrNull?.toFloat() ?: 1f).coerceIn(0.85f, 1.2f)
        val radius = ((o["cornerRadius"] as? JsonPrimitive)?.intOrNull ?: 22).coerceIn(8, 32)
        return A2uiTheme(
            backdrop = backdrop, accent = accent, trueBlack = trueBlack, surfaceStyle = surface,
            density = density, fontScale = fontScale, cornerRadius = radius,
            bgColor = bgColor, surfaceColor = surfaceColor, textColor = textColor,
            secondaryTextColor = secondaryTextColor, themeMode = themeMode,
            wallpaperMode = wallpaperMode, wallpaperDim = wallpaperDim, wallpaperPalette = wallpaperPalette,
        )
    }

    private fun collectComponents(arr: JsonArray, out: MutableMap<String, A2uiComponent>) {
        arr.forEach { el ->
            val obj = el as? JsonObject ?: throw IllegalArgumentException("each component must be a JSON object")
            val id = obj.strOrNull("id") ?: throw IllegalArgumentException("component missing \"id\"")
            val comp = obj.strOrNull("component") ?: throw IllegalArgumentException("component \"$id\" missing \"component\" type")
            require(comp in A2uiCatalog.COMPONENTS) {
                "unknown component \"$comp\" on \"$id\"; allowed: ${A2uiCatalog.COMPONENTS.joinToString()}"
            }
            val props = obj.filterKeys { it != "id" && it != "component" }.toMutableMap()
            if (comp == "AppGrid") validateAppGrid(id, props)
            out[id] = A2uiComponent(id, comp, props)
        }
    }

    private fun validateAppGrid(id: String, props: MutableMap<String, JsonElement>) {
        val mode = (props["mode"] as? JsonPrimitive)?.content?.lowercase() ?: "dock"
        require(mode in A2uiCatalog.GRID_MODES) { "$id.mode must be one of ${A2uiCatalog.GRID_MODES.joinToString()}" }
        val cols = (props["columns"] as? JsonPrimitive)?.intOrNull ?: 5
        props["columns"] = JsonPrimitive(cols.coerceIn(1, 7))
        val style = (props["tileStyle"] as? JsonPrimitive)?.content?.lowercase() ?: if (mode == "banner") "banner" else "glass"
        require(style in A2uiCatalog.TILE_STYLES) { "$id.tileStyle must be one of ${A2uiCatalog.TILE_STYLES.joinToString()}" }
        val shape = (props["shape"] as? JsonPrimitive)?.content?.lowercase() ?: "squircle"
        require(shape in A2uiCatalog.TILE_SHAPES) { "$id.shape must be one of ${A2uiCatalog.TILE_SHAPES.joinToString()}" }
        val labels = (props["labels"] as? JsonPrimitive)?.content?.lowercase() ?: "always"
        require(labels in A2uiCatalog.LABEL_MODES) { "$id.labels must be one of ${A2uiCatalog.LABEL_MODES.joinToString()}" }
    }

    private fun collectReachable(start: String, map: Map<String, A2uiComponent>): Set<String> {
        val seen = linkedSetOf<String>()
        val stack = ArrayDeque<String>()
        stack.add(start)
        while (stack.isNotEmpty()) {
            val cur = stack.removeFirst()
            if (!seen.add(cur)) continue
            val node = map[cur] ?: continue
            node.strList("children").forEach { stack.add(it) }
            node.str("child").takeIf { it.isNotEmpty() }?.let { stack.add(it) }
        }
        return seen
    }

    private fun JsonObject.strOrNull(k: String): String? =
        (this[k] as? JsonPrimitive)?.takeIf { it.isString }?.content?.trim()?.takeIf { it.isNotEmpty() }
}

/** Pure immutable transforms so the interactive A2UI Studio can customize any template or AI surface. */
object A2uiEditor {

    fun updateTheme(doc: A2uiDocument, block: A2uiTheme.() -> A2uiTheme): A2uiDocument =
        doc.copy(theme = doc.theme.block())

    fun updateFirst(doc: A2uiDocument, type: String, block: A2uiComponent.() -> A2uiComponent): A2uiDocument =
        doc.copy(components = doc.components.map { if (it.component == type) it.block() else it })

    fun setCustomLabel(doc: A2uiDocument, label: String): A2uiDocument =
        doc.copy(dataModel = doc.dataModel + ("customLabel" to JsonPrimitive(label.trim())))

    fun setTitle(doc: A2uiDocument, title: String, tagline: String = doc.dataStr("tagline")): A2uiDocument =
        doc.copy(dataModel = doc.dataModel + ("title" to JsonPrimitive(title)) + ("tagline" to JsonPrimitive(tagline)))

    fun setShowNowPlaying(doc: A2uiDocument, show: Boolean): A2uiDocument {
        val prev = (doc.dataModel["sections"] as? JsonObject)?.toMutableMap() ?: mutableMapOf()
        prev["showNowPlaying"] = JsonPrimitive(show)
        return doc.copy(dataModel = doc.dataModel + ("sections" to JsonObject(prev)))
    }

    /** Reorder a direct child of root (e.g. swap StatusBar / ClockHero / FocusSpotlight / AppGrid). */
    fun moveRootChild(doc: A2uiDocument, childId: String, delta: Int): A2uiDocument {
        val root = doc.node(doc.rootId) ?: return doc
        val kids = root.strList("children").toMutableList()
        val idx = kids.indexOf(childId)
        val next = idx + delta
        if (idx < 0 || next !in kids.indices) return doc
        val moved = kids.removeAt(idx)
        kids.add(next, moved)
        return doc.copy(components = doc.components.map { if (it.id == root.id) it.withList("children", kids) else it })
    }

    /** Toggle visibility of an optional section (`StatusBar`, `ClockHero`, `FocusSpotlight`, `ContinueWatching`). */
    fun toggleSection(doc: A2uiDocument, type: String, enabled: Boolean): A2uiDocument {
        val existing = doc.firstOf(type)
        if (existing != null) {
            return doc.copy(components = doc.components.map {
                if (it.id == existing.id) it.withBool("visible", enabled) else it
            })
        }
        if (!enabled) return doc
        val root = doc.node(doc.rootId) ?: return doc
        val newId = type.replaceFirstChar { it.lowercase() }
        val created = when (type) {
            "ClockHero" -> A2uiComponent(newId, "ClockHero", mapOf(
                "variant" to JsonPrimitive("editorial"),
                "size" to JsonPrimitive("lg"),
                "align" to JsonPrimitive("start"),
                "showDate" to JsonPrimitive(true),
            ))
            "FocusSpotlight" -> A2uiComponent(newId, "FocusSpotlight", mapOf(
                "variant" to JsonPrimitive("cinematic"),
                "showHint" to JsonPrimitive(true),
            ))
            "ContinueWatching" -> A2uiComponent(newId, "ContinueWatching", mapOf("variant" to JsonPrimitive("wide")))
            "StatusBar" -> A2uiComponent(newId, "StatusBar", mapOf(
                "showClock" to JsonPrimitive(true),
                "showGreeting" to JsonPrimitive(true),
                "showDate" to JsonPrimitive(true),
                "pillStyle" to JsonPrimitive("glass"),
            ))
            else -> return doc
        }
        val kids = root.strList("children").toMutableList()
        val insertAt = when (type) {
            "StatusBar" -> 0
            "ClockHero" -> if (kids.firstOrNull()?.let { doc.node(it)?.component == "StatusBar" } == true) 1 else 0
            else -> (kids.indexOfFirst { doc.node(it)?.component == "AppGrid" }.takeIf { it >= 0 } ?: kids.size)
        }
        kids.add(insertAt.coerceIn(0, kids.size), newId)
        val updated = doc.components.map { if (it.id == root.id) it.withList("children", kids) else it } + created
        return doc.copy(components = updated)
    }

    /** Switch overall A2UI layout composition while keeping user's current theme, colors, columns, and custom label. */
    fun switchComposition(doc: A2uiDocument, preset: A2uiDocument): A2uiDocument {
        val curGrid = doc.firstOf("AppGrid")
        val cols = curGrid?.int("columns", 5) ?: 5
        val customLabel = doc.dataStr("customLabel")
        val title = doc.dataStr("title", preset.dataStr("title"))
        var merged = preset.copy(
            theme = doc.theme,
            dataModel = preset.dataModel +
                ("title" to JsonPrimitive(title)) +
                ("customLabel" to JsonPrimitive(customLabel)),
        )
        merged = updateFirst(merged, "AppGrid") { withInt("columns", cols) }
        return merged
    }
}

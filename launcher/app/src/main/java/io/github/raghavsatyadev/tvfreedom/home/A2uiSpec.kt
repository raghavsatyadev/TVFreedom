package io.github.raghavsatyadev.tvfreedom.home

import android.content.Context
import android.graphics.Color
import org.json.JSONArray
import org.json.JSONObject

/**
 * TV-side A2UI v1.0 surface document: theme from `createSurface`, flat adjacency component map from
 * `updateComponents`, and reactive JSON data model from `updateDataModel`.
 */
data class A2uiThemeSpec(
    val backdrop: String = "aurora",
    val accentColor: Int = 0,
    val bgColor: Int = 0,
    val surfaceColor: Int = 0,
    val textColor: Int = 0,
    val secondaryTextColor: Int = 0,
    val themeMode: String = "auto",        // auto | dark | light
    val wallpaperMode: String = "none",    // none | custom
    val wallpaperDim: Int = 32,            // 0..80
    val wallpaperPalette: Boolean = true,
    val trueBlack: Boolean = false,
    val surfaceStyle: String = "glass",
    val density: String = "balanced",
    val fontScale: Float = 1f,
    val cornerRadius: Int = 22,
)

data class A2uiNode(
    val id: String,
    val component: String,
    val raw: JSONObject,
) {
    fun str(key: String, def: String = ""): String {
        val v = raw.opt(key) ?: return def
        return if (v is String) v.trim() else def
    }

    fun int(key: String, def: Int): Int {
        val v = raw.opt(key) ?: return def
        return when (v) {
            is Number -> v.toInt()
            is String -> v.toIntOrNull() ?: def
            else -> def
        }
    }

    fun float(key: String, def: Float): Float {
        val v = raw.opt(key) ?: return def
        return when (v) {
            is Number -> v.toFloat()
            is String -> v.toFloatOrNull() ?: def
            else -> def
        }
    }

    fun bool(key: String, def: Boolean): Boolean {
        val v = raw.opt(key) ?: return def
        return when (v) {
            is Boolean -> v
            is String -> v.equals("true", true) || v == "1"
            else -> def
        }
    }

    fun strList(key: String): List<String> {
        val arr = raw.optJSONArray(key) ?: return emptyList()
        val out = ArrayList<String>(arr.length())
        for (i in 0 until arr.length()) {
            val s = arr.optString(i, "").trim()
            if (s.isNotEmpty()) out.add(s)
        }
        return out
    }
}

data class A2uiSurfaceSpec(
    val surfaceId: String,
    val catalogId: String,
    val theme: A2uiThemeSpec,
    val rootId: String,
    val components: Map<String, A2uiNode>,
    val dataModel: JSONObject,
) {
    /** Resolve literal string or A2UI JSON Pointer binding `{"path": "/foo/bar"}` against [dataModel]. */
    fun resolveString(node: A2uiNode, key: String, def: String = ""): String {
        val v = node.raw.opt(key) ?: return def
        if (v is String) return v
        if (v is JSONObject) {
            val path = v.optString("path", "").trim()
            if (path.isNotEmpty()) return resolvePath(path)?.toString() ?: def
            val lit = v.optString("literalString", "")
            if (lit.isNotEmpty()) return lit
        }
        return def
    }

    fun resolveBool(node: A2uiNode, key: String, def: Boolean): Boolean {
        val v = node.raw.opt(key) ?: return def
        if (v is Boolean) return v
        if (v is JSONObject) {
            val path = v.optString("path", "").trim()
            if (path.isNotEmpty()) {
                val got = resolvePath(path)
                if (got is Boolean) return got
            }
        }
        return def
    }

    fun resolvePath(pointer: String): Any? {
        val parts = pointer.trimStart('/').split('/').filter { it.isNotEmpty() }
        var cur: Any? = dataModel
        for (part in parts) {
            cur = when (cur) {
                is JSONObject -> cur.opt(part)
                is JSONArray -> part.toIntOrNull()?.let { cur.opt(it) }
                else -> return null
            }
        }
        return cur
    }

    fun padScale(): Float = when (theme.density) {
        "airy" -> 1.2f
        "compact" -> 0.8f
        else -> 1f
    }

    companion object {
        const val CATALOG_V1 = "https://tvfreedom.dev/catalogs/tv-home/v1"

        /** Load persisted A2UI v1.0 JSON if present and valid, else synthesize a clean default A2UI surface. */
        fun load(ctx: Context): A2uiSurfaceSpec {
            val f = LogoProvider.a2uiFile(ctx)
            if (f.isFile && f.length() in 2L..262_144L) {
                try {
                    val parsed = parse(f.readText(Charsets.UTF_8))
                    if (parsed != null && parsed.components.containsKey(parsed.rootId)) return parsed
                } catch (_: Throwable) {
                    // Fall back cleanly to default surface (including StackOverflowError on deep nesting).
                }
            }
            return fromLegacyLook(ctx)
        }

        /** Parse either an A2UI v1.0 single envelope object or a JSON array of A2UI messages. */
        fun parse(jsonText: String): A2uiSurfaceSpec? {
            val trimmed = jsonText.trim()
            if (trimmed.isEmpty()) return null
            val messages = ArrayList<JSONObject>()
            if (trimmed.startsWith("[")) {
                val arr = JSONArray(trimmed)
                for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { messages.add(it) }
            } else {
                messages.add(JSONObject(trimmed))
            }
            var surfaceId = "tv-home"
            var catalogId = CATALOG_V1
            var theme = A2uiThemeSpec()
            var rootId = "root"
            val components = LinkedHashMap<String, A2uiNode>()
            val dataModel = JSONObject()

            for (msg in messages) {
                msg.optJSONObject("createSurface")?.let { cs ->
                    surfaceId = cs.optString("surfaceId", surfaceId).ifEmpty { surfaceId }
                    catalogId = cs.optString("catalogId", catalogId).ifEmpty { catalogId }
                    cs.optString("root", "").takeIf { it.isNotEmpty() }?.let { rootId = it }
                    cs.optJSONObject("theme")?.let { t -> theme = parseTheme(t) }
                    cs.optJSONArray("components")?.let { collectComponents(it, components) }
                    cs.optJSONObject("dataModel")?.let { mergeJson(dataModel, it) }
                }
                msg.optJSONObject("updateComponents")?.let { uc ->
                    uc.optString("root", "").takeIf { it.isNotEmpty() }?.let { rootId = it }
                    uc.optJSONArray("components")?.let { collectComponents(it, components) }
                }
                msg.optJSONObject("updateDataModel")?.let { ud ->
                    val contents = ud.optJSONObject("contents") ?: ud.optJSONObject("value")
                    val path = ud.optString("path", "/").trim()
                    if (contents != null) {
                        if (path.isEmpty() || path == "/") mergeJson(dataModel, contents)
                        else putAtPath(dataModel, path, contents)
                    }
                }
            }
            if (components.isEmpty()) return null
            if (!components.containsKey(rootId)) rootId = components.keys.first()
            return A2uiSurfaceSpec(surfaceId, catalogId, theme, rootId, components, dataModel)
        }

        private fun parseHex(raw: String): Int {
            val s = raw.trim()
            return if (s.matches(Regex("^#[0-9A-Fa-f]{6}$"))) 0xFF000000.toInt() or Color.parseColor(s) else 0
        }

        private fun parseTheme(t: JSONObject): A2uiThemeSpec {
            val accent = parseHex(t.optString("accent", ""))
            val bgColor = parseHex(t.optString("bgColor", ""))
            val surfaceColor = parseHex(t.optString("surfaceColor", ""))
            val textColor = parseHex(t.optString("textColor", ""))
            val secondaryTextColor = parseHex(t.optString("secondaryTextColor", ""))
            val themeMode = t.optString("themeMode", "auto").trim().lowercase()
                .takeIf { it in setOf("auto", "dark", "light") } ?: "auto"
            val wallpaperMode = t.optString("wallpaperMode", "none").trim().lowercase()
                .takeIf { it in setOf("none", "custom") } ?: "none"
            val wallpaperDim = t.optInt("wallpaperDim", 32).coerceIn(0, 80)
            val wallpaperPalette = t.optBoolean("wallpaperPalette", true)
            val backdrop = t.optString("backdrop", "aurora").trim().lowercase()
                .takeIf { it in BACKDROPS } ?: "aurora"
            val surface = t.optString("surfaceStyle", "glass").trim().lowercase()
                .takeIf { it in SURFACES } ?: "glass"
            val density = t.optString("density", "balanced").trim().lowercase()
                .takeIf { it in DENSITIES } ?: "balanced"
            val trueBlack = t.optBoolean("trueBlack", backdrop == "oled")
            val fontScale = t.optDouble("fontScale", 1.0).toFloat().coerceIn(0.85f, 1.2f)
            val radius = t.optInt("cornerRadius", 22).coerceIn(8, 32)
            return A2uiThemeSpec(
                backdrop = backdrop,
                accentColor = accent,
                bgColor = bgColor,
                surfaceColor = surfaceColor,
                textColor = textColor,
                secondaryTextColor = secondaryTextColor,
                themeMode = themeMode,
                wallpaperMode = wallpaperMode,
                wallpaperDim = wallpaperDim,
                wallpaperPalette = wallpaperPalette,
                trueBlack = trueBlack,
                surfaceStyle = surface,
                density = density,
                fontScale = fontScale,
                cornerRadius = radius,
            )
        }

        private fun collectComponents(arr: JSONArray, out: MutableMap<String, A2uiNode>) {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id", "").trim()
                val comp = obj.optString("component", "").trim()
                if (id.isNotEmpty() && comp.isNotEmpty()) out[id] = A2uiNode(id, comp, obj)
            }
        }

        private fun mergeJson(dst: JSONObject, src: JSONObject) {
            val keys = src.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                dst.put(k, src.opt(k))
            }
        }

        private fun putAtPath(root: JSONObject, path: String, value: Any) {
            val parts = path.trimStart('/').split('/').filter { it.isNotEmpty() }
            if (parts.isEmpty()) return
            var cur = root
            for (i in 0 until parts.size - 1) {
                val next = cur.optJSONObject(parts[i]) ?: JSONObject().also { cur.put(parts[i], it) }
                cur = next
            }
            cur.put(parts.last(), value)
        }

        /** Build a clean default A2UI surface from legacy [Look] + [Config] so upgraded TVs look great immediately. */
        fun fromLegacyLook(ctx: Context): A2uiSurfaceSpec {
            val cols = Config.columns(ctx).coerceIn(3, 6)
            val trueBlack = Config.trueBlack(ctx)
            val accent = when {
                Look.accent != 0 -> Look.accent
                Config.brandColor(ctx) and 0x00FFFFFF != 0 -> Config.brandColor(ctx)
                else -> 0
            }
            val backdrop = when {
                trueBlack -> "oled"
                Look.background == "glow" -> "horizon"
                Look.background == "plain" -> "minimal"
                Look.banners -> "cinema"
                else -> "aurora"
            }
            val mode = when (Look.layout) {
                "wall" -> "wall"
                "banner" -> "banner"
                else -> "dock"
            }
            val tileStyle = if (Look.banners) "banner" else "glass"
            val shape = when (Config.prefs(ctx).getString(Look.SHAPE, "").orEmpty()) {
                "circle" -> "circle"
                "square" -> "squircle"
                "flower" -> "flower"
                else -> "squircle"
            }
            val labels = when (Look.names) {
                Look.NAMES_FOCUS -> "focus"
                Look.NAMES_OFF -> "off"
                else -> "always"
            }
            val hasHeroClock = Look.clock == "big" || Look.clock == "analog"
            val rootChildren = JSONArray().apply {
                put("top")
                if (mode == "dock") put("spacer")
                if (hasHeroClock) put("clockHero") else put("spotlight")
                if (Config.continueWatching(ctx)) put("watch")
                put("apps")
            }
            val comps = LinkedHashMap<String, A2uiNode>()
            fun add(id: String, comp: String, block: JSONObject.() -> Unit) {
                val o = JSONObject().put("id", id).put("component", comp)
                o.block()
                comps[id] = A2uiNode(id, comp, o)
            }
            add("root", "Column") {
                put("paddingHorizontal", 48)
                put("paddingVertical", 27)
                put("gap", 14)
                put("children", rootChildren)
            }
            add("top", "StatusBar") {
                put("showClock", !hasHeroClock)
                put("showGreeting", true)
                put("showDate", true)
                put("showWeather", true)
                put("pillStyle", "glass")
            }
            if (hasHeroClock) {
                add("clockHero", "ClockHero") {
                    put("variant", if (Look.clock == "analog") "analog" else "editorial")
                    put("size", "lg")
                    put("align", "start")
                    put("showDate", true)
                    put("showGreeting", false)
                    put("showNowPlaying", true)
                }
            } else {
                add("spotlight", "FocusSpotlight") {
                    put("variant", "cinematic")
                    put("showHint", true)
                    put("showNowPlaying", true)
                }
            }
            if (Config.continueWatching(ctx)) {
                add("watch", "ContinueWatching") { put("variant", "wide") }
            }
            if (mode == "dock") {
                add("spacer", "Spacer") { put("weight", 1f) }
            }
            add("apps", "AppGrid") {
                put("mode", mode)
                put("columns", cols)
                put("tileStyle", tileStyle)
                put("shape", shape)
                put("labels", labels)
                put("focusStyle", "glow")
                put("dockStyle", "floating")
            }
            return A2uiSurfaceSpec(
                surfaceId = "tv-home",
                catalogId = CATALOG_V1,
                theme = A2uiThemeSpec(backdrop = backdrop, accentColor = accent, trueBlack = trueBlack),
                rootId = "root",
                components = comps,
                dataModel = JSONObject().put("title", "Aurora Glass"),
            )
        }

        private val BACKDROPS = setOf(
            "aurora", "aurora_live", "spotlight", "mesh", "horizon", "cinema",
            "sunset", "ocean", "forest", "graphite", "grid", "bicolor", "halo",
            "minimal", "oled", "wallpaper",
        )
        private val SURFACES = setOf("glass", "elevated", "outline", "flat")
        private val DENSITIES = setOf("airy", "balanced", "compact")
    }
}

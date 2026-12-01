package io.github.raghavsatyadev.tvfreedom.design

/**
 * Prompt builder for AI-generated & iteratively customizable A2UI v1.0 Android TV launchers.
 * Sends the TVFreedom A2UI v1.0 component catalog + current A2UI document JSON so Claude can
 * design rich custom layouts (splits, docks, banners, OLED clocks, glass cards) or refine an existing one.
 */
object A2uiPrompt {

    /** Quick one-tap inspiration prompts shown in the phone UI. */
    val SUGGESTIONS = listOf(
        "Split OLED + glass",
        "Warm cinema banners",
        "Minimal watch rail",
        "Living Room dock",
    )

    fun build(request: String, current: A2uiDocument, bad: String?, why: String?) = buildString {
        appendLine("You design a custom Android TV home screen using Google's A2UI v1.0 declarative JSON protocol.")
        appendLine("Reply with ONLY ONE valid JSON object (no prose or markdown fences before or after it).")
        appendLine()
        appendLine("Required A2UI v1.0 structure:")
        appendLine("{")
        appendLine("  \"version\": \"1.0\",")
        appendLine("  \"createSurface\": {")
        appendLine("    \"surfaceId\": \"tv-home\",")
        appendLine("    \"catalogId\": \"${A2uiCatalog.CATALOG_V1}\",")
        appendLine("    \"root\": \"root\",")
        appendLine("    \"theme\": {")
        appendLine("      \"backdrop\": \"aurora|aurora_live|spotlight|mesh|horizon|cinema|sunset|ocean|forest|graphite|grid|bicolor|halo|minimal|oled|wallpaper\",")
        appendLine("      \"accent\": \"\" (dynamic from focused app/wallpaper) OR \"#RRGGBB\" (fixed accent),")
        appendLine("      \"bgColor\": \"\" (auto) OR \"#RRGGBB\" (custom canvas/scrim color),")
        appendLine("      \"surfaceColor\": \"\" (auto) OR \"#RRGGBB\" (custom dock/card/pill surface),")
        appendLine("      \"textColor\": \"\" (auto WCAG contrast) OR \"#RRGGBB\" (custom text/icon color),")
        appendLine("      \"themeMode\": \"auto|dark|light\" (auto switches dark/light ink for bright wallpapers/backgrounds),")
        appendLine("      \"wallpaperMode\": \"none|custom\", \"wallpaperDim\": 0..80, \"wallpaperPalette\": true|false,")
        appendLine("      \"trueBlack\": true|false (pure #000000 OLED canvas),")
        appendLine("      \"surfaceStyle\": \"glass|elevated|outline|flat\",")
        appendLine("      \"density\": \"airy|balanced|compact\",")
        appendLine("      \"fontScale\": 0.85..1.20,")
        appendLine("      \"cornerRadius\": 8..32")
        appendLine("    }")
        appendLine("  },")
        appendLine("  \"updateComponents\": {")
        appendLine("    \"surfaceId\": \"tv-home\",")
        appendLine("    \"root\": \"root\",")
        appendLine("    \"components\": [ /* flat adjacency list; every item has unique \"id\" and \"component\" */ ]")
        appendLine("  },")
        appendLine("  \"updateDataModel\": {")
        appendLine("    \"surfaceId\": \"tv-home\",")
        appendLine("    \"path\": \"/\",")
        appendLine("    \"contents\": { \"title\": \"Short Name\", \"tagline\": \"One short line\", \"badge\": \"Tag\", \"customLabel\": \"\", \"sections\": { \"showNowPlaying\": true } }")
        appendLine("  }")
        appendLine("}")
        appendLine()
        appendLine("Allowed A2UI components (keep tree clean, lightweight, non-clipping on 16:9 TVs):")
        appendLine("- Column: { children: [ids], padding: 36..48, gap: 10..24, weight?: float, gravity?: start|center|end }")
        appendLine("- Row: { children: [ids], gap: 16..32, weight?: float }  (great for asymmetric split-screen TV layouts!)")
        appendLine("- Card: { child: id, style?: glass|elevated|outline|flat, padding?: 12..24, radius?: 12..28 }")
        appendLine("- Spacer: { weight: float } or { height: dp }")
        appendLine("- StatusBar: { showClock: bool, showGreeting: bool, showDate: bool, pillStyle: glass|tonal|minimal|icon|bare|island, pills: [\"inputs\",\"wifi\",\"settings\",\"apps\"] }")
        appendLine("- ClockHero: { variant: editorial|stacked|splitflap|analog|compact, size: sm|md|lg|xl, align: start|center|end, showDate: bool, showGreeting: bool, showAmPm: bool }")
        appendLine("- FocusSpotlight: { variant: stage|cinematic|corner|minimal|ticker, align?: start|center|end, showHint: bool }")
        appendLine("- ContinueWatching: { variant: wide }")
        appendLine("- AppGrid (REQUIRED in tree): { mode: dock|wall|banner|rail|vrail|list, columns: 1..7, tileStyle: glass|color|banner|tinted|minimal, shape: squircle|rounded|sharp|circle|flower|mixed, labels: always|focus|off, focusStyle: glow|ring|elevate|glass, dockStyle: floating|pill|edge|none, dockAlign?: stretch|center|start|end, maxVisible?: 4..7, weight?: 1.0 }")
        appendLine("- Text: { text: string or {\"path\": \"/customLabel\"}, variant: display|title|body|overline|caption, align?: start|center|end }")
        appendLine("- Badge: { text: string or {\"path\": \"/badge\"} }")
        appendLine("- Divider: { orientation: horizontal|vertical }")
        appendLine("- QuickActions: { pillStyle: glass|tonal|minimal|icon, pills: [\"inputs\",\"wifi\",\"settings\",\"apps\"] }")
        appendLine()
        appendLine("Rules:")
        appendLine("1. root must reach an AppGrid (use weight: 1.0 on wall/banner AppGrid or on a Spacer above dock/rail AppGrid).")
        appendLine("2. Avoid redundant clocks: if ClockHero is shown, set StatusBar.showClock = false.")
        appendLine("3. Keep typography balanced and uncluttered for 10-foot living-room readability.")
        appendLine()
        appendLine("Current A2UI home screen (modify what the user asked for, preserve the rest):")
        appendLine(A2uiCodec.toJson(current, pretty = false))
        appendLine()
        appendLine("User request:")
        appendLine(request.trim())
        if (bad != null && why != null) {
            appendLine()
            appendLine("Your previous A2UI JSON failed validation: $why")
            appendLine("Previous output:")
            appendLine(bad)
            appendLine("Fix that issue and output the complete valid A2UI v1.0 JSON object.")
        }
    }

    fun title(request: String, doc: A2uiDocument): String {
        val fromModel = doc.dataStr("title").trim()
        if (fromModel.isNotEmpty() && fromModel.length <= 36) return fromModel
        return DesignPrompt.title(request)
    }
}

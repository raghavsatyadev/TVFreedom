package io.github.raghavsatyadev.tvfreedom.core

/**
 * Plain-English warnings for packages whose disabling breaks another visible TV feature.
 * Shown wherever an app can be turned off (Debloat plan, Manage, App manager) before confirmation.
 */
object Breakage {
    private val RULES: List<Pair<Regex, String>> = listOf(
        Regex("""^com\.google\.android\.katniss$|(assistant|googlequicksearchbox)""") to
            "Stops voice search from the remote.",
        Regex("""(mediashell|chromecast|miracast|airplay|\.cast(\.|$)|whisperplay)""") to
            "Stops casting or screen mirroring from phones to this TV.",
        Regex("""^com\.google\.android\.youtube\.tv$""") to
            "Stops YouTube links from voice search and casting unless SmartTube replaces it.",
        Regex("""^com\.google\.android\.backdrop$|ambient|screensaver|daydream""") to
            "Turns off the TV's built-in screensaver.",
        Regex("""^com\.google\.android\.tv$|livechannels|livetv|tuner""") to
            "Turns off the built-in antenna or cable TV guide.",
        Regex("""^com\.android\.vending$|^com\.amazon\.venezia$""") to
            "Stops installing or updating apps from the TV's app store.",
        Regex("""^com\.google\.android\.play\.games$""") to
            "Stops cloud saves and achievements in Play Games titles.",
        Regex("""^com\.google\.android\.videos$""") to
            "Stops playing movies purchased on Google TV / Play Movies.",
        Regex("""talkback|accessibility""") to
            "Turns off spoken accessibility feedback.",
        Regex("""wellbeing|parental|kids\.home""") to
            "Turns off screen-time limits and parental PIN controls.",
        Regex("""(remotecontrol|quickconnect|smartthings|mi\.tv\.remote|rcu)""") to
            "May stop the TV maker's companion phone remote.",
        Regex("""^com\.amazon\.vizzini$|alexa""") to
            "Stops Alexa voice commands on Fire TV.",
        Regex("""^com\.google\.android\.syncadapters|calendar\.sync""") to
            "Stops Google account sync (contacts or calendar) on this TV.",
        Regex("""^com\.google\.android\.gms\.location|location""") to
            "Stops weather and location-based recommendations.",
        Regex("""gallery|photos|mediaplayer""") to
            "Removes a built-in media viewer for USB or local files.",
        Regex("""^org\.droidtv\.eum$""") to
            "Crashes the Philips HDMI Sources drawer; keep enabled and hide from Home instead.",
        Regex("""^com\.google\.android\.leanbacklauncher\.partnercustomizer$""") to
            "Causes a 6-second crash loop on MediaTek Android TV 11 sets.",
        Regex("""^com\.google\.android\.tungsten\.setupwraith$""") to
            "Deletes Wi-Fi credentials on Google TV 12-14 if Setup Wizard configured Wi-Fi.",
        Regex("""^com\.tcl\.ttvs$""") to
            "Stops TCL firmware OTA updates.",
        Regex("""^com\.sony\.dtv\.launcherxcustomizer$""") to
            "Part of Sony Google TV home customization; keep aligned with stock launcher state.",
    )

    /** What turning [pkg] off may break, or null when disabling has no known side effect. */
    fun warning(pkg: String): String? = RULES.firstOrNull { (rx, _) -> rx.containsMatchIn(pkg.lowercase()) }?.second
}

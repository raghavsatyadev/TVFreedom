package io.github.raghavsatyadev.tvfreedom.store

import io.github.raghavsatyadev.appkit.theme.AppThemeMode

/** Which AI plans, the optional Claude key, and the last TV. Private app storage, no backup. */
class Settings(private val prefs: Prefs) {
    enum class Ai(val label: String, val hint: String) {
        TERMUX("Claude in Termux", "Uses your Claude subscription"),
        NANO("Gemini Nano", "Runs on this phone"),
        CLAUDE("Claude API", "Uses an API key"),
        NONE("No AI", "Lists for 520+ TV models"),
    }

    var ai: Ai
        get() = runCatching { Ai.valueOf(prefs.string("ai", Ai.NONE.name)) }.getOrDefault(Ai.NONE)
        set(v) = prefs.putString("ai", v.name)

    /** Which Claude plans in Termux: a Claude Code model alias. Opus by default, the most capable for a first debloat. */
    var termuxModel: TermuxModel
        get() = runCatching { TermuxModel.valueOf(prefs.string("termux_model", TermuxModel.OPUS.name)) }
            .getOrDefault(TermuxModel.OPUS)
        set(v) = prefs.putString("termux_model", v.name)

    enum class TermuxModel(val alias: String, val label: String, val hint: String) {
        OPUS("opus", "Opus", "Most capable: best for a TV's first debloat"),
        SONNET("sonnet", "Sonnet", "Faster, and uses less of your plan"),
    }

    var claudeKey: String
        get() = prefs.string("claude_key", "")
        set(v) = prefs.putString("claude_key", v.trim())

    var claudeModel: String
        get() = prefs.string("claude_model", DEFAULT_CLAUDE_MODEL)
        set(v) = prefs.putString("claude_model", v.trim().ifEmpty { DEFAULT_CLAUDE_MODEL })

    var uninstallUserApps: Boolean
        get() = prefs.bool("uninstall_user_apps", false)
        set(v) = prefs.putBool("uninstall_user_apps", v)

    /** Turn off the TV's firmware update services when this model's own list names them. On unless the user keeps updates. */
    var stopUpdates: Boolean
        get() = prefs.bool("stop_updates", true)
        set(v) = prefs.putBool("stop_updates", v)

    /** The TV home screen's background from the company logo, #RRGGBB; "" for the plain black one. */
    var brandColor: String
        get() = prefs.string("brand_color", "")
        set(v) = prefs.putString("brand_color", v)

    var onboarded: Boolean
        get() = prefs.bool("onboarded", false)
        set(v) = prefs.putBool("onboarded", v)

    /** Primary goal selected during onboarding; tailors the Home screen's hero action. */
    enum class OnboardingGoal(
        val id: String,
        val label: String,
        val heroCta: String,
        val heroSubtitle: String,
    ) {
        SAFE_DEBLOAT(
            id = "safe_debloat",
            label = "Remove Ads & Bloatware",
            heroCta = "Clean TV now",
            heroSubtitle = "Safe preset for 520+ TV models with automatic backup before any change.",
        ),
        CLEAN_LAUNCHER(
            id = "clean_launcher",
            label = "Clean Ad-Free Launcher",
            heroCta = "Set up clean launcher",
            heroSubtitle = "Replace ad-heavy home rows with a fast, distraction-free TV launcher.",
        ),
        CUSTOM_CONTROL(
            id = "custom_control",
            label = "Full Custom Package Control",
            heroCta = "Scan & review packages",
            heroSubtitle = "Inspect every package, toggle phases, and keep critical system guards active.",
        );

        companion object {
            fun fromId(id: String?): OnboardingGoal =
                entries.firstOrNull { it.id == id } ?: SAFE_DEBLOAT
        }
    }

    var onboardingGoal: OnboardingGoal
        get() = OnboardingGoal.fromId(prefs.string("onboarding_goal", OnboardingGoal.SAFE_DEBLOAT.id))
        set(v) = prefs.putString("onboarding_goal", v.id)

    var autoBackupBeforeDebloat: Boolean
        get() = prefs.bool("auto_backup_before_debloat", true)
        set(v) = prefs.putBool("auto_backup_before_debloat", v)

    var hideCriticalSystemPackages: Boolean
        get() = prefs.bool("hide_critical_system_packages", true)
        set(v) = prefs.putBool("hide_critical_system_packages", v)

    var preferredLauncherStyle: String
        get() = prefs.string("preferred_launcher_style", "tvfreedom_clean")
        set(v) = prefs.putString("preferred_launcher_style", v)

    var onboardingBrandIndex: Int
        get() = prefs.string("onboarding_brand_index", "0").toIntOrNull() ?: 0
        set(v) = prefs.putString("onboarding_brand_index", v.toString())

    var lastAddress: String
        get() = prefs.string("last_address", "")
        set(v) = prefs.putString("last_address", v)

    var customListUrl: String
        get() = prefs.string("custom_list_url", "")
        set(v) = prefs.putString("custom_list_url", v.trim())

    /**
     * Light or dark, never the phone's setting. Dark by default: the app's look before the choice
     * existed. A stored legacy "SYSTEM" value reads back as dark.
     */
    var themeMode: AppThemeMode
        get() = AppThemeMode.fromStorage(prefs.string("theme_mode", ""), default = AppThemeMode.DARK)
        set(v) = prefs.putString("theme_mode", v.toStorage())

    var remoteHaptics: Boolean
        get() = prefs.bool("remote_haptics", true)
        set(v) = prefs.putBool("remote_haptics", v)

    /** Up to 3 package names for the Remote's bottom streaming shortcuts (comma-separated). */
    var remoteShortcuts: String
        get() = prefs.string("remote_shortcuts", "")
        set(v) = prefs.putString("remote_shortcuts", v)

    /** Check GitHub for a newer TVFreedom release every 30 min. */
    var checkUpdates: Boolean
        get() = prefs.bool("check_updates", true)
        set(v) = prefs.putBool("check_updates", v)

    /** Known LAN IPs the user marked "It's mine" on the Who Has Access screen (comma-separated). */
    var knownClients: String
        get() = prefs.string("known_clients", "")
        set(v) = prefs.putString("known_clients", v)

    companion object {
        const val DEFAULT_CLAUDE_MODEL = "claude-opus-5-5"
    }
}

package io.github.raghavsatyadev.tvfreedom.flow

import io.github.raghavsatyadev.tvfreedom.core.Classifier
import io.github.raghavsatyadev.tvfreedom.core.TvInfo
import io.github.raghavsatyadev.tvfreedom.design.A2uiCodec
import io.github.raghavsatyadev.tvfreedom.design.A2uiDocument
import io.github.raghavsatyadev.tvfreedom.design.A2uiPrompt
import io.github.raghavsatyadev.tvfreedom.design.A2uiTemplates
import io.github.raghavsatyadev.tvfreedom.design.Design
import io.github.raghavsatyadev.tvfreedom.design.Looks
import io.github.raghavsatyadev.tvfreedom.store.Storage
import io.github.raghavsatyadev.tvfreedom.store.Take
import io.github.raghavsatyadev.tvfreedom.store.stampNow
import io.github.raghavsatyadev.tvfreedom.tv.HomeOps
import io.github.raghavsatyadev.tvfreedom.tv.Parse
import io.github.raghavsatyadev.tvfreedom.tv.Tv
import io.github.raghavsatyadev.tvfreedom.tv.look
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay

/**
 * A2UI v1.0 home screen flow: keeps the TV launcher updated, pushes A2UI surfaces over ADB ContentProvider,
 * records history for Undo, captures TV screenshots, and generates/refines customizable A2UI launchers via AI.
 */
class DesignFlow(private val storage: Storage, private val log: (String) -> Unit) {

    /**
     * Ensures the TVFreedom launcher is installed and updated to A2UI v23+ (or at least LOOKS v21+).
     */
    suspend fun ready(tv: Tv, apk: suspend () -> Pair<ByteArray, Long>): HomeOps {
        val home = HomeOps(tv)
        val have = home.launcherVersion() ?: error(NO_HOME)
        if (have < A2UI) {
            val loaded = runCatching { apk() }.getOrNull()
            if (loaded != null && loaded.second > have) {
                log("updating the home screen on the TV to v${loaded.second}")
                val r = home.install(loaded.first)
                if ("Success" !in r) error("the TV did not update the home screen ($r)")
            } else if (have < LOOKS) {
                error("this TVFreedom is too old to change the home screen's look. Update TVFreedom")
            }
        }
        if (SHELL in Parse.names(tv.sh("pm list packages $SHELL"))) {
            log("removing the old designs app: ${tv.sh("pm uninstall $SHELL").trim()}")
        }
        return home
    }

    /** Send [take]'s A2UI surface (and optional custom wallpaper) to the TV and store it in history for Undo. */
    suspend fun send(home: HomeOps, info: TvInfo, take: Take, wallpaper: ByteArray? = null): String {
        val doc = take.a2ui ?: return "this is not a valid A2UI design"
        val now = home.config() ?: return NO_ANSWER
        val beforeDoc = home.readA2ui()?.let { A2uiCodec.parse(it).getOrNull() }
            ?: A2uiTemplates.fromLegacyLook(now.look())
        val beforeJson = A2uiCodec.toJson(beforeDoc)
        if (storage.designs.takes(info).lastOrNull()?.json != beforeJson) {
            storage.designs.add(info, Take(BEFORE, stampNow(), beforeJson))
        }
        val r = put(home, doc, now.columns, wallpaper)
        if (r == OK) storage.designs.add(info, take)
        return r
    }

    /** Drop the newest take and restore the previous A2UI surface. */
    suspend fun undo(home: HomeOps, info: TvInfo): String {
        val back = storage.designs.undo(info)?.a2ui ?: return "there is no look to go back to"
        val now = home.config() ?: return NO_ANSWER
        val wp = if (back.theme.wallpaperMode == "custom") storage.designs.readWallpaper() else null
        return put(home, back, now.columns, wp)
    }

    private suspend fun put(home: HomeOps, doc: A2uiDocument, columns: Int, wallpaper: ByteArray?): String {
        val ver = home.launcherVersion() ?: 0L
        val legacy = doc.toLegacyLook()
        val got = home.look(legacy, columns) ?: return NO_ANSWER
        if (ver >= A2UI) {
            if (doc.theme.wallpaperMode == "custom" && wallpaper != null && wallpaper.isNotEmpty()) {
                val wpErr = home.setWallpaper(wallpaper)
                if (wpErr.isNotEmpty() && "error" in wpErr.lowercase()) {
                    log("wallpaper upload error: $wpErr")
                }
            } else {
                runCatching { home.setWallpaper(null) }
            }
            val json = A2uiCodec.toJson(doc)
            val err = home.setA2ui(json)
            if (err.isNotEmpty() && "error" in err.lowercase()) {
                log("A2UI write error: $err")
                return "the home screen could not save the A2UI layout ($err)"
            }
            val expected = json.trim()
            var persisted = false
            for (attempt in 1..8) {
                val got = try {
                    home.readA2ui()
                } catch (_: TimeoutCancellationException) {
                    null
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                }
                if (got == expected) {
                    persisted = true
                    break
                }
                if (attempt < 8) delay(250)
            }
            if (!persisted) {
                log("A2UI read-back did not match sent layout")
                return "the home screen did not keep the A2UI layout"
            }
            return OK
        }
        val want = legacy.copy(columns = legacy.columns ?: columns)
        if (got.look() != want) {
            log("sent $want, the TV has ${got.look()}")
            return "the home screen did not keep the look"
        }
        return OK
    }

    /** Restart the home screen so it mounts the new A2UI surface, then capture a screenshot. */
    suspend fun show(home: HomeOps): ByteArray? {
        home.stopLauncher()
        home.openLauncher()
        delay(DRAW_MS)
        return home.screenshot()
    }

    /**
     * Ask [ai] to design or iteratively tweak a full A2UI v1.0 TV home screen from [current].
     * Retries up to [TRIES] times with exact A2UI validation errors if needed.
     */
    suspend fun write(ai: Classifier, request: String, current: A2uiDocument): Result<Design> {
        var bad: String? = null
        var why = "no answer"
        for (i in 1..TRIES) {
            log("asking ${ai.name} for an A2UI home screen (try $i of $TRIES)")
            val answer = ai.ask(A2uiPrompt.build(request, current, bad, why.takeIf { bad != null }), log)
            val parsed = A2uiCodec.extract(answer)
                .recoverCatching {
                    // Graceful fallback if model replies with legacy 8-key JSON
                    val legacy = Looks.extract(answer).getOrThrow()
                    A2uiTemplates.fromLegacyLook(legacy)
                }
            parsed.onSuccess { doc ->
                val title = A2uiPrompt.title(request, doc)
                val about = doc.dataStr("tagline").ifEmpty { "AI-designed A2UI launcher" }
                return Result.success(Design(title, about, doc.toLegacyLook(), doc, badge = "AI A2UI", custom = true))
            }.onFailure {
                bad = answer.take(MAX_BAD)
                why = it.message ?: "invalid A2UI JSON"
                log("the AI's A2UI answer failed validation: $why")
            }
        }
        return Result.failure(IllegalStateException(why))
    }

    companion object {
        const val OK = "ok"
        const val TRIES = 3
        const val BEFORE = "Before"

        /** Launcher versionCode supporting legacy looks (2.19). */
        const val LOOKS = 21L

        /** Launcher versionCode supporting full A2UI v1.0 surfaces + wallpapers + adaptive colors (2.33). */
        const val A2UI = 26L

        const val NO_HOME = "the TVFreedom home screen isn't on this TV yet. Set up the TV first; it puts the home screen on"
        private const val NO_ANSWER = "the home screen on the TV did not answer"
        private const val SHELL = "io.github.raghavsatyadev.tvfreedom.shell"
        private const val DRAW_MS = 2_600L
        private const val MAX_BAD = 4_000
    }
}

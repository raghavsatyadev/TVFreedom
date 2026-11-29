package io.github.raghavsatyadev.tvfreedom.tv

import io.github.raghavsatyadev.tvfreedom.core.Breakage
import io.github.raghavsatyadev.tvfreedom.core.Guard
import io.github.raghavsatyadev.tvfreedom.store.StagedApk
import io.github.raghavsatyadev.tvfreedom.ui.appName
import okio.ByteString.Companion.decodeBase64

data class TvApp(
    val pkg: String,
    val label: String,
    val isUser: Boolean,
    val isDisabled: Boolean,
    val isRunning: Boolean,
    val guardReason: String,
    val breakageWarning: String?,
    val iconPng: ByteArray? = null,
) {
    val isProtected: Boolean get() = guardReason.isNotEmpty()
}

data class InstalledVersion(val versionName: String, val versionCode: Long)

/** App manager + APK / split / bundle sideloader + transient /data/local/tmp label/icon helper. */
class AppOps(private val tv: Tv) {

    /**
     * Load all apps on the TV with running/disabled/user flags, guard protection, breakage warnings,
     * and (when [helperDex] is provided) real localized labels + 48x48 icons via a transient helper
     * pushed to /data/local/tmp and deleted immediately after reading.
     */
    suspend fun loadApps(keep: Set<String>, helperDex: ByteArray?): List<TvApp> {
        val raw = tv.sh(
            "echo ===ALL===; pm list packages -f; " +
                "echo ===DIS===; pm list packages -d; " +
                "echo ===USR===; pm list packages -3; " +
                "echo ===UID===; pm list packages -U; " +
                "echo ===HOME===; cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.HOME; " +
                "echo ===IME===; settings get secure default_input_method; " +
                "echo ===PS===; ps -A -o NAME 2>/dev/null"
        )
        val s = MonitorParse.sections(raw)
        val paths = Parse.paths(s["ALL"].orEmpty())
        val disabled = Parse.names(s["DIS"].orEmpty())
        val user = Parse.names(s["USR"].orEmpty())
        val uids = Parse.uids(s["UID"].orEmpty())
        val homes = s["HOME"].orEmpty().lines().filter { '/' in it }.map { it.trim().substringBefore('/') }.toSet()
        val ime = s["IME"].orEmpty().trim()
        val runningProcs = s["PS"].orEmpty().lines().map { it.trim().substringBefore(':') }.filter { it.isNotEmpty() }.toSet()

        val labelsAndIcons = if (helperDex != null) runLabelHelper(helperDex) else emptyMap()

        return paths.entries.map { (pkg, apk) ->
            val meta = labelsAndIcons[pkg]
            val label = meta?.first?.ifBlank { appName(pkg) } ?: appName(pkg)
            val guardWhy = Guard.keepReason(pkg, apk, homes, ime, keep, uids[pkg])
            TvApp(
                pkg = pkg,
                label = label,
                isUser = pkg in user,
                isDisabled = pkg in disabled,
                isRunning = pkg in runningProcs,
                guardReason = guardWhy,
                breakageWarning = Breakage.warning(pkg),
                iconPng = meta?.second,
            )
        }.sortedWith(compareBy<TvApp> { !it.isUser }.thenBy { it.label.lowercase() })
    }

    /** Read real localized labels and 48x48 PNG icons from the TV via the transient helper DEX (deleted immediately). */
    suspend fun readLabelsAndIcons(helperDex: ByteArray): Map<String, Pair<String, ByteArray?>> =
        runLabelHelper(helperDex)

    /** Push helper DEX to /data/local/tmp, run LabelsMain once, and ALWAYS delete the helper file afterwards. */
    private suspend fun runLabelHelper(dex: ByteArray): Map<String, Pair<String, ByteArray?>> {
        val remote = "/data/local/tmp/tvf-labels.dex"
        return try {
            tv.pushBytes(remote, dex)
            val out = tv.sh("CLASSPATH=$remote app_process /system/bin io.github.raghavsatyadev.tvfreedom.helper.LabelsMain 2>/dev/null")
            parseHelperOutput(out)
        } catch (_: Throwable) {
            emptyMap()
        } finally {
            runCatching { tv.sh("rm -f $remote") }
        }
    }

    private fun parseHelperOutput(out: String): Map<String, Pair<String, ByteArray?>> {
        val map = mutableMapOf<String, Pair<String, ByteArray?>>()
        out.lines().forEach { line ->
            val parts = line.split('\t')
            if (parts.size < 2) return@forEach
            val pkg = parts[0].trim()
            if (pkg.isEmpty()) return@forEach
            val label = parts[1].trim()
            val icon = parts.getOrNull(2)?.trim()?.takeIf { it.isNotEmpty() }?.decodeBase64()?.toByteArray()
            map[pkg] = label to icon
        }
        return map
    }

    /** Check whether [pkg] is currently installed on the TV and read its versionName & versionCode. */
    suspend fun installedVersion(pkg: String): InstalledVersion? {
        val safe = Parse.safePackage(pkg)
        if (safe !in Parse.names(tv.sh("pm list packages $safe"))) return null
        val dump = tv.sh("dumpsys package $safe")
        val code = Parse.versionCode(dump) ?: 0L
        val name = Regex("""versionName=([^\s]+)""").find(dump)?.groupValues?.get(1).orEmpty()
        return InstalledVersion(name, code)
    }

    /** Open [pkg] via Leanback launcher activity, falling back to standard launcher activity. */
    suspend fun openApp(pkg: String): String {
        val safe = Parse.safePackage(pkg)
        val out = tv.sh("monkey -p $safe -c android.intent.category.LEANBACK_LAUNCHER 1")
        if ("No activities found" !in out && "monkey aborted" !in out) return out
        return tv.sh("monkey -p $safe -c android.intent.category.LAUNCHER 1")
    }

    /** Open the TV's Play Store or Amazon Fire TV Appstore (optionally to a specific [pkg]). */
    suspend fun openStore(pkg: String? = null): String {
        val hasPlay = "com.android.vending" in Parse.names(tv.sh("pm list packages com.android.vending"))
        val hasAmazon = "com.amazon.venezia" in Parse.names(tv.sh("pm list packages com.amazon.venezia"))
        return when {
            pkg != null && hasPlay -> {
                val safe = Parse.safePackage(pkg)
                tv.sh("am start -a android.intent.action.VIEW -d ${HomeOps.quote("market://details?id=$safe")} com.android.vending")
            }
            pkg != null && hasAmazon -> {
                val safe = Parse.safePackage(pkg)
                tv.sh("am start -a android.intent.action.VIEW -d ${HomeOps.quote("amzn://apps/android?p=$safe")}")
            }
            hasPlay -> openApp("com.android.vending")
            hasAmazon -> openApp("com.amazon.venezia")
            else -> error("No Play Store or Fire TV Appstore found on this TV.")
        }
    }

    /**
     * Sideload a single APK or multi-APK split bundle to the TV.
     * Uses ADB sync to stage in /data/local/tmp/tvf-inst-* (streaming with real byte progress and
     * guaranteed cleanup in finally) and commits atomically via `pm install-create` / `pm install-commit`.
     */
    suspend fun installSplits(
        splits: List<StagedApk>,
        allowDowngrade: Boolean,
        onProgress: (sentBytes: Long, totalBytes: Long) -> Unit = { _, _ -> },
    ): String {
        require(splits.isNotEmpty()) { "No APK files to install." }
        val total = splits.sumOf { it.sizeBytes }.coerceAtLeast(1L)
        val remoteDir = "/data/local/tmp/tvf-inst"
        val flags = if (allowDowngrade) "-r -d" else "-r"
        return try {
            tv.sh("rm -rf $remoteDir && mkdir -p $remoteDir")
            var doneBefore = 0L
            val remotePaths = mutableListOf<Pair<StagedApk, String>>()
            for ((i, split) in splits.withIndex()) {
                val rPath = "$remoteDir/part_$i.apk"
                tv.pushFile(split.path, rPath) { sent, _ ->
                    onProgress((doneBefore + sent).coerceAtMost(total), total)
                }
                doneBefore += split.sizeBytes
                remotePaths += split to rPath
            }
            if (remotePaths.size == 1) {
                val out = tv.sh("pm install $flags ${remotePaths.first().second}").trim()
                if ("Success" in out) return out
                // Fallback for older/quirky TVs via cmd package
                tv.sh("cmd package install $flags ${remotePaths.first().second}").trim()
            } else {
                val createOut = tv.sh("pm install-create $flags -S $total").trim()
                val sessionId = Regex("""\[(\d+)]""").find(createOut)?.groupValues?.get(1)
                    ?: error("Could not start TV install session: $createOut")
                try {
                    remotePaths.forEachIndexed { idx, (split, rPath) ->
                        val wOut = tv.sh("pm install-write -S ${split.sizeBytes} $sessionId part_$idx.apk $rPath").trim()
                        if ("Success" !in wOut) error("Install write failed for ${split.name}: $wOut")
                    }
                    tv.sh("pm install-commit $sessionId").trim()
                } catch (e: Throwable) {
                    runCatching { tv.sh("pm install-abandon $sessionId") }
                    throw e
                }
            }
        } finally {
            runCatching { tv.sh("rm -rf $remoteDir") }
        }
    }

    /** Install a single in-memory APK byte array (e.g. verified launcher or VLC download), cleaning /data/local/tmp. */
    suspend fun installBytes(apkBytes: ByteArray): String {
        val streamOut = runCatching {
            tv.exec("cmd package install -r -S ${apkBytes.size}", apkBytes, 180_000).decodeToString().trim()
        }.getOrDefault("")
        if ("Success" in streamOut) return streamOut
        val remote = "/data/local/tmp/tvf-dl.apk"
        return try {
            tv.pushBytes(remote, apkBytes)
            tv.sh("pm install -r $remote").trim()
        } finally {
            runCatching { tv.sh("rm -f $remote") }
        }
    }
}

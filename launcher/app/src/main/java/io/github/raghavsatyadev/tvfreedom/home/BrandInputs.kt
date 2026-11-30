package io.github.raghavsatyadev.tvfreedom.home

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.tv.TvContract
import android.media.tv.TvInputInfo
import android.media.tv.TvInputManager
import android.net.Uri
import android.os.Build

/**
 * Multi-brand TV input switching & HDMI-CEC helpers:
 * - Two-pass CEC child device naming ("HDMI 1 · Console") + user custom aliases
 * - ARC/eARC soundbar detection (excludes audio-only ports from video indicators)
 * - Brand-specific fallbacks for CVTE (double foreground broadcast), Philips SOURCE_LIST,
 *   Xiaomi China INPUTSOURCE_POPUP, Skyworth/Coocaa, and MediaTek/TCL/Sony/Hisense Live TV tuners.
 */
object BrandInputs {

    private const val CHANNEL_TYPE = "vnd.android.cursor.item/channel"
    private const val ALIAS_PREFIX = "input_alias_"
    private val LIVE_TV_FALLBACKS = listOf(
        "com.mediatek.wwtv.tvcenter",
        "com.tcl.tv",
        "com.sony.dtv.tvx",
        "com.hisense.tv",
    )

    data class InputEntry(
        val id: String,
        val label: String,
        val isHdmi: Boolean,
        val state: Int,
        val isAudioOnly: Boolean,
    )

    /** Collect HDMI & AV inputs with HDMI-CEC child names and custom aliases. */
    fun listInputs(ctx: Context): List<InputEntry> {
        val tim = ctx.getSystemService(Context.TV_INPUT_SERVICE) as? TvInputManager ?: return emptyList()
        val all = tim.tvInputList
        val childrenByParent = HashMap<String, MutableList<TvInputInfo>>()
        for (info in all) {
            val parent = info.parentId
            if (parent != null && !info.isHidden(ctx)) {
                childrenByParent.getOrPut(parent) { ArrayList() }.add(info)
            }
        }
        val passthrough = all.filter { it.isPassthroughInput }.sortedWith { a, b ->
            val ha = a.type == TvInputInfo.TYPE_HDMI
            val hb = b.type == TvInputInfo.TYPE_HDMI
            if (ha != hb) if (ha) -1 else 1
            else a.loadLabel(ctx).toString().compareTo(b.loadLabel(ctx).toString(), ignoreCase = true)
        }
        val hdmi = passthrough.filter { it.type == TvInputInfo.TYPE_HDMI }
        val hdmiConnected = hdmi.count { tim.getInputState(it.id) == TvInputManager.INPUT_STATE_CONNECTED }
        val hdmiStateBogus = hdmi.size > 1 && hdmiConnected == hdmi.size

        return passthrough.map { info ->
            val isHdmi = info.type == TvInputInfo.TYPE_HDMI
            var baseLabel = info.loadLabel(ctx)?.toString()?.trim().orEmpty().ifEmpty { info.id }
            if (isHdmi && !baseLabel.uppercase().contains("HDMI")) baseLabel = "HDMI $baseLabel"
            val cecChildren = childrenByParent[info.id].orEmpty()
                .mapNotNull { it.loadLabel(ctx)?.toString()?.trim()?.takeIf { l -> l.isNotEmpty() && !l.equals(baseLabel, true) } }
                .distinct()
            val customAlias = getAlias(ctx, info.id)
            val label = when {
                customAlias.isNotEmpty() -> "$baseLabel \u00B7 $customAlias"
                cecChildren.isNotEmpty() -> "$baseLabel \u00B7 ${cecChildren.take(2).joinToString(", ")}"
                else -> baseLabel
            }
            val lower = label.lowercase()
            val isAudioOnly = "soundbar" in lower || "audio" in lower || "avr" in lower ||
                ("(arc)" in lower && cecChildren.isEmpty()) || ("earc" in lower && cecChildren.isEmpty())
            val rawState = if (isHdmi && hdmiStateBogus) -1 else tim.getInputState(info.id)
            InputEntry(info.id, label, isHdmi, if (isAudioOnly) -1 else rawState, isAudioOnly)
        }
    }

    /** Switch to a passthrough input with CVTE double-broadcast fallback. */
    fun openInput(act: Activity, inputId: String, open: (Intent) -> Unit) {
        if (tryCvteTune(act, inputId)) return
        open(Intent(Intent.ACTION_VIEW).setDataAndType(
            TvContract.buildChannelUriForPassthroughInput(inputId), CHANNEL_TYPE,
        ))
    }

    /** Quick-switch HDMI 1..4 via numeric remote keys `1`..`4`. */
    fun openHdmiNumber(act: Activity, number: Int, open: (Intent) -> Unit): Boolean {
        val hdmi = listInputs(act).filter { it.isHdmi }
        val target = hdmi.getOrNull(number - 1) ?: return false
        openInput(act, target.id, open)
        return true
    }

    /** Try OEM native source pickers (Philips SOURCE_LIST, Xiaomi China INPUTSOURCE_POPUP) when TvInputManager is empty. */
    fun tryBrandSourcePicker(act: Activity, open: (Intent) -> Unit): Boolean {
        val candidates = listOf(
            Intent("org.droidtv.intent.action.SOURCE_LIST").setPackage("org.droidtv.channels"),
            Intent("com.xiaomi.mitv.settings.INPUTSOURCE_POPUP"),
        )
        for (i in candidates) {
            if (act.packageManager.resolveActivity(i, 0) != null) {
                open(i)
                return true
            }
        }
        return false
    }

    /** Resolve Live TV intent with MediaTek/TCL/Sony/Hisense OEM fallbacks. */
    fun liveTvIntent(act: Activity, configuredPkg: String, tunerId: String?): Intent? {
        val pm = act.packageManager
        val pkgs = (listOf(configuredPkg) + LIVE_TV_FALLBACKS).filter { it.isNotEmpty() }.distinct()
        for (pkg in pkgs) {
            val base = pm.getLeanbackLaunchIntentForPackage(pkg) ?: pm.getLaunchIntentForPackage(pkg) ?: continue
            return if (tunerId != null) {
                Intent(Intent.ACTION_VIEW)
                    .setDataAndType(TvContract.buildChannelUriForPassthroughInput(tunerId), CHANNEL_TYPE)
                    .setPackage(pkg)
            } else base
        }
        return if (tunerId != null) {
            Intent(Intent.ACTION_VIEW).setDataAndType(TvContract.buildChannelsUriForInput(tunerId), CHANNEL_TYPE)
        } else null
    }

    fun getAlias(ctx: Context, inputId: String): String =
        Config.prefs(ctx).getString(ALIAS_PREFIX + inputId, "").orEmpty().trim()

    fun setAlias(ctx: Context, inputId: String, alias: String) {
        Config.prefs(ctx).edit().putString(ALIAS_PREFIX + inputId, alias.trim()).commit()
    }

    /** CVTE boards: query receivers for ACTION_TUNE_SOURCE_OR_CHANNEL, extract /HW(\d+)$, send twice. */
    private fun tryCvteTune(ctx: Context, inputId: String): Boolean {
        val action = "com.cvte.intent.ACTION_TUNE_SOURCE_OR_CHANNEL"
        val receivers = ctx.packageManager.queryBroadcastReceivers(Intent(action), 0)
        if (receivers.isEmpty()) return false
        val hw = Regex("""/HW(\d+)$""").find(inputId)?.groupValues?.get(1)?.toIntOrNull() ?: return false
        val targetPkg = receivers.first().activityInfo?.packageName ?: return false
        val intent = Intent(action)
            .setPackage(targetPkg)
            .addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
            .putExtra("sourceId", hw)
        try {
            ctx.sendBroadcast(intent)
            ctx.sendBroadcast(intent)
            return true
        } catch (_: Exception) {
            return false
        }
    }
}

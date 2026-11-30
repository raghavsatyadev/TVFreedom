package io.github.raghavsatyadev.tvfreedom.home

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.media.tv.TvContract
import android.media.tv.TvInputInfo
import android.media.tv.TvInputManager
import android.view.View
import android.view.ViewGroup
import android.widget.Toast

/** Dropdown menu under the Inputs pill: HDMI ports (with connection state), AV and Live TV. */
object InputsPopup {

    private const val CHANNEL_TYPE = "vnd.android.cursor.item/channel"

    fun show(act: Activity, anchor: View, root: ViewGroup, liveTvPkg: String, open: (Intent) -> Unit) {
        val density = act.resources.displayMetrics.density
        val menu = GlassMenu(act, root, maxOf(anchor.width, (210 * density).toInt()))

        val tim = act.getSystemService(Context.TV_INPUT_SERVICE) as TvInputManager?
        var sawNonHdmi = false
        var tunerId: String? = null
        if (tim != null) {
            for (info in tim.tvInputList) {
                if (info.type == TvInputInfo.TYPE_TUNER &&
                    (info.serviceInfo.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 &&
                    (tunerId == null || info.id < tunerId)
                ) {
                    tunerId = info.id
                }
            }
            for (entry in BrandInputs.listInputs(act)) {
                if (!entry.isHdmi && !menu.isEmpty() && !sawNonHdmi) menu.addSeparator()
                if (!entry.isHdmi) sawNonHdmi = true
                menu.addRow(if (entry.isHdmi) R.drawable.ic_input else R.drawable.ic_av, entry.label, entry.state) {
                    BrandInputs.openInput(act, entry.id, open)
                }
            }
        }
        val liveTvIntent = BrandInputs.liveTvIntent(act, liveTvPkg, tunerId)
        if (liveTvIntent != null) {
            if (!menu.isEmpty()) menu.addSeparator()
            menu.addRow(R.drawable.ic_livetv, act.getString(R.string.live_tv), -1) { open(liveTvIntent) }
        }
        if (menu.isEmpty()) {
            if (BrandInputs.tryBrandSourcePicker(act, open)) return
            Toast.makeText(act, R.string.no_inputs, Toast.LENGTH_SHORT).show()
            return
        }
        menu.showBelow(anchor)
    }
}

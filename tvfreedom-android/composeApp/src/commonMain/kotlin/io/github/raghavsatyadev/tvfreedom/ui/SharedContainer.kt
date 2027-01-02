package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.nav.sharedContainer

/** The container of design [name]: its thumbnail on the designs list, its full preview and its customizer. */
internal fun designContainerKey(name: String): String = "design-$name"

/**
 * The card or row a screen was opened from: its shared container [key] and its corner radius, so the
 * screen grows out of that exact card and shrinks back into it.
 */
data class ContainerOrigin(val key: String, val cornerDp: Float)

// One key per source composable: the hub shows the Monitor, Remote, Apps and Files targets twice
// (a card or quick button plus a tool row), and two live containers may never share a key.
internal const val HUB_VITALS_KEY = "hub-vitals"
internal const val HUB_UPDATE_KEY = "hub-update"
internal const val HUB_QUICK_REMOTE_KEY = "hub-quick-remote"
internal const val HUB_QUICK_APPS_KEY = "hub-quick-apps"
internal const val HUB_QUICK_FILES_KEY = "hub-quick-files"

/** The hub's tool row that opens [screen]. */
internal fun hubRowKey(screen: Screen): String = "hub-row-${screen.name}"

/** A saved TV's row on the connect screen, which the TV hub grows out of. */
internal fun savedTvContainerKey(id: String): String = "saved-tv-$id"

/** Corner radii of the source shapes: extraLarge card, large card, 52 dp pill, segmented row (average). */
internal const val VITALS_CORNER = 28f
internal const val UPDATE_CORNER = 16f
internal const val PILL_CORNER = 26f
internal const val ROW_CORNER = 12f

/**
 * The source side of a container transform: always tags this card or row with [origin]. The shared
 * bounds must already be placed before an open's first frame, or the screen starts full size instead
 * of growing out of the card; an unmatched source is skipped by sharedBounds, and every key is unique.
 */
@Composable
internal fun Modifier.containerSource(origin: ContainerOrigin): Modifier =
    sharedContainer(key = origin.key, cardCorner = origin.cornerDp.dp)

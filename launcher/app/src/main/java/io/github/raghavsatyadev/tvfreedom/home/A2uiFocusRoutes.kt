package io.github.raghavsatyadev.tvfreedom.home

import android.view.View

/**
 * D-pad Up and Down between the rows of the home surface: status bar pills, Continue Watching and the app grids.
 * Designs can put these in any order and Continue Watching comes and goes, so each step is worked out from where the
 * rows are on screen when the key is pressed. Android's own focus search prefers what is straight above or below, so
 * it misses a row with one or two cards on the left when it starts from the pills on the right.
 */
class A2uiFocusRoutes(
    private val bars: List<A2uiStatusBarView>,
    private val watchRows: List<ContinueWatching>,
    private val grids: List<A2uiAppGridView>,
    private val openAllApps: () -> Unit,
) {
    private class Row(val area: View, val isWatch: Boolean = false, val isGrid: Boolean = false, val focus: () -> Boolean) {
        private val at = IntArray(2).also(area::getLocationInWindow)
        val left = at[0]
        val right = at[0] + area.width
        val top = at[1]
        val bottom = at[1] + area.height

        fun sharesColumn(o: Row) = left < o.right && o.left < right
    }

    /** Down on a bottom pill: Continue Watching, or the app grid between the two. False: Android's own search. */
    fun fromPillDown(bar: A2uiStatusBarView, pill: View): Boolean {
        val from = Row(bar.pillArea ?: return false) { false }
        val rows = rows(pill)
        val watch = below(from, rows.filter { it.isWatch }) ?: return false
        val between = rows.filter { it.isGrid && it.bottom <= watch.top && it.sharesColumn(watch) && it.top >= from.bottom }
        return (between.minByOrNull { it.top } ?: watch).focus()
    }

    /** Up or Down on a Continue Watching card: the row next to it. Down under a dock opens all apps, as the dock does. */
    fun fromCard(watch: ContinueWatching, card: View, down: Boolean): Boolean {
        val from = Row(watch.list) { false }
        val rows = rows(card)
        if (!down) return above(from, rows)?.focus() == true
        below(from, rows)?.let { return it.focus() }
        val grid = above(from, rows.filter { it.isGrid })?.area ?: return false
        if (grids.none { it.tileArea === grid && it.opensAllApps }) return false
        openAllApps()
        return true
    }

    /** Up on the top row of a grid: Continue Watching when it is the next row up, otherwise the status bar. */
    fun fromGridUp(grid: A2uiAppGridView, tile: View): Boolean {
        val next = above(Row(grid.tileArea) { false }, rows(tile))
        return next?.isWatch == true && next.focus() || bars.firstOrNull()?.focusFirstPill() == true
    }

    /** Down on the bottom row of a grid: Continue Watching when a design puts it below the apps. */
    fun fromGridDown(grid: A2uiAppGridView, tile: View): Boolean {
        val next = below(Row(grid.tileArea) { false }, rows(tile))
        return next?.isWatch == true && next.focus()
    }

    /** The rows on screen now; a hidden or empty one is left out. [from] picks the nearest card of a row. */
    private fun rows(from: View): List<Row> = buildList {
        bars.forEach { bar -> bar.pillArea?.let { add(Row(it) { bar.focusFirstPill() }) } }
        watchRows.forEach { add(Row(it.list, isWatch = true) { it.focusNearest(from) }) }
        grids.forEach { add(Row(it.tileArea, isGrid = true) { it.requestInitialFocus() }) }
    }.filter { it.area.isShown && it.area.width > 0 && it.area.height > 0 }

    private fun above(from: Row, rows: List<Row>): Row? =
        rows.filter { it.bottom <= from.top && it.sharesColumn(from) }.maxByOrNull { it.bottom }

    private fun below(from: Row, rows: List<Row>): Row? =
        rows.filter { it.top >= from.bottom && it.sharesColumn(from) }.minByOrNull { it.top }
}

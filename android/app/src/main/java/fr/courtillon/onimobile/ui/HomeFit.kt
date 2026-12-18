package fr.courtillon.onimobile.ui

import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.OnItsSide

/** Home's rolls on a phone on its side: the grid's columns, the last roll's band, and whether the first row under it is `whole` at rest. */
data class HomeFit(val columns: Int, val ratio: Float, val whole: Boolean)

/**
 * The fit of a pane `width` wide and `room` high inside its margins, in pixels: the band takes what the heading and
 * the first row of `others` covers (`row`, by its columns) leave, with the fewest columns that keep it a band.
 */
fun homeFit(width: Float, room: Float, header: Float, gap: Float, cardMin: Float, others: Int, row: (columns: Int) -> Float): HomeFit {
    val band = OnItsSide.heroWideMin..OnItsSide.heroWideMax
    val few = DS.HomeStyle.wideColumns
    // One roll alone: its band at its deepest, shallower only where the window is too low for it.
    if (others <= 0) return HomeFit(few, (width / room).takeIf { room > 0f }?.coerceIn(band) ?: band.endInclusive, true)
    val ratio = { columns: Int ->
        val high = room - header - row(columns) - 2 * gap
        if (high > 0f) width / high else Float.POSITIVE_INFINITY
    }
    // Covers too narrow to read are no column: past the first count, a column more must keep them `cardMin` wide.
    val counts = (few..OnItsSide.wideColumnsMax).filter { it == few || (width - (it - 1) * gap) / it >= cardMin }
    for (columns in counts) {
        val asked = ratio(columns)
        if (asked <= band.endInclusive) return HomeFit(columns, asked.coerceAtLeast(band.start), true)
    }
    // No count leaves a band: the shallowest one, the first row cut at the foot where the fade dresses it.
    return HomeFit(counts.last(), band.endInclusive, false)
}

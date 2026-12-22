package fr.courtillon.onimobile.ds

import androidx.compose.ui.unit.dp

/** The stock list: canisters in a dense grid, each over its short name, a maker's name over its own. */
object StockStyle {
    /** The canister's square, whose art takes half its width. */
    val can = DS.Touch.target
    /** A cell's least width, four to a phone's row; grown with the system's font size so a name keeps its words whole. */
    val cell = 80.dp
    val pad = DS.Space.xs
    val corner = DS.Corner.band
    /** A name's room under its canister, two lines of it, so a row's cells stand alike. */
    const val nameLines = 2
    /** The grid from the sheet's sides: a cell's words then stand near the title's edge. */
    val side = DS.Space.sm
    /** A maker's name: from its cells' edge, air above it, less under it. */
    val brandStart = DS.Space.s
    val brandTop = DS.Space.sm
    val brandBottom = DS.Space.xs
    /** The chosen stock is shown with this much of the list over it as the sheet opens. */
    val over = DS.Touch.target * 3
    /** A picked canister lands growing from this share of its size. */
    const val landFrom = 0.8f
}

/** A row of short words that lead to places in the list under it, the one it stands at on a pill that slides. */
object ShortcutStyle {
    val height = DS.Touch.target
    val pill = DS.Space.xl
    /** A word from its pill's ends, and the row from the sheet's sides. */
    val pad = DS.Space.sm
    val side = DS.Space.sm
}

/** A sheet's title giving its place to a search field: how far each slides as they cross. */
object SeekStyle {
    val slide = DS.Space.l
    /** The field reaches out of the title's edge, so its words and not its shape stand near it. */
    val out = DS.Space.s
}

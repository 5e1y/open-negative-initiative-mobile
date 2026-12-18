package fr.courtillon.onimobile.ds

import androidx.compose.ui.unit.dp

/** A grid tile grown into the editor's photo and back: shares of the one progress, 0 the grid, 1 the editor. */
object PhotoFlightStyle {
    /** The grid's tiles are gone by this share of the way in, and come back from it on the way out. */
    const val gridGone = 0.6f
    /** The grid sinks to this size as the photo leaves it. */
    const val gridScale = 0.94f
    /** The editor's chrome comes from this share on, once the photo is mostly there; it leaves first on the way out. */
    const val chromeFrom = 0.6f
    /** The flying picture hands off to the stage's own over the last part of the way in. */
    const val handFrom = 0.92f
    /** How far below its place the chrome rises from. */
    val rise = 16.dp
    /** How much of the photo's way back a whole back swipe takes it. */
    const val reach = 0.7f
}

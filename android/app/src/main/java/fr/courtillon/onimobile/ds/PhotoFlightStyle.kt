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
    /** Coming in, its parts follow the bar from the photo outward, each this long after the last, over this much way. */
    const val partMs = 45L
    const val parts = 4
    val partTravel = 40.dp
    /** A tile tapped is taken off the grid by this much while its photo is read. */
    const val rise = 0.05f
    /** Past the time a wait takes to show, the tile dims under its mark: the ground's share over it. */
    const val dims = 0.45f
    /** The longest a sharp copy of the photo just drawn is waited for. */
    const val copyMs = 200L
    /** The flying picture hands off to the stage's own over the last part of the way in. */
    const val handFrom = 0.92f
    /** How far past the screen's edge the chrome leaves to, beyond its own size (r29: off the screen, not faded on it). */
    val clear = 48.dp
    /** The photo's size at the end of a swipe down's way, held under the finger. */
    const val held = 0.55f
    /** How much of the photo's way back a whole back swipe takes it. */
    const val reach = 0.7f
}

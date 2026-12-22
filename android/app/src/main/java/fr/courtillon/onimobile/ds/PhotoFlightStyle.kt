package fr.courtillon.onimobile.ds

import androidx.compose.ui.unit.dp

/** A grid tile grown into the editor's photo and back: shares of the one progress, 0 the grid, 1 the editor. */
object PhotoFlightStyle {
    /** The way in, a spring with no bounce: slow enough to be followed by the eye, and how near its end it is over. */
    const val wayDamping = 1f
    val wayStiffness = stiffness(0.5f)
    const val wayRest = 0.01f
    /** On its way the photo comes up off the grid as a print does: tipped back, turned toward its side, nearer the eye. */
    const val tips = -16f
    const val turns = 12f
    const val nears = 0.08f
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
    /** The small mark stands this far under a photo at rest in the editor while it is read. */
    val markGap = DS.Space.m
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

package fr.courtillon.onimobile.ds

import androidx.compose.ui.unit.dp

/**
 * The head of an open roll's grid (owner, 2026-12-23): its own pocket stands over its photos, open and empty since they lie
 * under it, and shrinks into the bar's corner as they go up. Shares are of the way down to the bar.
 */
object HeadStyle {
    /** The bar left once it is all gone up, and Back's line at its top. */
    val bar = 84.dp
    val line = 72.dp
    /** The pocket at rest against Home's, and the air over its front: what a raised flap stands in, `flapAir` over its tip. */
    const val rest = 0.94f
    val air = 60.dp
    val flapAir = DS.Space.s
    val foot = DS.Space.l
    /** In the bar: this wide at most, no taller than this with its fan, its foot this far over the bar's, its air to the edge and to the keys. */
    val small = 100.dp
    val smallTall = 62.dp
    val smallFoot = DS.Space.m
    val smallEnd = DS.Space.sm
    val smallAir = DS.Space.s
    /** Fewer than this many rows left in sight under it, the pocket stands in the bar from the start. */
    const val rowsLeast = 1.5f

    /** The keys are gone within this much of the way, before the pocket reaches their corner; the name comes at its end. */
    const val keysFrom = 0.02f
    const val keysGone = 0.16f
    const val nameFrom = 0.68f
    val nameRise = DS.Space.sm

    /** A photo goes into the pocket once it is this much of a tile under the bar, over this much more: tied to the finger. */
    const val hides = 0.8f
    const val rises = 0.4f
    /** How low in the pocket it starts, in the pocket's units, and how upright: it only fans out as it comes up. */
    const val sunk = 112f
    const val clears = 28f
    const val fanFrom = 0.3f
    const val shows = 0.3f

    /** Going home, the photos it filled with go down again within this much of the way, and Home's own come up over the rest. */
    const val empties = 0.4f

    /** Let go between its two places it goes to the nearer one, once the hand has been still this long. */
    const val settleMs = 90L
    const val settlesDown = 0.42f
}

package fr.courtillon.onimobile.ds

import androidx.compose.ui.unit.dp

/**
 * The head of an open roll's grid (owner, 2026-12-24, « Tranches »): its own pocket stands over its photos, empty since
 * they lie under it, and lies down as they go up, its spine then the roll's title under Back and the keys.
 */
object HeadStyle {
    /** Back's line, the keys at its end, and what the bar keeps under the spine. */
    val line = 72.dp
    val barAir = DS.Space.s
    /** The pocket at rest against Home's, and the air over its front: what a raised flap stands in, `flapAir` over its tip. */
    const val rest = 0.72f
    val air = 20.dp
    val flapAir = DS.Space.s
    val foot = DS.Space.l
    /** How far over its foot the eye stands, at rest and once it lies in the bar. */
    val eye = 56.dp
    val eyeLying = 24.dp
    /** It lies whole within this much of the way. */
    const val lies = 0.75f
    /** On the phone's side its spine lies on Back's own line, at most this wide, before the room of the keys. */
    val sideMost = 300.dp
    val keysRoom = 244.dp
    /** The ground's fade under the bar. */
    val fade = DS.Space.m
    /** Fewer than this many rows left in sight under it, the pocket lies in the bar from the start. */
    const val rowsLeast = 1.5f

    /** How low in the pocket a print starts, in the pocket's units, and how upright: it only fans out as it comes up. */
    const val sunk = 112f
    const val clears = 28f
    const val fanFrom = 0.3f
    const val shows = 0.3f
    /** Going home, Home's prints come up in it past this much of the way. */
    const val empties = 0.4f

    /** Let go between its two places it goes to the nearer one, once the hand has been still this long. */
    const val settleMs = 90L
    const val settlesDown = 0.42f
}

/** A pocket put away on Home once its export is done with: a spring over its whole way. */
object HomewardStyle {
    const val swings = 0.85f
    const val damping = 0.95f
    /** It lies back by so many degrees at the middle of its way, thick within this share of it, and opens from here on. */
    const val leans = 58f
    const val thick = 0.2f
    const val opens = 0.55f
    /** The longest Home's place for it is waited for. */
    const val waitsMs = 600L
}

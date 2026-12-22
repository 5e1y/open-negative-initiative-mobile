package fr.courtillon.onimobile.ds

/**
 * A roll opened from Home (owner, r31, then 2026-12-22): its pile glides to the screen's middle, its film
 * drawn under it through the light, a frame for each photo loaded, then every print is dealt from the pile onto its own tile of the grid.
 */
object ArrivalStyle {
    /** Home goes under the ground as the pile leaves it. */
    const val veilInMs = 220
    /** The pile's middle at this share of the window's height, its name and bar under it. */
    const val centreY = 0.42f
    /** The name, then the film, this far under the pile; the film at least this far from the screen's foot. */
    val nameGap = DS.Space.m
    val filmGap = DS.Space.xl
    val filmFoot = DS.Space.l
    /** The film comes in only once the wait has lasted this long: a roll quickly read is dealt with no film. */
    const val filmAfterMs = DS.Motion.waitMs
    /** Once out, the film is seen for this long at least, so it never flickers. */
    const val filmHeldMs = 500L
    /** The film runs off by its end over this share of the deal. */
    const val filmOut = 0.3f
    /** The longest the deal waits on tiles once the grid is there: the prints still drawn then stay out of it. */
    const val loadMostMs = 8000L
    /** The deal: each print leaves within `spreadMs`, in a shuffled order, and takes `flyMs` to land. */
    const val spreadMs = 560
    const val flyMs = 620
    /** The pile as drawn fades into the deck it is dealt from over this share of the deal. */
    const val pileOut = 0.12f
    /** The ground lifts off the grid over this share of the deal. */
    const val groundOut = 0.4f
    /** A print in the air bows off its line by this share of its way, rises by `rise` at the middle, and leans up to `lean`°. */
    const val arc = 0.14f
    const val rise = 0.08f
    const val lean = 9f
    /** Each print's start drawn this far either way of its turn in the order, as a share of one turn. */
    const val jitter = 0.6f
}

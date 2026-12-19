package fr.courtillon.onimobile.ds

/**
 * A roll opened from Home (owner, r31): its pile glides to the screen's middle over a bar while its photos load, then
 * every one of its prints is dealt from the pile onto its own tile of the grid.
 */
object ArrivalStyle {
    /** Home goes under the ground as the pile leaves it. */
    const val veilInMs = 220
    /** The pile's middle at this share of the window's height, its name and bar under it. */
    const val centreY = 0.42f
    /** The name, then the bar, this far under the pile, and the bar's width at most. */
    val nameGap = DS.Space.m
    val barGap = DS.Space.m
    val barMost = DS.Space.xxl * 4
    /** The share of the bar the roll's own opening takes; its tiles drawn take the rest. */
    const val opened = 0.15f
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

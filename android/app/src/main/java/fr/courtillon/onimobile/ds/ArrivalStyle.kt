package fr.courtillon.onimobile.ds

/**
 * A roll opened from Home: its own pocket drops to the foot of the screen, its photos leave it one by one for their place
 * on the grid as each is ready, it sinks as the rows come down to it, then comes up in the head. Times are in seconds.
 */
object ArrivalStyle {
    /** Where the pocket waits: its foot at this share of the window's height, what is read said under it, this large, leant back this much. */
    const val dockAt = 0.9f
    const val dockScale = 0.8f
    /** It takes at most this much of the screen's height, on a phone on its side. */
    const val dockTall = 0.5f
    const val dockRise = 16f
    /** The spring that takes it there, let go after `dropFrom`: its one small bounce. */
    const val dropFrom = 0.06f
    const val dropSwings = 1.45f
    const val dropDamping = 0.62f
    /** Home's other pockets leave past the near edge, this many of its height away, as the ground comes over them. */
    const val partOver = 0.55f
    const val partBy = 0.45f
    const val groundFrom = 0.08f
    const val groundBy = 0.34f
    /** The ground lifts off the grid once it is laid. */
    const val groundOut = 0.2f

    /** The first photo leaves this long after the tap, the next ones at most this far apart. */
    const val firstLeaves = 0.36f
    const val turnMost = 0.09f
    /** The fan closes up by half as it drops; the prints left spread its mouth. */
    const val fanned = 0.55f
    /** The pocket follows the rows down on a spring with no bounce, this quick, and has gone at this much of its height. */
    const val sinks = 7f
    const val gone = 1.35f
    /** The empty pocket then slides under the photos laid to the grid's head, on a spring that passes its place by a hair. */
    const val riseSwings = 0.95f
    const val riseDamping = 0.78f
    const val riseLasts = 1.3f
    /** The head's keys come between these seconds of it. */
    const val keysFrom = 0.3f
    const val keysBy = 0.65f
    /** Waited for past a grace, the fan gathers to this much of its spread, then opens with the share of the roll read, this quick. */
    const val readShut = 0.12f
    const val reads = 6f
    /** With nothing ready for this long, the fan breathes. */
    const val restsAfter = 0.7f
    /** The longest the next photo is waited for: those still to come then show where they lie. */
    const val loadMost = 8f
}

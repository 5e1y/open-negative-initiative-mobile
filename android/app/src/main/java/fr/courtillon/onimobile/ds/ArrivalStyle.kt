package fr.courtillon.onimobile.ds

import androidx.compose.ui.unit.dp

/**
 * A roll opened from Home: its own pocket drops to the foot of the screen, its photos leave it one by one for their place
 * on the grid as each is ready, and it sinks as the rows come down to it. Times are in seconds.
 */
object ArrivalStyle {
    /** Where the pocket waits: its foot at this share of the window's height, this large, leant back this much. */
    const val dockAt = 0.93f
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
    /** The sticker's way to the grid's head, how high it arcs, and how often it turns over. */
    const val stickerFlies = 0.7f
    val stickerArc = 56.dp
    const val stickerTurns = 360f
    /** With nothing ready for this long, the fan breathes. */
    const val restsAfter = 0.7f
    /** The longest the grid's photos are waited for: those still to come then show where they lie. */
    const val loadMost = 8f
}

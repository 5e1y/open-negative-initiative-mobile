package fr.courtillon.onimobile.ds

import androidx.compose.ui.unit.dp

/**
 * Home's shelf (owner, 2026-12-24, « Tranches »): the rolls' pockets lie one over the other, seen by their spines, and the
 * one the scroll brings to its middle stands up with its prints. Distances are down the screen, `p` counted in rolls.
 */
object ShelfStyle {
    /** From one spine to the next, which is what the finger scrolls for a roll. */
    val step = 92.dp
    /** The air the one standing takes under its foot, and what it leaves between its prints and the spine over it. */
    val under = 26.dp
    val over = 8.dp
    /** The eye: this share of the way down once a roll is past, and that much under the first one's foot before; the foot of the one standing is `foot` under it. */
    const val eye = 0.45f
    val eyeFirst = 33.dp
    val foot = 104.dp
    /** A pocket is lying again this share of a step from the middle. */
    const val rises = 1.15f
    /** Its sheets are made and its prints read this many steps from the middle. */
    const val near = 2.2f
    /** What a finger touches of one lying: this much over its spine and under it. */
    val touchOver = 30.dp
    val touchUnder = 12.dp
}

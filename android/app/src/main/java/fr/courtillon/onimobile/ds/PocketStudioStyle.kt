package fr.courtillon.onimobile.ds

import androidx.compose.ui.unit.dp

/** The pocket's own screen: its pocket held large, the choices it is made of under it. */
object PocketStudioStyle {
    /** The pocket's widest, the air it keeps above and under, and how far it is turned as it comes in. */
    val most = 460.dp
    val air = DS.Space.s
    const val comes = -26f
    /** The hand let go, the pocket turns back on a spring that never passes its place. */
    const val backStiffness = 81f
    const val backDamping = 1f

    /** A choice: a small pocket or a swatch of paper, on a plate once taken, its name under it. */
    val shape = 92.dp
    val shapeTall = shape * (PocketShape.tallest / PocketStyle.wide)
    val paper = 56.dp
    val plate = DS.Space.xs
    val corner = DS.Corner.well
    /** The blank prints a small pocket holds. */
    const val prints = 3
    /** The small pockets take a new paper once the large one has it, from the one taken outward, in milliseconds. */
    const val waveAfter = 320
    const val waveStep = 24
    /** The next draw is made once the hand has rested this long. */
    const val aheadAfter = 700

    fun wave(from: Int) = waveAfter + waveStep * from
}

package fr.courtillon.onimobile.ds

import androidx.compose.ui.unit.dp

/** The pocket's own screen: its pocket held large, the choices it is made of under it. */
object PocketStudioStyle {
    /** The pocket's widest, and the air it keeps above and under. */
    val most = 460.dp
    val air = DS.Space.s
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
    const val waveAfter = 60
    const val waveStep = 24
    /** A draw stops on the last of so many pockets, made once the hand has rested this long; the rows follow it over `rowMs`. */
    const val passes = 4
    const val aheadAfter = 700
    const val rowMs = 1500

    /** A closed pocket changed for another opens over this share of its time, so the choice shows at once. */
    const val hurried = 0.4f

    fun wave(from: Int) = waveAfter + waveStep * from
}

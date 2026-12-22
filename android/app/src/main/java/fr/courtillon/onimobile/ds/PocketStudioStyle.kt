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
    /** The blank prints a small pocket holds, and how open they stand. */
    const val prints = 3
}

package fr.courtillon.onimobile.ds

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** A photo developing in: how long the one left is held, the wait's grace, and what stands in until its frame lands. */
object DevelopStyle {
    /** The photo left stays this long, so an open that lands within it shows nothing in between. */
    const val holdMs = 120L
    /** The wait's grace: past it with no tile to stand in, the photo's empty shape breathes. */
    const val voidMs = 300L
    /** The stand-in tile's blur, cleared as the frame surfaces. */
    val blur = 12.dp
    /** The grey the photo's empty shape breathes to, from `Colour.raised`. */
    val breathTo = Color(0xFF202020)
    /** `SURFACE` and `BREATH` in milliseconds, and the crossfade a reduced motion leaves on. */
    const val surfaceMs = 220
    const val breathMs = 1600
    const val crossfadeMs = 90
}

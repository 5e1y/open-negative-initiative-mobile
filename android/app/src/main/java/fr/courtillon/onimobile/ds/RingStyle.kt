package fr.courtillon.onimobile.ds

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** The ring an export draws on its key (`exportRing`): a thin stroke inside the cap's face, and its done check. */
object RingStyle {
    val width = 2.dp
    /** From the face's own outline to the stroke's outer edge. */
    val inset = 3.dp
    val track = Color(0x33FFFFFF)
    val arc = Color(0xF2FFFFFF)
    /** A ring stopped short of its end: frozen, in the ink of what no longer moves. */
    val halted = DS.Ink.secondary
    /** The arc catching up with the work: no travel in space, so a plain ease out. */
    const val fillMs = 240
    /** The check held on the key once the arc has closed, then the glyph's return. */
    const val holdMs = 3000L
    const val returnMs = 220
    /** The check grows from this share of its size. */
    const val checkFrom = 0.6f
    // stand-in for w1-06: the direction's POP spring, damping ratio and stiffness.
    const val popDamping = 0.55f
    const val popStiffness = 1542f
}

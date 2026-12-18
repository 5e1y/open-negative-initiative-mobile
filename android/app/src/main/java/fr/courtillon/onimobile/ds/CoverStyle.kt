package fr.courtillon.onimobile.ds

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** Home's one light besides its key: the last roll's own cover, a faint glow round it. */
object HaloStyle {
    /** How far the glow reaches past the cover, fading to the ground at its end. */
    val spill = 24.dp
    /** The glow's fall along its spill, from the cover's edge to its end: how far out, and what is left of it there. */
    val fall = listOf(0f to 1f, 0.25f to 0.5625f, 0.5f to 0.25f, 0.75f to 0.0625f, 1f to 0f)
    const val alpha = 0.18f
    /** The cover's colour held back: its saturation, then its chroma in CIELAB. */
    const val saturation = 0.7f
    const val chroma = 18f
    /** The brightest grey the glow may reach on the ground, a white cover included. */
    val ceiling = Color(0xFF2A2A2A)
    /** The cover is read this small on its long side, in pixels: its light, not its picture. */
    const val side = 24
    const val fadeMs = 400
}

/** A cover turning from the negative into its print, the first time a session shows it. */
object CoverDevelopStyle {
    const val ms = 600
    /** A tile comes up from the bare film over its develop's first moments. */
    const val fadeMs = 120
    /** A cover's tiles follow one another, and covers shown together too, up to a cap. */
    const val tileStagger = 80
    const val cardStagger = 40
    const val cardStaggerCap = 240
    /** The orange of a colour negative's base, and how much of it tints the negative. */
    val mask = floatArrayOf(1f, 0.62f, 0.38f)
    const val maskStrength = 0.7f
    /** A cover whose mean saturation lies under this is black and white: its negative has no mask. */
    const val bwSaturation = 0.06f
    /** A print rewritten by an edit rises over the one shown. */
    const val swapMs = 160
}

package fr.courtillon.onimobile.ds

import androidx.compose.ui.unit.dp

/** The crop's tool on the stage: the photo whole under an upright frame, and the formats over the angle. */
object CropStyle {
    /** The whole photo's long side as it first comes, and once magnified past it, in pixels. */
    const val first = 1600
    const val sharp = 3072
    /** The frame's sides off the stage's: clear of the edge a finger goes back from, and of the bar and the formats. */
    val side = 20.dp
    val ends = DS.Space.xs
    /** What is left of the photo outside its frame. */
    const val outside = 0.3f
    /** A handle held this far past the frame's own room has the photo recede, at its fastest there, by this share of the frame a second. */
    val beyond = 22.dp
    const val recedes = 1.1f
    /** In the middle of the frame, this share of each side is never a handle's, so a thin one still slides the photo. */
    const val middle = 0.5f
    /** The photo comes over the engine's own as the tool opens, and goes back to it. */
    const val comesMs = 140
    /** A screen reader's step on the frame, a share of its size. */
    const val nudge = 0.1f
    /** The angle's last figure, in degrees: what a press of − or + adds. */
    const val step = 0.1

    // A format's key: its shape, then its name
    val glyph = 14.dp
    val glyphLine = 1.5.dp
    /** A free frame's corners, a share of its side. */
    const val glyphArm = 0.3f
    val glyphGap = DS.Space.xs
    /** Reset's key off the screen's side. */
    val resetSide = DS.Space.s
}

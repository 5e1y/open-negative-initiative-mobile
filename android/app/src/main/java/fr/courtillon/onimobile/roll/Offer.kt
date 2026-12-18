package fr.courtillon.onimobile.roll

import androidx.compose.ui.graphics.ImageBitmap
import fr.courtillon.onimobile.ds.OrientStyle

/**
 * The open photo's orientation offered to the roll's `apart` other photos, as the notice under the bar says it: its
 * `turns` and `mirrored`; then `turned`, how many it turned, once taken; then `undone`, what its Undo took back.
 */
data class Offer(
    val apart: Int,
    val turns: Int,
    val mirrored: Boolean,
    val turned: Int? = null,
    val undone: String? = null,
    /** Bumped each time it is said anew, so the same words restart their life. */
    val serial: Int = 0,
) {
    /** Still an offer: neither taken nor taken back. */
    val pending get() = turned == null && undone == null
}

/**
 * Whether the roll is offered the open photo's orientation: `apart` of its other photos stand otherwise, enough of
 * its `frames` (the flat-field left out) to be worth one tap, and it was never `seen` on this roll.
 */
fun offered(apart: Int, frames: Int, seen: Boolean = false): Boolean =
    !seen && frames > OrientStyle.minFrames && apart >= OrientStyle.minApart

/** What lays one tile onto another: flipped left to right if `flipped`, then turned `degrees` clockwise. */
data class Turn(val degrees: Float, val flipped: Boolean) {
    /** What takes it back. */
    fun back() = if (flipped) this else Turn(-degrees, false)

    companion object {
        /**
         * From a photo at `q0` quarter turns, mirrored `m0`, to one at `q1`, `m1`, the shorter way round. The engine
         * counts its quarter turns counter-clockwise and mirrors the turned picture, so a mirror reverses them.
         */
        fun between(q0: Int, m0: Boolean, q1: Int, m1: Boolean): Turn {
            val quarters = (q1 - q0).mod(4).let { if (it == 3) -1 else it }
            return Turn((if (m1) quarters else -quarters) * OrientStyle.quarter, m0 != m1)
        }
    }
}

/**
 * The roll's turn as the strip plays it: `by` what each tile turns, none where the roll's photos stood unalike and
 * only fade to their new tile; `old` the tiles as they stood.
 */
data class Wave(val serial: Int, val by: Turn?, val old: Map<Int, ImageBitmap>)

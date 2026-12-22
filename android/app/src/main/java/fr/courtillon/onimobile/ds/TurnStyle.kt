package fr.courtillon.onimobile.ds

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** The runs a turned dial plays beside `Motion`'s springs. */
object TurnMotion {
    /** HANDOVER, one thing giving its place to another, and FADE, a state crossing over. */
    const val fadeMs = 160
}

/** A slider's key beside its name: a chip on the carousel's row, a small keycap on the readout's first line. */
object ChipStyle {
    val height = 20.dp
    val padX = 8.dp
}

/** A slider's rest: its mark on the track, the knob caught by it, the key that brings it back. */
object RestStyle {
    /** The rest's mark (direction §4.9): 2 × 12 dp in `ink`. */
    val tick = 2.dp
    val ink = DS.Colour.ink
    /** The reset key, shown once the value is this share of the track off its rest; it comes in from `enter` of its size. */
    val key = 24.dp
    val glyph = 16.dp
    const val enter = 0.8f
}

/** A slow hand's fine mode: when it comes and goes, its caption, the ruler under the knob. */
object FineStyle {
    /** Entered once the hand's gain has stayed under `enter` for `holdMs`, left as it passes `leave`. */
    const val fadeMs = 150
    /** The ruler: this far either side of the knob, a tick a `pitch`, every `major`th taller, moving `magnify` times the knob. */
    val reach = 48.dp
    val pitch = 6.dp
    val tick = 5.dp
    val tall = 9.dp
    val line = 1.dp
    const val magnify = 5f
    val ink = Color(0x47FFFFFF)
    /** The share of `reach` at each end over which the ticks fade out. */
    const val edge = 1f / 3
}

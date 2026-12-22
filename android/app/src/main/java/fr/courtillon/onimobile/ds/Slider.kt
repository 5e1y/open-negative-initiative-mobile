package fr.courtillon.onimobile.ds

import androidx.compose.ui.graphics.Color

/** How a slider fills from its rest to its value: the track's fill, a tint's ramp, two ends' gradient, or metal. */
sealed interface SliderFill {
    data object Level : SliderFill
    data class Ramp(val tint: Color) : SliderFill
    data class Bipolar(val low: Color, val high: Color) : SliderFill
    data object Metal : SliderFill
}

/** What a hand does to a slider; the owner holds the value and writes the readout. */
interface SliderHand {
    /** The hand on the slider, once as a drag begins, before its first `slide`. */
    fun grab()
    /** The value at `position` on the track, 0 to 1, at every move of a held drag. */
    fun slide(position: Float)
    /** The hand off the slider. */
    fun release()
    /** A double tap: back where the desktop's double click returns it. */
    fun reset()
}

package fr.courtillon.onimobile.ds

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import kotlin.math.sqrt
import uniffi.oni_mobile_ffi.FilmFormat

/** The frames a film may hold, each drawn as its outline at its true proportions, the way its camera is held level. */
object FrameFormatStyle {
    /** Every outline covers the ground of a square this wide, the panoramic one the longest. */
    val side = 18.dp
    val room = 32.dp
    val tall = 24.dp
    val stroke = 1.5.dp
    val corner = 2.dp
    /** Left to the scans, the frame is its four corners alone, each this share of its sides. */
    const val corners = 0.3f
    /** A choice's least width, and the air on both sides of its name. */
    val cell = DS.Touch.target
    val pad = DS.Space.s
    /** The row's ends from the screen's sides, a name's air counted in, and the air over it. */
    val ends = FilmStepStyle.side
    val over = DS.Space.sm

    /** The gate's width over its height; left to the scans, a 24×36's. */
    fun ratio(f: FilmFormat?): Float = when (f) {
        null, FilmFormat.FULL -> 36f / 24f
        FilmFormat.HALF -> 18f / 24f
        FilmFormat.SIX_FOUR_FIVE -> 42f / 56f
        FilmFormat.SIX_SIX -> 1f
        FilmFormat.SIX_SEVEN -> 70f / 56f
        FilmFormat.SIX_NINE -> 84f / 56f
        FilmFormat.PANORAMIC -> 65f / 24f
    }

    /** The outline's size for `f`, `side` pixels being its square's. */
    fun outline(f: FilmFormat?, side: Float): Size = sqrt(ratio(f)).let { Size(side * it, side / it) }
}

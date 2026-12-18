package fr.courtillon.onimobile.ds

/**
 * Where the `k`th perforation in view starts, from a film strip's left edge: holes `pitchPx` apart from the first frame
 * on, the scroll at `first` cells of `cellPx` and `offsetPx` more, the start padding `padPx` before them.
 */
fun holeX(k: Int, first: Int, offsetPx: Float, cellPx: Float, padPx: Float, pitchPx: Float, holePx: Float): Float {
    val phase = (first * cellPx + offsetPx - padPx).mod(pitchPx)
    return k * pitchPx - phase + (pitchPx - holePx) / 2
}

package fr.courtillon.onimobile.ds

/** Negatives turned to positives where they lie on the grid, one after the other. Times are in seconds. */
object ConversionStyle {
    /** The first turns once this share of the photos in sight has landed. */
    const val beginsAt = 0.6f
    /** One photo's turn: the positive comes over it from one side behind a soft edge this share of the tile wide. */
    const val turns = 0.62f
    const val edge = 0.45f
    /** It lifts off the grid meanwhile: larger by this, its top tipped back by this many degrees, seen from this far. */
    const val lifts = 0.05f
    const val tips = -9f
    const val eye = 8f
    /** The photos start at most this far apart, and the grid rests this long once the last has turned. */
    const val turnMost = 0.16f
    const val rests = 0.3f
    /** The longest a positive is waited for: the grid then opens, the tiles still to come landing on it. */
    const val loadMost = 4f
    /** With animations off, every positive fades in at once over this. */
    const val fades = 0.25f
}

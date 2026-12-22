package fr.courtillon.onimobile.ds

/**
 * How long each of the app's waits lasts once its work is done, in seconds: ours to choose, for the pleasure of it, and
 * set here alone. A slower phone's work leads instead, each picture leaving as it is ready.
 */
object Pace {
    /** A roll opened from Home, from the tap to its last photo laid. */
    const val opening = 2.2f
    /** A roll turned from negative to positive, from the first photo to the last in sight. */
    const val converting = 2.4f
    /** A roll exported, from the first photo taken off the grid to the pocket shut. */
    const val exporting = 4.2f

    /** How long after one of `n` starts the next does, for all to have started within `within`, no slower than `most`. */
    fun turn(n: Int, within: Float, most: Float): Float = if (n < 2) most else (within / (n - 1)).coerceIn(0f, most)
}

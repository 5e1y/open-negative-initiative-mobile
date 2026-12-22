package fr.courtillon.onimobile.ds

/** Preparing's pace: what it says and when, and how often it asks the engine. */
object PreparingStyle {
    /** The least time between two readings of the progress aloud. */
    const val countSayMs = 10_000L
    /** The frames measured before the finish is said, and the progress poll's pace on screen. */
    const val etaAfter = 3
    const val pollMs = 150L
    /** A Prepare begun this lately brings its pocket; one come back to has its photos laid already. */
    const val freshMs = 600L
}

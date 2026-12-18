package fr.courtillon.onimobile.ds

/** A cover flown to its photo's place and back: what the flight alone measures. */
object FlightStyle {
    /** The editor's bar and strip wait this long after take-off, then fade in. */
    const val chromeDelayMs = 120L
    /** The frames a photo flown back waits for its cover to be laid before it fades where it stands. */
    const val patience = 3
    /** The flight is down once every edge lies this near its place, in pixels. */
    const val settled = 0.5f
}

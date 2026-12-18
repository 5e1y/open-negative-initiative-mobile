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

// stand-in for w1-06
/** The SHEET spring and the two opacity runs `DS.Motion` holds under these names once w1-06 lands. */
object FlightMotion {
    const val sheetDamping = 0.88f
    const val sheetStiffness = 380f
    const val dissolveMs = 220
    const val handoverMs = 160
}

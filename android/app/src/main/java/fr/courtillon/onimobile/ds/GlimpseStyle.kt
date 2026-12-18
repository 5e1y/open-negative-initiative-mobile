package fr.courtillon.onimobile.ds

/** A frame's glimpse while its reading is awaited: how dim it stands, and how the frame read takes over from it. */
object GlimpseStyle {
    const val high = 0.60f
    /** ARRIVAL, the frame's opacity over its glimpse, in milliseconds. */
    const val handoverMs = DS.Motion.arrivalMs
    /** The slot's shape before any frame was read: a 35 mm frame on its side. */
    const val aspect = 1.5f
}

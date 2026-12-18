package fr.courtillon.onimobile.ds

/** A frame's glimpse while its reading is awaited: how dim it breathes, and how the frame read takes over from it. */
object GlimpseStyle {
    const val low = 0.45f
    const val high = 0.60f
    /** BREATH, there and back, and HANDOVER, the frame's opacity over its glimpse, in milliseconds. */
    const val breathMs = 1600
    const val handoverMs = 160
    /** The slot's shape before any frame was read: a 35 mm frame on its side. */
    const val aspect = 1.5f
}

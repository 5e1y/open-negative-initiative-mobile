package fr.courtillon.onimobile.ds

/** The photo's still handed from one surface to the next as the phone turns. */
object HandoffStyle {
    /** The longest the turn waits for the screen's own pixels, and the still for the live frame under it. */
    const val captureMs = 50L
    const val timeoutMs = 800L
    /** The bar and the strip come in their new places once the still has set off. */
    const val chromeDelayMs = 80L
    // stand-in for w1-06: DS.Motion.sheetDamping, sheetStiffness and handoverMs.
    const val sheetDamping = 0.88f
    const val sheetStiffness = 380f
    const val handoverMs = 160
}

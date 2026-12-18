package fr.courtillon.onimobile.ds

/** The photo's still handed from one surface to the next as the phone turns. */
object HandoffStyle {
    /** The longest the turn waits for the screen's own pixels (a frame), and the still for the live frame under it. */
    const val captureMs = 16L
    const val timeoutMs = 800L
    /** The bar and the strip come in their new places once the still has set off. */
    const val chromeDelayMs = 80L
    /** SHEET's spring and HANDOVER's run. */
    const val sheetDamping = DS.Motion.chromeDamping
    const val sheetStiffness = DS.Motion.chromeStiffness
    const val handoverMs = DS.Motion.arrivalMs
}

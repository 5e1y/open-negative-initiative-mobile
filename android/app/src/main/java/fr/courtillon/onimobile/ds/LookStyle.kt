package fr.courtillon.onimobile.ds

/** The held look's key over the tools: a compact disc of the photo it was copied from, and its way into it. */
object LookStyle {
    val disc = DS.ButtonStyle.compact
    val ring = DS.Stroke.emphasis
    val glyph = DS.ButtonStyle.icon
    /** The picture left on the photo it came from, where the key lets the look go. */
    const val own = 0.35f
    /** The photo going into its key: how long, and the last stretch of the way it fades over. */
    const val flyMs = 360
    const val fadeOver = 0.15f
}

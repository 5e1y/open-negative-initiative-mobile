package fr.courtillon.onimobile.ds

/** Preparing's band and its pace. */
object PreparingStyle {
    /** The least time between two readings of the progress aloud. */
    const val countSayMs = 10_000L
    /** The frames measured before the finish is said, and the progress poll's pace on screen. */
    const val etaAfter = 3
    const val pollMs = 150L
    /** Under the band: its count, the caption on leaving under it. */
    val progressTop = DS.Rhythm.content
    val leaveTop = DS.Rhythm.sectionBelow
    /** The band as large as its room: the photo measured across all but this each side, where its neighbours peek. */
    val peek = DS.Space.l
    /** On its side, the band's ends melt over this, inside the neighbours' peek so the photo measured is never dimmed. */
    val sideFade = DS.Space.l
    /** A photo's width over its height until the first scan tells the roll's own, and the narrowest a band's photo is. */
    const val shape = 1.5f
    const val shapeLeast = 0.66f
}

package fr.courtillon.onimobile.ds

/** The offer to measure the roll: a card in the unmeasured band's place over the photo, its two keys under its words. */
object AccuracyStyle {
    val lift = UnmeasuredStyle.lift
    val margin = UnmeasuredStyle.margin
    val radius = UnmeasuredStyle.radius
    val maxWidth = UnmeasuredStyle.maxWidth
    val padding = UnmeasuredStyle.padding
    /** Between the title and its note, and between the note and the keys. */
    val noteGap = DS.Space.xs
    val keysGap = DS.Space.m
}

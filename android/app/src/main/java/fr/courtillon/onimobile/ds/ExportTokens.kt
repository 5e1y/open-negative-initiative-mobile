package fr.courtillon.onimobile.ds

import androidx.compose.ui.unit.dp

/** A menu risen from a key: the lifted grey, each row a finger high, a breath from the key it answers. */
/** The menu card (direction §4.13): `surface`, corner 20, 240 to 280 wide, rows 56 with a 20 dp glyph. */
object MenuStyle {
    val radius = DS.Corner.card
    val row = DS.Touch.row
    val inset = DS.Rhythm.rowInset + DS.Rhythm.rowText
    val gap = DS.Space.s
    val narrowest = 240.dp
    val widest = 280.dp
    val glyph = DS.Touch.chevron
}

/** The line under the export's format: what the format is for and what it will weigh. */
object WeightStyle {
    /** HANDOVER, the crossfade of words that take each other's place. */
    const val handoverMs = DS.Motion.arrivalMs
    /** An export fits while it takes no more than this many tenths of the room left. */
    const val roomTenths = 9L
}

/** The Share key while its JPEG copies are made: the progress groove inside the cap, under its words. */
object ShareKeyStyle {
    val grooveSide = DS.ButtonStyle.padding
    val grooveFoot = DS.Space.s
}

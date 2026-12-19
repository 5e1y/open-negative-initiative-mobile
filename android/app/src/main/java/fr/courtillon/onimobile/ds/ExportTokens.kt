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
    /** A row is a key (r29): its corner, the air between two, and the air between two groups. */
    val key = DS.Corner.well
    val keyGap = DS.Space.xs
    /** A row held sinks to this share of its size, flat, as a key under the finger. */
    const val held = 0.98f
    val groupGap = DS.Space.s
    /** The air under a docked menu's last row, over the system's bar: its row inset and a step. */
    val foot = DS.Rhythm.rowInset + DS.Space.m
}

/** The line under the export's format: what the format is for and what it will weigh. */
object WeightStyle {
    /** An export fits while it takes no more than this many tenths of the room left. */
    const val roomTenths = 9L
}

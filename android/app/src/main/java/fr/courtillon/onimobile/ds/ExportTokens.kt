package fr.courtillon.onimobile.ds

import androidx.compose.ui.unit.dp

/** A menu risen from a key: the lifted grey, each row a finger high, a breath from the key it answers. */
object MenuStyle {
    val radius = 16.dp
    val row = DS.Touch.target
    val inset = DS.Space.m
    val gap = DS.Space.s
}

/** The line under the export's format: what the format is for and what it will weigh. */
object WeightStyle {
    /** HANDOVER, the crossfade of words that take each other's place. */
    const val handoverMs = DS.Motion.handoverMs
    /** An export fits while it takes no more than this many tenths of the room left. */
    const val roomTenths = 9L
}

/** The Share key while its JPEG copies are made: the progress groove inside the cap, under its words. */
object ShareKeyStyle {
    val grooveSide = DS.ButtonStyle.padding
    val grooveFoot = DS.Space.s
}

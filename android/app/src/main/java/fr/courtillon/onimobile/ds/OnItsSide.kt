package fr.courtillon.onimobile.ds

import androidx.compose.ui.unit.dp

/** A phone on its side: the room its screens keep from the glass, and how Home and Preparing are measured to it. */
object OnItsSide {
    /** A pane's side margin, and the least a key keeps above the screen's foot. */
    val gutterWide = DS.Space.m
    val keyFoot = DS.Space.l
    /** Home's last roll, a band between these ratios so the first row of covers under it is whole at rest. */
    const val heroWideMin = 2.2f
    const val heroWideMax = 3.4f
    /** A cover no narrower than this lets the grid take a fourth column. */
    val cardMinWide = 128.dp
    const val wideColumnsMax = 4
    /** How far a scrolled end melts into the canvas: Home's covers, a contained strip. */
    val homeFade = 32.dp
    val stripFade = DS.Space.l
    /** Stop hugs its word, never narrower than this; the roll's name holds this many lines. */
    val stopMin = 120.dp
    const val nameLines = 2
}

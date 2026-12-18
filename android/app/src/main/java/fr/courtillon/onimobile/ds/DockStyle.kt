package fr.courtillon.onimobile.ds

import androidx.compose.ui.unit.dp

/**
 * The island over the stage's end on a phone on its side: Settings, Export or the film base's request, the roll's
 * frames along its top.
 */
object DockStyle {
    /** Its width, and the narrower one a window under `narrowBelow` gets so the photo keeps its room. */
    val width = 360.dp
    val narrowWidth = 320.dp
    val narrowBelow = 640.dp
    /** Its air from the screen's edges, and the least it leaves between itself and the photo. */
    val margin = DS.Space.s + DS.Space.xs
    val photoGap = DS.Space.m
    val radius = 28.dp
    /** The roll's row, a frame in it, the title's row and its close key. */
    val rollRow = 56.dp
    val rollTile = 36.dp
    val titleRow = 48.dp
    val close = 40.dp
    /** A drag shuts it past this share of its travel, or flung faster than `closeFling` a second. */
    const val closeShare = 0.25f
    val closeFling = 1200.dp
    /** One mode's content fading into the next, with no slide. */
    const val modeFadeMs = 180
}

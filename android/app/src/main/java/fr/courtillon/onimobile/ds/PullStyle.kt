package fr.courtillon.onimobile.ds

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** The strip's pull that draws the Settings sheet: where a release opens it, the grab pill. */
object PullStyle {
    /** A release past this share of the way opens the sheet, or a flick this fast, in dp a second. */
    const val share = 0.30f
    val fling = 800.dp
    /** The grab pill, a sheet's handle: its width at rest and under the finger, its height, its ink. */
    val handle = 36.dp
    val handleHeld = 44.dp
    val handleHeight = 4.dp
    val handleInk = Color(0x3DFFFFFF)
}

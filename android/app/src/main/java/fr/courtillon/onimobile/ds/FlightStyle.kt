package fr.courtillon.onimobile.ds

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** A print flown between its pile and the stage, and back (home.md §8): what the flight alone measures. */
object FlightStyle {
    /** A pile's print flying to its tile bows off the straight line by this share of its way at the middle, as Material's arcs. */
    const val arc = 0.12f
    /** The editor's bar and strip wait this long after take-off, then fade in. */
    const val chromeDelayMs = 120L
    /** The frames a photo flown back waits for its print to be laid before it fades where it stands. */
    const val patience = 12
    /** The print turning into the photo's preview as it leaves, the desktop's tile cross-fade. */
    const val crossFadeMs = 150
    /** A still of the flight shows the print turned whole by this share of the way, its cross-fade's in a flight. */
    const val crossFadeShare = 4f
    /** The flight is down once every edge lies this near its place, in pixels. */
    const val settled = 0.5f
    /** The share of the way, nearest the pile, over which border, corners, lean and shadow change. */
    const val shed = 0.4f
    /** How far toward its pile the photo travels at a full held back swipe. */
    const val peekReach = 0.35f
    /** The swipe's progress by which Home has wholly covered the editor. */
    const val peekChrome = 0.6f
    /** Each print under a pile's top one leaves this long after the one above it, for its own photo's place. */
    const val mateLagMs = 45L
    /** A print in the air is this much larger than at rest; it sets down from it. */
    const val lift = RollStyle.lift
    /** A print in the air's shadow (direction §2.2's floating shadow). */
    val airShadowY = 4.dp
    val airShadowBlur = 16.dp
    val airShadow = Color.Black.copy(alpha = 0.6f)
}

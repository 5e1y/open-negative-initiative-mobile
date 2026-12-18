package fr.courtillon.onimobile.ds

import androidx.compose.ui.unit.dp

/**
 * The strip's gate (direction §4.10): four corner brackets fixed at the strip's centre, round the frame resting there,
 * `clear` outside its tile; locked in `ink` with long arms when that frame is the photo on stage and the roll is still,
 * loose in `ink2` with short arms otherwise, the two on one CHROME share. Their length along the run follows the frame
 * passing under them.
 */
object GateStyle {
    /** Portrait tiles stand this far apart, the column's `columnGap`: room for the brackets' side arms and their halo. */
    val gap = DS.Space.s                                   // 8 (was StripStyle.gap, 4)
    /** From the tile's edge to the stroke's inner edge. */
    val clear = 2.dp
    val stroke = DS.Stroke.emphasis                        // 2
    /** A keyline in the ground each side of the stroke, so it reads over a passing picture. */
    val halo = DS.Stroke.hairline                          // 1 each side: 4 wide under the 2 dp stroke
    val haloInk = DS.Colour.ground
    /** Corner on the stroke's centre line: tile 2 + clear 2 + half stroke 1 = 5. */
    val radius = DS.StripStyle.radius + clear + stroke / 2
    /** Each arm's length from the corner's bounding point along its edge, locked and loose; never under `radius`. */
    val arm = 10.dp
    val armLoose = 6.dp
    val ink = DS.Colour.ink                                // #EDEDED, locked
    val looseInk = DS.Colour.ink2                          // #ADADAD, loose
    /** A mismatch at rest loosens the gate only once it has held this many frames: a re-lay never flickers it. */
    const val settleFrames = 2
}

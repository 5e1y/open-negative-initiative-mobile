package fr.courtillon.onimobile.ds

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * A photo its roll never measured: grey and a little faded over a hollow dot in the strip, its tile on the stage and
 * a band at the photo's foot holding the key that measures it.
 */
object UnmeasuredStyle {
    /** The strip's tile, drawn without colour at this opacity, and what the stage's skeleton keeps of a frame's shape. */
    const val tileAlpha = 0.7f
    const val skeletonAspect = 1.5f
    /** The hollow dot a step out from the tile: under it in the row, on the photo's side in the column. */
    val dot = 6.dp
    val dotRing = 1.5.dp
    val dotGap = 4.dp
    val dotInk = Color(0xFFBFBFBF)
    const val dotOutMs = 200
    /** The measured photo's own tile crossfading over the grey one. */
    const val tileInMs = 160

    /** The band: a veil over the photo, this far above the stage's foot and from its sides. */
    val lift = 24.dp
    val margin = DS.Touch.edge
    val radius = 16.dp
    val minHeight = 52.dp
    val maxWidth = 420.dp
    val padding = 16.dp
    /** What the band keeps above and under its 40 dp key, which fills its least height. */
    val inset = 6.dp
    val gap = DS.Space.m
    /** How far the band rises as it comes, and how far a refused drag lifts it. */
    val rise = DS.Space.s
    val nudge = 4.dp

    /** The ring turning in the key once a measure has lasted this long. */
    const val spinnerAfterMs = 300L
    val spinner = 16.dp
    val spinnerStroke = 2.dp
    const val spinnerSweep = 270f
    const val spinnerTurnMs = 900

    /** The direction's SETTLE and POP springs, a damping ratio and a stiffness each. */
    const val settleDamping = DS.Motion.chromeDamping
    val settleStiffness = DS.Motion.chromeStiffness
    const val popDamping = Tokens.Motion.liftDamping
    val popStiffness = ZoomStyle.stiffness(Tokens.Motion.liftResponse)
}

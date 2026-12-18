package fr.courtillon.onimobile.ds

import androidx.compose.ui.unit.dp

/**
 * The measuring window's loupe: a neutral disc by the thumb while a grip is held, the grip point enlarged under the
 * window's own hairline, a small float's shadow under it.
 */
object LoupeStyle {
    val diameter = 96.dp
    /** Its size where the picture's slot is shorter than `smallBelow`. */
    val diameterSmall = 80.dp
    val smallBelow = 240.dp
    const val magnify = 2.5f
    /** Its centre this far above the finger, or beside it where no room is left above. */
    val lift = 104.dp
    /** How far it leans toward the picture's centre. */
    val nudge = 32.dp
    /** What it keeps from its layer's edges, and its own edge from the finger. */
    val margin = 8.dp
    val clear = 24.dp
    /** Its rim, the outermost of the disc. */
    val ring = DS.Stroke.emphasis
    val ringInk = DS.Colour.raised
    /** What lies past the picture's edge. */
    val ground = DS.Colour.ground
    val shadow = DS.VeilStyle.floatShadow
    val shadowBlur = DS.VeilStyle.floatBlur
    val shadowDrop = DS.VeilStyle.floatDrop
    /** A grip held this long shows it with no move; a tap never does. */
    const val holdMs = 120L
    /** The share of its size it opens from and closes toward. */
    const val openFrom = 0.6f
    const val closeTo = 0.9f
    /** GRAB opens and closes it, REVEAL has it follow, each a damping ratio and a stiffness. */
    const val grabDamping = Tokens.Motion.grabDamping
    val grabStiffness = ZoomStyle.stiffness(Tokens.Motion.grabResponse)
    const val revealDamping = Tokens.Motion.revealDamping
    val revealStiffness = ZoomStyle.stiffness(Tokens.Motion.revealResponse)
}

package fr.courtillon.onimobile.ds

import kotlin.math.PI

/** The roll turned as one: when its offer comes, how long each notice stays, and the wave its tiles turn in. */
object OrientStyle {
    /** The offer waits this long after the hand's last turn, so a second turn is not cut short. */
    const val afterMs = 400L
    /** It is offered only for this many other photos standing otherwise, on a roll of more than `minFrames`. */
    const val minApart = 2
    const val minFrames = 2
    /** How long the count of the photos turned stays, its Undo within reach. */
    const val doneMs = 5000L
    /** Each tile of the strip turns this long after the one before it. */
    const val staggerMs = 30L
    /** The tile's turn settles as `motion::SETTLE`, the fresh tile then crossing over the old. */
    const val damping = Tokens.Motion.settleDamping
    val stiffness = (2 * PI / Tokens.Motion.settleResponse).let { (it * it).toFloat() }
    const val handoverMs = 160
    /** With the phone's animations off, the fresh tile only fades in. */
    const val stillMs = 120
    /** A quarter turn, in degrees. */
    const val quarter = 90f
}

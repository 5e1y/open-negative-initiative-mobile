package fr.courtillon.onimobile.ds

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos

/** Preparing's beam, film and count: the tokens `DS.FilmStyle` does not hold yet. */
object PreparingStyle {
    /** The beam's pass ends this far down the window and waits there for its photo, then falls to the foot. */
    const val beamHold = 0.92f
    const val beamLandMs = 160
    val beamEasing = CubicBezierEasing(0.3f, 0f, 0.2f, 1f)
    /** A beam kept waiting breathes: its glow down to this share of white and back, on a sine of this period. */
    const val beamGlowLow = 0.10f
    const val beamBreathMs = 2500
    val breathEasing = Easing { ((1 - cos(PI * it)) / 2).toFloat() }
    /** The window's whites at rest, and their rise to full as a photo lands: in, held, back. */
    const val bracketRest = 0.72f
    const val brightInMs = 60
    const val brightHoldMs = 60L
    const val brightOutMs = 300
    /** A photo dissolving over the last when motion is reduced. */
    const val stillFadeMs = 200
    /** The least time between two ticks of photos landing. */
    const val tickGapMs = 250L

    /** The film's rails. Under the frame: a gap, the hole row, a gap, the edge print's band, a margin. */
    val railTop = 14.dp
    val railHoleDrop = 3.dp
    val printGap = 2.dp
    val printBand = 7.dp
    val printMargin = 2.dp
    val railBottom = railHoleDrop + DS.FilmStyle.holeHeight + printGap + printBand + printMargin
    /** The edge print: its face, its ink's share, the face's cap height in ems, where its two words are centred. */
    val printSize = 8.sp
    val printTracking = 0.04.em
    const val printInk = 0.8f
    const val printCap = 0.714f
    const val printFirst = 0.25f
    const val printSecond = 0.75f
    /** The arrow before a frame's number. */
    val arrowWidth = 4.dp
    val arrowHeight = 5.dp
    val arrowGap = 2.dp

    /** A figure turning over: its time, its travel, the wait of each higher figure, its dissolve when motion is reduced. */
    const val rollMs = 160
    val rollTravel = 8.dp
    const val rollCascadeMs = 60
    const val rollStillMs = 90
    /** A leading zero's share of white. */
    const val padInk = 0.22f
    /** The total beside the count, and the least time between two readings of the count aloud. */
    val total = 26.sp
    val totalGap = 6.dp
    const val countSayMs = 10_000L
}

package fr.courtillon.onimobile.ds

import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.pow

/** The strip's pull that draws the Settings sheet: where a release opens it, the sheet's spring, the grab pill. */
object PullStyle {
    /** A release past this share of the way opens the sheet, or a flick this fast, in dp a second. */
    const val share = 0.30f
    val fling = 800.dp
    /** The sheet's spring, under a key and after a release alike. */
    val sheet: SpringSpec<Float> = spring(dampingRatio = 0.88f, stiffness = 380f)
    /** The grab pill, a sheet's handle: its width at rest and under the finger, its height, its ink. */
    val handle = 36.dp
    val handleHeld = 44.dp
    val handleHeight = 4.dp
    val handleInk = Color(0x3DFFFFFF)
    // stand-in for w2-37: StripStyle.air, the band's top air, the pill in its middle.
    val air = DS.Space.m
    // stand-in for w2-37: StripStyle.back, what is left of the band while a dial turns.
    const val back = 0.30f

    // stand-in for w2-37: DS.Spring.grab.
    fun <T> grab(): SpringSpec<T> = spring(Tokens.Motion.grabDamping, (2 * PI / Tokens.Motion.grabResponse).pow(2).toFloat())
}

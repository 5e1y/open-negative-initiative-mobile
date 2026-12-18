package fr.courtillon.onimobile.ds

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// stand-in for w1-09: its DS.NoticeStyle, token for token, read as DS.NoticeStyle until DS.kt holds it.
val DS.NoticeStyle: NoticeTokens get() = NoticeTokens

/** A passing fact on the chrome's edge: a pill that floats in, stays its life and leaves, or is swiped away. */
object NoticeTokens {
    val height = 44.dp
    val padH = DS.Space.m
    val padV = 12.dp
    val glyph = 16.dp
    val gap = DS.Space.s
    val minWidth = 160.dp
    val maxWidth = Tokens.Control.noticeWidth
    /** How far under the chrome's edge it rests. */
    val below = DS.Space.s
    val glyphInk = Color(0xFFBFBFBF)
    val ink = Color(0xFFE6E6E6)
    val text = 14.sp
    /** It comes down from `slide` above its rest, and leaves `exit` up. */
    val slide = Studio.Surfaces.noticeSlide.dp
    val exit = 12.dp
    /** Its life: a short line, a long one (past `long` characters), one with an action. */
    const val life = 2400L
    const val longLife = 3200L
    const val actionLife = 4000L
    const val long = 40
    /** A swipe up past this, or any fling up, sends it away. */
    val swipe = 16.dp
    const val damping = 0.8f
    const val stiffness = 400f
    const val exitMs = 180
    const val swapMs = 150
}

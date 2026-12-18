package fr.courtillon.onimobile.ds

import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** The phone's glyph family: one box, one stroke, the mirror's axis a touch finer; Close and a chevron in smaller boxes. */
object IconStyle {
    val side = 24.dp
    const val view = 24f
    const val stroke = 1.75f
    const val axis = 1.5f
    const val close = 18f
    const val chevron = 16f
}

/** A bar's key under the hand: its round veil, its glyph giving way, a lit key's floor, a refusal's shake. */
object BarKeyStyle {
    /** The press on a bare key, a round light growing from `veilFrom` of its size; on a lit key, its floor darkened. */
    val pressVeil = Color(0x14FFFFFF)
    val litPress = Color(0x0A000000)
    const val veilFrom = 0.6f
    const val veilOutMs = 180
    /** The glyph's size while held, and how long its ink takes to change. */
    const val glyphHeld = 0.92f
    const val inkMs = 90
    /** A refused tap, a bar key's or the readout's: where it stands at each even step of `shakeMs`, in dp. */
    val shake = listOf(0f, -6f, 6f, -4f, 4f, 0f)
    const val shakeMs = 320
    /** The glyph's opacity at the depth of a refusal's dip, when motion is reduced. */
    const val refusedDip = 0.35f
}

/** A held key's caption: when it shows, how long it stays past the lift, the chip and where it lies. */
object CaptionStyle {
    const val holdMs = 400L
    const val lingerMs = 1200L
    val height = 28.dp
    val padding = 12.dp
    val gap = 8.dp
    /** The margin it keeps from the screen's sides, shifted along the bar rather than cut. */
    val gutter = 20.dp
    const val from = 0.9f
}

/** The bar key's own runs of opacity and ink, beside `Motion`'s. */
object KeyMotion {
    val VEIL_OUT = Fade(BarKeyStyle.veilOutMs, FastOutLinearInEasing)
    val INK = Fade(BarKeyStyle.inkMs, LinearEasing)
}

/** A timed run for what is not a place: an opacity, a colour. */
class Fade(val ms: Int, val easing: Easing) {
    fun <T> spec(): FiniteAnimationSpec<T> = tween(ms, easing = easing)
}

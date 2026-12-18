package fr.courtillon.onimobile.ds

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** The direction's motions a turned dial plays, under their names there. */
object TurnMotion {
    /** REVEAL and POP, each a spring's damping ratio and stiffness. */
    const val revealDamping = 1f
    const val revealStiffness = 987f
    const val popDamping = 0.55f
    const val popStiffness = 1542f
    /** HANDOVER, one thing giving its place to another, and FADE, a state crossing over. */
    const val handoverMs = 160
    const val fadeMs = 160
}

/** An option rail: the band its names slide through, the well that stays, how the row follows the finger. */
object RailStyle {
    val band = 44.dp
    val gap = 24.dp
    val maxName = 160.dp
    val well = 30.dp
    val wellPad = 24.dp
    /** How far in from each end the names fade out. */
    val fade = 28.dp
    /** A dot a stop under the well, from three stops up: its size, the gap between two, its centre above the band's foot. */
    val dot = 4.dp
    val dotGap = 6.dp
    val dotLift = 3.dp
    val dotInk = Color(0x3DFFFFFF)
    /** The share of the way to the next name the row goes before its detent is crossed. */
    const val follow = 0.35f
    /** A name aside from the well, and the well's own as the hand leans off it, as shares of its size. */
    const val near = 0.86f
    const val far = 0.93f
    /** Past an end the row gives this share of the push, never more than `rubberMax`. */
    const val rubber = 0.3f
    val rubberMax = 24.dp
}

/** A slider's key beside its name: a chip on the carousel's row, a small keycap on the readout's first line. */
object ChipStyle {
    val height = 20.dp
    val padX = 8.dp
    /** The chips a row shows before the rest are counted. */
    const val most = 2
    /** The readout's key; its touch target is the least the system gives any key, which reaches round a smaller one. */
    val keyHeight = 28.dp
    val keyPadding = 10.dp
}

/** A slider's rest: its socket on the track, the knob caught by it, the key that brings it back. */
object RestStyle {
    val socketWidth = 10.dp
    val socketHeight = 6.dp
    /** The ridge under the socket's foot, and as the knob catches. */
    const val ridge = 0.06f
    const val ridgeLit = 0.3f
    const val glowMs = 300
    /** One rest mark on every track: sunk under a top shade, lit at its foot, no edge stroked. */
    val socket = DS.HollowStyle.Set(
        floor = DS.Colour.hollow,
        lip = Color.White.copy(alpha = ridge),
        shade = Color(0x80000000),
        reach = null,
        edge = Color.Transparent,
    )
    /** The knob caught: its size's share, then back on POP; pulled out, its width's share toward the finger for `pullMs`. */
    const val catchScale = 0.96f
    const val pullScale = 1.04f
    const val pullMs = 80
    /** The reset key, shown once the value is this share of the track off its rest; it comes in from `enter` of its size. */
    val key = 24.dp
    val glyph = 16.dp
    const val off = 0.005f
    const val enter = 0.8f
}

/** A slow hand's fine mode: when it comes and goes, its caption, the ruler under the knob. */
object FineStyle {
    /** Entered once the hand's gain has stayed under `enter` for `holdMs`, left as it passes `leave`. */
    const val enter = 0.45f
    const val leave = 0.6f
    const val holdMs = 120L
    const val fadeMs = 150
    /** The caption's gap to the value. */
    val gap = 6.dp
    /** The ruler: this far either side of the knob, a tick a `pitch`, every `major`th taller, moving `magnify` times the knob. */
    val reach = 48.dp
    val pitch = 6.dp
    val tick = 5.dp
    val tall = 9.dp
    val line = 1.dp
    const val major = 5
    const val magnify = 5f
    val ink = Color(0x47FFFFFF)
    /** The share of `reach` at each end over which the ticks fade out. */
    const val edge = 1f / 3
}

/** A dial the photo does not use: its row's ink, its soft tick under the lens, the readout's shake at a push. */
object IdleStyle {
    /** The tertiary ink's share an idle row keeps. */
    const val ink = 0.6f
    const val tick = 0.35f
    /** The refuse shake: where the readout stands, at even times over `shakeMs`. */
    val shake = listOf(0.dp, (-6).dp, 6.dp, (-4).dp, 4.dp, 0.dp)
    const val shakeMs = 320
}

package fr.courtillon.onimobile.ds

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** A choice's row: each name's air either side in its cell, and the edge a name scrolled away fades under. */
object ChoiceStyle {
    val cellPad = 14.dp
    val fade = 16.dp
    /** The room kept clear either side of the chosen name as the row brings it into view. */
    val air = 16.dp
}

/** A rail under the hand: how near its rest a release is caught, and the rest's mark lighting as it is crossed. */
object SliderFeel {
    val catch = 4.dp
    const val restLitMs = 80
    const val restDimMs = 160
    /** Where a gliding knob may stop, a share of its track. */
    const val settled = 0.0005f
}

/** A switch on: a calm grey stretch, never a glare, the knob's face turned to the full ink at its end. */
object SwitchFeel {
    val on = Color(0xFF5A5A5A)
    val knobOn = DS.Ink.full
    /** Half a capital's height as a share of the label's size: the switch is centred this far above the baseline. */
    const val capHalf = 0.36f
    /** The lines an idle switch's reason may take under its label. */
    const val reasonLines = 2
}

/** A block's controls opening under its head: their fade waits this long for the room to open. */
object FoldStyle {
    const val fadeLagMs = 40
}

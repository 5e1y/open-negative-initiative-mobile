package fr.courtillon.onimobile.ds

import androidx.compose.ui.unit.dp

/** A rail under the hand: how near its rest a release is caught, and the rest's mark lighting as it is crossed. */
object SliderFeel {
    val catch = 4.dp
    /** Where a gliding knob may stop, a share of its track. */
    const val settled = 0.0005f
}

/** A switch on: a calm grey stretch, never a glare, the knob's face turned to the full ink at its end. */
object SwitchFeel {
    /** Half a capital's height as a share of the label's size: the switch is centred this far above the baseline. */
    const val capHalf = 0.36f
    /** The lines an idle switch's reason may take under its label. */
    const val reasonLines = 2
}

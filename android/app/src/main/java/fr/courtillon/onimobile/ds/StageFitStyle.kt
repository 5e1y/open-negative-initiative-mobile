package fr.courtillon.onimobile.ds

import androidx.compose.ui.unit.dp

/** The turned dial's capsule on a phone on its side: fitted to the stage, kept off its foot, slid off the thumb. */
object ReadoutFit {
    /** How far it slides toward the half the thumb is not in, and the gutter it keeps to the stage's edges. */
    val thumbSlide = 40.dp
    val sideGutter = 16.dp
    /** The least it keeps above the screen's foot; the gesture zone's own height where that is taller. */
    val floor = 24.dp
    // stand-in for w1-18: ReadoutStyle's widthMax, narrow, half its narrowMargin and liftSide
    val widest = 360.dp
    val narrow = 320.dp
    val narrowGutter = 12.dp
    val liftSide = 16.dp
}

/** The carousel's window on a short stage: an odd count of rows, the column's lead from the rail on its side. */
object CarouselFit {
    const val windowMax = 7
    const val windowMin = 3
    /** What the window keeps clear at each end of the stage. */
    val margin = DS.Space.s
    // stand-in for w1-16: DialStyle.columnLead, which this item sets to 24 dp
    val columnLead = 24.dp
}

/** Rolling figures: how far a changed one slides, and the changes a second past which they switch plainly. */
object OdometerStyle {
    val travel = 8.dp
    const val rate = 12f
}

// stand-in for w1-06: SETTLE's spring, ROLL's run and whether motion is reduced
internal object MotionStandIn {
    const val settleDamping = 0.72f
    const val settleStiffness = 273f
    const val rollMs = 160
    /** Until w1-06 decides it, the system's animator scale cuts every run by itself. */
    val reduced: Boolean get() = false
}

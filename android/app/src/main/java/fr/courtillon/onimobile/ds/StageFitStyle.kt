package fr.courtillon.onimobile.ds

import androidx.compose.ui.unit.dp

/** The turned dial's capsule on a phone on its side: fitted to the stage, kept off its foot, slid off the thumb. */
object ReadoutFit {
    /** How far it slides toward the half the thumb is not in, and the gutter it keeps to the stage's edges. */
    val thumbSlide = 40.dp
    val sideGutter = 16.dp
    /** ReadoutStyle's widthMax, narrow, half its narrowMargin and liftSide. */
    val widest = DS.ReadoutStyle.widthMax
    val narrow = DS.ReadoutStyle.narrow
    val narrowGutter = DS.ReadoutStyle.narrowMargin / 2
    val liftSide = DS.ReadoutStyle.liftSide
}

/** The carousel's window on a short stage: an odd count of rows, the column's lead from the rail on its side. */
object CarouselFit {
    const val windowMax = 7
    const val windowMin = 3
    /** What the window keeps clear at each end of the stage. */
    val margin = DS.Space.s
    val columnLead = DS.DialStyle.columnLead
}

/** Rolling figures: how far a changed one slides, and the changes a second past which they switch plainly. */
object OdometerStyle {
    val travel = 8.dp
    const val rate = 12f
}

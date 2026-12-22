package fr.courtillon.onimobile.ds

import androidx.compose.ui.graphics.Color
import androidx.compose.animation.core.spring
import androidx.compose.ui.unit.dp

/** The home screen's covers out of reach, held under a finger and taken off: their measures and their moves. */
object RollStyle {
    /** A roll whose folder is out of reach: its pocket dimmed whole, its colours kept, its name still read. */
    const val missing = 0.6f
    /** The disc in a ghost cover's corner, whose glyph says why. */
    val disc = 24.dp
    val discInset = DS.Space.s
    val discFill = DS.Colour.ground.copy(alpha = 0.7f)
    val glyph = 14.dp
    val glyphInk = DS.Colour.ink2
    /** A ghost never seen: its prints' outlines, dashed. */
    val sleeveLine = DS.Stroke.hairline
    val sleeveDash = 6.dp
    val sleeveGap = 4.dp
    /** A roll back in reach lights up again; its disc and its reason leave faster. */
    const val healMs = 320
    const val markMs = 160

    /** The sheet a ghost's tap raises, capped and centred on a phone on its side. */
    val sheetRadius = 28.dp
    val sheetMaxWidth = 560.dp
    val handleWidth = 36.dp
    val handleHeight = 4.dp
    val handleInk = Color(0x3DFFFFFF)

    /** A cover held: lifted off the table on a spring, the other pockets dimmed under the menu's own scrim. */
    const val lift = 1.03f
    val liftY = (-4).dp
    const val dimmed = 0.6f
    const val dimMs = 120

    /** A roll taken off: its cover folds away, the grid closes over it, and its undo stays in reach awhile. */
    const val collapse = 0.9f
    const val collapseMs = 160
}

package fr.courtillon.onimobile.ds

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp

/** The home screen's covers out of reach, held under a finger and taken off: their measures and their moves. */
object RollStyle {
    /** A roll whose folder is out of reach: its cover and its name dimmed, their colours kept. */
    const val missing = 0.4f
    const val ghostName = 0.6f
    /** The disc in a ghost cover's corner, whose glyph says why. */
    val disc = 24.dp
    val discInset = DS.Space.s
    val discFill = DS.Colour.ground.copy(alpha = 0.7f)
    val glyph = 14.dp
    val glyphInk = DS.Ink.tertiary
    /** A ghost never seen: an empty sleeve, its outline dashed. */
    val sleeve = Color(0xFF2A2A2A)
    val sleeveLine = DS.Stroke.hairline
    val sleeveDash = 6.dp
    val sleeveGap = 4.dp
    /** A roll back in reach lights up again; its disc and its reason leave faster. */
    val heal = tween<Float>(320, easing = FastOutSlowInEasing)
    const val markMs = 160

    /** The sheet a ghost's tap raises, capped and centred on a phone on its side. */
    val sheetRadius = 28.dp
    val sheetMaxWidth = 560.dp
    val handleWidth = 36.dp
    val handleHeight = 4.dp
    val handleInk = Color(0x3DFFFFFF)

    /** A cover held: lifted off the table on a spring, the rest of the screen dimmed under it. */
    const val lift = 1.03f
    val liftY = (-4).dp
    val grab = spring<Float>(DS.Motion.lively, 816f)
    const val dimmed = 0.45f
    const val dimMs = 120

    /** The held cover's menu: a card under it, its rows a thumb wide. */
    val menuWidth = 248.dp
    val menuRadius = DS.Radius.group
    val menuPadding = 6.dp
    val menuGap = DS.Space.s
    val menuRoom = DS.Space.m
    const val menuFrom = 0.92f
    const val menuTo = 0.96f
    val pop = spring<Float>(0.75f, 600f)
    val row = DS.Touch.target
    val rowRadius = 16.dp
    val rowPressed = Color(0x14FFFFFF)
    val rowGlyph = 20.dp
    val rowInset = DS.Space.m
    val rowGap = 12.dp

    /** A roll taken off: its cover folds away, the grid closes over it, and its undo stays in reach awhile. */
    const val collapse = 0.9f
    const val collapseMs = 160
    val place = spring<IntOffset>(0.9f, 400f)
    const val undoMs = 4000L
    val noticeHeight = 44.dp
    val noticePadding = DS.Space.m
    val noticeGap = DS.Space.m
    val noticeRise = DS.Space.m
}

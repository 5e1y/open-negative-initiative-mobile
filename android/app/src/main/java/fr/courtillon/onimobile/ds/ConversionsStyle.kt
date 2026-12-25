package fr.courtillon.onimobile.ds

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.floor
import kotlin.math.roundToInt

/** The conversions to choose from: the open photo on each, in the effects' own swatches. */
object ConversionsStyle {
    /** What the engine draws each picture at, on its long side, in pixels: a 3:2 photo covering its swatch at three pixels a dp. */
    val side = 384u
    /** The picture off the swatch's sides, clear of the ring; its corner, concentric with the swatch's. */
    val inset = ToolsStyle.swatchWithin
    val corner = DS.Corner.inner(ToolsStyle.swatchCorner - ToolsStyle.swatchInset, ToolsStyle.swatchRing)
    /** How much closer than covering its place a picture is drawn: a scan's bare border stays out of sight. */
    const val closer = 1.12f
    /** The name's air, off its picture and off the swatch's foot. */
    val nameGap = DS.Space.xs / 2
    val nameFoot = DS.Space.xs + nameGap
    /** The glyph over a picture whose amount a second tap opens: its disc, how much of the ground's ink it holds, and what it comes from. */
    val dose = 28.dp
    val doseIcon = 18.dp
    const val doseVeil = 0.7f
    const val doseFrom = 0.7f
    /** A swatch goes down to this share of its height for all to stand in view; narrower, the row scrolls. */
    const val narrowest = 0.8f
    /** Room to spare, it widens to this share of its height, a name then on one line. */
    const val widest = 1.25f
    /** The air a name keeps at its sides in a swatch widened for it, off the ring's corners. */
    val nameSide = DS.Space.xs
    /** Where the row scrolls, a swatch widens up to this share of its height for its name to be read whole. */
    const val named = 1.75f

    /** Each of `n` swatches' width in a row `room` wide and `tall` high: all in view, whole points, else squares. */
    fun wide(room: Dp, tall: Dp, n: Int): Dp {
        val even = floor(((room - ToolsStyle.swatchEnds) / maxOf(n, 1)).value).dp
        return if (even >= tall * narrowest) minOf(even, tall * widest) else tall
    }

    /** The widths a swatch `tall` high may take in a row that scrolls, whole points from its square up, two of them always whole in `room`. */
    fun widths(room: Dp, tall: Dp): List<Dp> {
        val least = tall.value.roundToInt()
        return (least..floor(minOf(tall * named, (room - ToolsStyle.swatchEnds) / 2).value).toInt().coerceAtLeast(least)).map { it.dp }
    }
}

package fr.courtillon.onimobile.ds

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.floor
import kotlin.math.roundToInt

/** Looks to choose from: the open photo fills each swatch, its name on it over a light veil (owner's call, 2026-12-25). */
object ConversionsStyle {
    /** What the engine draws each picture at, on its long side, in pixels: a 3:2 photo covering its swatch at three pixels a dp. */
    val side = 432u
    /** The picture off the swatch's sides, as every swatch's ground; the chosen one draws in by `held`, dark between it and its ring. */
    val inset = ToolsStyle.swatchInset
    val held = ToolsStyle.swatchRing + DS.Space.xs / 2
    val corner = ToolsStyle.swatchCorner
    /** How much closer than covering its place a picture is drawn: a scan's bare border stays out of sight. */
    const val closer = 1.12f
    /** How much closer than covering its place a picture is drawn from its corner, where what is laid round the photo shows; the engine draws it `cornerSide` long. */
    const val cornered = 2.8f
    val cornerSide = side * 2u
    /** The name's air off the swatch's foot, and off its sides. */
    val nameFoot = DS.Space.s + DS.Space.xs / 2
    val nameSide = DS.Space.s
    /** The veil under a name, light for the photo to be seen through it: none `veilRise` over the name, whole at its first line, eased between. */
    val veilRise = DS.Space.xl
    const val veilWhole = 0.5f
    val veil = listOf(0f, 0.16f, 0.5f, 0.84f, 1f).map { DS.Colour.ground.copy(alpha = veilWhole * it) }
    /** The dark a name wears close about its letters: with the veil, it reads at 4.5:1 on a white photo. */
    val nameHalo = 3.dp
    val nameHaloInk = DS.Colour.ground
    /** The glyph over a picture whose amount a second tap opens: its disc, how much of the ground's ink it holds, and what it comes from. */
    val dose = 28.dp
    val doseIcon = 18.dp
    const val doseVeil = 0.7f
    const val doseFrom = 0.7f
    /** A swatch goes down to this share of its height for all to stand in view; narrower, the row scrolls. */
    const val narrowest = 0.8f
    /** Room to spare, it widens to this share of its height, a name then on one line. */
    const val widest = 1.25f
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

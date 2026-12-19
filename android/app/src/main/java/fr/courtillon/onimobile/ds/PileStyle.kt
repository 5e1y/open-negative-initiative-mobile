package fr.courtillon.onimobile.ds

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** A roll as a loose pile of its prints under its film's canister (home.md §4): its geometry, its prints, its can. */
object PileStyle {
    /** One print's place in its layer: its lean in degrees, then its offset from the anchor as shares of the box. */
    data class Layer(val lean: Float, val dx: Float, val dy: Float)

    /** The box is its width × this; each print fits in these shares of it; the top print's centre sits here. */
    const val boxRatio = 0.8f
    const val printFitW = 0.72f
    const val printFitH = 0.78f
    const val anchorX = 0.46f
    const val anchorY = 0.45f
    /** Each depth's layers, bottom … top. */
    val layers = mapOf(
        1 to listOf(Layer(-1.5f, 0f, 0f)),
        2 to listOf(Layer(6f, 0.04f, -0.02f), Layer(-1.5f, 0f, 0f)),
        3 to listOf(Layer(-7f, -0.04f, 0.025f), Layer(6f, 0.045f, -0.02f), Layer(-1.5f, 0f, 0f)),
        4 to listOf(Layer(-8f, -0.05f, 0.03f), Layer(7f, 0.05f, -0.02f), Layer(-3f, -0.02f, 0.02f), Layer(-1.5f, 0f, 0f)),
    )
    /** Every print but the top adds a lean within ± this, fixed per roll; the top print always leans so. */
    const val jitter = 1.2f
    const val topLean = -1.5f
    /** The canisters kept drawn, in bytes: a home screen's piles and a stock list's small cans together. */
    const val canistersKept = 32 * 1024 * 1024
    /** A roll not read yet lies as this many drawn negatives; a drawn negative is this wide over its height. */
    const val unread = 3
    const val drawnAspect = 1.5f

    /** A print: its paper's corner, border and tint, its table shadow; a negative's lit edge; the empty table's blank. */
    val printRadius = DS.Corner.tile
    val printBorder = DS.Stroke.emphasis
    val printEdge = DS.Colour.print
    val printShadowY = 2.dp
    val printBlur = DS.Space.s
    val printShadow = DS.Colour.black.copy(alpha = 0.5f)
    val negativeEdge = DS.Colour.lit
    val negativeLine = DS.Stroke.hairline
    val blank = DS.Colour.control
    /** A ghost never seen: its prints' outlines, dashed. */
    val outline = DS.Colour.chosen
    /** A drawn negative: its orange mask, a frame denser, its holes and its edge print. */
    val mask = Color(0xFFB8672E)
    val maskFrame = Color(0xFF8C461F)
    val maskHole = DS.FilmStyle.hole
    val maskInk = Color(0xFFF4C88E)

    /** The canister: its square's share of the width and its clamp, where its art lies in its 48-unit square. */
    const val canisterShare = 0.38f
    val canisterMin = 48.dp
    val canisterMax = 72.dp
    const val artLeft = 11f / 48f
    const val artRight = 37f / 48f
    const val artTop = 2f / 48f
    const val artBottom = 45f / 48f
    /** How much of the art lies over the top print, how far its foot stands below it, its lean in degrees. */
    const val canisterOver = 0.55f
    const val canisterBelow = 0.2f
    const val canisterLean = -6f
    val canisterShadowY = 2.dp
    val canisterShadowBlur = 6.dp
    val canisterShadow = DS.Colour.black.copy(alpha = 0.6f)
    /** A film not developed yet: its can grey, at this value. */
    const val undeveloped = 0.8f

    /** A cell: its most width (r29: one column on a phone, centred past it), its name's lines, the opening bar under it. */
    val mostCell = 400.dp
    const val nameLines = 2
    const val lineLines = 2
    val barGap = DS.Space.s
}

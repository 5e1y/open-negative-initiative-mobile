package fr.courtillon.onimobile.ds

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The editor's tools (r12): the open effect's section over its zone, and one row of every effect, the centred one open
 * under a fixed ring; every height hangs on the window and the font scale, never on content.
 */
object ToolsStyle {
    // Bands
    /** The overline over the zone: the open effect's section, Caption Medium. */
    val overline = DS.Space.m
    val zoneLine = DS.Touch.target
    val zoneBand = DS.Space.xxl + DS.Space.s
    val zoneBandCompact = DS.Touch.target
    val carousel = 88.dp
    val carouselCompact = DS.Space.xxl + DS.Space.m
    /** The ground under the row, down to the tools' foot. */
    val rowFoot = DS.Space.m
    val rowFootCompact = DS.Space.s
    val tools = overline + zoneLine + zoneBand + carousel + rowFoot
    val toolsCompact = overline + zoneLine + zoneBandCompact + carouselCompact + rowFootCompact
    /** The column on its side holds the regular anatomy from this height under its bar: the tools and 48 of ground. */
    val columnLeast = tools + DS.Touch.target
    /** Under this height between the insets the tools take their compact anatomy. */
    val compactBelow = 700.dp
    /** The stage's least, a share of the height: checked, never enforced by clipping. */
    const val stageFloor = 0.25f
    val fade = DS.Space.l
    /** The ground fades at the row's two ends, over the items, so an item there dissolves rather than being cut. */
    val edgeFade = DS.Space.xl
    /** The share of an end's fade that is whole ground, at the very edge. */
    const val edgeSolid = 0.25f
    /** Under a drag, items crossed faster than this (ms) apart leave the open control until the row rests or holds. */
    const val crossSlow = 120L
    // Effect items
    /** An item's least width: about four and a half show at 411, a target each, 8 of air between two labels. */
    val item = DS.Touch.target + DS.Space.m
    val itemMost = 128.dp
    val itemStep = DS.Space.s
    val itemLeastCompact = DS.Space.xxl + DS.Space.m
    /** The open ring's and the press veil's diameter, fixed at the row's middle. */
    val ring = DS.Touch.bar
    val ringCompact = DS.Space.xl + DS.Space.xs
    val ringStroke = 1.5.dp
    val ringTop = DS.Space.xs
    val labelGap = DS.Space.xs
    val itemBottom = DS.Space.xs
    val glyph = DS.Touch.glyph
    val glyphCompact = DS.Touch.chevron
    /** A film stock's canister in the ring. */
    val canister = 28.dp
    val canisterCompact = DS.Touch.glyph
    /** A film stock's canister leading its row in the list sheet. */
    val canisterRow = 40.dp
    /** A label's air either side inside its item. */
    val labelPad = DS.Space.xs
    /** Between two sections: the air holding their divider, 1 by 28 at 14 % white. */
    val groupGap = 28.dp
    val divider = 28.dp
    val dividerInk = Color(0x24FFFFFF)
    /** The glyphs of the sections not open, and their dots: 3.4:1 on the ground. */
    val dim = Color(0xFF666666)
    /** The labels of the sections not open: 4.5:1 on the ground, a clear step under the open section's ink2. */
    val dimLabel = Color(0xFF7A7A7A)
    val mark = 6.dp
    val markKeyline = 1.5.dp
    val lock = DS.Space.sm
    val lockDisc = DS.Space.m
    const val markAngle = 45f
    /** The row's sides when it cannot centre its ends (never in the app: the ends are padded to the middle). */
    val side = DS.Rhythm.gutter
    // Zone
    /** Keys leave the zone's line for a tile of their own when they would leave its name less than this. */
    val nameLeast = 96.dp
    const val passShare = 0.25f
    val passMost = DS.Space.xl
    /** The newcomer's fade waits this long, in ms, as the zone passes to another effect. */
    const val zoneLag = 40
    /** The line's parts: its keys and its name, value and reset apart. */
    val lineGap = DS.Space.s
    val lineParts: Arrangement.Horizontal = Arrangement.spacedBy(lineGap)
    val bandKeys: Arrangement.Horizontal = Arrangement.spacedBy(DS.Space.s)
    /** The stepper's chevron under its name. */
    val stepperChevron = DS.Space.m

    /** The bands' heights for a window `compact` or not at `fontScale`: each a least, grown by its words' lines. */
    fun sized(compact: Boolean, fontScale: Float): ToolsSize {
        val body = DS.Type.body.lineHeight.value * fontScale
        val caption = DS.Type.caption.lineHeight.value * fontScale
        val over = maxOf(overline, caption.dp)
        val line = maxOf(zoneLine, (2 * body).dp)
        val band = if (compact) zoneBandCompact else zoneBand
        val ringSide = if (compact) ringCompact else ring
        val lines = if (compact) 1 else 2
        val row = maxOf(if (compact) carouselCompact else carousel, ringTop + ringSide + labelGap + (lines * caption).dp + itemBottom)
        return ToolsSize(compact, over, line, band, ringSide, row, if (compact) rowFootCompact else rowFoot)
    }
}

/** The tools' bands as laid: the overline, the zone's line and band, the ring, the row and the ground under it. */
data class ToolsSize(val compact: Boolean, val overline: Dp, val line: Dp, val band: Dp, val ring: Dp, val carousel: Dp, val foot: Dp) {
    val zone: Dp get() = line + band
    val total: Dp get() = overline + line + band + carousel + foot
}

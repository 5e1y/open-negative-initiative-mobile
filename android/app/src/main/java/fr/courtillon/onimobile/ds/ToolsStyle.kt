package fr.courtillon.onimobile.ds

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The editor's tools (r11): the zone holding the open effect's control, the carousel of effect tiles and the category
 * rail, three fixed bands under the strip; every height hangs on the window and the font scale, never on content.
 */
object ToolsStyle {
    // Bands
    val zoneLine = DS.Touch.target
    val zoneBand = DS.Space.xxl + DS.Space.s
    val zoneBandCompact = DS.Touch.target
    val carousel = 88.dp
    val carouselCompact = DS.Space.xxl + DS.Space.m
    val rail = DS.Touch.target
    val tools = zoneLine + zoneBand + carousel + rail
    val toolsCompact = zoneLine + zoneBandCompact + carouselCompact + rail
    /** Under this height between the insets the tools take their compact anatomy. */
    val compactBelow = 700.dp
    /** The stage's least, a share of the height: checked, never enforced by clipping. */
    const val stageFloor = 0.25f
    // Rail
    val railPad = DS.Space.sm
    val underline = DS.Stroke.emphasis
    val underlineTop = DS.Space.xl + DS.Space.s
    val dividerHeight = DS.Space.m
    val fade = DS.Space.l
    // Tiles
    val tile = 72.dp
    val tileCompact = 56.dp
    val tileLeast = 84.dp
    val tileMost = 160.dp
    val tileStep = DS.Space.s
    val tileLeastCompact = 72.dp
    val tileRadius = DS.Corner.band
    val glyph = DS.Touch.glyph
    val glyphCompact = DS.Touch.chevron
    val glyphTop = 10.dp
    /** A film stock's canister leading its row in the list sheet. */
    val canisterRow = 40.dp
    val glyphTopCompact = DS.Space.s
    val labelGap = 6.dp
    val labelGapCompact = DS.Space.xs
    /** A label's air either side inside its tile. */
    val labelPad = DS.Space.s
    val tileGap = DS.Space.sm
    val groupGap = DS.Space.l
    val tileTop = DS.Space.s
    val tileTopCompact = DS.Space.xs
    val ring = DS.Stroke.emphasis
    val ringOutset = DS.Space.xs
    val ringOutsetCompact = DS.Stroke.emphasis
    val mark = 6.dp
    val markInset = 10.dp
    val markInsetCompact = DS.Space.s
    val lock = DS.Space.sm
    val lockInset = DS.Space.s
    /** The carousel's and the rail's sides: the first tile and label on the gutter. */
    val side = DS.Rhythm.gutter
    // The live miniature a tile draws for its control until the engine names a glyph.
    val miniStroke = 1.75.dp
    val miniLine = DS.Space.ml
    val miniTick = DS.Space.s
    val miniDot = 6.dp
    val miniBar = DS.Stroke.emphasis
    val miniBarGap = DS.Space.xs
    val miniPill = DS.Space.m
    val miniPillTall = 10.dp
    val miniKey = DS.Space.m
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
    /** A rail label's changed dot: its centre past the label's end. */
    val dotPast = DS.Space.xs - DS.Stroke.hairline

    /** The bands' heights for a window `compact` or not at `fontScale`: each a least, grown by its words' lines. */
    fun sized(compact: Boolean, fontScale: Float): ToolsSize {
        val body = DS.Type.body.lineHeight.value * fontScale
        val caption = DS.Type.caption.lineHeight.value * fontScale
        val line = maxOf(zoneLine, (2 * body).dp)
        val band = if (compact) zoneBandCompact else zoneBand
        val tileTall = if (compact) maxOf(tileCompact, glyphTopCompact + glyphCompact + labelGapCompact + caption.dp + tileTopCompact)
        else maxOf(tile, glyphTop + glyph + labelGap + (2 * caption).dp)
        val carouselTall = tileTall + (if (compact) tileTopCompact else tileTop) * 2
        val railTall = maxOf(rail, body.dp + DS.Space.xs)
        return ToolsSize(compact, line, band, tileTall, carouselTall, railTall)
    }
}

/** The tools' bands as laid: the zone's line and band, a tile, the carousel and the rail. */
data class ToolsSize(val compact: Boolean, val line: Dp, val band: Dp, val tile: Dp, val carousel: Dp, val rail: Dp) {
    val zone: Dp get() = line + band
    val total: Dp get() = line + band + carousel + rail
}

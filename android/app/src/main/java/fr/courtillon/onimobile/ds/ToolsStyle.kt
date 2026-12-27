package fr.courtillon.onimobile.ds

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.staticCompositionLocalOf
import kotlin.math.ceil

/** The face a neutral control takes where a place gives one (the tools' zone: the swatches' ground, owner r33). */
val LocalControlFace = staticCompositionLocalOf<Color?> { null }

/**
 * The editor's tools (r12, r23, r26): the open effect's control, and one list of equal swatches, a tap opening one,
 * the open one ringed; every height hangs on the window and the font scale, never on content.
 */
object ToolsStyle {
    // Bands
    /** The zone: a slider's value over its line of − track + (r24), or one band; no name over it. */
    val zoneBand = DS.Touch.target + DS.Space.ml
    val zoneBandCompact = DS.Touch.target + DS.Space.m
    /** The row: one square swatch tall (r28), its glyph and two caption lines at font scale 1. */
    val carousel = 84.dp
    val carouselCompact = 76.dp
    /** The ground under the row, down to the tools' foot. */
    val rowFoot = DS.Space.s
    val rowFootCompact = DS.Space.xs
    /** The tools on the photo, over the open control: a thumb's row, whose own air sets it off from the photo, and its air below. */
    val toolbar = DS.Touch.target
    val toolbarFoot = DS.Space.s
    // The open effect in the row's place: Done at its right, its face grown from its swatch
    /** Done's key, at the row's own right; what parts it from the face; the face's content off its corners. */
    val done = 56.dp
    val doneCorner = 24.dp
    val doneGlyph = DS.Space.ml
    val deckGap = DS.Space.s
    val deckRows: Arrangement.Vertical = Arrangement.spacedBy(deckGap, Alignment.CenterVertically)
    /** What is open stops this far from the row's end, left of Done. */
    val deckEnd get() = swatchEnds + swatchInset + done + deckGap
    val faceSide = DS.Space.m
    val keySide = DS.Space.xs
    /** The other swatches part this far from the one that opens, gone by the time the face covers their place. */
    val part = 28.dp
    const val partFade = 2.4f
    /** A tool's face has no swatch to grow from: it comes from this share of itself. */
    const val faceFrom = 0.92f
    /** What stands on a face shows over this stretch of its growth; its keys start `keyLag` of it apart, from `keyFrom` of their size. */
    const val showsFrom = 0.35f
    const val showsOver = 0.6f
    const val keyLag = 0.05f
    const val keyFrom = 0.86f
    /** What is left of the tools on the photo as the square takes their room. */
    const val toolsFade = 2.5f
    val toolGap = DS.Space.s
    /** A tool at the row's end, its disc over Done's own edge. */
    val toolsEnd = DS.Space.xs
    val toolKeys: Arrangement.Horizontal = Arrangement.spacedBy(toolGap)
    /** A tool's mark off its target's corner, on its pill's shoulder. */
    val toolMark = DS.Space.s
    // On its side (landscape §10)
    /** Under this height between the insets the side tools take their compact anatomy. */
    val sideCompactBelow = 400.dp
    /** The row under the photo: its floor, regular and compact, and its content's most on wide windows. */
    val sideRow = zoneBand + DS.Space.s
    val sideRowCompact = zoneBandCompact + DS.Space.s
    val sideRowMost = 640.dp
    /** The least that row leaves its control, gutters and keys beside it included: a value whole between − and +. */
    val sideControlLeast = 336.dp
    /** The row's content off the left column's sides. */
    val sideRowGutter = DS.Rhythm.gutterWide
    /** The plate on the photo (tags): its fill, floor height, ends' air. */
    val plateFill = Color(0xCC0D0D0D)
    val plateHeight = DS.Space.xl
    val platePad = DS.Space.m
    /** The plate's text off its top and foot. */
    val plateLift = DS.Space.xs
    /** Under this height between the insets the tools take their compact anatomy. */
    val compactBelow = 700.dp
    /** The stage's least, a share of the height: checked, never enforced by clipping. */
    const val stageFloor = 0.25f
    // Effect swatches (owner, r27, r28): every one a square of the row's height, its name up to two lines.
    /** The open swatch's ring: a 2 dp ink line all round, inset from the swatch, over the swatch's ground. */
    val swatchInset = DS.Space.xs / 2
    /** Every swatch's ground, open or not (owner, r32): quieter than the slider's blob (`control`). */
    val swatchGround = DS.Colour.surface
    /** The ring's superellipse corners, as the slider's blob has them (r29). */
    val swatchCorner = DS.Corner.sheet
    val swatchRing = DS.Stroke.emphasis
    val swatchEdge = DS.Colour.ink2
    /** The ring's inner edge off the swatch's sides: its inset and its line. */
    val swatchWithin = swatchInset + swatchRing
    /** The list's ends off the screen's sides. */
    val swatchEnds = DS.Space.s
    /** The open item's glyph box and the press veil's side. */
    val ring = DS.Touch.bar
    val ringCompact = DS.Space.xl + DS.Space.xs
    /** The glyph box from the swatch's top: the glyph then has the air inside the ring that its name has below. */
    val ringTop = DS.Space.xs / 2
    val labelGap = DS.Space.xs
    val glyph = DS.Touch.glyph
    val glyphCompact = DS.Touch.chevron
    /** A film stock's canister in the ring. */
    val canister = 28.dp
    val canisterCompact = DS.Touch.glyph
    /** A label's air either side inside its swatch (r27: more than the ring's inset, the name clear of the ring). */
    val labelPad = DS.Space.s
    /** A swatch's name: up to two lines, centred, an ellipsis only past the second. */
    const val labelLines = 2

    // A digital photo's films to try: a second row of the same swatches, over the effects'
    /** A film's canister in its swatch, from its top; its name under it, `filmPad` clear of the ring at the least. */
    val filmCan = 36.dp
    val filmCanCompact = 32.dp
    val filmTop = DS.Space.s
    val filmFoot = DS.Space.xs
    val filmPad = DS.Space.xs
    /** The least air between the films and the effects under them. */
    val filmAir = DS.Space.s
    /** How much of the next film stays in sight beside the one picked, so there is always one to try. */
    val filmPeek = DS.Space.xl
    /** The row comes from this far toward its end, each swatch from `filmLag` of it further than the last, over the first `filmSteps`. */
    val filmTravel = DS.Space.l
    const val filmLag = 0.5f
    const val filmSteps = 5

    /** The air inside the ring over the glyph; the name keeps as much under it, never on the ring (r27). */
    fun swatchAir(ring: Dp, glyph: Dp): Dp = ringTop + (ring - glyph) / 2 - swatchWithin

    /** A name's top: under the glyph itself, not its touch box, so two lines leave the air below the glyph has above. */
    fun labelTop(ring: Dp, glyph: Dp): Dp = ringTop + (ring + glyph) / 2 + labelGap

    /** A name's foot off the swatch's: the ring and that air. */
    fun labelFoot(ring: Dp, glyph: Dp): Dp = swatchWithin + swatchAir(ring, glyph)
    /** Between two sections: the air holding their divider, 1 by 28 at 14 % white. */
    val groupGap = 28.dp
    val divider = 28.dp
    val dividerInk = Color(0x24FFFFFF)
    /** An idle effect's name: 5.6:1 on the ground; its glyph, at [idleGlyph], carries the idle state. */
    val idleLabel = Color(0xFF8C8C8C)
    const val idleGlyph = 0.55f
    val mark = 6.dp
    val markKeyline = 1.5.dp
    val lock = DS.Space.sm
    val lockDisc = DS.Space.m
    const val markAngle = 45f
    // Zone
    const val passShare = 0.25f
    /** The newcomer's fade waits this long, in ms, as the zone passes to another effect. */
    const val zoneLag = 40
    /** The line's parts: its keys, track, value and reset apart. */
    val lineGap = DS.Space.s
    /** − and + either side of a track: their glyph, small in a whole target. */
    val stepGlyph = DS.Space.m
    /** Held this long (ms), − or + repeats every `stepRepeatMs`, the hold one undo step. */
    const val stepHoldMs = 400L
    const val stepRepeatMs = 70L
    /** Taps closer than this (ms) step on from the last aim, not from a readout still on its way. */
    const val stepAimMs = 600L

    /** A face's name over its value, whose own line stands in the middle of the face. */
    fun nameTop(size: ToolsSize, fontScale: Float): Dp =
        (((size.face.value - (DS.Type.body.lineHeight.value + 2 * DS.Type.caption.lineHeight.value) * fontScale) / 2) - 1f).coerceAtLeast(0f).dp

    /** Where that name ends, all else on the face standing under it. */
    fun nameFoot(size: ToolsSize, fontScale: Float): Dp = nameTop(size, fontScale) + (DS.Type.caption.lineHeight.value * fontScale).dp

    /** The effects column's width on its side: the upright swatch (r29), whatever the window's height, and the list's end. */
    fun sideColumn(fontScale: Float): Dp = sized(false, fontScale).carousel + swatchEnds

    /** The row's height on its side: one Body line and its air, never under its floor. */
    fun sideRowOf(compact: Boolean, fontScale: Float): Dp {
        val line = ceil(DS.Type.body.lineHeight.value * fontScale).dp
        return maxOf(if (compact) sideRowCompact else sideRow, line + DS.Space.l + DS.Space.s)
    }

    /** The bands' heights for a window `compact` or not at `fontScale`: each a least, grown by its words' lines. */
    fun sized(compact: Boolean, fontScale: Float): ToolsSize {
        val body = DS.Type.body.lineHeight.value * fontScale
        val caption = DS.Type.caption.lineHeight.value * fontScale
        val band = maxOf(if (compact) zoneBandCompact else zoneBand, (caption + DS.Touch.target.value).dp)
        val ringSide = if (compact) ringCompact else ring
        // A swatch's name takes two lines: they fit the 84 (76 compact) at 1.0; larger type grows every square alike.
        val least = if (compact) carouselCompact else carousel
        val glyphSide = if (compact) glyphCompact else glyph
        val lines = labelLines
        // The open face holds its name clear over a value on its middle line.
        val named = ceil(body + 2 * caption).dp + swatchInset * 2
        val row = maxOf(least, named, labelTop(ringSide, glyphSide) + ceil(lines * caption).dp + labelFoot(ringSide, glyphSide))
        return ToolsSize(compact, band, ringSide, row, if (compact) rowFootCompact else rowFoot, lines)
    }
}

/** The tools' bands as laid: a control's own band, the ring, the row, which the open control takes, and the ground under it. */
data class ToolsSize(
    val compact: Boolean, val band: Dp, val ring: Dp, val carousel: Dp, val foot: Dp, val labelLines: Int = ToolsStyle.labelLines,
) {
    val total: Dp get() = carousel + foot
    /** A swatch's ground, and so the open control's face: the row less its inset. */
    val face: Dp get() = carousel - ToolsStyle.swatchInset * 2
}

package fr.courtillon.onimobile.ds

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * The flat-field taught: two grey tiles, uneven light then even light, an arrow between them; its tag, its note and
 * its sheet. Every colour a grey, so the diagram brings no hue to the page.
 */
object FlatDiagramStyle {
    /** The note's air under the flat-field line it explains. */
    val noteAbove = DS.Space.s
    /** The diagram beside the note, and the room it is drawn larger in on the sheet. */
    val width = 124.dp
    val height = 48.dp
    val bigWidth = 280.dp
    val bigHeight = 100.dp
    val tileWidth = 52.dp
    val tileHeight = 36.dp
    val tileRadius = DS.Corner.tile
    val tileGap = 20.dp

    /** Uneven light: this grey at the tile's centre falling to the lifted grey in its corners; `even` is the light evened. */
    val centre = Color(0xFF6E6E6E)
    val corner = DS.Colour.control
    val even = Color(0xFF5E5E5E)

    /** The arrow, an icon's stroke; `arrowOff` when no photo of the light is chosen and nothing is evened. */
    val arrowLength = 12.dp
    val arrowHead = 4.dp
    val arrowStroke = 1.75.dp
    val arrow = Color(0xFF5A5A5A)
    val arrowOff = Color(0x26FFFFFF)

    /** The right tile handing over between even and uneven as the choice changes. */
    const val handoverMs = 160

    /** The tag after the caption: a filled capsule, no line round it. */
    val tagHeight = 18.dp
    val tagPadding = 6.dp

    /** The diagram beside the note; under it, `under` from the words and from the key, on large type or a narrow screen. */
    val beside = 12.dp
    val under = DS.Space.s
    const val largeType = 1.3f
    val narrow = 360.dp

    /** The sheet no wider than a dialog, its paragraphs apart, and the share of its height a drag down must pass to close it. */
    val sheetWidth = DS.DialogStyle.width
    val paragraph = 12.dp
    const val dismiss = 0.25f
}

package fr.courtillon.onimobile.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.offset
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.textStyle

/** The edge print a leader carries: the film's name, as the maker prints it. */
private const val EDGE_PRINT = "ONI 400"

/** Where a leader's marks lie along it, in pixels: the holes of its top rail and of its foot's, and its edge prints. */
data class LeaderMarks(val top: List<Float>, val foot: List<Float>, val prints: List<Float>)

/**
 * The marks of a leader `width` long whose full band begins at `full`, the tongue before it: holes `hole` wide at
 * `pitch` along the foot from `clear`, along the top only past the tongue, and prints `print` wide every `printPitch`
 * there too; none runs off the band's end.
 */
fun leaderMarks(width: Float, full: Float, clear: Float, hole: Float, pitch: Float, print: Float, printPitch: Float): LeaderMarks {
    fun run(from: Float, step: Float, size: Float) = generateSequence(from) { it + step }.takeWhile { it + size <= width }.toList()
    return LeaderMarks(run(full + clear, pitch, hole), run(clear, pitch, hole), run(full + printPitch / 4, printPitch, print))
}

/**
 * A film's leader, still, where a first roll will be: the base's band bled `bleed` past the gutters each side, its
 * start cut to the tongue a camera takes, its holes and its edge print on the rails, nothing on the tongue.
 */
@Composable
fun Leader(bleed: Dp, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val style = textStyle(TextRole.CAPTION).copy(color = DS.HomeStyle.blankPrint.copy(alpha = DS.HomeStyle.edgePrintAlpha))
    Canvas(
        modifier
            .layout { measurable, constraints ->
                val out = bleed.roundToPx()
                val p = measurable.measure(constraints.offset(horizontal = 2 * out))
                layout(constraints.constrainWidth(p.width - 2 * out), p.height) { p.place(-out, 0) }
            }
            .fillMaxWidth()
            .height(DS.HomeStyle.leaderHeight)
            .clearAndSetSemantics {},
    ) {
        val h = size.height
        val cut = DS.HomeStyle.leaderTongue.toPx()
        val run = DS.HomeStyle.leaderRun.toPx()
        val slope = DS.HomeStyle.leaderSlope.toPx()
        val r = DS.HomeStyle.leaderRound.toPx()
        val full = run + slope
        val band = Path().apply {
            moveTo(0f, h - r)
            lineTo(0f, cut + r)
            quadraticTo(0f, cut, r, cut)
            lineTo(run - r, cut)
            // The cut climbs as the camera's tongue does: a soft S from the tongue up to the full band.
            cubicTo(run + slope / 2, cut, run + slope / 2, 0f, full + r, 0f)
            lineTo(size.width, 0f)
            lineTo(size.width, h)
            lineTo(r, h)
            quadraticTo(0f, h, 0f, h - r)
            close()
        }
        drawPath(band, DS.HomeStyle.blank)
        val text = measurer.measure(EDGE_PRINT, style)
        val hole = Size(DS.FilmStyle.holeWidth.toPx(), DS.FilmStyle.holeHeight.toPx())
        val rail = DS.FilmStyle.rail.toPx()
        val marks = leaderMarks(size.width, full, DS.FilmStyle.holePitch.toPx() / 2, hole.width, DS.FilmStyle.holePitch.toPx(), text.size.width.toFloat(), DS.HomeStyle.edgePrintPitch.toPx())
        val corner = CornerRadius(hole.height * DS.FilmStyle.holeRound)
        val (top, foot) = (rail - hole.height) / 2 to h - (rail + hole.height) / 2
        marks.top.forEach { drawRoundRect(DS.FilmStyle.hole, Offset(it, top), hole, corner) }
        marks.foot.forEach { drawRoundRect(DS.FilmStyle.hole, Offset(it, foot), hole, corner) }
        marks.prints.forEach { drawText(text, topLeft = Offset(it, rail)) }
    }
}

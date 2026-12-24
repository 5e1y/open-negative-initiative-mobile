package fr.courtillon.onimobile.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import fr.courtillon.onimobile.ds.PrintedStyle
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * The contact sheet as its file is printed, fitted in a room: the black paper, each photo's place on it, its number under
 * it and the signature at its foot, in the engine's own proportions (`oni_engine::contact::sheet::laid`).
 */
internal class PrintedSheet(val paper: Rect, val cells: List<Rect>, private val unit: Float, private val band: Offset?) {
    /** What is printed around the photos, once for the sheet's size: `numbers` by photo. */
    fun inks(numbers: List<Int>, density: Density, measurer: TextMeasurer): ImageBitmap = pressed(density) {
        val s = PrintedStyle
        val figures = s.numbers(s.number * unit, density)
        for ((cell, n) in cells.zip(numbers)) {
            val line = measurer.measure("$n", figures)
            drawText(line, topLeft = Offset(cell.left, cell.bottom + (s.margin * unit - line.size.height) / 2) - paper.topLeft)
        }
        if (band != null) {
            // The signature is a photo wide: measured once at any size, then set at the one that spans it.
            val wide = measurer.measure(s.SIGNATURE, s.signature).size.width
            val line = measurer.measure(s.SIGNATURE, s.signature(s.tile * unit, wide))
            drawText(line, topLeft = band + Offset(0f, (s.band * unit - line.size.height) / 2) - paper.topLeft)
        }
    }

    /** The whole sheet as one picture, `photo` drawing each in its place. */
    fun whole(inks: ImageBitmap?, density: Density, photo: DrawScope.(Int, Rect) -> Unit): ImageBitmap = pressed(density) {
        drawRect(PrintedStyle.paper)
        cells.forEachIndexed { i, cell -> photo(i, cell.translate(-paper.topLeft)) }
        if (inks != null) drawImage(inks)
    }

    private fun pressed(density: Density, draw: DrawScope.() -> Unit): ImageBitmap {
        val made = ImageBitmap(paper.width.roundToInt().coerceAtLeast(1), paper.height.roundToInt().coerceAtLeast(1))
        CanvasDrawScope().draw(density, LayoutDirection.Ltr, Canvas(made), Size(made.width.toFloat(), made.height.toFloat()), draw)
        return made
    }
}

/** The sheet of photos of `aspects` whole in the middle of `room`, five to a row, a row as tall as its tallest photo. */
internal fun printedSheet(aspects: List<Float>, room: Rect): PrintedSheet {
    val s = PrintedStyle
    val sizes = aspects.map { a -> Size(s.tile * min(a, 1f), s.tile / max(a, 1f)) }
    val columns = sizes.size.coerceIn(1, s.columns)
    val wide = 2 * s.margin + columns * s.tile + (columns - 1) * s.gap
    val places = ArrayList<Rect>(sizes.size)
    var y = s.margin
    for (row in sizes.chunked(s.columns)) {
        val tall = row.maxOf { it.height }
        row.forEachIndexed { c, size -> places += Rect(Offset(s.margin + c * (s.tile + s.gap) + (s.tile - size.width) / 2, y + (tall - size.height) / 2), size) }
        y += tall + s.apart
    }
    // A full row brings the signature under a wide foot; fewer photos end on the rows' spacing.
    val band = if (sizes.size >= s.columns) y - s.apart + s.foot else null
    val tall = if (band != null) band + s.band + s.margin else y
    val unit = min(room.width / wide, room.height / tall)
    val at = room.center - Offset(wide * unit / 2, tall * unit / 2)
    fun set(r: Rect) = Rect(at + r.topLeft * unit, r.size * unit)
    return PrintedSheet(set(Rect(0f, 0f, wide, tall)), places.map(::set), unit, band?.let { at + Offset(s.margin, it) * unit })
}

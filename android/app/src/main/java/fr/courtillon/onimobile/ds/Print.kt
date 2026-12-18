package fr.courtillon.onimobile.ds

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import kotlin.math.roundToInt

/** Words printed on the film's edge, `TextRole.CAPTION`: one line, never cut, every figure as wide as the next. */
@Composable
fun Print(text: String, modifier: Modifier = Modifier, ink: Color = DS.StripStyle.printInk) {
    val style = textStyle(TextRole.CAPTION).copy(color = ink, fontFeatureSettings = DS.Type.figures, textAlign = TextAlign.Center)
    BasicText(text, modifier, style = style, maxLines = 1, softWrap = false)
}

/** SINGLE lays the first tile alone, the photo a tap lands on; CONTACT lays three as a contact print, two beside one. */
enum class PrintLayout { SINGLE, CONTACT }

/**
 * A roll's cover as a print on the table: its `tiles` cropped to their places, its corners `radius`, lit by the
 * keycap's own walls so its edges fall softly into the ground, its middle untouched; a bare film when it has none.
 * `scrim` shades its foot for words laid over it; a bare film's lower holes give way while `footFree`, for what runs
 * there. One node draws it all, its shapes made once a size.
 */
@Composable
fun Print(tiles: List<ImageBitmap>, radius: Dp, layout: PrintLayout, scrim: Boolean, modifier: Modifier = Modifier, footFree: Boolean = false) {
    Spacer(
        modifier.drawWithCache {
            val outer = RoundRect(size.toRect(), CornerRadius(radius.toPx()))
            val whole = Path().apply { addRoundRect(outer) }
            val shown = if (tiles.size < 3) PrintLayout.SINGLE else layout
            val cells = if (tiles.isEmpty()) emptyList() else cells(size, shown, radius.toPx(), DS.CoverStyle.tileRadius.toPx(), DS.CoverStyle.gap.roundToPx().toFloat())
            val laid = cells.zip(tiles).map { (cell, tile) -> Laid(cell, tile) }
            val paper = if (laid.isEmpty()) whole else Path().apply { laid.forEach { addPath(it.path) } }
            val holes = if (tiles.isEmpty()) Film.perforations(size, radius.toPx(), this).filter { !footFree || it.top < size.height / 2 } else emptyList()
            val shade = if (scrim && laid.isNotEmpty()) {
                Brush.verticalGradient(*DS.CoverStyle.scrim.toTypedArray(), startY = size.height * DS.CoverStyle.scrimFrom, endY = size.height)
            } else null
            onDrawBehind {
                if (laid.isEmpty()) {
                    drawPath(whole, DS.FilmStyle.base)
                    holes.forEach { drawRoundRect(DS.FilmStyle.hole, Offset(it.left, it.top), Size(it.width, it.height), it.topLeftCornerRadius) }
                }
                for (tile in laid) clipPath(tile.path) {
                    drawImage(tile.image, srcOffset = tile.from, srcSize = tile.taken, dstOffset = tile.at, dstSize = tile.into)
                }
                if (shade != null) drawPath(paper, shade)
                clipPath(paper) { walls(outer, DS.CoverStyle.lit, DS.CoverStyle.shade) }
            }
        },
    )
}

/** A tile in its cell: the cell's shape, and the middle of the image at the cell's proportions, as a crop takes it. */
private class Laid(cell: RoundRect, val image: ImageBitmap) {
    val path = Path().apply { addRoundRect(cell) }
    val at = IntOffset(cell.left.roundToInt(), cell.top.roundToInt())
    val into = IntSize(cell.width.roundToInt(), cell.height.roundToInt())
    val from: IntOffset
    val taken: IntSize

    init {
        val (tw, th) = image.width.toFloat() to image.height.toFloat()
        val scale = maxOf(cell.width / tw, cell.height / th)
        val (sw, sh) = (cell.width / scale).coerceAtMost(tw) to (cell.height / scale).coerceAtMost(th)
        from = IntOffset(((tw - sw) / 2).roundToInt(), ((th - sh) / 2).roundToInt())
        taken = IntSize(sw.roundToInt().coerceAtLeast(1), sh.roundToInt().coerceAtLeast(1))
    }
}

/**
 * The tiles' places in `size`: one whole, or the photo left open over `CoverStyle.lead` of the width and two stacked
 * beside it, `gap` apart, each tile's outer corners the print's `outer` and its inner ones `inner`.
 */
internal fun cells(size: Size, layout: PrintLayout, outer: Float, inner: Float, gap: Float): List<RoundRect> {
    val (w, h) = size.width to size.height
    if (layout == PrintLayout.SINGLE) return listOf(RoundRect(0f, 0f, w, h, CornerRadius(outer)))
    // Whole pixels, so each tile's crop and the gaps between them are sharp.
    val lead = ((w - gap) * DS.CoverStyle.lead).roundToInt().toFloat()
    val right = lead + gap
    val half = ((h - gap) / 2).roundToInt().toFloat()
    val (o, i) = CornerRadius(outer) to CornerRadius(inner)
    return listOf(
        RoundRect(Rect(0f, 0f, lead, h), o, i, i, o),
        RoundRect(Rect(right, 0f, w, half), i, o, i, i),
        RoundRect(Rect(right, half + gap, w, h), i, i, o, i),
    )
}

package fr.courtillon.onimobile.ds

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * A keycap of `face` in `box` at `at` whose length changes every frame, along x, or y when `vertical`: one cap made at
 * its shortest, its two ends drawn as they are and its middle stretched between them, so none is made as it grows.
 */
fun DrawScope.capSpan(face: Color, at: Offset, box: Size, r: Float, vertical: Boolean, alpha: Float = 1f) {
    val blur = DS.CapStyle.blur.toPx()
    val across = (if (vertical) box.width else box.height).roundToInt()
    val length = (if (vertical) box.height else box.width).roundToInt()
    // An end holds its corner and the walls' whole shade; two pixels of plain face between them are what stretches.
    val end = ceil(r + 2 * blur).toInt()
    val least = 2 * end + 2
    if (across <= 0 || length <= 0) return
    val (w, h) = if (vertical) across to least else least to across
    val image = Caps.image(face, w, h, r.coerceAtMost(across / 2f), blur, h / density / DS.PHONE)
    val (x, y) = at.x.roundToInt() to at.y.roundToInt()
    // Shorter than the cap made, it is that cap pressed to the length: a pixel or two, never a cap of its own.
    if (length <= least) {
        val whole = if (vertical) IntSize(w, length) else IntSize(length, h)
        return drawImage(image, IntOffset.Zero, IntSize(w, h), IntOffset(x, y), whole, alpha)
    }
    // Each slice: where it starts along the cap made, how long it is there, where it starts and how long it is drawn.
    val slices = listOf(
        intArrayOf(0, end, 0, end),
        intArrayOf(end, least - 2 * end, end, length - 2 * end),
        intArrayOf(least - end, end, length - end, end),
    )
    for ((from, span, to, drawn) in slices) {
        if (vertical) drawImage(image, IntOffset(0, from), IntSize(w, span), IntOffset(x, y + to), IntSize(w, drawn), alpha)
        else drawImage(image, IntOffset(from, 0), IntSize(span, h), IntOffset(x + to, y), IntSize(drawn, h), alpha)
    }
}

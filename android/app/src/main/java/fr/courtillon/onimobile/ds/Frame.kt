package fr.courtillon.onimobile.ds

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.min

/**
 * `frame::hatched`: the measuring window at `window` over a picture at `picture`, both in this layer's pixels: the film
 * it leaves out hatched in its teal, its border, a bracket at each corner and a bar across each edge, each on a dark halo.
 */
fun DrawScope.measuringWindow(picture: Rect, window: Rect, held: Boolean = false) {
    val s = DS.WindowStyle
    clipRect(picture.left, picture.top, picture.right, picture.bottom) {
        clipRect(window.left, window.top, window.right, window.bottom, ClipOp.Difference) { hatch(picture) }
    }
    val border = s.edge.toPx() * if (held) 2 else 1
    drawRect(s.ink, window.topLeft, window.size, style = Stroke(border))
    val stroke = s.cornerStroke.toPx()
    val halo = s.halo.toPx()
    val corner = min(s.corner.toPx(), min(window.width, window.height) / 3)
    val span = min(s.edgeBar.toPx(), maxOf(min(window.width, window.height) - 2 * corner, 4 * stroke))
    val bar = { x: Float, y: Float, w: Float, h: Float ->
        drawRect(s.haloInk, Offset(x - halo / 2, y - halo / 2), Size(w + halo, h + halo))
        drawRect(s.ink, Offset(x, y), Size(w, h))
    }
    val (l, t, r, b) = listOf(window.left, window.top, window.right, window.bottom)
    for ((right, bottom) in listOf(false to false, true to false, false to true, true to true)) {
        val cx = if (right) r - stroke else l
        val cy = if (bottom) b - stroke else t
        bar(if (right) r - corner else l, cy, corner, stroke)
        bar(cx, if (bottom) b - corner else t, stroke, corner)
    }
    bar(l + (window.width - span) / 2, t - stroke / 2, span, stroke)
    bar(l + (window.width - span) / 2, b - stroke / 2, span, stroke)
    bar(l - stroke / 2, t + (window.height - span) / 2, stroke, span)
    bar(r - stroke / 2, t + (window.height - span) / 2, stroke, span)
}

/** Stripes rising to the right every hatch tile, each on a dark line a point below, anchored on the picture's corner. */
private fun DrawScope.hatch(picture: Rect) {
    val s = DS.WindowStyle
    val tile = s.hatchTile.toPx()
    val width = s.hatchStroke.toPx()
    val (l, t, w, h) = listOf(picture.left, picture.top, picture.width, picture.height)
    val first = floor((l + t) / tile).toInt()
    val last = ceil((l + w + t + h) / tile).toInt()
    for ((drop, ink) in listOf(1f * density to s.haloInk, 0f to s.ink.copy(alpha = s.hatchInk))) {
        for (n in first..last) {
            val sum = n * tile
            drawLine(ink, Offset(sum - t - h - tile, t + h + tile + drop), Offset(sum - t + tile, t - tile + drop), width)
        }
    }
}

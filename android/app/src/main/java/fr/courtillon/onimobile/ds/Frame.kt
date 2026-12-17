package fr.courtillon.onimobile.ds

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import kotlin.math.min

/**
 * The measuring window at `window` over a picture at `picture`, both in this layer's pixels: the film it leaves out
 * under one flat veil, its border, a bracket at each corner and a bar across each edge in white, each bar on a dark halo.
 */
fun DrawScope.measuringWindow(picture: Rect, window: Rect, held: Boolean = false) {
    val s = DS.WindowStyle
    clipRect(picture.left, picture.top, picture.right, picture.bottom) {
        clipRect(window.left, window.top, window.right, window.bottom, ClipOp.Difference) { drawRect(s.veil, picture.topLeft, picture.size) }
    }
    // Halos first, then the white as one shape: a translucent ink laid twice where bars cross would show the seam.
    val border = s.edge.toPx() * if (held) 2 else 1
    val ring = Path().apply {
        op(
            Path().apply { addRect(window.inflate(border / 2)) },
            Path().apply { addRect(window.deflate(border / 2)) },
            PathOperation.Difference,
        )
    }
    val stroke = s.cornerStroke.toPx()
    val halo = s.halo.toPx()
    val corner = min(s.corner.toPx(), min(window.width, window.height) / 3)
    val span = min(s.edgeBar.toPx(), maxOf(min(window.width, window.height) - 2 * corner, 4 * stroke))
    val halos = Path()
    val bars = Path()
    val bar = { x: Float, y: Float, w: Float, h: Float ->
        halos.addRect(Rect(x - halo / 2, y - halo / 2, x + w + halo / 2, y + h + halo / 2))
        bars.addRect(Rect(x, y, x + w, y + h))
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
    drawPath(halos, s.haloInk)
    drawPath(Path().apply { op(ring, bars, PathOperation.Union) }, s.ink)
}

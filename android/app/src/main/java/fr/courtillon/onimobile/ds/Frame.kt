package fr.courtillon.onimobile.ds

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import kotlin.math.min

/** The measuring window's two shapes, kept by whoever draws it and filled again each frame, so a drag makes none. */
class WindowPaths {
    internal val halos = Path()
    internal val whites = Path()
}

/**
 * The measuring window at `window` over a picture at `picture`, both in this layer's pixels: the film it leaves out
 * under one flat veil, its border and, unless `bare` as the loupe shows it, a bracket at each corner and a bar across
 * each edge in white, each bar on a dark halo. The whites are drawn at `bracketAlpha` of their ink.
 */
fun DrawScope.measuringWindow(
    picture: Rect, window: Rect, paths: WindowPaths, held: Boolean = false, bracketAlpha: Float = 1f, bare: Boolean = false,
) {
    val s = DS.WindowStyle
    clipRect(picture.left, picture.top, picture.right, picture.bottom) {
        clipRect(window.left, window.top, window.right, window.bottom, ClipOp.Difference) { drawRect(s.veil, picture.topLeft, picture.size) }
    }
    // Halos first, then the white as one shape: every box wound alike fills once where boxes cross, so no seam shows.
    val halos = paths.halos
    val whites = paths.whites
    halos.rewind()
    whites.rewind()
    val (l, t, r, b) = window
    val edge = s.edge.toPx() * if (held) 2 else 1
    whites.box(l - edge / 2, t - edge / 2, r + edge / 2, t + edge / 2)
    whites.box(l - edge / 2, b - edge / 2, r + edge / 2, b + edge / 2)
    whites.box(l - edge / 2, t + edge / 2, l + edge / 2, b - edge / 2)
    whites.box(r - edge / 2, t + edge / 2, r + edge / 2, b - edge / 2)
    if (bare) {
        drawPath(whites, s.ink)
        return
    }
    val stroke = s.cornerStroke.toPx()
    val halo = s.halo.toPx()
    val corner = min(s.corner.toPx(), min(window.width, window.height) / 3)
    val span = min(s.edgeBar.toPx(), maxOf(min(window.width, window.height) - 2 * corner, 4 * stroke))
    for (n in 0 until 4) {
        val right = (n and 1) != 0
        val bottom = (n and 2) != 0
        val cx = if (right) r - stroke else l
        val cy = if (bottom) b - stroke else t
        bar(paths, halo, if (right) r - corner else l, cy, corner, stroke)
        bar(paths, halo, cx, if (bottom) b - corner else t, stroke, corner)
    }
    bar(paths, halo, l + (window.width - span) / 2, t - stroke / 2, span, stroke)
    bar(paths, halo, l + (window.width - span) / 2, b - stroke / 2, span, stroke)
    bar(paths, halo, l - stroke / 2, t + (window.height - span) / 2, stroke, span)
    bar(paths, halo, r - stroke / 2, t + (window.height - span) / 2, stroke, span)
    drawPath(halos, s.haloInk)
    drawPath(whites, s.ink.copy(alpha = s.ink.alpha * bracketAlpha))
}

/** A bar of `w` by `h` at `x`, `y` in the whites, its halo `halo` wider in the halos. */
private fun bar(paths: WindowPaths, halo: Float, x: Float, y: Float, w: Float, h: Float) {
    paths.halos.box(x - halo / 2, y - halo / 2, x + w + halo / 2, y + h + halo / 2)
    paths.whites.box(x, y, x + w, y + h)
}

/** A box added clockwise, as every other, so the non-zero fill unites them. */
private fun Path.box(left: Float, top: Float, right: Float, bottom: Float) {
    moveTo(left, top)
    lineTo(right, top)
    lineTo(right, bottom)
    lineTo(left, bottom)
    close()
}

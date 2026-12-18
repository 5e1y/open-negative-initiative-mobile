package fr.courtillon.onimobile.ds

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.IntSize

/**
 * Where a film `frame` lies in a pane of `box`: whole and centred, `margin` kept free on each side. The measuring
 * step and Preparing both lay it by this, so the frame does not move from one to the other.
 */
fun filmRect(box: Size, frame: IntSize, margin: Float): Rect =
    if (frame.width <= 0 || frame.height <= 0) Rect(Offset(box.width / 2, box.height / 2), Size.Zero)
    else filmRect(box, frame.width.toFloat() / frame.height, margin)

/** The same for a frame `aspect` wide for one high, before its pixels are read. */
fun filmRect(box: Size, aspect: Float, margin: Float): Rect {
    val inner = Rect(Offset.Zero, box).deflate(margin)
    if (inner.width <= 0f || inner.height <= 0f) return Rect(Offset(box.width / 2, box.height / 2), Size.Zero)
    return fitted(inner, aspect)
}

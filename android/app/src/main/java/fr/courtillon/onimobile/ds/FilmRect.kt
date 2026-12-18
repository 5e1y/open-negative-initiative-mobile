package fr.courtillon.onimobile.ds

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.IntSize
import kotlin.math.max
import kotlin.math.min

/**
 * Where a film `frame` lies in a pane of `box`: whole and centred, `margin` kept free on each side. The measuring
 * step and Preparing both lay it by this, so the frame does not move from one to the other.
 */
fun filmRect(box: Size, frame: IntSize, margin: Float): Rect {
    if (frame.width <= 0 || frame.height <= 0) return Rect(Offset(box.width / 2, box.height / 2), Size.Zero)
    val scale = max(0f, min((box.width - 2 * margin) / frame.width, (box.height - 2 * margin) / frame.height))
    val size = Size(frame.width * scale, frame.height * scale)
    return Rect(Offset((box.width - size.width) / 2, (box.height - size.height) / 2), size)
}

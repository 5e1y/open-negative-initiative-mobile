package fr.courtillon.onimobile.ds

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect

/**
 * A scanner's light passing along `width` from `x`: a stretch of `ProgressStyle.segment` of it, soft at both ends, at
 * `phase` of its pass (0 enters at the start, 1 leaves at the end), `alpha` of its ink. Kept under a print when motion is reduced.
 */
fun DrawScope.lightPass(x: Float, y: Float, width: Float, height: Float, phase: Float, alpha: Float = 1f) {
    val w = width * DS.ProgressStyle.segment
    val at = x - w + (width + w) * phase
    val ink = DS.ProgressStyle.fill
    val lit = ink.copy(alpha = ink.alpha * alpha)
    val light = Brush.horizontalGradient(0f to lit.copy(alpha = 0f), 0.5f to lit, 1f to lit.copy(alpha = 0f), startX = at, endX = at + w)
    clipRect(x, y, x + width, y + height) { drawRect(light, Offset(at, y), Size(w, height)) }
}

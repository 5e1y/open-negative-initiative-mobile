package fr.courtillon.onimobile.ds

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import kotlin.math.abs
import kotlin.math.min

/**
 * A scrolling row's or column's ends melting into what lies under it over `reach`, each by its own strength, 0 whole
 * to 1 gone at the edge: the content is masked, so no ground is painted over it.
 */
fun Modifier.fadeEnds(vertical: Boolean, start: Float, end: Float, reach: Dp = OnItsSide.stripFade): Modifier =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
        drawContent()
        val far = reach.toPx()
        val length = if (vertical) size.height else size.width
        fade(vertical, start, 0f, far)
        fade(vertical, end, length, length - far)
    }

/** One end's mask, from `from` (kept at `1 - strength`) to `to` (kept whole): the content's alpha times the brush's. */
private fun DrawScope.fade(vertical: Boolean, strength: Float, from: Float, to: Float) {
    if (strength <= 0f) return
    val ramp = listOf(Color.Black.copy(alpha = 1f - strength.coerceAtMost(1f)), Color.Black)
    val lead = min(from, to)
    val reach = abs(to - from)
    if (vertical) drawRect(Brush.verticalGradient(ramp, from, to), Offset(0f, lead), Size(size.width, reach), blendMode = BlendMode.DstIn)
    else drawRect(Brush.horizontalGradient(ramp, from, to), Offset(lead, 0f), Size(reach, size.height), blendMode = BlendMode.DstIn)
}

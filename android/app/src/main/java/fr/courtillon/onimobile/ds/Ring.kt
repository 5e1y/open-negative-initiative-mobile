package fr.courtillon.onimobile.ds

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.min

/** What an export's ring tells: the work going, done, or halted short of its end. */
enum class RingState { RUNNING, DONE, HALTED }

/**
 * A keycap's export told on its face: a thin ring inside the face's own outline, a circle on a round key and a pill
 * on a worded one, filled clockwise from twelve o'clock to `fraction`. Drawn over the cap, which it never changes.
 */
fun Modifier.exportRing(fraction: Float, state: RingState?): Modifier = if (state == null) this else drawWithCache {
    val width = RingStyle.width.toPx()
    // The stroke's centre line: the socket's ring, then the inset, then half the stroke, inside the key's box.
    val inset = DS.ButtonStyle.ring.toPx() + RingStyle.inset.toPx() + width / 2
    val box = Rect(inset, inset, size.width - inset, size.height - inset)
    val radius = (DS.ButtonStyle.radius.toPx() - inset).coerceIn(0f, min(box.width, box.height) / 2)
    val outline = Path().apply {
        moveTo(box.center.x, box.top)
        lineTo(box.right - radius, box.top)
        arcTo(Rect(box.right - 2 * radius, box.top, box.right, box.top + 2 * radius), -90f, 90f, false)
        lineTo(box.right, box.bottom - radius)
        arcTo(Rect(box.right - 2 * radius, box.bottom - 2 * radius, box.right, box.bottom), 0f, 90f, false)
        lineTo(box.left + radius, box.bottom)
        arcTo(Rect(box.left, box.bottom - 2 * radius, box.left + 2 * radius, box.bottom), 90f, 90f, false)
        lineTo(box.left, box.top + radius)
        arcTo(Rect(box.left, box.top, box.left + 2 * radius, box.top + 2 * radius), 180f, 90f, false)
        close()
    }
    val measure = PathMeasure().apply { setPath(outline, false) }
    val filled = fraction.coerceIn(0f, 1f)
    val arc = Path().also { if (filled < 1f) measure.getSegment(0f, measure.length * filled, it, true) }
    val ink = if (state == RingState.HALTED) RingStyle.halted else RingStyle.arc
    onDrawWithContent {
        drawContent()
        if (box.width <= 0f || box.height <= 0f) return@onDrawWithContent
        drawPath(outline, RingStyle.track, style = Stroke(width))
        if (filled >= 1f) drawPath(outline, ink, style = Stroke(width))
        else if (filled > 0f) drawPath(arc, ink, style = Stroke(width, cap = StrokeCap.Round))
    }
}

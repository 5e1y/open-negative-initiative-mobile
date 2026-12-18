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
 * A bar key's export told on its face: a thin ring inside the face's own outline, a circle on a round key and a pill
 * on a worded one, filled clockwise from twelve o'clock to `fraction`, read as it draws. Drawn over the cap.
 */
fun Modifier.exportRing(fraction: () -> Float, state: RingState?): Modifier = if (state == null) this else drawWithCache {
    val width = RingStyle.width.toPx()
    // The bar's face is `export` tall, centred in the key's box; the stroke's centre line lies `inset` inside it.
    val face = (size.height - DS.BarStyle.export.toPx()) / 2
    val inset = face + RingStyle.inset.toPx() + width / 2
    val box = Rect(inset, inset, size.width - inset, size.height - inset)
    val radius = min(box.width, box.height) / 2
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
    val arc = Path()
    val ink = if (state == RingState.HALTED) RingStyle.halted else RingStyle.arc
    val track = Stroke(width)
    val round = Stroke(width, cap = StrokeCap.Round)
    onDrawWithContent {
        drawContent()
        if (box.width <= 0f || box.height <= 0f) return@onDrawWithContent
        drawPath(outline, RingStyle.track, style = track)
        val filled = fraction().coerceIn(0f, 1f)
        if (filled >= 1f) drawPath(outline, ink, style = track)
        else if (filled > 0f) {
            arc.rewind()
            measure.getSegment(0f, measure.length * filled, arc, true)
            drawPath(arc, ink, style = round)
        }
    }
}

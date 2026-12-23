package fr.courtillon.onimobile.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChangeIgnoreConsumed
import androidx.compose.ui.input.pointer.util.VelocityTracker
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.roll.RollModel

/**
 * Whether the black's point has the stage: it is the open photo's, so while another one passes in, is asked or has its
 * frame awaited, the stage is that one's and swipes chain on.
 */
internal fun RollModel.placing(pager: Pager): Boolean {
    val open = photo?.index?.toInt()
    return basePoint != null && pager.from == null && askedPhoto.let { it == null || it == open } && waiting.let { it == null || it == open }
}

/**
 * The film base's point on the photo while it is placed, its loupe open over it all the while (owner). The
 * stage's every touch is its own: a drag from anywhere moves it by the finger's travel, so the finger never hides it and
 * nothing jumps; nothing pans or zooms meanwhile. Let go, the base is picked under it and the point goes; a flick along
 * picks nothing and pages. `image` is the photo's rect here, read before its first frame.
 */
@Composable
internal fun BasePoint(m: RollModel, pager: Pager, image: () -> Rect?) {
    val at = m.basePoint ?: return
    if (!m.placing(pager)) return
    val model by rememberUpdatedState(m)
    val rect = image()
    val place by rememberUpdatedState(rect)
    val haptics = LocalHaptics.current
    // The stage is the point's from the first moment it stands, its place known or not, so no touch falls through.
    Box(
        Modifier.fillMaxSize().pointerInput(pager) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                down.consume()
                val from = model.basePoint
                val pace = VelocityTracker()
                pace.addPosition(down.uptimeMillis, down.position)
                var travel = Offset.Zero
                var moving = false
                while (true) {
                    val event = awaitPointerEvent()
                    val c = event.changes.firstOrNull { it.id == down.id }
                    // Read before the events are consumed: a consumed change reports no travel.
                    val d = c?.positionChangeIgnoreConsumed() ?: Offset.Zero
                    event.changes.forEach { it.consume() }
                    // The lift told too: a finger that rested before it has no speed left.
                    if (c != null) pace.addPosition(c.uptimeMillis, c.position)
                    if (c == null || !c.pressed) {
                        // A touch that moved nothing, or one the system took away, picks nothing.
                        if (moving && c != null) {
                            val speed = pace.calculateVelocity().x
                            val held = c.uptimeMillis - down.uptimeMillis
                            val flick = flicked(c.position - down.position, speed, held, DS.EditorStyle.pageFling.toPx(), viewConfiguration.longPressTimeoutMillis)
                            if (flick && pager.flick(speed)) model.passPoint(from) else model.dropPoint()
                        }
                        break
                    }
                    val r = place ?: continue
                    if (!moving) {
                        travel += d
                        if (travel.getDistance() <= viewConfiguration.touchSlop) continue
                        moving = true
                        haptics.tick()
                        continue
                    }
                    if (r.width > 0f && r.height > 0f) model.dragPoint(Offset(d.x / r.width, d.y / r.height))
                }
            }
        },
    )
    rect ?: return
    val p = Offset(rect.left + at.x * rect.width, rect.top + at.y * rect.height)
    // The loupe follows the point and reads again as each frame of the photo lands under it.
    LaunchedEffect(p, rect.size, m.displayed, m.veiled) { model.aimPoint(p, rect.size) }
    Spacer(Modifier.fillMaxSize().drawBehind { basePoint(p) })
}

/** The point at `p`: a crosshair round its ring, so it reads on any film, its ticks, then the ring, then the dot. */
internal fun DrawScope.basePoint(p: Offset) {
    val st = DS.BasePointStyle
    val r = st.ring.toPx()
    val (a, b) = r + st.tickGap.toPx() to r + st.tickGap.toPx() + st.tick.toPx()
    for ((dx, dy) in listOf(1f to 0f, -1f to 0f, 0f to 1f, 0f to -1f)) {
        val from = p + Offset(dx * a, dy * a)
        val to = p + Offset(dx * b, dy * b)
        drawLine(st.rimInk, from, to, st.stroke.toPx() + 2 * st.rim.toPx(), StrokeCap.Round)
        drawLine(st.ink, from, to, st.stroke.toPx(), StrokeCap.Round)
    }
    drawCircle(st.rimInk, r, p, style = Stroke(st.stroke.toPx() + 2 * st.rim.toPx()))
    drawCircle(st.ink, r, p, style = Stroke(st.stroke.toPx()))
    drawCircle(st.rimInk, st.dot.toPx() + st.rim.toPx(), p)
    drawCircle(st.ink, st.dot.toPx(), p)
}

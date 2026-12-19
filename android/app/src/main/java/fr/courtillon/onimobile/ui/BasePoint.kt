package fr.courtillon.onimobile.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.pointerInput
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.roll.RollModel

/**
 * The film base's point on the photo while it is placed, the stage's every touch its own (owner, r32): a drag anywhere
 * moves it by the finger's travel, so the finger never hides it, a tap sets it where it lands; the loupe shows what
 * lies under it all the while. Nothing pages, pans or zooms meanwhile. `image` is the photo's rect here.
 */
@Composable
internal fun BasePoint(m: RollModel, image: () -> Rect?) {
    val at = m.basePoint ?: return
    // The point is the open photo's: while a photo is asked, or another's frame awaited, the stage is that one's.
    if (m.askedPhoto != null || m.waiting.let { it != null && it != m.photo?.index?.toInt() }) return
    val model by rememberUpdatedState(m)
    val place by rememberUpdatedState(image() ?: m.displayed?.photo?.rect())
    val rect = place ?: return
    val haptics = LocalHaptics.current
    val st = DS.BasePointStyle
    val p = Offset(rect.left + at.x * rect.width, rect.top + at.y * rect.height)
    Spacer(
        Modifier.fillMaxSize().drawBehind {
            val r = st.ring.toPx()
            val (a, b) = r + st.tickGap.toPx() to r + st.tickGap.toPx() + st.tick.toPx()
            // A crosshair round the ring, so the point reads on any film: its ticks, then the ring, then the dot.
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
        },
    )
    Box(
        Modifier.fillMaxSize().pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                down.consume()
                val start = place ?: return@awaitEachGesture
                val first = model.basePoint ?: return@awaitEachGesture
                // The loupe comes as the finger lands, over the point as it stands.
                fun moveTo(q: Offset, r: Rect) {
                    val c = Offset(q.x.coerceIn(0f, 1f), q.y.coerceIn(0f, 1f))
                    model.dragPoint(c, Offset(r.left + c.x * r.width, r.top + c.y * r.height), r.size)
                }
                moveTo(first, start)
                var travel = Offset.Zero
                var dragging = false
                var lifted = false
                try {
                    while (true) {
                        val event = awaitPointerEvent()
                        event.changes.forEach { it.consume() }
                        val c = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!c.pressed) {
                            lifted = true
                            break
                        }
                        val r = place ?: break
                        val from = model.basePoint ?: break
                        val d = c.positionChange()
                        travel += d
                        if (!dragging && travel.getDistance() > viewConfiguration.touchSlop) {
                            dragging = true
                            haptics.tick()
                        }
                        if (dragging) moveTo(Offset(from.x + d.x / r.width, from.y + d.y / r.height), r)
                    }
                    // A tap sets the point where the finger landed, on the photo.
                    if (lifted && !dragging) {
                        val r = place ?: return@awaitEachGesture
                        if (r.width > 0f && r.height > 0f) {
                            moveTo(Offset((down.position.x - r.left) / r.width, (down.position.y - r.top) / r.height), r)
                            haptics.tick()
                        }
                    }
                } finally {
                    model.dropPoint()
                }
            }
        },
    )
}

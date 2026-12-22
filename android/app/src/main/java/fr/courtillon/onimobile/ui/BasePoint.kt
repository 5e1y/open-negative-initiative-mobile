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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChangeIgnoreConsumed
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.roll.RollModel

/**
 * The film base's point on the photo while it is placed, its loupe open over it all the while (owner). The
 * stage's every touch is its own: a drag from anywhere moves it by the finger's travel, so the finger never hides it and
 * nothing jumps; nothing pages, pans or zooms meanwhile. Let go, the base is picked under it. `image` is the photo's rect here, read before its first frame.
 */
@Composable
internal fun BasePoint(m: RollModel, image: () -> Rect?) {
    val at = m.basePoint ?: return
    // The point is the open photo's: while another photo is asked, or its frame awaited, the stage is that one's.
    val open = m.photo?.index?.toInt()
    if (m.askedPhoto.let { it != null && it != open } || m.waiting.let { it != null && it != open }) return
    val model by rememberUpdatedState(m)
    val rect = image()
    val place by rememberUpdatedState(rect)
    val haptics = LocalHaptics.current
    // The stage is the point's from the first moment it stands, its place known or not, so no touch falls through.
    Box(
        Modifier.fillMaxSize().pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                down.consume()
                var travel = Offset.Zero
                var moving = false
                while (true) {
                    val event = awaitPointerEvent()
                    val c = event.changes.firstOrNull { it.id == down.id }
                    // Read before the events are consumed: a consumed change reports no travel.
                    val d = c?.positionChangeIgnoreConsumed() ?: Offset.Zero
                    event.changes.forEach { it.consume() }
                    if (c == null || !c.pressed) {
                        // A touch that moved nothing, or one the system took away, picks nothing.
                        if (moving && c != null) model.dropPoint()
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
    val st = DS.BasePointStyle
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
}

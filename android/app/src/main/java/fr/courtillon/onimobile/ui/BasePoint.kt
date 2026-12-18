package fr.courtillon.onimobile.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.roll.RollModel
import kotlin.math.roundToInt

/**
 * The film base's point on the photo while it is placed: it follows zoom and pan, and a finger within its reach drags
 * it, the loupe showing what lies under it; elsewhere the stage keeps its touches. `image` is the photo's rect here.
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
            drawCircle(st.rimInk, r, p, style = Stroke(st.stroke.toPx() + 2 * st.rim.toPx()))
            drawCircle(st.ink, r, p, style = Stroke(st.stroke.toPx()))
            drawCircle(st.rimInk, st.dot.toPx() + st.rim.toPx(), p)
            drawCircle(st.ink, st.dot.toPx(), p)
        },
    )
    // Only the point's reach takes a touch: pinch, pan, swipe and hold stay the stage's around it.
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .offset { IntOffset((p.x - st.reach.toPx()).roundToInt(), (p.y - st.reach.toPx()).roundToInt()) }
                .size(st.reach * 2)
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        down.consume()
                        haptics.tick()
                        try {
                            // The loupe comes as the finger lands, over the point as it stands.
                            val r0 = place
                            val a0 = model.basePoint
                            if (r0 != null && a0 != null) model.dragPoint(a0, Offset(r0.left + a0.x * r0.width, r0.top + a0.y * r0.height), r0.size)
                            while (true) {
                                val event = awaitPointerEvent()
                                if (event.changes.count { it.pressed } > 1) break
                                val c = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!c.pressed) break
                                val r = place ?: break
                                val from = model.basePoint ?: break
                                val d = c.positionChange()
                                c.consume()
                                val q = Offset(
                                    (from.x + d.x / r.width).coerceIn(0f, 1f),
                                    (from.y + d.y / r.height).coerceIn(0f, 1f),
                                )
                                model.dragPoint(q, Offset(r.left + q.x * r.width, r.top + q.y * r.height), r.size)
                            }
                        } finally {
                            model.dropPoint()
                        }
                    }
                },
        )
    }
}

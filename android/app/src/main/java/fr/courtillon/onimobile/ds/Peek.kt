package fr.courtillon.onimobile.ds

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput

/**
 * The control's value held without it: `peek(true)` and a hold felt, then the touch kept from every other hand until it
 * lifts or strays past the slop, which lets it go (`peek(false)`); no drag starts in that touch.
 */
internal suspend fun AwaitPointerEventScope.peekHeld(id: PointerId, haptics: Grammar, peek: (Boolean) -> Unit) {
    val from = currentEvent.changes.firstOrNull { it.id == id }?.position ?: return
    haptics.hold()
    peek(true)
    var on = true
    try {
        while (true) {
            // Taken first, so neither the photo's hand nor a tap under it reads this touch.
            val c = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == id } ?: break
            c.consume()
            if (!c.pressed) break
            if (on && (c.position - from).getDistance() > viewConfiguration.touchSlop) {
                on = false
                peek(false)
            }
        }
    } finally {
        if (on) peek(false)
    }
}

/** Whether the finger `down` stays still for `holdMs`: false once it lifts, strays past the slop or another hand takes it. */
internal suspend fun AwaitPointerEventScope.heldStill(down: PointerInputChange, holdMs: Long): Boolean =
    withTimeoutOrNull(holdMs) {
        while (true) {
            val c = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
            if (!c.pressed || c.isConsumed || (c.position - down.position).getDistance() > viewConfiguration.touchSlop) break
        }
        false
    } ?: true

/**
 * A control's line that shows the photo without it while a finger holds it still `holdMs` (see `peekHeld`), for a
 * control with no rail of its own; nothing when `peek` is null.
 */
fun Modifier.peekable(holdMs: Long = DS.SliderStyle.holdMs, peek: ((Boolean) -> Unit)?): Modifier =
    if (peek == null) this else composed {
        val haptics = LocalHaptics.current
        val owner by rememberUpdatedState(peek)
        pointerInput(holdMs) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                if (heldStill(down, holdMs)) peekHeld(down.id, haptics) { owner(it) }
            }
        }
    }

/** A hairline in the tertiary ink drawn through the content's middle, `along` of its width from the left. */
fun Modifier.struck(along: () -> Float): Modifier = drawWithContent {
    drawContent()
    val t = along().coerceIn(0f, 1f)
    if (t <= 0f) return@drawWithContent
    val line = DS.Stroke.hairline.toPx()
    drawRect(DS.Ink.tertiary, Offset(0f, (size.height - line) / 2), Size(size.width * t, line))
}

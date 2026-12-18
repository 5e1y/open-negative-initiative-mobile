package fr.courtillon.onimobile.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.positionChange
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Grammar
import fr.courtillon.onimobile.ds.letGo
import fr.courtillon.onimobile.ds.opening
import fr.courtillon.onimobile.roll.RollModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import uniffi.oni_mobile_ffi.Displayed

/** The photo as the screen shows it, in the surface's pixels, within the stage: its sides, its top and its foot. */
data class Span(val left: Float, val top: Float, val right: Float, val foot: Float)

/** The photo's displayed rectangle met with the stage it is laid in. */
fun Displayed.span(): Span = Span(
    max(photo.left, stage.left).toFloat(),
    max(photo.top, stage.top).toFloat(),
    min(photo.right, stage.right).toFloat(),
    min(photo.bottom, stage.bottom).toFloat(),
)

/**
 * A split's seam across the photo, from `left` to `right` in pixels: kept on the photo, each arrival on either side
 * told once until the seam is back `DS.HapticStyle.rearm` of the width, and a tag on either side while `room` is left.
 */
class Wipe(private val left: Float, private val right: Float, private val room: Float) {
    enum class Edge { LEFT, RIGHT }

    var seam = left
        private set
    private var leftArmed = true
    private var rightArmed = true
    private var arrival: Edge? = null

    /** The split opened under the finger at `x`: a seam begun on a side has not arrived at it. */
    fun enter(x: Float): Float {
        seam = x.coerceIn(left, right)
        leftArmed = seam != left
        rightArmed = seam != right
        arrival = null
        return seam
    }

    /** The seam following the finger to `x`, on the photo. */
    fun move(x: Float): Float {
        seam = x.coerceIn(left, right)
        val back = (right - left) * DS.HapticStyle.rearm
        if (seam - left >= back) leftArmed = true
        if (right - seam >= back) rightArmed = true
        if (seam == left && leftArmed) {
            leftArmed = false
            arrival = Edge.LEFT
        }
        if (seam == right && rightArmed) {
            rightArmed = false
            arrival = Edge.RIGHT
        }
        return seam
    }

    /** The side the seam has just arrived at, told once. */
    fun arrived(): Edge? = arrival.also { arrival = null }

    /** Whether each side keeps room for its tag: Before left of the seam, After right of it. */
    fun labels(): Pair<Boolean, Boolean> = labels(left, right, seam, room)

    companion object {
        /** A slide past `slop` leaning sideways by `DS.CompareStyle.dominance` and more. */
        fun dominant(dx: Float, dy: Float, slop: Float): Boolean =
            hypot(dx, dy) > slop && abs(dx) > DS.CompareStyle.dominance * abs(dy)

        fun labels(left: Float, right: Float, seam: Float, room: Float): Pair<Boolean, Boolean> =
            (seam - left > room) to (right - seam > room)
    }
}

/**
 * Compare as a held finger works it: Before shown on the hold, a sideways slide splitting it at the finger, the
 * release fading back to the photo. `onHeld`, `onHeldMove` and `onHeldEnd` take it from whichever recogniser holds.
 */
internal class Compare(private val m: RollModel, private val haptics: Grammar, val span: () -> Span?) {
    /** Where the entry and the release animate, the touch slop and a tag's room, in pixels, as the screen sets them. */
    var scope: CoroutineScope? = null
    var slop = 0f
    var room = 0f

    private var wipe: Wipe? = null
    private var from = Offset.Zero
    private var after = 0f
    private var entering: Job? = null
    private var fading: Job? = null
    /** Bumped by each hold and each cut, so a release fading out never ends the hold come after it. */
    private var held = 0

    /** When the last hold ended, so its lift is never the first tap of a double tap. */
    private var endedAt = 0L

    /** Whether a hold ended within `ms`. */
    fun lately(ms: Long): Boolean = android.os.SystemClock.uptimeMillis() - endedAt < ms

    /** Whether a split follows the finger. */
    val splitting: Boolean get() = wipe != null

    /** Held still at `x`, `y` past the long press: Before over the whole photo. */
    fun onHeld(x: Float, y: Float) {
        held++
        entering?.cancel()
        fading?.cancel()
        wipe = null
        from = Offset(x, y)
        haptics.tick()
        m.compare(true)
    }

    /** The held finger at `x`, `y`: a sideways slide opens the split there, which then follows it. */
    fun onHeldMove(x: Float, y: Float) {
        if (!m.comparing) return
        val w = wipe
        if (w != null) {
            m.split(w.move(x), after)
            if (w.arrived() != null) haptics.edge()
            return
        }
        val s = span() ?: return
        if (s.right <= s.left || !Wipe.dominant(x - from.x, y - from.y, slop)) return
        val opened = Wipe(s.left, s.right, room)
        wipe = opened
        haptics.tick()
        after = 0f
        m.split(opened.enter(x), after)
        val sc = scope ?: return run { after = 1f; m.split(opened.seam, after) }
        entering = sc.launch {
            opening(DS.CompareStyle.splitInMs) { v ->
                if (wipe === opened && m.comparing) {
                    after = v
                    m.split(opened.seam, v)
                }
            }
        }
    }

    /** The finger lifted: a split fades back to the photo, Before whole is let go at once. */
    fun onHeldEnd() {
        endedAt = android.os.SystemClock.uptimeMillis()
        entering?.cancel()
        val split = wipe != null
        wipe = null
        if (!m.comparing) return
        val sc = scope
        if (!split || sc == null) return m.compare(false)
        val mine = held
        fading = sc.launch {
            try {
                letGo(DS.CompareStyle.outMs) { v -> if (mine == held) m.fade(v) }
            } finally {
                if (mine == held) m.compare(false)
            }
        }
    }

    /** The gesture cut off (the phone turned, the editor left): Before let go at once. */
    fun cut() {
        endedAt = android.os.SystemClock.uptimeMillis()
        held++
        entering?.cancel()
        fading?.cancel()
        wipe = null
        if (m.comparing) m.compare(false)
    }
}

/**
 * The interim recogniser of a held Compare: a finger held still past the long press, alone, while `ready`, then
 * followed until it lifts or a second one comes, its points moved by `shift` into the photo's own. A drag another
 * detector took first is never held.
 */
internal suspend fun PointerInputScope.held(compare: Compare, shift: () -> Offset = { Offset.Zero }, ready: () -> Boolean) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        if (!ready()) return@awaitEachGesture
        compare.slop = viewConfiguration.touchSlop
        compare.room = DS.CompareStyle.labelRoom.toPx()
        // Null once the long press is reached; read after every other detector, so a drag one took ends the wait.
        val left = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
            var travel = Offset.Zero
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Final)
                val c = event.changes.firstOrNull { it.id == down.id }
                if (c == null || !c.pressed || c.isConsumed || event.changes.count { it.pressed } > 1) break
                travel += c.positionChange()
                if (travel.getDistance() > viewConfiguration.touchSlop) break
            }
            true
        }
        if (left != null || !ready()) return@awaitEachGesture
        val at = currentEvent.changes.firstOrNull { it.id == down.id }?.position ?: down.position
        val d = shift()
        compare.onHeld(at.x + d.x, at.y + d.y)
        var ended = false
        try {
            while (true) {
                val event = awaitPointerEvent()
                val c = event.changes.firstOrNull { it.id == down.id }
                if (c == null || !c.pressed || event.changes.count { it.pressed } > 1) break
                compare.onHeldMove(c.position.x + d.x, c.position.y + d.y)
                if (compare.splitting) c.consume()
            }
            ended = true
            compare.onHeldEnd()
        } finally {
            if (!ended) compare.cut()
        }
    }
}

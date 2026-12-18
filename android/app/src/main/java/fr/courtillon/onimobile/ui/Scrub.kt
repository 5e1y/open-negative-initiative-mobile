package fr.courtillon.onimobile.ui

import android.graphics.Rect as AndroidRect
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.snap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Grammar
import fr.courtillon.onimobile.ds.Motion
import fr.courtillon.onimobile.ds.unless
import fr.courtillon.onimobile.roll.RollModel
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The photo paged by the hand at fit, as the Photos app does (owner, 2026-12-18): it follows the finger, the next one's
 * preview beside it; past a third or flung, the next opens, else it springs back. The roll's ends give like rubber.
 */
internal class Pager(private val m: RollModel, private val haptics: Grammar) {
    var scope: CoroutineScope? = null
    var glass: Glass? = null
    var reduced = false
    /** The stage's width the photo travels, in the overlay's pixels. */
    var room = 1f
    /** Between two photos as they pass, and the speed that flings, in pixels. */
    var gapPx = 0f
    var flingPx = 0f
    /** How far the photo stands from its place: the overlay draws while it is not zero or a hand-over runs. */
    var shift by mutableFloatStateOf(0f)
        private set
    var from by mutableStateOf<Int?>(null)
        private set
    /** The photo left as the screen showed it, copied as the drag began. */
    var here by mutableStateOf<ImageBitmap?>(null)
        private set
    var alpha by mutableFloatStateOf(1f)
        private set
    private var raw = 0f
    private var ended = false
    private var moving: Job? = null

    private fun count(): Int = m.roll?.photos?.size ?: 0
    private fun openable(i: Int): Boolean = i in 0 until count() && m.roll?.prepared?.getOrElse(i) { false } == true && i != m.flat

    /** The neighbour the photo moves toward, `raw` its direction. */
    fun toward(): Int? = from?.let { if (raw < 0f || shift < 0f) it + 1 else it - 1 }

    /** What stands for photo `i` beside the one left: its preview, else one read while the drag runs. */
    fun picture(i: Int): ImageBitmap? = m.preview(i) ?: m.scrubShot?.takeIf { it.first == i }?.second ?: m.tiles[i]

    /** A drag along the photo began. */
    fun begin() {
        val at = m.photo?.index?.toInt() ?: m.waiting ?: return
        moving?.cancel()
        if (from != at) here = null
        from = at
        raw = shift
        alpha = 1f
        ended = false
        val v = glass?.view
        val photo = m.displayed?.takeIf { it.fitted }?.photo
        if (m.pictures) here = m.picture
        else if (v != null && photo != null && here == null) scope?.launch {
            val r = AndroidRect(photo.left.roundToInt(), photo.top.roundToInt(), photo.right.roundToInt(), photo.bottom.roundToInt())
            if (!r.intersect(0, 0, v.width, v.height)) return@launch
            snapshot(v, r, stageSide(v, r.width(), r.height()))?.let { if (from == at) here = it.asImageBitmap() }
        }
    }

    /** The finger moved `dx` along. */
    fun drag(dx: Float) {
        if (from == null) return
        raw += dx
        val next = toward() ?: return
        val beyond = !openable(next)
        shift = if (beyond) raw * DS.EditorStyle.pageBand else raw
        if (!beyond && m.preview(next) == null && m.scrubbing != next) m.scrub(next)
        if (beyond && !ended && abs(raw) > room * DS.EditorStyle.pageEndAt) {
            ended = true
            haptics.edge()
        }
    }

    /** The finger lifted at `speed` px/s along: the next photo opened past a third or flung, else back to its place. */
    fun release(speed: Float) {
        val at = from ?: return
        val next = toward()
        val flung = abs(speed) > flingPx && (speed < 0f) == (raw < 0f)
        val goes = next != null && openable(next) && (abs(raw) > room * DS.EditorStyle.pageCommit || flung)
        val sc = scope ?: return reset()
        moving?.cancel()
        moving = sc.launch {
            val gap = room + gapPx
            val end = if (!goes) 0f else if (raw < 0f) -gap else gap
            animate(shift, end, speed, Motion.settle<Float>().unless(reduced)) { v, _ -> shift = v }
            if (!goes || next == null) return@launch reset()
            m.scrub(null)
            m.open(next)
            // The neighbour holds the stage till the open has laid its own stand-in or its frame, then fades away.
            withTimeoutOrNull(DS.EditorStyle.pageHandMs) {
                snapshotFlow { (m.develop.photo == next && m.develop.phase.covers) || (m.photo?.index?.toInt() == next && m.pictured()) }.first { it }
            }
            animate(1f, 0f, animationSpec = if (reduced) snap() else Motion.fadeOut()) { v, _ -> alpha = v }
            if (from == at) reset()
        }
    }

    /** The gesture cut off: the photo back in its place at once. */
    fun reset() {
        m.scrub(null)
        shift = 0f
        raw = 0f
        from = null
        here = null
        alpha = 1f
    }
}

/**
 * The pager's recogniser: one finger along the photo at fit, past the slop and more across than down, while `ready`;
 * taken from the photo's other gestures once it moves it.
 */
internal suspend fun PointerInputScope.paging(pager: Pager, ready: () -> Boolean) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        if (!ready()) return@awaitEachGesture
        pager.room = size.width.toFloat()
        pager.gapPx = DS.EditorStyle.pageGap.toPx()
        pager.flingPx = DS.EditorStyle.pageFling.toPx()
        var travel = Offset.Zero
        var paging = false
        val speed = VelocityTracker()
        var along = 0f
        var done = false
        try {
            while (true) {
                val event = awaitPointerEvent()
                val c = event.changes.firstOrNull { it.id == down.id }
                if (c == null || !c.pressed) break
                if (event.changes.count { it.pressed } > 1) {
                    if (paging) { pager.release(0f); done = true }
                    return@awaitEachGesture
                }
                val d = c.positionChange()
                if (!paging) {
                    if (c.isConsumed) return@awaitEachGesture
                    travel += d
                    if (travel.getDistance() <= viewConfiguration.touchSlop) continue
                    if (abs(travel.x) <= abs(travel.y) || !ready()) return@awaitEachGesture
                    paging = true
                    pager.begin()
                }
                along += d.x
                speed.addPosition(c.uptimeMillis, Offset(along, 0f))
                pager.drag(d.x)
                c.consume()
            }
            if (paging) { pager.release(speed.calculateVelocity().x); done = true }
        } finally {
            if (paging && !done) pager.release(0f)
        }
    }
}

/** The pager's stage: the photo left and its neighbour side by side in `stage`, over the photo while it moves. */
@Composable
internal fun PagerOverlay(m: RollModel, pager: Pager, modifier: Modifier = Modifier, stage: Rect? = null) {
    val at = pager.from ?: return
    BoxWithConstraints(modifier.fillMaxSize().graphicsLayer { alpha = pager.alpha }) {
        val box = Rect(0f, 0f, constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat())
        val room = stage?.takeUnless { it.isEmpty } ?: box
        Box(
            Modifier.matchParentSize().drawBehind {
                clipRect(room.left, room.top, room.right, room.bottom) {
                    drawRect(DS.Colour.ground, room.topLeft, room.size)
                    val s = pager.shift
                    val gap = room.width + DS.EditorStyle.pageGap.toPx()
                    val left = m.displayed?.takeIf { it.fitted && m.photo?.index?.toInt() == at }?.photo?.rect()
                    (pager.here ?: pager.picture(at))?.let { picture(it, box, room, s, left) }
                    val next = pager.toward() ?: return@clipRect
                    if (next != at) pager.picture(next)?.let { picture(it, box, room, s + if (s < 0f) gap else -gap, null) }
                }
            },
        )
    }
}

/** `b` fitted whole in `room`, or laid on `on`, moved `dx` along. */
private fun DrawScope.picture(b: ImageBitmap, box: Rect, room: Rect, dx: Float, on: Rect?) {
    val at = on ?: lay(null, Size(b.width.toFloat(), b.height.toFloat()), box, room)?.photo ?: return
    drawImage(
        b,
        dstOffset = IntOffset((at.left + dx).roundToInt(), at.top.roundToInt()),
        dstSize = IntSize(at.width.roundToInt(), at.height.roundToInt()),
    )
}

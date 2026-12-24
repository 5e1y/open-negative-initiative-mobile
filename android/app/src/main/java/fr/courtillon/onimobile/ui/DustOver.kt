package fr.courtillon.onimobile.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.positionChangeIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.res.stringResource
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Grammar
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.easeTo
import fr.courtillon.onimobile.ds.fade
import fr.courtillon.onimobile.ds.motionShare
import fr.courtillon.onimobile.ds.reducedMotion
import fr.courtillon.onimobile.roll.Healing
import fr.courtillon.onimobile.roll.RollModel
import kotlinx.coroutines.withTimeoutOrNull
import uniffi.oni_mobile_ffi.Window
import kotlin.math.max
import kotlin.math.min

/**
 * The open photo's dust under the finger while its tool is up, `image` the photo's rect here: a tap takes a defect away
 * or gives a corrected place back, a drag heals what it follows; two fingers frame the photo, a flick at fit pages.
 */
@Composable
internal fun DustOver(m: RollModel, pager: Pager, image: () -> Rect?) {
    val d = m.dusting
    val open = m.photo?.index?.toInt()
    val away = pager.from != null || m.askedPhoto.let { it != null && it != open } || m.waiting.let { it != null && it != open }
    val stands = d.up && !away && !m.comparing && !m.veiled && !m.straightening
    val shown by fade(stands)
    if (!stands && shown == 0f) return
    val place by rememberUpdatedState(image)
    val haptics = LocalHaptics.current
    val restored by rememberUpdatedState(stringResource(R.string.dust_restored))
    val hand = if (!stands) Modifier else Modifier.pointerInput(m, pager) { dustHand(m, pager, haptics, { place() }) { restored } }
    // The photo runs on under the tools when zoomed: what lies on it is cut to the stage.
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = shown }.clipToBounds().then(hand)) {
        Rings(m) { place() }
        for (h in d.healing) key(h) { Under(m, h) { place() } }
    }
}

/** The one finger over the dust; a second one leaves the photo to the stage's own hand. */
private suspend fun PointerInputScope.dustHand(m: RollModel, pager: Pager, haptics: Grammar, image: () -> Rect?, restored: () -> String) {
    val st = DS.DustStyle
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        down.consume()
        val r = image()?.takeIf { it.width > 0f && it.height > 0f } ?: return@awaitEachGesture
        val on = { p: Offset, at: Rect -> Offset(((p.x - at.left) / at.width).coerceIn(0f, 1f), ((p.y - at.top) / at.height).coerceIn(0f, 1f)) }
        val fitted = atFit(m.zoom?.fitted, m.magnified())
        if (fitted) pager.prime()
        val brush = min(st.brush.toPx() / r.width, m.dusting.dust?.widest?.toFloat() ?: Float.MAX_VALUE)
        val step = st.step.toPx()
        val points = mutableStateListOf(on(down.position, r))
        val under = Healing(points, brush)
        val pace = VelocityTracker()
        pace.addPosition(down.uptimeMillis, down.position)
        var travel = Offset.Zero
        var last = down.position
        var drawn = false
        var kept = false
        try {
            while (true) {
                val event = awaitPointerEvent()
                // A second finger frames the photo: nothing is healed, the event left whole to the stage.
                if (event.changes.count { it.pressed } > 1) break
                val c = event.changes.firstOrNull { it.id == down.id } ?: break
                // A lift the system took away comes consumed: it heals nothing.
                if (!c.pressed && c.isConsumed) break
                travel += c.positionChangeIgnoreConsumed()
                c.consume()
                pace.addPosition(c.uptimeMillis, c.position)
                if (!drawn && travel.getDistance() > viewConfiguration.touchSlop) {
                    drawn = true
                    m.dusting.lay(under)
                }
                if (drawn && (c.position - last).getDistance() >= step) {
                    points += on(c.position, image() ?: r)
                    last = c.position
                }
                if (c.pressed) continue
                if (!drawn) {
                    // Off the photo there is nothing to heal.
                    if (!r.inflate(st.reach.toPx()).contains(down.position)) break
                    m.dusting.lay(under)
                    m.dusting.touch(under, st.reach.toPx() / r.width) { m.did(restored()) }
                } else {
                    val speed = pace.calculateVelocity().x
                    val flick = fitted && flicked(c.position - down.position, speed, c.uptimeMillis - down.uptimeMillis, DS.EditorStyle.pageFling.toPx(), viewConfiguration.longPressTimeoutMillis)
                    if (flick && pager.flick(speed)) break
                    m.dusting.paint(under)
                }
                kept = true
                haptics.tick()
                break
            }
        } finally {
            if (!kept) m.dusting.drop(under)
        }
    }
}

/** A ring round each defect found, coming in turn across the photo, and a fainter one round each place healed. */
@Composable
private fun Rings(m: RollModel, image: () -> Rect?) {
    val d = m.dusting
    val st = DS.DustStyle
    val reduced = reducedMotion()
    val read = d.dust?.found != null
    // Already read as the stage is laid (the phone turned), they stand at rest.
    val come = remember { motionShare(if (read) 1f else 0f) }
    LaunchedEffect(read) { if (read) come.easeTo(1f, st.foundMs, reduced) else come.snapTo(0f) }
    Spacer(
        Modifier.fillMaxSize().drawBehind {
            val at = image() ?: return@drawBehind
            val dust = d.dust ?: return@drawBehind
            for (w in dust.laid) ring(w, at, 1f, st.laidStroke.toPx(), healed = true)
            for (w in dust.found.orEmpty()) {
                val turn = if (reduced) come.value else ((come.value - w.x.toFloat() * (1f - st.ringShare)) / st.ringShare).coerceIn(0f, 1f)
                if (turn > 0f) ring(w, at, if (reduced) 1f else st.ringFrom + (1f - st.ringFrom) * turn, st.stroke.toPx(), alpha = turn)
            }
        },
    )
}

/** What the hand laid, and the rings it takes off, until the photo is healed under it; then it goes. */
@Composable
private fun Under(m: RollModel, h: Healing, image: () -> Rect?) {
    val st = DS.DustStyle
    val reduced = reducedMotion()
    val gone = remember { motionShare(0f) }
    LaunchedEffect(h.done) {
        if (!h.done) return@LaunchedEffect
        // The frame that shows it healed is in before it goes.
        val asked = m.askedFrame()
        withTimeoutOrNull(DS.TurnStyle.giveUpMs) { while (m.paintedFrame() < asked) withFrameNanos { } }
        gone.easeTo(1f, st.healedMs, reduced)
        m.dusting.drop(h)
    }
    val path = remember { Path() }
    Spacer(
        Modifier.fillMaxSize().drawBehind {
            val at = image() ?: return@drawBehind
            val alpha = 1f - gone.value
            for (w in h.rings) ring(w, at, if (reduced) 1f else 1f + (st.ringTo - 1f) * gone.value, st.stroke.toPx(), alpha)
            val points = h.points.map { Offset(at.left + it.x * at.width, at.top + it.y * at.height) }
            val brush = h.brush * at.width
            val ink = st.mark.copy(alpha = st.mark.alpha * alpha)
            when (points.size) {
                0 -> Unit
                1 -> drawCircle(ink, brush, points[0])
                else -> {
                    path.rewind()
                    path.moveTo(points[0].x, points[0].y)
                    for (p in points.drop(1)) path.lineTo(p.x, p.y)
                    drawPath(path, ink, style = Stroke(2 * brush, cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
            }
        },
    )
}

/** A ring round `w` of the photo at `at`, `grown` times its size: a light line on a dark rim, the line alone where `healed`. */
private fun DrawScope.ring(w: Window, at: Rect, grown: Float, line: Float, alpha: Float = 1f, healed: Boolean = false) {
    val st = DS.DustStyle
    val centre = Offset(at.left + (w.x + w.width / 2).toFloat() * at.width, at.top + (w.y + w.height / 2).toFloat() * at.height)
    val side = { share: Double, of: Float -> max(share.toFloat() * of + 2 * st.air.toPx(), st.least.toPx()) * grown }
    val size = Size(side(w.width, at.width), side(w.height, at.height))
    val from = centre - Offset(size.width / 2, size.height / 2)
    val round = CornerRadius(min(size.width, size.height) / 2)
    if (!healed) drawRoundRect(st.rimInk, from, size, round, Stroke(line + 2 * st.rim.toPx()), alpha)
    drawRoundRect(if (healed) st.laidInk else st.ink, from, size, round, Stroke(line), alpha)
}

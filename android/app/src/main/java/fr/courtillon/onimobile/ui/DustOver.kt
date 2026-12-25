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
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChangeIgnoreConsumed
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Grammar
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.Share
import fr.courtillon.onimobile.ds.easeTo
import fr.courtillon.onimobile.ds.fade
import fr.courtillon.onimobile.ds.motionShare
import fr.courtillon.onimobile.ds.reducedMotion
import fr.courtillon.onimobile.ds.runTo
import fr.courtillon.onimobile.roll.Close
import fr.courtillon.onimobile.roll.Effect
import fr.courtillon.onimobile.roll.Healing
import fr.courtillon.onimobile.roll.RollModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import uniffi.oni_mobile_ffi.Spot
import uniffi.oni_mobile_ffi.Window
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * The open photo's dust under the finger while its tool is up, `image` the photo's rect here: the light of its search, a
 * ring round each defect to take away; a tap takes one, a drag heals what it follows, a hold shows the photo before,
 * two fingers frame it, a flick at fit pages.
 */
@Composable
internal fun DustOver(m: RollModel, pager: Pager, loupe: Loupe, places: DustPlaces, image: () -> Rect?) {
    val d = m.dusting
    val open = m.photo?.index?.toInt()
    val away = pager.from != null || m.askedPhoto.let { it != null && it != open } || m.waiting.let { it != null && it != open }
    val stands = d.up && !away && !m.comparing && !m.veiled && !m.straightening
    val place by rememberUpdatedState(image)
    // What is looked at outlives the tool: put down, it brings the photo back whole.
    val again = remember { motionShare(0f) }
    Looked(m, loupe, again)
    val shown by fade(stands)
    if (!stands && shown == 0f) return
    val haptics = LocalHaptics.current
    val none by rememberUpdatedState(stringResource(R.string.dust_nothing))
    Felt(m, haptics)
    val hand = if (!stands) Modifier else Modifier.pointerInput(m, pager) { dustHand(m, pager, haptics, { place() }) { none } }
    // The photo runs on under the tools when zoomed: what lies on it is cut to the stage.
    Box(Modifier.fillMaxSize().onGloballyPositioned { places.stage = it.boundsInWindow() }.graphicsLayer { alpha = shown }.clipToBounds().then(hand)) {
        Again(m, { again.value }) { place() }
        Light(m) { place() }
        Rings(m) { place() }
        for (h in d.laid) key(h) { Under(m, h) { place() } }
    }
}

/** What the hand feels of the dust: each defect found, and each one gone. */
@Composable
private fun Felt(m: RollModel, haptics: Grammar) {
    val d = m.dusting
    LaunchedEffect(d, haptics) {
        var few = 0
        snapshotFlow { if (d.searching) d.spots.size else 0 }.collect { n ->
            if (n > few) haptics.tick(DS.DustStyle.tick)
            few = n
        }
    }
    LaunchedEffect(d, haptics) { snapshotFlow { d.taking?.done ?: 0 }.collect { if (it > 0) haptics.tick(DS.DustStyle.tick) } }
}

/** The one finger over the dust; a second one leaves the photo to the stage's own hand. */
private suspend fun PointerInputScope.dustHand(m: RollModel, pager: Pager, haptics: Grammar, image: () -> Rect?, none: () -> String) {
    val st = DS.DustStyle
    val d = m.dusting
    val before = { on: Boolean ->
        d.before = on
        // With nothing taken away, the photo is as it was: its rings alone say so.
        if (!on || d.spots.any { it.gone }) m.peek(if (on) Effect.Dust.key else null)
    }
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        down.consume()
        val r = image()?.takeIf { it.width > 0f && it.height > 0f } ?: return@awaitEachGesture
        val on = { p: Offset, at: Rect -> Offset(((p.x - at.left) / at.width).coerceIn(0f, 1f), ((p.y - at.top) / at.height).coerceIn(0f, 1f)) }
        val fitted = atFit(m.zoom?.fitted, m.magnified())
        if (fitted) pager.prime()
        // While it searches or takes away, the photo is only paged, framed and seen before.
        val free = !d.searching && d.taking == null
        val points = mutableStateListOf(on(down.position, r))
        val under = Healing(points, min(st.brush.toPx() / r.width, d.widest.toFloat()))
        val side = st.bubble.toPx()
        // A place healed is read as large as its defect was.
        val magnified = { w: Window -> st.pictureSide.toDouble() / (w.width * (image() ?: r).width) }
        val step = st.step.toPx()
        val pace = VelocityTracker()
        pace.addPosition(down.uptimeMillis, down.position)
        var travel = Offset.Zero
        var last = down.position
        var now = down.uptimeMillis
        var moved = false
        var held = false
        var kept = false
        try {
            while (true) {
                val waits = !moved && !held
                val event = if (waits) withTimeoutOrNull((viewConfiguration.longPressTimeoutMillis - (now - down.uptimeMillis)).coerceAtLeast(0L)) { awaitPointerEvent() } else awaitPointerEvent()
                if (event == null) {
                    held = true
                    haptics.tick()
                    before(true)
                    continue
                }
                // A second finger frames the photo: nothing is healed, the event left whole to the stage.
                if (event.changes.count { it.pressed } > 1) break
                val c = event.changes.firstOrNull { it.id == down.id } ?: break
                // A lift the system took away comes consumed: it heals nothing.
                if (!c.pressed && c.isConsumed) break
                travel += c.positionChangeIgnoreConsumed()
                now = c.uptimeMillis
                c.consume()
                pace.addPosition(now, c.position)
                if (held) if (c.pressed) continue else break
                if (!moved && travel.getDistance() > viewConfiguration.touchSlop) {
                    moved = true
                    if (free) d.lay(under)
                }
                val at = image() ?: r
                if (moved && free && (c.position - last).getDistance() >= step) {
                    points += on(c.position, at)
                    last = c.position
                    if (now - down.uptimeMillis > st.bubbleAfterMs) d.follow(c.position, points.last(), st.magnify, side.roundToInt().toUInt())
                }
                if (c.pressed) continue
                if (!moved) {
                    // Off the photo there is nothing to heal.
                    if (!free || !r.inflate(st.reach.toPx()).contains(down.position)) break
                    d.lay(under)
                    d.touch(under, st.reach.toPx() / r.width, magnified) { m.did(none()) }
                } else {
                    val speed = pace.calculateVelocity().x
                    val flick = fitted && flicked(c.position - down.position, speed, now - down.uptimeMillis, DS.EditorStyle.pageFling.toPx(), viewConfiguration.longPressTimeoutMillis)
                    if (flick && pager.flick(speed)) break
                    if (!free) break
                    d.paint(under, magnified)
                }
                kept = true
                haptics.tick()
                break
            }
        } finally {
            if (held) before(false)
            d.unfollow()
            if (!kept) d.drop(under)
        }
    }
}

/** The photo flown to the defect looked at, and back whole; one already gone is seen once more, `again` 1, then goes. */
@Composable
private fun Looked(m: RollModel, loupe: Loupe, again: Share) {
    val d = m.dusting
    val st = DS.DustStyle
    val near = with(LocalDensity.current) { st.near.toPx() }
    val haptics = LocalHaptics.current
    LaunchedEffect(d.shown) {
        val asked = d.shown
        val s = asked?.id?.let { id -> d.spots.firstOrNull { it.id == id } }
        val gone = s?.gone == true && s.id !in d.leaving
        again.snapTo(if (gone) 1f else 0f)
        if (asked == null) return@LaunchedEffect
        if (asked.id == null) {
            loupe.fly(null, CENTRE, CENTRE)
            return@LaunchedEffect
        }
        val laid = m.laid() ?: return@LaunchedEffect
        val w = s?.at ?: return@LaunchedEffect
        val wide = max(w.width * laid.fullWidth, w.height * laid.fullHeight).coerceAtLeast(1.0)
        val scale = (near / wide).coerceIn(laid.fit * st.nearLeast, laid.fit * st.nearMost).coerceAtMost(laid.most)
        loupe.fly(scale, w.x + w.width / 2, w.y + w.height / 2)?.join()
        if (gone) {
            delay(st.againMs)
            haptics.tick(st.tick)
            again.runTo(0f, st.goesMs)
        }
        // Brought back whole by two fingers, nothing is looked at any more.
        snapshotFlow { m.zoom?.fitted == true }.first { it }
        d.unlook()
    }
}

/** The defect looked at though it is gone, as it was scanned, over the photo by `share`. */
@Composable
private fun Again(m: RollModel, share: () -> Float, image: () -> Rect?) {
    val d = m.dusting
    val close = d.shown?.id?.let { d.pictures[it] } ?: return
    Spacer(Modifier.fillMaxSize().drawBehind {
        val a = share()
        val at = image()
        if (a > 0f && at != null) closeOn(close, at, a)
    })
}

/** `close` where it lies on the photo at `at`. */
private fun DrawScope.closeOn(close: Close, at: Rect, alpha: Float) {
    val w = close.at
    val from = Offset(at.left + w.x.toFloat() * at.width, at.top + w.y.toFloat() * at.height)
    drawImage(
        close.picture, dstOffset = IntOffset(from.x.roundToInt(), from.y.roundToInt()),
        dstSize = IntSize((w.width * at.width).roundToInt(), (w.height * at.height).roundToInt()), alpha = alpha,
    )
}

/** The light the search passes over the photo: wide and soft, as far across as what is searched, gone once it is whole. */
@Composable
private fun Light(m: RollModel, image: () -> Rect?) {
    val d = m.dusting
    val st = DS.DustStyle
    if (reducedMotion()) return
    val passed = remember { motionShare(d.share ?: 0f) }
    val lit = fade(d.share != null)
    LaunchedEffect(d.share) {
        val to = d.share ?: 1f
        if (to < passed.value) passed.snapTo(0f)
        passed.runTo(to, st.lightMs, linear = true)
    }
    Spacer(Modifier.fillMaxSize().drawBehind {
        val at = image()
        if (lit.value == 0f || at == null) return@drawBehind
        val (behind, ahead) = (at.width * st.lightBehind) to (at.width * st.lightBehind * st.lightAhead)
        val past = behind * st.lightPast
        val x = at.left - past + (at.width + 2 * past) * passed.value
        val stops = st.light.map { (stop, ink) -> stop to st.lightInk.copy(alpha = ink) }.toTypedArray()
        clipRect(at.left, at.top, at.right, at.bottom) {
            drawRect(Brush.horizontalGradient(*stops, startX = x - behind, endX = x + ahead), Offset(x - behind, at.top), Size(behind + ahead, at.height), alpha = lit.value)
        }
    })
}

/** How far a defect's ring has come, and how far it has closed on what is gone. */
private class RingShares(whole: Boolean) {
    val come = motionShare(if (whole) 1f else 0f)
    val shut = motionShare(0f)
}

/** A ring round each defect to take away, lit as it is found, closing on the photo healed; before its corrections, round every one. */
@Composable
private fun Rings(m: RollModel, image: () -> Rect?) {
    val d = m.dusting
    // Already found as the stage is laid (the phone turned), they stand at rest.
    val first = remember { booleanArrayOf(true) }
    for (s in d.spots) key(s.id) { Ring(m, s, first[0] && !d.searching, image) }
    LaunchedEffect(Unit) { first[0] = false }
}

@Composable
private fun Ring(m: RollModel, s: Spot, whole: Boolean, image: () -> Rect?) {
    val d = m.dusting
    val st = DS.DustStyle
    val reduced = reducedMotion()
    val near = d.shown?.id == s.id
    val stands = (d.ringed(s) || d.before) && !near
    val closes = s.gone && !near
    val shares = remember { RingShares(whole && stands) }
    LaunchedEffect(stands) {
        when {
            stands -> {
                if (shares.shut.value > 0f) { shares.come.snapTo(0f); shares.shut.snapTo(0f) }
                shares.come.easeTo(1f, st.foundMs, reduced)
            }
            closes && !d.before && shares.come.value > 0f -> {
                shares.shut.easeTo(1f, st.goneMs, reduced)
                shares.come.snapTo(0f)
                shares.shut.snapTo(0f)
            }
            else -> shares.come.easeTo(0f, DS.Motion.fadeOutMs, reduced)
        }
    }
    Spacer(Modifier.fillMaxSize().drawBehind {
        val (come, shut) = shares.come.value to shares.shut.value
        val at = image()
        if (come == 0f || at == null) return@drawBehind
        // It comes from round it as it is found, and goes the way it stands where the hand leaves it out.
        val grown = if (reduced) 1f else if (shut > 0f) 1f - (1f - st.ringTo) * shut else if (stands) st.ringFrom + (1f - st.ringFrom) * come else 1f
        if (stands && !reduced && come < 1f) {
            val c = centre(s.at, at)
            val r = st.glow.toPx()
            drawCircle(Brush.radialGradient(listOf(st.glowInk, st.glowInk.copy(alpha = 0f)), c, r), r, c, alpha = 1f - come)
        }
        ring(s.at, at, grown, come * (1f - shut))
    })
}

/** What the hand laid, until the photo is healed under it; then it goes. */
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
    Spacer(Modifier.fillMaxSize().drawBehind {
        val at = image() ?: return@drawBehind
        traced(h.points.map { Offset(at.left + it.x * at.width, at.top + it.y * at.height) }, h.brush * at.width, path, 1f - gone.value)
    })
}

/** A finger's places `points`, `brush` in radius. */
internal fun DrawScope.traced(points: List<Offset>, brush: Float, path: Path, alpha: Float) {
    val ink = DS.DustStyle.mark
    if (points.size == 1) return drawCircle(ink, brush, points[0], alpha = alpha)
    path.rewind()
    points.forEachIndexed { i, p -> if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y) }
    drawPath(path, ink, alpha, Stroke(2 * brush, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/** The middle of `w` of the photo at `at`. */
private fun centre(w: Window, at: Rect) = Offset(at.left + (w.x + w.width / 2).toFloat() * at.width, at.top + (w.y + w.height / 2).toFloat() * at.height)

/** A ring round `w` of the photo at `at`, `grown` times its size: a light line on a dark rim. */
private fun DrawScope.ring(w: Window, at: Rect, grown: Float, alpha: Float) {
    val st = DS.DustStyle
    val side = { share: Double, of: Float -> max(share.toFloat() * of + 2 * st.air.toPx(), st.least.toPx()) * grown }
    val size = Size(side(w.width, at.width), side(w.height, at.height))
    val from = centre(w, at) - Offset(size.width / 2, size.height / 2)
    val round = CornerRadius(min(size.width, size.height) / 2)
    drawRoundRect(st.rimInk, from, size, round, Stroke((st.stroke + st.rim * 2).toPx()), alpha)
    drawRoundRect(st.ink, from, size, round, Stroke(st.stroke.toPx()), alpha)
}

/** The photo's middle, in fractions of it. */
private const val CENTRE = 0.5

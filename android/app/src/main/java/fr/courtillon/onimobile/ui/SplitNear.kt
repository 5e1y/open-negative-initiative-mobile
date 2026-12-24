package fr.courtillon.onimobile.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.util.lerp
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.CheckDisc
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.SplitStyle
import fr.courtillon.onimobile.ds.TextKey
import fr.courtillon.onimobile.ds.catchOn
import fr.courtillon.onimobile.ds.footKeys
import fr.courtillon.onimobile.ds.gutters
import fr.courtillon.onimobile.ds.motionShare
import fr.courtillon.onimobile.ds.reducedMotion
import fr.courtillon.onimobile.ds.runTo
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.SplitScan
import fr.courtillon.onimobile.roll.SplitSide
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Where the eye stands over a scan of `aspect`: `centre` of it at the middle of `room`, `tall` pixels from its top to its foot. */
@Stable
internal class SplitEye(private val aspect: Float, private val room: Size, private val beside: Float, private val over: Float, on: Rect) {
    var centre by mutableStateOf(on.center)
    var tall by mutableFloatStateOf(fit(on))
        private set
    val wide: Float get() = tall * aspect
    val film: Rect get() = Rect(Offset(room.width / 2 - centre.x * wide, room.height / 2 - centre.y * tall), Size(wide, tall))

    /** As large as `on` stands whole, its air kept round it. */
    private fun fit(on: Rect) = min((room.width - 2 * beside) / (on.width * aspect), (room.height - over) / on.height)

    /** The eye on its way to `on`, `again` as large as that one stands whole, else as near as it is. */
    suspend fun to(on: Rect, again: Boolean, still: Boolean) {
        val (from, was) = centre to tall
        val will = if (again) fit(on) else was
        if (still) {
            centre = on.center
            tall = will
        } else catchOn(0f, 1f, 0f) { k ->
            centre = lerp(from, on.center, k)
            tall = lerp(was, will, k)
        }
    }

    fun pan(by: Offset) {
        centre = Offset((centre.x - by.x / wide).coerceIn(0f, 1f), (centre.y - by.y / tall).coerceIn(0f, 1f))
    }
}

/**
 * Scan `s` up close, come from its place `from` on the table and going back to it: photo `first` in the middle, a side
 * drawn by its grip, the next photo a swipe or a tap away, one added where a tap finds bare film. `told` says how far it has come.
 */
@Composable
internal fun SplitNear(m: RollModel, s: SplitScan, first: Int, from: () -> Rect, still: Boolean, told: (() -> Float) -> Unit, gone: () -> Unit) {
    val density = LocalDensity.current
    val haptics = LocalHaptics.current
    val scope = rememberCoroutineScope()
    val reduced = reducedMotion() || still
    val come = remember { motionShare(if (still) 1f else 0f) }
    var at by remember { mutableStateOf(first) }
    var sharp by remember { mutableStateOf<ImageBitmap?>(null) }
    var leaving by remember { mutableStateOf(false) }
    var moving by remember { mutableStateOf<Job?>(null) }
    LaunchedEffect(Unit) {
        told { come.value }
        if (!still) come.runTo(1f, SplitStyle.opensMs)
    }
    // Read once the scan has come: nothing holds its way back.
    LaunchedEffect(s) { if (!still) sharp = m.splits.close(s) }
    val leave = {
        if (!leaving) {
            leaving = true
            moving?.cancel()
            s.settle()
            scope.launch {
                if (!reduced) come.runTo(0f, SplitStyle.closesMs)
                gone()
            }
        }
    }
    BackHandler { leave() }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // On its side the photo stands over the keys' band, not in the middle of the whole screen.
        val wide = maxWidth > maxHeight
        val band = if (wide) with(density) { SplitStyle.band.toPx() } else 0f
        val room = Size(constraints.maxWidth.toFloat(), constraints.maxHeight - band)
        val over = if (wide) SplitStyle.overWide else SplitStyle.over
        val eye = remember(room) { with(density) { SplitEye(s.aspect, room, SplitStyle.beside.toPx(), over.toPx(), s.stood(at)) } }
        val seen = { lerp(from(), eye.film, come.value) }
        val go = { on: Rect, again: Boolean ->
            moving?.cancel()
            moving = scope.launch { eye.to(on, again, reduced) }
        }
        val tapped by rememberUpdatedState { p: Offset ->
            val f = eye.film
            val share = Offset((p.x - f.left) / f.width, (p.y - f.top) / f.height)
            val hit = s.views.indexOfFirst { it.place.contains(share) }
            when {
                s.whole || leaving || share.x !in 0f..1f || share.y !in 0f..1f -> {}
                hit >= 0 -> {
                    if (s.views[hit].out) s.takeOut(hit, false)
                    if (hit != at || s.views[hit].place != s.stood(at)) haptics.tick()
                    at = hit
                    go(s.views[hit].place, false)
                }
                else -> s.add(share)?.let {
                    haptics.tick()
                    at = it
                    go(s.views[it].place, false)
                } ?: haptics.edge()
            }
        }
        val swept by rememberUpdatedState { pace: Offset ->
            val aim = eye.centre - Offset(pace.x / eye.wide, pace.y / eye.tall) * SplitStyle.flick
            if (!s.whole) s.nearest(aim)?.let { at = it }
            go(s.stood(at), false)
        }
        Spacer(
            Modifier.fillMaxSize().pointerInput(eye) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    moving?.cancel()
                    val pace = VelocityTracker()
                    pace.addPosition(down.uptimeMillis, down.position)
                    var travel = Offset.Zero
                    var panning = false
                    while (true) {
                        val c = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        pace.addPosition(c.uptimeMillis, c.position)
                        if (!c.pressed) {
                            if (panning) pace.calculateVelocity().let { swept(Offset(it.x, it.y)) } else tapped(c.position)
                            break
                        }
                        val by = c.positionChange()
                        c.consume()
                        travel += by
                        if (!panning && travel.getDistance() > viewConfiguration.touchSlop) panning = true
                        if (!panning || leaving) continue
                        eye.pan(by)
                        if (!s.whole) s.nearest(eye.centre)?.takeIf { it != at }?.let {
                            at = it
                            haptics.tick()
                        }
                    }
                }
            }.drawBehind { near(s, sharp ?: s.picture, seen(), come.value) },
        )
        if (!s.whole && s.views.getOrNull(at)?.out == false) SplitSide.entries.forEach { side ->
            SplitGrip(s, at, side, { eye.film }) { span(come.value, SplitStyle.gripsFrom, 1f - SplitStyle.gripsFrom) }
        }
        SplitTools(
            s, s.views.getOrNull(at)?.out == false && !s.whole,
            Modifier.graphicsLayer {
                alpha = come.value
                translationY = SplitStyle.rises.toPx() * (1f - come.value)
            },
            out = { s.takeOut(at, true) },
            whole = {
                s.leaveWhole(!s.whole)
                go(s.stood(at), true)
            },
            done = leave,
        )
    }
}

/** What stands in the middle of the eye: photo `at`, or the scan where it is left whole. */
private fun SplitScan.stood(at: Int): Rect = views.getOrNull(at)?.place?.takeIf { !whole } ?: Rect(0f, 0f, 1f, 1f)

/** The scan at `film`: its photos lit on it, a plus where one was taken out. */
private fun DrawScope.near(s: SplitScan, picture: ImageBitmap?, film: Rect, come: Float) {
    scan(s, picture, film, if (s.whole) 1f else SplitStyle.film)
    if (s.whole) return
    val arm = SplitStyle.plus.toPx() / 2
    for (v in s.views) if (v.out) film.part(v.place).center.let { c ->
        drawLine(DS.Colour.ink, c - Offset(arm, 0f), c + Offset(arm, 0f), SplitStyle.plusStroke.toPx(), alpha = come)
        drawLine(DS.Colour.ink, c - Offset(0f, arm), c + Offset(0f, arm), SplitStyle.plusStroke.toPx(), alpha = come)
    }
}

/** The grip in the middle of side `side` of photo `i`, the scan at `film`: drawn by the finger's travel, stopped by the photo beside. */
@Composable
private fun SplitGrip(s: SplitScan, i: Int, side: SplitSide, film: () -> Rect, shown: () -> Float) {
    val haptics = LocalHaptics.current
    val density = LocalDensity.current
    val target = with(density) { DS.Touch.target.toPx() }
    val least = with(density) { SplitStyle.least.toPx() }
    val lies = { s.views.getOrNull(i)?.place?.edge(side) ?: 0f }
    val move = { to: Float -> film().let { s.move(i, side, to, least / if (side.across) it.width else it.height) } }
    val now by rememberUpdatedState(move)
    val said = stringResource(
        when (side) {
            SplitSide.LEFT -> R.string.split_left
            SplitSide.TOP -> R.string.split_top
            SplitSide.RIGHT -> R.string.split_right
            SplitSide.BOTTOM -> R.string.split_bottom
        },
    )
    Spacer(
        Modifier
            .offset {
                val r = film().part(s.views.getOrNull(i)?.place ?: Rect.Zero)
                val x = if (side.across) (if (side.first) r.left else r.right) else r.center.x
                val y = if (side.across) r.center.y else if (side.first) r.top else r.bottom
                IntOffset((x - target / 2).roundToInt(), (y - target / 2).roundToInt())
            }
            .size(DS.Touch.target)
            .systemGestureExclusion()
            .semantics {
                contentDescription = said
                progressBarRangeInfo = ProgressBarRangeInfo(lies(), 0f..1f)
                setProgress { to -> now(to) }
            }
            .pointerInput(s, i, side) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    var to = lies()
                    var free = true
                    while (true) {
                        val c = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        val by = c.positionChange()
                        c.consume()
                        if (!c.pressed) break
                        val f = film()
                        // What the finger goes past a stop is gone back over before the side moves again.
                        to += if (side.across) by.x / f.width else by.y / f.height
                        val went = now(to)
                        if (!went && free) haptics.edge()
                        free = went
                    }
                }
            }
            .graphicsLayer { alpha = shown() }
            .drawBehind {
                val (long, thick, edge) = Triple(SplitStyle.bar.toPx(), SplitStyle.stroke.toPx(), SplitStyle.edge.toPx())
                val bar = if (side.across) Size(thick, long) else Size(long, thick)
                val rim = Size(bar.width + 2 * edge, bar.height + 2 * edge)
                drawRoundRect(DS.Colour.shadow, center - Offset(rim.width, rim.height) / 2f, rim, CornerRadius(max(rim.width, rim.height)))
                drawRoundRect(DS.Colour.white, center - Offset(bar.width, bar.height) / 2f, bar, CornerRadius(thick / 2))
            },
    )
}

private fun Rect.edge(side: SplitSide): Float = when (side) {
    SplitSide.LEFT -> left
    SplitSide.TOP -> top
    SplitSide.RIGHT -> right
    SplitSide.BOTTOM -> bottom
}

/** What the hand does to the photo in the middle and to its scan, then the check that goes back to the table. */
@Composable
private fun BoxScope.SplitTools(s: SplitScan, lit: Boolean, modifier: Modifier, out: () -> Unit, whole: () -> Unit, done: () -> Unit) {
    Row(modifier.align(Alignment.BottomCenter).fillMaxWidth().background(DS.Colour.ground).gutters().padding(top = SplitStyle.footOver).footKeys(), verticalAlignment = Alignment.CenterVertically) {
        TextKey(stringResource(R.string.split_out), enabled = lit, clicked = out)
        TextKey(stringResource(if (s.whole) R.string.split_cut else R.string.split_whole), clicked = whole)
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) { CheckDisc(stringResource(R.string.split_done), clicked = done) }
    }
}

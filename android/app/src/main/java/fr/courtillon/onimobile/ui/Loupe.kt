package fr.courtillon.onimobile.ui

import fr.courtillon.onimobile.ds.coast
import fr.courtillon.onimobile.ds.Motion
import fr.courtillon.onimobile.ds.zoom
import fr.courtillon.onimobile.ds.reducedMotion
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.AnimationVector3D
import androidx.compose.animation.core.TwoWayConverter
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import fr.courtillon.onimobile.ds.Grammar
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.ZoomStyle
import fr.courtillon.onimobile.roll.RollModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.withContext
import uniffi.oni_mobile_ffi.Bounds
import uniffi.oni_mobile_ffi.Displayed
import uniffi.oni_mobile_ffi.Felt
import uniffi.oni_mobile_ffi.View
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln

/** The engine's view as the loupe drives it: the engine holds the view and its rules, the loupe only the time. */
internal interface Viewed {
    /** A count that changes as another photo is asked for. */
    val opening: Int
    fun gesture(zoom: Float, x: Float, y: Float, dx: Float, dy: Float): Felt?
    fun view(): View?
    fun rest(): View?
    fun laid(): Displayed?
    fun setView(scale: Double?, cx: Double, cy: Double, held: Boolean)
    fun settle()
    fun toggleZoom(x: Float, y: Float)
    fun toggled(x: Float, y: Float): View?
    /** The picture at `to` made ready before the view goes there: the frame that says it stands, `painted` reaching it. */
    fun glide(to: View): Long
    fun painted(): Long
}

internal fun RollModel.viewed(): Viewed = object : Viewed {
    override val opening get() = this@viewed.photoAsks
    override fun gesture(zoom: Float, x: Float, y: Float, dx: Float, dy: Float) = this@viewed.gesture(zoom, x, y, dx, dy)
    override fun view() = this@viewed.view()
    override fun rest() = this@viewed.rest()
    override fun laid() = this@viewed.laid()
    override fun setView(scale: Double?, cx: Double, cy: Double, held: Boolean) = this@viewed.setView(scale, cx, cy, held)
    override fun settle() = this@viewed.settle()
    override fun toggleZoom(x: Float, y: Float) = this@viewed.toggleZoom(x, y)
    override fun toggled(x: Float, y: Float) = this@viewed.toggled(x, y)
    override fun glide(to: View) = this@viewed.glide(to)
    override fun painted() = this@viewed.paintedFrame()
}

/** What the engine says a pinch met, as the hand feels it: a tick on a detent it catches, the edge on a hard stop. */
internal fun Grammar.felt(felt: Felt) {
    if (felt.caught != null) tick()
    if (felt.bound) edge()
}

/**
 * The photo's view in time: a pinch passed to the engine, a flick gliding on once two fingers lift, and the spring
 * that brings a view left loose back to the one it rests at. A hand landing on it takes over from where it is.
 */
internal class Loupe(
    private val view: Viewed,
    private val scope: CoroutineScope,
    private val haptics: Grammar,
    /** The speeds, in pixels a second, a flick glides on from and comes to rest under. */
    private val flingFrom: Float,
    private val flingRest: Float,
    /** Animations off: a double tap lays its view at once. */
    private val reduced: Boolean = false,
) {
    private var moving: Job? = null
    private var zoomed = false
    /** Whether the view lies where the engine rests it: not from a hand's first move until its release has settled. */
    private var rested = true

    fun pinch(zoom: Float, at: Offset, pan: Offset) {
        hold()
        rested = false
        val felt = view.gesture(zoom, at.x, at.y, pan.x, pan.y) ?: return
        zoomed = !felt.fitted
        haptics.felt(felt)
    }

    /**
     * A double tap about `at`: whatever was moving the view stops first, then the view springs to where the engine says
     * the tap leads, the point under the finger staying under it as the scale moves, the edges met only as it lands.
     */
    fun toggle(at: Offset) {
        hold()
        val from = view.view()
        val to = view.toggled(at.x, at.y)
        val laid = view.laid()
        if (reduced || from == null || to == null || laid == null || from == to) {
            view.toggleZoom(at.x, at.y)
            rested = true
            return
        }
        travel(from, to, laid, at - laid.stage.centre())
    }

    /** The photo brought from where it is to `scale` (none, whole) about its point `x`, `y`, straight across the stage. */
    fun fly(scale: Double?, x: Double, y: Double): Job? {
        hold()
        val from = view.view() ?: return null
        val laid = view.laid() ?: return null
        val s = scale ?: laid.fit
        // As near the stage's middle as the photo's edges let its point come.
        val across = (laid.stage.right - laid.stage.left) / (s * laid.fullWidth.coerceAtLeast(1.0)) / 2
        val down = (laid.stage.bottom - laid.stage.top) / (s * laid.fullHeight.coerceAtLeast(1.0)) / 2
        val within = { at: Double, half: Double -> if (half >= 0.5) 0.5 else at.coerceIn(half, 1 - half) }
        val to = View(scale, within(x, across), within(y, down))
        if (from == to) return null
        if (reduced) {
            view.setView(to.scale, to.cx, to.cy, false)
            view.settle()
            zoomed = scale != null
            rested = true
            return null
        }
        // The one point of the stage that holds still between the two views; none where they are as large, a plain pan.
        val s0 = from.scale ?: laid.fit
        val apart = 1 / s0 - 1 / s
        val still = if (abs(ln(s / s0)) < ZoomStyle.alike) Offset.Zero
        else Offset(((to.cx - from.cx) * laid.fullWidth / apart).toFloat(), ((to.cy - from.cy) * laid.fullHeight / apart).toFloat())
        travel(from, to, laid, still)
        return moving
    }

    /** From view `from` to `to` on the view's spring, the photo's point `off` the stage's middle kept there as the scale moves. */
    private fun travel(from: View, to: View, laid: Displayed, off: Offset) {
        rested = false
        val (s0, s1) = (from.scale ?: laid.fit) to (to.scale ?: laid.fit)
        // That point, in fractions of the photo as the centre is, and how far the way must still bring it.
        val (fw, fh) = laid.fullWidth.coerceAtLeast(1.0) to laid.fullHeight.coerceAtLeast(1.0)
        val (px, py) = (from.cx + off.x / (s0 * fw)) to (from.cy + off.y / (s0 * fh))
        val (ex, ey) = (to.cx - (px - off.x / (s1 * fw))) to (to.cy - (py - off.y / (s1 * fh)))
        moving = scope.launch {
            val photo = view.opening
            // The way only lays pictures once the one it ends on stands; past the lead, the hand is answered anyway.
            val stands = view.glide(to)
            withTimeoutOrNull(ZoomStyle.leadMs) { while (view.painted() < stands) withFrameNanos {} }
            animate(0f, 1f, 0f, Motion.zoom(ZoomStyle.revealDamping, ZoomStyle.revealStiffness, ZoomStyle.restScale)) { t, _ ->
                ours(photo)
                val s = exp(ln(s0) + (ln(s1) - ln(s0)) * t)
                view.setView(s, px - off.x / (s * fw) + ex * t, py - off.y / (s * fh) + ey * t, true)
            }
            view.setView(to.scale, to.cx, to.cy, false)
            view.settle()
            zoomed = to.scale != null
            rested = true
        }
    }

    fun hold() {
        moving?.cancel()
        moving = null
    }

    /** Two fingers lifted at `velocity`, in pixels a second: a zoomed photo glides on, then the view comes to rest. */
    fun release(velocity: Offset) {
        hold()
        moving = scope.launch {
            val photo = view.opening
            val left = if (zoomed && velocity.getDistance() >= flingFrom) fling(velocity, photo) else Offset.Zero
            comeToRest(left, photo)
            view.settle()
            rested = true
        }
    }

    /** The stage is leaving: a view still in the hand or on its way lies at once on the one it rests at. */
    fun drop() {
        hold()
        if (rested) return
        view.rest()?.let { view.setView(it.scale, it.cx, it.cy, false) }
        view.settle()
        rested = true
    }

    /** The pan gliding on along `velocity` until it rests or the view goes loose: the speed it is left with. */
    private suspend fun fling(velocity: Offset, photo: Int): Offset {
        val speed = velocity.getDistance()
        val along = velocity / speed
        var last = 0f
        val left = coast(speed, ZoomStyle.friction, flingRest) { at ->
            val step = at - last
            last = at
            ours(photo)
            view.gesture(1f, 0f, 0f, along.x * step, along.y * step)?.loose == false
        }
        return along * left
    }

    /** The view brought from where it is to the one it rests at, on the view's spring, starting at `velocity`. */
    private suspend fun comeToRest(velocity: Offset, photo: Int) {
        val from = view.view() ?: return
        val to = view.rest() ?: return
        val laid = view.laid()
        if (from == to || laid == null) return
        // A view fitted at both ends keeps no scale of its own; fitted at one, its scale there is the fit's.
        val scaled = from.scale != null || to.scale != null
        val (width, height) = (laid.photo.right - laid.photo.left).toFloat() to (laid.photo.bottom - laid.photo.top).toFloat()
        animate(
            Whole,
            AnimationVector3D(ln(from.scale ?: laid.fit).toFloat(), from.cx.toFloat(), from.cy.toFloat()),
            AnimationVector3D(ln(to.scale ?: laid.fit).toFloat(), to.cx.toFloat(), to.cy.toFloat()),
            // A pan of the photo moves the point at the stage's centre the other way.
            AnimationVector3D(0f, -velocity.x / width, -velocity.y / height),
            Motion.zoom(
                ZoomStyle.revealDamping,
                ZoomStyle.revealStiffness,
                AnimationVector3D(ZoomStyle.restScale, ZoomStyle.restPixels / width, ZoomStyle.restPixels / height),
            ),
        ) { at, _ ->
            ours(photo)
            view.setView(if (scaled) exp(at.v1.toDouble()) else null, at.v2.toDouble(), at.v3.toDouble(), true)
        }
        view.setView(to.scale, to.cx, to.cy, false)
    }

    /** Another photo asked for ends what moved this one's view: the engine lays the next lawful itself. */
    private fun ours(photo: Int) {
        if (view.opening != photo) throw CancellationException("another photo")
    }

    private companion object {
        /** A view as the spring moves it: its scale's logarithm and its centre, each copied so none is shared. */
        val Whole = TwoWayConverter<AnimationVector3D, AnimationVector3D>({ AnimationVector3D(it.v1, it.v2, it.v3) }, { AnimationVector3D(it.v1, it.v2, it.v3) })
    }
}

private fun Bounds.centre() = Offset(((left + right) / 2).toFloat(), ((top + bottom) / 2).toFloat())

/** The stage's loupe, its speeds in this screen's pixels, and the engine told how far a pan gives past an edge. */
@Composable
internal fun rememberLoupe(m: RollModel): Loupe {
    val haptics = LocalHaptics.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val reduced = reducedMotion()
    // Told again as each photo opens: the first may land before the engine is built.
    LaunchedEffect(m, density, m.photo?.index) { m.rubber(with(density) { ZoomStyle.reach.toPx() }) }
    val loupe = remember(m, haptics, density, reduced) {
        with(density) { Loupe(m.viewed(), scope, haptics, ZoomStyle.flingFrom.toPx(), ZoomStyle.flingRest.toPx(), reduced) }
    }
    DisposableEffect(loupe) { onDispose { loupe.drop() } }
    return loupe
}


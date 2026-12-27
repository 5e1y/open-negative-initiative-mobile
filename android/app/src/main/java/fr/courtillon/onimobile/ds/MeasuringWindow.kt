package fr.courtillon.onimobile.ds

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Density
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import uniffi.oni_mobile_ffi.Window
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * How the window looks under the hand: the grip shown held, and how far its holding has come (`held`), its handle grown
 * (`grow`) and the others dimmed (`dim`), each 0 at rest to 1.
 */
@Immutable
data class WindowLook(val grip: Grip? = null, val held: Float = 0f, val grow: Float = 0f, val dim: Float = 0f) {
    companion object {
        val Rest = WindowLook()
    }
}

/** The measuring window's shapes, kept by whoever draws it and filled again each frame, so a drag makes none. */
class WindowPaths {
    internal val shades = Path()
    internal val whites = Path()
    internal val others = Path()
}

/**
 * The measuring window at `window` over a picture at `picture`, both in this layer's pixels. The film it leaves out is
 * greyed, veiled and striped: the blend greys whatever lies under this layer, so the picture is never drawn twice. The border and
 * every handle are one white shape on a dropped shade, a fainter line inside it round what is read, clear of the margin; under
 * the hand (`look`) the held handle grows inside that shape, the others dimmed in a second. Not `greys` over a picture on another surface, which no blend here can reach.
 */
fun DrawScope.measuringWindow(
    picture: Rect, window: Rect, paths: WindowPaths, look: WindowLook = WindowLook.Rest, bare: Boolean = false, bracketAlpha: Float = 1f,
    greys: Boolean = true,
) {
    val s = DS.WindowStyle
    val held = look.held.coerceIn(0f, 1f)
    // The border's outer box on whole pixels, its line a whole number of them, so it never blurs across two rows.
    val line = max(1f, s.line.toPx().roundToInt().toFloat())
    val half = floor(line / 2)
    val ol = window.left.roundToInt() - half
    val ot = window.top.roundToInt() - half
    val or = window.right.roundToInt() - half + line
    val ob = window.bottom.roundToInt() - half + line
    clipRect(picture.left, picture.top, picture.right, picture.bottom) {
        clipRect(ol, ot, or, ob, ClipOp.Difference) {
            if (greys) drawRect(Color.Gray, picture.topLeft, picture.size, alpha = s.outsideSaturation, blendMode = BlendMode.Saturation)
            drawRect(s.veil, picture.topLeft, picture.size, alpha = mix(s.veilRest, s.veilHeld, held))
            // The loupe aims on the film itself, unstriped.
            if (!bare) stripes(picture)
        }
    }
    if (!bare) {
        val read = WindowGeometry.read(window)
        drawRect(
            s.ink, Offset(read.left.roundToInt() + line / 2, read.top.roundToInt() + line / 2),
            Size(read.width.roundToInt() - line, read.height.roundToInt() - line), alpha = s.readInk * bracketAlpha, style = Stroke(line),
        )
    }
    windowFrame(window, paths, look, bare, bracketAlpha)
}

/** The frame alone at `window`: its border and its handles, `bare` its border alone; `strength` fades all of it. */
fun DrawScope.windowFrame(window: Rect, paths: WindowPaths, look: WindowLook = WindowLook.Rest, bare: Boolean = false, bracketAlpha: Float = 1f, strength: Float = 1f) {
    val s = DS.WindowStyle
    val held = look.held.coerceIn(0f, 1f)
    val line = max(1f, s.line.toPx().roundToInt().toFloat())
    val half = floor(line / 2)
    val ol = window.left.roundToInt() - half
    val ot = window.top.roundToInt() - half
    val or = window.right.roundToInt() - half + line
    val ob = window.bottom.roundToInt() - half + line
    // The dark line just outside the border, so it reads over bright film.
    drawRect(s.outline, Offset(ol - line, ot - line), Size(or - ol + 2 * line, line), alpha = strength)
    drawRect(s.outline, Offset(ol - line, ob), Size(or - ol + 2 * line, line), alpha = strength)
    drawRect(s.outline, Offset(ol - line, ot), Size(line, ob - ot), alpha = strength)
    drawRect(s.outline, Offset(or, ot), Size(line, ob - ot), alpha = strength)

    val shades = paths.shades
    val whites = paths.whites
    val others = paths.others
    shades.rewind()
    whites.rewind()
    others.rewind()
    // Every box is added alike, so the non-zero fill unites them: no seam where a handle crosses the border.
    whites.box(ol, ot, or, ot + line, 0f)
    whites.box(ol, ob - line, or, ob, 0f)
    whites.box(ol, ot + line, ol + line, ob - line, 0f)
    whites.box(or - line, ot + line, or, ob - line, 0f)
    // The loupe's window is its border alone.
    if (bare) {
        drawPath(whites, s.ink, alpha = strength)
        return
    }

    val grip = look.grip
    val split = grip != null && grip != Grip.MOVE && look.dim > 0f
    val stroke = s.handleStroke.toPx()
    val spread = s.shadeSpread.toPx()
    val moving = if (grip == Grip.MOVE) mix(1f, s.moveStroke.toPx() / stroke, look.grow) else 1f
    // A bar of the handle `of`, `x0`..`x1` by `y0`..`y1`: its shade below it, its white with the border or with the others.
    fun bar(of: Grip, x0: Float, y0: Float, x1: Float, y1: Float) {
        val r = min(x1 - x0, y1 - y0) / 2
        shades.box(x0 - spread / 2, y0 - spread / 2, x1 + spread / 2, y1 + spread / 2, r + spread / 2)
        (if (split && of != grip) others else whites).box(x0, y0, x1, y1, r)
    }
    val arm = min(s.cornerArm.toPx(), min(or - ol, ob - ot) / 3)
    for (corner in corners) {
        val g = if (corner == grip) look.grow else 0f
        val len = arm * mix(1f, s.heldGrow, g)
        val th = stroke * (1 + g / 2) * moving
        val right = corner == Grip.TR || corner == Grip.BR
        val bottom = corner == Grip.BL || corner == Grip.BR
        val x0 = if (right) or - len else ol
        val y0 = if (bottom) ob - th else ot
        bar(corner, x0, y0, x0 + len, y0 + th)
        val vx = if (right) or - th else ol
        val vy = if (bottom) ob - len else ot
        bar(corner, vx, vy, vx + th, vy + len)
    }
    // An edge's bar across its line at its middle, kept clear of the corners' arms.
    for (edge in edges) {
        val g = if (edge == grip) look.grow else 0f
        val th = stroke * (1 + g / 2) * moving
        val across = edge == Grip.T || edge == Grip.B
        val span = if (across) or - ol else ob - ot
        val len = min(s.edgeBar.toPx() * mix(1f, s.heldGrow, g), span - 2 * arm - stroke)
        if (len < 2 * th) continue
        val mid = line / 2
        when (edge) {
            Grip.T -> bar(edge, (ol + or - len) / 2, ot + mid - th / 2, (ol + or + len) / 2, ot + mid + th / 2)
            Grip.B -> bar(edge, (ol + or - len) / 2, ob - mid - th / 2, (ol + or + len) / 2, ob - mid + th / 2)
            Grip.L -> bar(edge, ol + mid - th / 2, (ot + ob - len) / 2, ol + mid + th / 2, (ot + ob + len) / 2)
            else -> bar(edge, or - mid - th / 2, (ot + ob - len) / 2, or - mid + th / 2, (ot + ob + len) / 2)
        }
    }
    translate(0f, s.shadeDrop.toPx()) { drawPath(shades, s.shade, alpha = strength) }
    val ink = mix(s.inkRest, 1f, held) * bracketAlpha * strength
    if (split) drawPath(others, s.ink, alpha = ink * mix(1f, s.dimmed, look.dim))
    drawPath(whites, s.ink, alpha = ink)
}

/** Slanted stripes over `picture`, laid from its own corner so they stay on the film as it moves; the clip keeps them outside. */
private fun DrawScope.stripes(picture: Rect) {
    val s = DS.WindowStyle
    val step = s.stripeStep.toPx()
    val line = s.stripe.toPx()
    // Zoomed, the picture runs far past the layer: only the stripes crossing it are drawn.
    val from = -(picture.left + picture.top)
    val to = minOf(picture.width + picture.height, from + size.width + size.height)
    var x = step / 2 + step * maxOf(0f, floor(from / step))
    while (x < to) {
        drawLine(s.stripeInk, Offset(picture.left + x, picture.top), Offset(picture.left + x - picture.height, picture.bottom), line)
        x += step
    }
}

private val corners = listOf(Grip.TL, Grip.TR, Grip.BL, Grip.BR)
private val edges = listOf(Grip.T, Grip.B, Grip.L, Grip.R)

/** A box with corners `r` added to the path, as every other is added. */
private fun Path.box(left: Float, top: Float, right: Float, bottom: Float, r: Float) {
    addRoundRect(RoundRect(left, top, right, bottom, CornerRadius(r)))
}

private fun mix(a: Float, b: Float, t: Float) = a + (b - a) * t

/**
 * The hand on the measuring window: the grip it holds, the window and the finger's place when it took it, the held look's
 * springs, and each side's limit felt once until it comes back. `feel` says the haptic words; `scope` runs the springs.
 */
@Stable
class WindowGrips(private val feel: (Word) -> Unit, private val scope: CoroutineScope, private val reduced: Boolean = false) {
    /** The grip in hand, null between gestures. */
    var grip by mutableStateOf<Grip?>(null)
        private set
    // The grip last held, still shown while its look springs back to rest.
    private var shown by mutableStateOf<Grip?>(null)
    private val held = motionShare(0f)
    private val grow = motionShare(0f)
    private val dim = motionShare(0f)
    internal var start: Window = WindowGeometry.default
        private set
    internal var down: Offset = Offset.Zero
        private set
    private val armed = BooleanArray(Side.entries.size) { true }
    private val limits = DoubleArray(Side.entries.size)

    /** The look to draw, read in a draw so a spring's frame redraws alone. */
    val look: WindowLook get() = WindowLook(shown, held.value, grow.value, dim.value)

    /** `grip` taken of the window `from` by a finger come down at `at`: a tick, the held look growing in. */
    fun take(grip: Grip, from: Window, at: Offset) {
        this.grip = grip
        shown = grip
        start = from
        down = at
        armed.fill(true)
        feel(Word.TICK)
        go(held, 1f) { grabTo(it) }
        go(grow, 1f) { grabTo(it) }
        go(dim, if (grip == Grip.MOVE) 0f else 1f) { fadeOn(it) }
    }

    /** The window as the drag left it: a side newly held at a limit is felt, and armed again once it comes back. */
    fun moved(d: Dragged) {
        for (side in Side.entries) {
            val i = side.ordinal
            val at = WindowGeometry.at(d.window, side)
            if (side in d.clamped) {
                if (armed[i]) {
                    armed[i] = false
                    limits[i] = at
                    feel(Word.EDGE)
                }
            } else if (!armed[i] && abs(at - limits[i]) >= DS.WindowStyle.rearm) armed[i] = true
        }
    }

    /** The finger lifted or the gesture lost: the look springs back, the window stays where it was left. */
    fun release() {
        grip = null
        go(held, 0f) { popTo(it) }
        go(grow, 0f) { popTo(it) }
        go(dim, 0f) { fadeOn(it) }
    }

    private fun go(a: Share, to: Float, move: suspend Share.(Float) -> Unit) {
        scope.launch { if (reduced) a.snapTo(to) else a.move(to) }
    }
}

/** The hand on a measuring window, its haptics the view's. */
@Composable
fun rememberWindowGrips(): WindowGrips {
    val haptics = LocalHaptics.current
    val scope = rememberCoroutineScope()
    val reduced = LocalMotion.current.reduced
    return remember(haptics, scope, reduced) { WindowGrips({ haptics.play(it) }, scope, reduced) }
}

/** The distances a finger is judged by, in this density's pixels. */
fun Density.windowReach() = DS.WindowStyle.run { Reach(DS.Touch.reach.toPx(), sideReach.toPx(), sideSlack.toPx(), cornerBias.toPx()) }

/**
 * The window over `picture` (in this node's pixels) taken by a finger: the grip is picked where it came down, then the
 * window follows the finger's whole travel from there, past the touch slop, `onMove` told each step. Only the finger that
 * came down is followed, `onDone` told once it lifts. Not `whole`, the picture keeps its swipes: only a side or a corner
 * is taken, by a finger resting on it (`rested`), `onHeld` told as it is taken and as it is let go.
 */
@Composable
internal fun Modifier.windowGrips(
    state: WindowGrips, window: () -> Window, picture: () -> Rect, loupe: LoupeState? = null, whole: Boolean = true, onDone: () -> Unit = {},
    across: () -> Boolean = { false }, onHeld: (Boolean) -> Unit = {}, onMove: (Window) -> Unit,
): Modifier {
    val now by rememberUpdatedState(window)
    val frame by rememberUpdatedState(picture)
    val told by rememberUpdatedState(onMove)
    val done by rememberUpdatedState(onDone)
    val kept by rememberUpdatedState(onHeld)
    return pointerInput(state, whole) {
        val reach = windowReach()
        awaitEachGesture {
            val first = awaitFirstDown(requireUnconsumed = false)
            val from = now()
            val pic = frame()
            if (pic.width <= 0f || pic.height <= 0f) return@awaitEachGesture
            val grip = WindowGeometry.pick(first.position, WindowGeometry.rect(pic, from), reach)
            var taken = false
            var origin = first.position
            // A corner alone opens the loupe, on the corner itself: moving the whole window needs none.
            fun take(at: Offset) {
                taken = true
                state.take(grip, from, at)
                if (grip != Grip.MOVE) WindowGeometry.rect(pic, from).let { loupe?.grab(pic, size.height.toFloat(), it, it.at(grip), at) }
            }
            try {
                if (!whole) {
                    if (grip == Grip.MOVE) return@awaitEachGesture
                    origin = rested(first, (grip == Grip.T || grip == Grip.B) && across()) ?: return@awaitEachGesture
                    kept(true)
                    take(origin)
                }
                while (true) {
                    val change = awaitPointerEvent().changes.firstOrNull { it.id == first.id } ?: break
                    if (!change.pressed) break
                    val travel = change.position - origin
                    if (!taken) {
                        if (travel.getDistance() <= viewConfiguration.touchSlop) continue
                        take(first.position)
                    }
                    change.consume()
                    val d = WindowGeometry.dragged(from, grip, (travel.x / pic.width).toDouble(), (travel.y / pic.height).toDouble())
                    state.moved(d)
                    told(d.window)
                    if (grip != Grip.MOVE) WindowGeometry.rect(pic, d.window).let { loupe?.move(it, it.at(grip), change.position) }
                }
            } finally {
                if (taken) {
                    state.release()
                    loupe?.release()
                    if (!whole) kept(false)
                    done()
                }
            }
        }
    }
}

/**
 * Where a finger come down on a side or a corner takes it: where it lies once it has rested `restMs`, or where it came
 * down if it left straight `across` a top or a foot side. None for one that went otherwise, lifted, or was joined by a
 * second: a swipe begun at the photo's edge turns the page and never moves the window.
 */
private suspend fun AwaitPointerEventScope.rested(first: PointerInputChange, across: Boolean): Offset? {
    var at = first.position
    val crossed = withTimeoutOrNull(DS.WindowStyle.restMs) {
        var left: Boolean? = null
        while (left == null) {
            val c = awaitPointerEvent().changes.singleOrNull()
            if (c == null || c.id != first.id || !c.pressed) left = false
            else {
                at = c.position
                val run = at - first.position
                if (run.getDistance() > viewConfiguration.touchSlop) left = across && abs(run.y) > abs(run.x)
            }
        }
        left
    }
    return when (crossed) {
        null -> at
        true -> first.position
        false -> null
    }
}

/** The corner `grip` names on this rect. */
private fun Rect.at(grip: Grip) = Offset(if (grip == Grip.TR || grip == Grip.BR) right else left, if (grip == Grip.BL || grip == Grip.BR) bottom else top)

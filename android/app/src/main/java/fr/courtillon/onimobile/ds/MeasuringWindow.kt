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
 * greyed and veiled: the blend greys whatever lies under this layer, so the picture is never drawn twice. The border and
 * every handle are one white shape on a dropped shade; under the hand (`look`) the held handle grows inside that shape,
 * the others dimmed in a second.
 */
fun DrawScope.measuringWindow(
    picture: Rect, window: Rect, paths: WindowPaths, look: WindowLook = WindowLook.Rest, bare: Boolean = false, bracketAlpha: Float = 1f,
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
            drawRect(Color.Gray, picture.topLeft, picture.size, alpha = s.outsideSaturation, blendMode = BlendMode.Saturation)
            drawRect(s.veil, picture.topLeft, picture.size, alpha = mix(s.veilRest, s.veilHeld, held))
        }
    }
    // The dark line just outside the border, so it reads over bright film.
    drawRect(s.outline, Offset(ol - line, ot - line), Size(or - ol + 2 * line, line))
    drawRect(s.outline, Offset(ol - line, ob), Size(or - ol + 2 * line, line))
    drawRect(s.outline, Offset(ol - line, ot), Size(line, ob - ot))
    drawRect(s.outline, Offset(or, ot), Size(line, ob - ot))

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
        drawPath(whites, s.ink)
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
    translate(0f, s.shadeDrop.toPx()) { drawPath(shades, s.shade) }
    val ink = mix(s.inkRest, 1f, held) * bracketAlpha
    if (split) drawPath(others, s.ink, alpha = ink * mix(1f, s.dimmed, look.dim))
    drawPath(whites, s.ink, alpha = ink)
}

/**
 * The decided window, measured in while Prepare runs: the film it leaves out under its veil, a hairline on its edge,
 * then an L at each corner, its arms as long as the placing handles', at `alpha`.
 */
fun DrawScope.decidedWindow(picture: Rect, window: Rect, paths: WindowPaths, alpha: Float = 1f) {
    val s = DS.WindowStyle
    clipRect(picture.left, picture.top, picture.right, picture.bottom) {
        clipRect(window.left, window.top, window.right, window.bottom, ClipOp.Difference) { drawRect(s.decidedVeil, picture.topLeft, picture.size) }
    }
    val line = DS.Stroke.hairline.toPx()
    drawRect(s.decidedEdge, window.topLeft + Offset(line / 2, line / 2), Size(window.width - line, window.height - line), style = Stroke(line))
    val whites = paths.whites
    whites.rewind()
    val stroke = s.bracket.toPx()
    val arm = min(s.cornerArm.toPx(), min(window.width, window.height) / 3)
    val (l, t, r, b) = window
    for (n in 0 until 4) {
        val right = (n and 1) != 0
        val bottom = (n and 2) != 0
        val x = if (right) r - arm else l
        val y = if (bottom) b - stroke else t
        whites.box(x, y, x + arm, y + stroke, 0f)
        val vx = if (right) r - stroke else l
        val vy = if (bottom) b - arm else t
        // The upright arm stops at the flat one, so the corner is laid once and reads at one ink.
        if (bottom) whites.box(vx, vy, vx + stroke, b - stroke, 0f) else whites.box(vx, t + stroke, vx + stroke, vy + arm, 0f)
    }
    drawPath(whites, s.bracketInk, alpha = alpha)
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
 * came down is followed.
 */
@Composable
internal fun Modifier.windowGrips(state: WindowGrips, window: () -> Window, picture: () -> Rect, loupe: LoupeState? = null, onMove: (Window) -> Unit): Modifier {
    val now by rememberUpdatedState(window)
    val frame by rememberUpdatedState(picture)
    val told by rememberUpdatedState(onMove)
    return pointerInput(state) {
        val reach = windowReach()
        awaitEachGesture {
            val first = awaitFirstDown(requireUnconsumed = false)
            val from = now()
            val pic = frame()
            if (pic.width <= 0f || pic.height <= 0f) return@awaitEachGesture
            val grip = WindowGeometry.pick(first.position, WindowGeometry.rect(pic, from), reach)
            var taken = false
            try {
                while (true) {
                    val change = awaitPointerEvent().changes.firstOrNull { it.id == first.id } ?: break
                    if (!change.pressed) break
                    val travel = change.position - first.position
                    if (!taken) {
                        if (travel.getDistance() <= viewConfiguration.touchSlop) continue
                        taken = true
                        state.take(grip, from, first.position)
                        // A corner alone opens the loupe, on the corner itself: moving the whole window needs none.
                        if (grip != Grip.MOVE) WindowGeometry.rect(pic, from).let { loupe?.grab(pic, size.height.toFloat(), it, it.at(grip), change.position) }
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
                }
            }
        }
    }
}

/** The corner `grip` names on this rect. */
private fun Rect.at(grip: Grip) = Offset(if (grip == Grip.TR || grip == Grip.BR) right else left, if (grip == Grip.BL || grip == Grip.BR) bottom else top)

package fr.courtillon.onimobile.ds

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.util.lerp
import kotlin.math.abs
import kotlin.math.atanh
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tanh

/** Where a pocket `w` pixels wide lays its parts, in its own box: its prints rise out of the front's edge, the `slit`. */
class PocketLayout(w: Float, val shape: PocketShape = PocketLook.PLAIN.shape) {
    /** One unit of `PocketStyle`, in pixels. */
    val unit = w / PocketStyle.wide
    val box = Size(w, shape.tall * unit)
    /** The front's top left corner, laid flat: where the sheets' own units start. */
    val origin = Offset((w - PocketStyle.across * unit) / 2, shape.room * unit)
    val slit = origin.y
    /** Where on the front the eye looks, in units. */
    internal val eye = Offset(PocketStyle.across / 2, shape.front * PocketStyle.eyeDown)

    /**
     * Print `k` of `n`, the first one the rightmost, on top: its rect before its lean, the fan `open` from 0 to 1, every
     * print leaning `sway` more, this one lifted out by `lift`; laid flat, as the eye tilts the pocket after.
     */
    fun print(k: Int, n: Int, open: Float, sway: Float = 0f, lift: Float = 0f): PilePlace {
        val s = PocketStyle
        val lean = ((n - 1) / 2f - k) * lerp(s.shut, s.spread, open) + sway
        val turn = Math.toRadians(lean.toDouble())
        val grow = 1f + s.liftGrow * lift
        val size = Size(s.printWide * unit * grow, s.printTall * unit * grow)
        val centre = origin + Offset(
            s.across / 2 + (sin(turn) * s.pivot).toFloat(),
            s.printTall / 2 - s.out + shape.sunk + lerp(s.sunk, 0f, open) - s.liftRise * lift + (s.pivot - cos(turn) * s.pivot).toFloat(),
        ) * unit
        return PilePlace(Rect(centre - Offset(size.width / 2, size.height / 2), size), lean * lerp(1f, s.liftLean, lift))
    }

    /** The print of `n` under a finger at `x` sliding across them. */
    fun under(x: Float, n: Int): Int {
        val across = box.width * PocketStyle.slide
        val place = ((x - (box.width - across) / 2) / across * n).toInt().coerceIn(0, n - 1)
        return n - 1 - place
    }
}

/** How far open a pocket is whose eye stands `at` of the way along its screen: whole about `near`, shut past the fall. */
fun pocketOpen(at: Float, near: Float, plateau: Float, fall: Float): Float {
    val t = 1f - ((abs(at - near) - plateau) / fall).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/** How a pocket is turned under the eye, in degrees: `rise` about its width, `turn` about its height. */
@Immutable
data class Tilt(val rise: Float = PocketStyle.rest, val turn: Float = 0f)

/** A turn of `run` degrees asked by the finger, held ever more as it nears `most`; `slack` is the run that gave a turn. */
fun taut(run: Float, most: Float): Float = most * tanh(run / most)
fun slack(turn: Float, most: Float): Float = most * atanh((turn / most).coerceIn(-0.99f, 0.99f))

/** Where a step from `a` to `b` stands at `t`, eased at both ends. */
internal fun eased(t: Float, a: Float = 0f, b: Float = 1f): Float = ((t - a) / (b - a)).coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }

/**
 * A sheet's plane in space, in a pocket's units of `unit` pixels: turned and moved from where it stands, then seen by an
 * eye that faces `at`, in pixels.
 */
internal class Plane(private val at: Offset, private val unit: Float) {
    /** Three rows of four: where a point of the sheet stands. */
    private val m = floatArrayOf(1f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 1f, 0f)

    /** The front of the pocket `l` lays, turned by `tilt` about where the eye looks at it. */
    constructor(l: PocketLayout, tilt: Tilt) : this(l.origin + l.eye * l.unit, l.unit) {
        pitch(tilt.rise)
        yaw(tilt.turn)
        move(-l.eye.x, -l.eye.y)
    }

    fun move(x: Float, y: Float, z: Float = 0f) = apply { for (r in 0..8 step 4) m[r + 3] += m[r] * x + m[r + 1] * y + m[r + 2] * z }
    /** About the width: a sheet's top away from the eye. */
    fun pitch(degrees: Float) = turn(1, 2, degrees)
    fun yaw(degrees: Float) = turn(2, 0, degrees)
    fun roll(degrees: Float) = turn(0, 1, degrees)
    fun grow(by: Float) = apply { for (r in 0..8 step 4) { m[r] *= by; m[r + 1] *= by } }

    private fun turn(a: Int, b: Int, degrees: Float) = apply {
        val t = Math.toRadians(degrees.toDouble())
        val (c, s) = cos(t).toFloat() to sin(t).toFloat()
        for (r in 0..8 step 4) {
            val (x, y) = m[r + a] to m[r + b]
            m[r + a] = x * c + y * s
            m[r + b] = y * c - x * s
        }
    }

    /** The plane as the canvas lays it: its units onto the box's pixels, as the eye sees them. */
    fun seen(): Matrix {
        val out = Matrix()
        val far = PocketStyle.eyeFar
        for ((column, i) in listOf(0 to 0, 1 to 1, 3 to 3)) {
            val w = (if (i == 3) 1f else 0f) - m[8 + i] / far
            out[column, 0] = m[i] * unit + at.x * w
            out[column, 1] = m[4 + i] * unit + at.y * w
            out[column, 3] = w
        }
        return out
    }

    /** Where a sticker lies on this front of a pocket of `shape`, its middle the origin, in the pocket's units; `box` its box's corner. */
    fun stuck(shape: PocketShape, box: Offset = Offset.Zero): Matrix = seen().apply {
        // Moved after the eye has seen it: moved before, it would be seen from elsewhere.
        for (column in 0..3) {
            this[column, 0] += box.x * this[column, 3]
            this[column, 1] += box.y * this[column, 3]
        }
        translate(shape.stickerAt.x, shape.stickerAt.y)
        rotateZ(PocketStyle.stickerLean)
    }

    /** Where the plane's point stands in the box. */
    fun point(x: Float, y: Float, z: Float = 0f): Offset {
        fun row(r: Int) = m[r] * x + m[r + 1] * y + m[r + 2] * z + m[r + 3]
        val w = 1f - row(8) / PocketStyle.eyeFar
        return at + Offset(row(0), row(4)) / w * unit
    }
}

/** How wide the mouth of a pocket stands, in degrees, its fan `open` and `shut` on it. */
internal fun mouth(open: Float, shut: Float = 0f): Float =
    lerp(lerp(PocketStyle.mouthShut, PocketStyle.mouthOpen, open), PocketStyle.mouthClosed, eased(shut, 0.3f, 0.7f))

/** The front of the pocket `l` lays, hinged at its foot, its fan `open` and `shut` on it. */
internal fun hinged(l: PocketLayout, tilt: Tilt, open: Float, shut: Float = 0f): Plane {
    val h = l.shape.front
    return Plane(l, tilt).move(PocketStyle.across / 2, h).pitch(-mouth(open, shut)).move(-PocketStyle.across / 2, -h)
}

/** `k` of the way from `a` to `b`, each as the eye sees the middle of what it lays. */
internal fun blended(a: Matrix, b: Matrix, k: Float): Matrix = Matrix().also {
    for (column in 0..3) for (row in 0..3) it[column, row] = lerp(a[column, row] / a[3, 3], b[column, row] / b[3, 3], k)
}

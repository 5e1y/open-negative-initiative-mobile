package fr.courtillon.onimobile.ds

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import uniffi.oni_mobile_ffi.Window
import kotlin.math.abs
import kotlin.math.hypot

/** What a finger holds of the measuring window: the whole of it, a corner, or a side. */
enum class Grip { MOVE, TL, TR, BL, BR, L, T, R, B }

/** A side of the window, as a drag may press it against a limit. */
enum class Side { LEFT, TOP, RIGHT, BOTTOM }

/** A window dragged, and the sides a limit held where the finger went further: the frame's edge or the least size. */
data class Dragged(val window: Window, val clamped: Set<Side>)

/** The distances a finger is judged by, in pixels: a corner's reach, a side's reach and slack, a corner's bias over a side. */
data class Reach(val corner: Float, val side: Float, val slack: Float, val bias: Float)

/** The measuring window's geometry, pure, so it is tested on the JVM. */
object WindowGeometry {
    /** The default window: the whole frame, which stands on the picture's edge of a scan cropped to it. */
    val default = Window(0.0, 0.0, 1.0, 1.0)

    /** What a window at `box` reads: clear of its margin on every side. */
    fun read(box: Rect): Rect {
        val dx = box.width * DS.WindowStyle.margin.toFloat()
        val dy = box.height * DS.WindowStyle.margin.toFloat()
        return Rect(box.left + dx, box.top + dy, box.right - dx, box.bottom - dy)
    }

    /** The window that reads `w` once its margin is left out, kept inside the frame. */
    fun reading(w: Window): Window {
        val by = DS.WindowStyle.margin / (1 - 2 * DS.WindowStyle.margin)
        val left = (w.x - w.width * by).coerceAtLeast(0.0)
        val top = (w.y - w.height * by).coerceAtLeast(0.0)
        val right = (w.x + w.width * (1 + by)).coerceAtMost(1.0)
        val bottom = (w.y + w.height * (1 + by)).coerceAtMost(1.0)
        return Window(left, top, right - left, bottom - top)
    }

    /**
     * The grip a finger down at `p` takes of the window at `box`: the nearest corner within reach, else the nearest side
     * within reach whose span (stretched by the slack) the finger lies along, else the whole window. Where both a corner
     * and a side are in reach, the corner wins unless the side is nearer by the bias.
     */
    fun pick(p: Offset, box: Rect, reach: Reach): Grip {
        val corners = listOf(
            Grip.TL to box.topLeft, Grip.TR to box.topRight, Grip.BL to box.bottomLeft, Grip.BR to box.bottomRight,
        ).map { (g, c) -> g to hypot(p.x - c.x, p.y - c.y) }.filter { it.second < reach.corner }.minByOrNull { it.second }
        val along = { v: Float, from: Float, to: Float -> v >= from - reach.slack && v <= to + reach.slack }
        val sides = listOfNotNull(
            (Grip.L to abs(p.x - box.left)).takeIf { along(p.y, box.top, box.bottom) },
            (Grip.R to abs(p.x - box.right)).takeIf { along(p.y, box.top, box.bottom) },
            (Grip.T to abs(p.y - box.top)).takeIf { along(p.x, box.left, box.right) },
            (Grip.B to abs(p.y - box.bottom)).takeIf { along(p.x, box.left, box.right) },
        ).filter { it.second < reach.side }.minByOrNull { it.second }
        return when {
            corners != null && sides != null -> if (sides.second + reach.bias <= corners.second) sides.first else corners.first
            corners != null -> corners.first
            sides != null -> sides.first
            else -> Grip.MOVE
        }
    }

    /**
     * `start` dragged by `grip` the whole way the finger has gone since it came down, `dx` and `dy` as shares of the
     * frame: a side moves alone and ignores the other axis, a corner moves its two, the whole window keeps its size.
     * Nothing leaves the frame or falls under the least size; the sides a limit held are told.
     */
    fun dragged(start: Window, grip: Grip, dx: Double, dy: Double): Dragged {
        val least = DS.WindowStyle.least
        var left = start.x
        var top = start.y
        var right = start.x + start.width
        var bottom = start.y + start.height
        val clamped = mutableSetOf<Side>()
        // A value pushed past its bounds stops on the bound, and its side is said held.
        fun bound(v: Double, lo: Double, hi: Double, side: Side): Double {
            if (v < lo || v > hi) clamped += side
            return v.coerceIn(lo, hi)
        }
        val moveX = grip == Grip.TL || grip == Grip.BL || grip == Grip.L
        val moveR = grip == Grip.TR || grip == Grip.BR || grip == Grip.R
        val moveT = grip == Grip.TL || grip == Grip.TR || grip == Grip.T
        val moveB = grip == Grip.BL || grip == Grip.BR || grip == Grip.B
        if (grip == Grip.MOVE) {
            if (dx < -left) clamped += Side.LEFT
            if (dx > 1 - right) clamped += Side.RIGHT
            if (dy < -top) clamped += Side.TOP
            if (dy > 1 - bottom) clamped += Side.BOTTOM
            val mx = dx.coerceIn(-left, 1 - right)
            val my = dy.coerceIn(-top, 1 - bottom)
            left += mx; right += mx; top += my; bottom += my
        }
        if (moveX) left = bound(left + dx, 0.0, right - least, Side.LEFT)
        if (moveR) right = bound(right + dx, left + least, 1.0, Side.RIGHT)
        if (moveT) top = bound(top + dy, 0.0, bottom - least, Side.TOP)
        if (moveB) bottom = bound(bottom + dy, top + least, 1.0, Side.BOTTOM)
        return Dragged(Window(left, top, right - left, bottom - top), clamped)
    }

    /** `w` grown by `by` on every side (shrunk if negative), kept inside the frame and at least the least size. */
    fun grown(w: Window, by: Double): Window {
        val least = DS.WindowStyle.least
        val cx = w.x + w.width / 2
        val cy = w.y + w.height / 2
        val width = (w.width + 2 * by).coerceIn(least, 1.0)
        val height = (w.height + 2 * by).coerceIn(least, 1.0)
        val x = (cx - width / 2).coerceIn(0.0, 1 - width)
        val y = (cy - height / 2).coerceIn(0.0, 1 - height)
        return Window(x, y, width, height)
    }

    /** The window between `a` (at 0) and `b` (at 1). */
    fun mix(a: Window, b: Window, t: Float): Window {
        val f = { x: Double, y: Double -> x + (y - x) * t }
        return Window(f(a.x, b.x), f(a.y, b.y), f(a.width, b.width), f(a.height, b.height))
    }

    /** Where `side` of `w` stands, as a share of the frame. */
    fun at(w: Window, side: Side): Double = when (side) {
        Side.LEFT -> w.x
        Side.TOP -> w.y
        Side.RIGHT -> w.x + w.width
        Side.BOTTOM -> w.y + w.height
    }

    /** The window `w` over a picture laid at `picture`, in its pixels. */
    fun rect(picture: Rect, w: Window): Rect = Rect(
        picture.left + (w.x * picture.width).toFloat(),
        picture.top + (w.y * picture.height).toFloat(),
        picture.left + ((w.x + w.width) * picture.width).toFloat(),
        picture.top + ((w.y + w.height) * picture.height).toFloat(),
    )
}

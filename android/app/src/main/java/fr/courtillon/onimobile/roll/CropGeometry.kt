package fr.courtillon.onimobile.roll

import fr.courtillon.onimobile.ds.Grip
import uniffi.oni_mobile_ffi.Window
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt

/** The part of a photo kept: its centre from the photo's own, x right and y down, and its two sides, in the photo's full-resolution pixels. */
data class Cut(val x: Double, val y: Double, val w: Double, val h: Double) {
    /** The same cut of the photo turned over, left to right. */
    fun mirrored() = copy(x = 0.0 - x)

    /** The way from this cut to `to`, at `t` of it. */
    fun toward(to: Cut, t: Double) = Cut(x + (to.x - x) * t, y + (to.y - y) * t, w + (to.w - w) * t, h + (to.h - h) * t)
}

/** A photo's two sides as it stands turned, and the degrees counter-clockwise it leans by under its upright frame. */
data class Leaning(val w: Double, val h: Double, val degrees: Double) {
    private val c = cos(Math.toRadians(degrees))
    private val s = sin(Math.toRadians(degrees))

    /** A point of the frame's own axes in the photo's, which lean. */
    fun along(x: Double, y: Double) = Pair(x * c - y * s, x * s + y * c)

    /** A point of the photo's axes back in the frame's. */
    fun back(u: Double, v: Double) = Pair(u * c + v * s, -u * s + v * c)

    val whole get() = Cut(0.0, 0.0, w, h)
}

/** The crop's geometry, pure: a frame that stands upright and never leaves the photo leaning under it. */
object CropGeometry {
    /** The least a side may be, as a share of the photo's: the engine's own (`geometry::MIN_CROP`). */
    const val LEAST = 0.05

    /** `c` held in the photo as the engine holds it (`fit_crop_inside_image`): both sides by one factor where it is too large, then moved. */
    fun within(c: Cut, on: Leaning): Cut {
        val (ax, ay) = reach(c, on)
        val k = minOf(1.0, on.w / 2 / ax, on.h / 2 / ay)
        val (u, v) = on.along(c.x, c.y)
        val roomX = max(0.0, on.w / 2 - ax * k)
        val roomY = max(0.0, on.h / 2 - ay * k)
        val (x, y) = on.back(u.coerceIn(-roomX, roomX), v.coerceIn(-roomY, roomY))
        return Cut(x, y, c.w * k, c.h * k)
    }

    /** Half of what `c` spans along the leaning photo's own axes. */
    private fun reach(c: Cut, on: Leaning): Pair<Double, Double> {
        val a = on.along(c.w / 2, 0.0)
        val b = on.along(0.0, c.h / 2)
        return Pair(abs(a.first) + abs(b.first), abs(a.second) + abs(b.second))
    }

    /** How far from `from` toward `to` a frame goes before a corner leaves the photo, from 0 to 1. */
    fun share(from: Cut, to: Cut, on: Leaning): Double {
        var t = 1.0
        for (i in SIDES) for (j in SIDES) {
            val corner = { c: Cut -> on.along(c.x + i * c.w / 2, c.y + j * c.h / 2).toList() }
            val (a, b) = corner(from) to corner(to)
            for ((axis, most) in listOf(on.w / 2, on.h / 2).withIndex()) {
                val way = b[axis] - a[axis]
                if (abs(b[axis]) > most + TINY && way != 0.0) t = min(t, max(0.0, (sign(way) * most - a[axis]) / way))
            }
        }
        return t
    }

    private fun reached(from: Cut, to: Cut, on: Leaning): Cut = from.toward(to, share(from, to, on))

    /** `from` slid by `dx`, `dy`, each way by itself, so along an edge it still follows the other. */
    fun slid(from: Cut, dx: Double, dy: Double, on: Leaning): Cut {
        val across = reached(from, from.copy(x = from.x + dx), on)
        return reached(across, across.copy(y = across.y + dy), on)
    }

    /** `from` with its handle `grip` drawn by `dx`, `dy`, what lies opposite staying; held to `ratio`, width over height, where one is given. */
    fun drawn(from: Cut, grip: Grip, dx: Double, dy: Double, ratio: Double?, on: Leaning): Cut {
        val px = grip.across
        val py = grip.down
        val leastW = on.w * LEAST
        val leastH = on.h * LEAST
        if (ratio == null) {
            var c = from
            if (px != 0) {
                val w = max(leastW, from.w + px * dx)
                c = reached(c, c.copy(w = w, x = from.x + px * (w - from.w) / 2), on)
            }
            if (py != 0) {
                val h = max(leastH, from.h + py * dy)
                c = reached(c, c.copy(h = h, y = from.y + py * (h - from.h) / 2), on)
            }
            return c
        }
        val byWidth = from.w + px * dx
        val byHeight = (from.h + py * dy) * ratio
        val w = maxOf(if (py == 0) byWidth else if (px == 0) byHeight else max(byWidth, byHeight), leastW, leastH * ratio)
        val h = w / ratio
        return reached(from, Cut(from.x + px * (w - from.w) / 2, from.y + py * (h - from.h) / 2, w, h), on)
    }

    /** `c` cut to `ratio` about its centre, as much of the photo kept as it had. */
    fun shaped(c: Cut, ratio: Double, on: Leaning): Cut {
        val side = sqrt(c.w * c.h)
        return within(c.copy(w = side * sqrt(ratio), h = side / sqrt(ratio)), on)
    }

    /** `c` magnified `zoom` times under the fingers at `at`, from its centre in the photo's pixels, which moved by `pan`; its shape kept. */
    fun pinched(c: Cut, zoom: Double, at: Pair<Double, Double>, pan: Pair<Double, Double>, on: Leaning): Cut {
        val k = max(1 / zoom, max(on.w * LEAST / c.w, on.h * LEAST / c.h))
        return within(Cut(c.x + at.first - (at.first + pan.first) * k, c.y + at.second - (at.second + pan.second) * k, c.w * k, c.h * k), on)
    }

    /** `c` as the photo turned a quarter clockwise carries it. */
    fun turned(c: Cut) = Cut(-c.y, c.x, c.h, c.w)

    /** Whether `a` and `b` are one frame, to a hundredth of a pixel. */
    fun same(a: Cut, b: Cut): Boolean = max(max(abs(a.x - b.x), abs(a.y - b.y)), max(abs(a.w - b.w), abs(a.h - b.h))) < SAME

    /** The frame as the engine reads it, in shares of the photo. */
    fun window(c: Cut, on: Leaning) = Window(0.5 + (c.x - c.w / 2) / on.w, 0.5 + (c.y - c.h / 2) / on.h, c.w / on.w, c.h / on.h)

    fun cut(w: Window, on: Leaning) = Cut((w.x + w.width / 2 - 0.5) * on.w, (w.y + w.height / 2 - 0.5) * on.h, w.width * on.w, w.height * on.h)

    private val SIDES = listOf(-1, 1)
    private const val TINY = 1e-6
    private const val SAME = 0.01
}

/** The side a handle draws across, left -1 or right 1, none 0. */
val Grip.across: Int get() = when (this) {
    Grip.L, Grip.TL, Grip.BL -> -1
    Grip.R, Grip.TR, Grip.BR -> 1
    else -> 0
}

/** The side a handle draws up or down, top -1 or foot 1, none 0. */
val Grip.down: Int get() = when (this) {
    Grip.T, Grip.TL, Grip.TR -> -1
    Grip.B, Grip.BL, Grip.BR -> 1
    else -> 0
}

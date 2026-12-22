package fr.courtillon.onimobile.ui

import fr.courtillon.onimobile.ds.ConversionStyle
import fr.courtillon.onimobile.ds.Pace

/**
 * Which of the photos in sight has turned positive, a frame at a time and free of the screen: they turn in the grid's
 * order at `Pace.converting`'s pace, one whose positive is late letting the next go first.
 */
internal class Converting(private val reduced: Boolean) {
    private val s = ConversionStyle
    private var t = 0f
    private var began = false
    private var last = Float.NEGATIVE_INFINITY
    private var rested = 0f
    private val since = LinkedHashMap<Int, Float>()

    /** Everything in sight turned and rested, or waited for long enough. */
    var over = false
        private set

    /** How far photo `i` has turned, 0 its negative, 1 its positive. */
    fun share(i: Int): Float = since[i]?.let { ((t - it) / if (reduced) s.fades else s.turns).coerceIn(0f, 1f) } ?: 0f

    /** The share of `seen` turned. */
    fun turned(seen: List<Int>): Float = if (seen.isEmpty()) 0f else seen.count { share(it) >= 1f }.toFloat() / seen.size

    /** One frame later by `dt` seconds: `seen` the photos in sight in order, `landed` those lying there, `ready` those whose positive is. */
    fun step(dt: Float, seen: List<Int>, landed: (Int) -> Boolean, ready: (Int) -> Boolean) {
        t += dt.coerceAtMost(LATE)
        if (seen.isEmpty()) return
        if (!began) {
            began = seen.count(landed) >= seen.size * if (reduced) 1f else s.beginsAt
            if (!began) return
            last = t - s.turnMost
        }
        val turn = if (reduced) 0f else Pace.turn(seen.size, Pace.converting - s.turns, s.turnMost)
        while (t >= last + turn) {
            val i = seen.firstOrNull { it !in since && landed(it) && ready(it) } ?: break
            last = if (turn <= 0f) t else maxOf(last + turn, t - LATE)
            since[i] = last
        }
        val done = seen.all { share(it) >= 1f }
        val given = t - last > s.loadMost
        rested = if (done) rested + dt else 0f
        if (rested >= s.rests || given) over = true
    }

    /** Laid as it stands `at` seconds after the first photo turned, for a still picture of it. */
    fun laid(at: Float, seen: List<Int>) {
        t = at
        val turn = Pace.turn(seen.size, Pace.converting - s.turns, s.turnMost)
        seen.forEachIndexed { k, i -> since[i] = k * turn }
    }

    private companion object {
        const val LATE = 0.05f
    }
}

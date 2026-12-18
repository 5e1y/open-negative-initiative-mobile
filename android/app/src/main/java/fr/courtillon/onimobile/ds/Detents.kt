package fr.courtillon.onimobile.ds

import kotlin.math.abs

/**
 * A rail under the finger: a notch crossed ticks, the rest crossed or landed on is spoken in the tick's place, and the
 * gesture remembers it, so a hand let go beside the rest it crossed is caught there. The grammar's gap spaces the words.
 */
class Detents(private val grammar: Grammar) {
    /** Whether this gesture has crossed the rest. */
    var crossed = false
        private set

    /** A hand takes the knob: nothing crossed yet. */
    fun start() {
        crossed = false
    }

    /** The knob gone from `was` to `now` on its track; whether it crossed or landed on `rest`. */
    fun move(was: Float, now: Float, rest: Float?, notches: List<Float>): Boolean {
        if (was == now) return false
        if (rest != null && ((was - rest) * (now - rest) < 0f || now == rest)) {
            crossed = true
            grammar.rest()
            return true
        }
        if (notches.any { (was - it) * (now - it) < 0f }) grammar.tick()
        return false
    }

    /** Whether a hand let go at `at` is caught: the rest this gesture crossed lies within `reach` of it. */
    fun catches(at: Float, rest: Float?, reach: Float): Boolean = crossed && rest != null && at != rest && abs(at - rest) <= reach
}

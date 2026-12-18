package fr.courtillon.onimobile.ui

import fr.courtillon.onimobile.ds.DS

/**
 * The finale's timeline: each element's progress a pure function of the one clock `t`, in ms from its start, so a
 * frozen `t` lays any moment of it. The hero develops decelerating, the strip's frames left to right on a capped
 * stagger, then Ready is held before the editor takes over; with animations off, one plain crossfade, then the hold.
 */
object Timeline {
    private val F = DS.FinaleStyle

    /** How far `t` has gone through the span of `length` ms that starts at `from`, from 0 to 1. */
    private fun share(t: Float, from: Float, length: Float): Float = ((t - from) / length).coerceIn(0f, 1f)

    /** Decelerating: quick at first, settling into place. */
    private fun settle(x: Float): Float = 1f - (1f - x) * (1f - x) * (1f - x)

    /** The window's marks and the stop key: 1 as they were, 0 gone. */
    fun marks(t: Float): Float = 1f - share(t, 0f, F.fadeMs)

    /** The big frame's positive over its negative. */
    fun hero(t: Float, reduced: Boolean = false): Float = if (reduced) share(t, 0f, F.crossMs) else settle(share(t, 0f, F.heroMs))

    /** The strip's frame `k` places from the left: each a little after the one before it, the wait capped. */
    fun fade(t: Float, k: Int = 0, reduced: Boolean = false): Float =
        if (reduced) share(t, 0f, F.crossMs) else settle(share(t, (k.coerceAtLeast(0) * F.staggerMs).coerceAtMost(F.staggerMaxMs), F.crossMs))

    /** The stop key given way to the open key, in a finale reached while away. */
    fun held(t: Float): Float = share(t, 0f, F.heldMs)

    /** The ready moment, once the hero and the strip's last frame have developed. */
    fun readyAt(reduced: Boolean = false): Float = if (reduced) F.crossMs else maxOf(F.heroMs, F.staggerMaxMs + F.crossMs)

    /** When the editor takes over, unless the finale is held: Ready held a moment first, so it is read. */
    fun openAt(reduced: Boolean): Float = readyAt(reduced) + F.holdMs
}

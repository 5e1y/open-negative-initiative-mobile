package fr.courtillon.onimobile.ui

import fr.courtillon.onimobile.ds.DS

/**
 * The finale's timeline: each element's progress a pure function of the one clock `t`, in ms from its start, so a
 * frozen `t` lays any moment of it. One plain crossfade, whatever the motion setting; only the editor's wait differs.
 */
object Timeline {
    private val F = DS.FinaleStyle

    /** How far `t` has gone through the span of `length` ms that starts at `from`, from 0 to 1. */
    private fun share(t: Float, from: Float, length: Float): Float = ((t - from) / length).coerceIn(0f, 1f)

    /** The window's marks and the stop key: 1 as they were, 0 gone. */
    fun marks(t: Float): Float = 1f - share(t, 0f, F.fadeMs)

    /** The big frame's positive over its negative. */
    fun hero(t: Float): Float = share(t, 0f, F.crossMs)

    /** Every frame of the strip at once. */
    fun fade(t: Float): Float = share(t, 0f, F.crossMs)

    /** The stop key given way to the open key, in a finale reached while away. */
    fun held(t: Float): Float = share(t, 0f, F.heldMs)

    /** The ready moment, felt as the crossfade ends. */
    fun readyAt(): Float = F.crossMs

    /** When the editor takes over, unless the finale is held: with animations off, as soon as the crossfade ends. */
    fun openAt(reduced: Boolean): Float = if (reduced) maxOf(F.fadeMs, F.crossMs) else F.totalMs
}

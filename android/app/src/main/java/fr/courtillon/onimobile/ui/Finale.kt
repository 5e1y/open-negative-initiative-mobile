package fr.courtillon.onimobile.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import fr.courtillon.onimobile.ds.DS
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The finale's timeline: each element's progress a pure function of the one clock `t`, in ms from its start, so a
 * frozen `t` lays any moment of it. `plain`: no cascade, one crossfade (positives late, or animations off).
 */
object Timeline {
    private val F = DS.FinaleStyle

    /** How far `t` has gone through the span of `length` ms that starts at `from`, from 0 to 1. */
    private fun share(t: Float, from: Float, length: Float): Float = ((t - from) / length).coerceIn(0f, 1f)

    /** The window's marks and the beam: 1 as they were, 0 gone. */
    fun fadeOut(t: Float): Float = 1f - share(t, 0f, F.fadeMs)

    /** The big frame's positive over its negative. */
    fun hero(t: Float, plain: Boolean): Float = share(t, 0f, if (plain) F.reducedMs else F.heroMs)

    /** The strip's frame at visible `slot` wiped top to bottom, 60 ms after the one left of it; one out of view (-1) has switched. */
    fun wipe(t: Float, slot: Int): Float = if (slot < 0) 1f else FastOutSlowInEasing.transform(share(t, F.staggerMs * slot, F.wipeMs))

    /** Every frame of the strip at once, in the plain finale. */
    fun fade(t: Float): Float = share(t, 0f, F.reducedMs)

    /** The count's total sliding out: 0 in place, 1 gone. */
    fun totalOut(t: Float, plain: Boolean): Float = share(t, 0f, if (plain) F.reducedMs else F.totalOutMs)

    /**
     * The check's scale, sprung in from `checkFrom` as `spring(checkDamping, checkStiffness)` would move it, overshoot
     * included; whole at once when animations are off.
     */
    fun checkIn(t: Float, reduced: Boolean): Float {
        if (reduced) return 1f
        val s = max(t, 0f) / 1000f
        val w = sqrt(F.checkStiffness)
        val z = F.checkDamping
        val wd = w * sqrt(1f - z * z)
        val x = 1f - exp(-z * w * s) * (cos(wd * s) + z * w / wd * sin(wd * s))
        return F.checkFrom + (1f - F.checkFrom) * x
    }

    /** The eyebrow and the time's line turned to the summary. */
    fun eyebrow(t: Float): Float = share(t, 0f, F.eyebrowMs)

    /** The stop key given way to the open key, in a finale reached while away. */
    fun held(t: Float): Float = share(t, 0f, F.heldMs)

    /** When the last of `n` visible frames has wiped. */
    fun cascadeEnd(n: Int): Float = if (n <= 0) 0f else F.staggerMs * (n - 1) + F.wipeMs

    /** The ready moment, felt: as the cascade and the big frame have settled, or as the plain crossfade ends. */
    fun readyAt(n: Int, plain: Boolean): Float = if (plain) F.reducedMs else max(cascadeEnd(n), F.heroMs)

    /** When the editor takes over, unless the finale is held. */
    fun openAt(reduced: Boolean): Float = if (reduced) F.reducedOpenMs else F.totalMs
}

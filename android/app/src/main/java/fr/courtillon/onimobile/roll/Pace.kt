package fr.courtillon.onimobile.roll

/**
 * The pace a Prepare keeps: the time from one photo landing to the next, smoothed, as one pass of the beam. Pure
 * Kotlin: the times are milliseconds of any clock that only goes forward.
 */
class Pace {
    private var last = NEVER
    private var intervals = 0
    private var mean = 0f

    /** A new Prepare: nothing landed yet. */
    fun reset() {
        last = NEVER
        intervals = 0
        mean = 0f
    }

    /** `count` photos landed at `now`: a burst shares the time since the last landing evenly among its photos. */
    fun landed(now: Long, count: Int = 1) {
        if (count <= 0) return
        // The first landing closes the interval that read the whole roll: it says nothing of a photo's pace.
        if (last == NEVER) intervals = 1 else repeat(count) { took((now - last).toFloat() / count) }
        last = now
    }

    private fun took(interval: Float) {
        mean = if (intervals < 2) interval else mean + ALPHA * (interval - mean)
        intervals++
    }

    /** One pass of the beam, in milliseconds: the pace held between `MIN_MS` and `MAX_MS`, `UNKNOWN_MS` until it is known. */
    val passMs: Int get() = if (intervals < 2) UNKNOWN_MS else mean.toInt().coerceIn(MIN_MS, MAX_MS)

    companion object {
        /** How much of the mean each new interval takes. */
        const val ALPHA = 0.35f
        const val MIN_MS = 1_500
        const val MAX_MS = 20_000
        const val UNKNOWN_MS = 6_000
        private const val NEVER = Long.MIN_VALUE
    }
}

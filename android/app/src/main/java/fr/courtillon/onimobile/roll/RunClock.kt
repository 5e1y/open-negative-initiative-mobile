package fr.courtillon.onimobile.roll

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlin.math.ceil
import kotlin.math.max

/**
 * A run over a roll's frames, Prepare's or an export's, in the engine's clock (`elapsedRealtime`): how many it takes,
 * how many have landed and when, when the engine began; every reader of one run says the same time from it.
 */
data class FrameRun(
    val total: Int,
    val done: Int = 0,
    /** When each frame landed, in landing order; a burst read in one poll lands at one time. */
    val landedAt: List<Long> = emptyList(),
    /** When the engine was seen begun, null until then: its counts before are the last step's. */
    val begunAt: Long? = null,
    val finished: Boolean = false,
    val stopped: Boolean = false,
    val failed: Boolean = false,
) {
    val begun: Boolean get() = begunAt != null
    val over: Boolean get() = finished || stopped || failed

    /** Seconds a frame takes, smoothed over the intervals after the first, which holds the roll's read; null before two. */
    fun pace(): Double? {
        if (landedAt.size < 2) return null
        var pace = (landedAt[1] - landedAt[0]).toDouble()
        for (i in 2 until landedAt.size) pace += RunClock.SMOOTHING * ((landedAt[i] - landedAt[i - 1]) - pace)
        return pace
    }

    /**
     * What is left at `now`, in ms: the frame under way takes `max(pace, since)`, so once it runs past the pace it is
     * all but done and the finish slips later with it; the frames after it each take the pace.
     */
    fun remaining(now: Long): Long? {
        val pace = pace() ?: return null
        val left = total - done
        if (left <= 0) return 0
        val since = (now - landedAt.last()).toDouble()
        return (max(pace, since) - since + pace * (left - 1)).toLong()
    }

    /** What the time says at `now`, unsteadied: [RunClock] holds what it last showed. */
    fun estimate(now: Long): Estimate = when {
        !begun || over -> Estimate.Idle
        done >= total -> Estimate.Writing
        else -> remaining(now)?.let { Estimate.Ready(now + it, it) }
            ?: Estimate.Estimating(slow = done == 0 && now - begunAt!! >= RunClock.SLOW_MS)
    }
}

/** What a run's time says. */
sealed interface Estimate {
    /** Nothing to say: the engine has not begun, or the run is over. */
    data object Idle : Estimate

    /** Too few frames landed to know their pace; `slow` once the first file has been read a long while. */
    data class Estimating(val slow: Boolean = false) : Estimate

    /** Every frame landed, what follows them being written. */
    data object Writing : Estimate

    /** The finish, at `at` in the engine's clock, `left` ms from when it was said. */
    data class Ready(val at: Long, val left: Long) : Estimate

    /** This estimate read at `now`, a finish's time left counted from then. */
    fun readAt(now: Long): Estimate = if (this is Ready) Ready(at, (at - now).coerceAtLeast(0)) else this
}

/**
 * The finish shown, steadied: it comes earlier by at most a minute a reading and goes later only by two minutes or
 * more, or once the finish shown has passed, so the clock neither lies nor twitches.
 */
class RunClock {
    private var shown: Long? = null

    fun next(run: FrameRun, now: Long): Estimate {
        val raw = run.estimate(now)
        if (raw !is Estimate.Ready) {
            shown = null
            return raw
        }
        val last = shown
        val at = when {
            last == null || last <= now -> raw.at
            raw.at < last -> max(raw.at, last - MINUTE)
            raw.at - last >= 2 * MINUTE -> raw.at
            else -> last
        }
        shown = at
        return Estimate.Ready(at, at - now)
    }

    /** When to read again after `said`: each second under a minute, once the first file is slow, else every 30 s. */
    fun wait(run: FrameRun?, said: Estimate, now: Long): Long = when {
        said is Estimate.Ready && said.left < MINUTE -> SECOND
        said is Estimate.Estimating && !said.slow && run?.begunAt != null -> (run.begunAt + SLOW_MS - now).coerceIn(SECOND, TICK)
        else -> TICK
    }

    companion object {
        /** The pace's smoothing: the weight of the newest interval. */
        const val SMOOTHING = 0.35
        const val SECOND = 1_000L
        const val MINUTE = 60_000L
        const val TICK = 30_000L
        /** The first file read this long says why it is slow. */
        const val SLOW_MS = 20_000L
        /** Past this the finish is a time of day; at it and under, a count of minutes; under a minute, of seconds. */
        const val CLOCK_FROM = 15 * MINUTE
        /** Past this a time of day is rounded up to five minutes, under it to the minute; seconds to five. */
        const val COARSE_FROM = 20 * MINUTE
        const val COARSE = 5 * MINUTE
        const val SECONDS_STEP = 5
    }
}

/**
 * `out` kept to what each run of `runs` says, steadied by one `RunClock`: read again on each landing, then as
 * `RunClock.wait` says, until the run is over. Prepare and an export both tell their finish by it.
 */
suspend fun follow(runs: StateFlow<FrameRun?>, out: MutableStateFlow<Estimate>, now: () -> Long) {
    val clock = RunClock()
    runs.collectLatest { r ->
        while (true) {
            val t = now()
            val said = r?.let { clock.next(it, t) } ?: Estimate.Idle
            out.value = said
            if (r == null || r.over) break
            delay(clock.wait(r, said, t))
        }
    }
}

/** How a finish `left` ms away is said: a time of day, minutes, or seconds; rounded up, never to a percentage. */
sealed interface Band {
    /** A time of day, `wall` in ms since the epoch, already rounded. */
    data class Clock(val wall: Long) : Band
    data class Minutes(val n: Int) : Band
    data class Seconds(val n: Int) : Band

    companion object {
        /** The band of a finish `left` ms away, the wall clock reading `wall` now. */
        fun of(left: Long, wall: Long): Band = when {
            left > RunClock.CLOCK_FROM -> {
                val step = if (left >= RunClock.COARSE_FROM) RunClock.COARSE else RunClock.MINUTE
                Clock(ceilTo(wall + left, step))
            }
            left >= RunClock.MINUTE -> Minutes(ceil(left / RunClock.MINUTE.toDouble()).toInt())
            else -> Seconds(max(RunClock.SECONDS_STEP, ceilTo(left, RunClock.SECONDS_STEP * RunClock.SECOND).toInt() / 1000))
        }

        private fun ceilTo(value: Long, step: Long): Long = ((value + step - 1) / step) * step
    }
}

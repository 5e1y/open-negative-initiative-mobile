package fr.courtillon.onimobile.roll

import fr.courtillon.onimobile.shots.alone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The estimator: the first interval left out, the pace smoothed, a stall counted, the shown finish steadied. */
class RunClockTest {
    private val minute = RunClock.MINUTE

    /** A run of `total` begun at 0, its frames landed at `at`. */
    private fun run(total: Int, vararg at: Long) = FrameRun(total, at.size, at.toList(), begunAt = 0L)

    @Test
    fun theFirstIntervalHoldsTheRollsReadAndIsLeftOut() = alone {
        // A minute to read the roll, then ten seconds a frame.
        val r = run(10, 60_000, 70_000, 80_000)
        assertEquals(10_000.0, r.pace()!!, 1e-9)
        assertEquals(10_000L * 7, r.remaining(80_000))
        // Twin: counted, the read would have made the pace far slower.
        assertNotEquals(r.pace()!!, run(10, 0, 60_000, 70_000, 80_000).pace()!!, 1.0)
    }

    @Test
    fun thePaceIsAnAverageWeightedAtThirtyFiveHundredthsToTheNewest() = alone {
        val r = run(10, 0, 10_000, 30_000)
        assertEquals(10_000 + 0.35 * (20_000 - 10_000), r.pace()!!, 1e-9)
    }

    @Test
    fun aFrameSlowerThanThePaceCountsAsLongAsItHasTaken() = alone {
        val r = run(10, 0, 10_000, 20_000)
        // Half a frame in: its other half, then six frames.
        assertEquals(5_000L + 10_000L * 6, r.remaining(25_000))
        assertEquals(90_000L, 25_000 + r.remaining(25_000)!!)
        // Stalled 30 s on it: the finish slips by the 20 s it ran past the pace, never by the 30 s twice.
        assertEquals(110_000L, 50_000 + r.remaining(50_000)!!)
    }

    @Test
    fun beforeTwoLandingsItEstimatesAndSaysTheFirstFileIsSlowAfterTwentySeconds() = alone {
        assertEquals(Estimate.Idle, FrameRun(10).estimate(5_000))
        assertEquals(Estimate.Estimating(slow = false), FrameRun(10, begunAt = 0).estimate(19_999))
        assertEquals(Estimate.Estimating(slow = true), FrameRun(10, begunAt = 0).estimate(20_000))
        assertEquals(Estimate.Estimating(slow = false), run(10, 30_000).estimate(60_000))
    }

    @Test
    fun everyFrameMeasuredIsTheSettingsBeingWritten() = alone {
        assertEquals(Estimate.Writing, run(3, 0, 10, 20).estimate(30))
        assertEquals(Estimate.Idle, run(3, 0, 10, 20).copy(finished = true).estimate(30))
    }

    @Test
    fun theBandsAreATimeOfDayThenMinutesThenSecondsAndNeverAPercentage() = alone {
        val wall = 1_000_000L * minute
        assertEquals(Band.Clock(wall + 25 * minute), Band.of(21 * minute, wall))
        // Past twenty minutes to five, under it to the minute.
        assertEquals(Band.Clock(wall + 17 * minute), Band.of(16 * minute + 1, wall))
        assertEquals(Band.Minutes(15), Band.of(15 * minute, wall))
        assertEquals(Band.Minutes(2), Band.of(minute + 1, wall))
        assertEquals(Band.Minutes(1), Band.of(minute, wall))
        assertEquals(Band.Seconds(45), Band.of(41_000, wall))
        assertEquals(Band.Seconds(5), Band.of(10, wall))
        for (b in listOf(Band.of(21 * minute, wall), Band.of(3 * minute, wall), Band.of(9_000, wall))) assertTrue(b.toString().contains("%").not())
    }

    @Test
    fun theShownFinishComesEarlierAMinuteAReadingAndGoesLaterOnlyByTwo() = alone {
        val clock = RunClock()
        val slow = run(100, 0, 60_000, 120_000)
        val first = clock.next(slow, 120_000) as Estimate.Ready
        // Frames suddenly fast: the finish comes a minute earlier, no more.
        val fast = slow.copy(done = 4, landedAt = slow.landedAt + 121_000)
        val second = clock.next(fast, 121_000) as Estimate.Ready
        assertEquals(first.at - minute, second.at)
        // A finish a minute later is held; two minutes later is shown.
        val held = RunClock().apply { next(slow, 120_000) }
        val stalled = held.next(slow, 120_000 + 60_000 + 59_000) as Estimate.Ready
        assertEquals(first.at, stalled.at)
        val later = held.next(slow, 120_000 + 60_000 + 2 * minute) as Estimate.Ready
        assertEquals(slow.estimate(120_000 + 60_000 + 2 * minute).let { (it as Estimate.Ready).at }, later.at)
    }

    @Test
    fun aFinishShownThatHasPassedGivesWay() = alone {
        val clock = RunClock()
        val r = run(5, 0, 10_000, 20_000)
        val shown = clock.next(r, 20_000) as Estimate.Ready
        val late = clock.next(r, shown.at + 5_000) as Estimate.Ready
        assertTrue(late.at > shown.at)
    }

    @Test
    fun itIsReadAgainEachSecondInTheLastMinuteAndEveryThirtySecondsBefore() = alone {
        val clock = RunClock()
        val r = run(10, 0, 10_000)
        assertEquals(RunClock.TICK, clock.wait(r, Estimate.Ready(0, 2 * minute), 0))
        assertEquals(RunClock.SECOND, clock.wait(r, Estimate.Ready(0, 30_000), 0))
        // Waiting on the first file: read again when it turns slow.
        assertEquals(15_000L, clock.wait(FrameRun(10, begunAt = 0), Estimate.Estimating(), 5_000))
    }
}

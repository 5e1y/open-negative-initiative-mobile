package fr.courtillon.onimobile.roll

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/** The pace the beam keeps time with: what it counts, how it smooths, the bounds it holds. */
class PaceTest {
    @Test
    fun thePassIsSixSecondsUntilTwoIntervalsExist() {
        val pace = Pace()
        assertEquals(Pace.UNKNOWN_MS, pace.passMs)
        pace.landed(9_000)
        assertEquals(Pace.UNKNOWN_MS, pace.passMs)
        pace.landed(12_000)
        assertEquals(3_000, pace.passMs)
    }

    @Test
    fun theFirstIntervalIsDropped() {
        // Thirty seconds reading the roll before the first photo: the pace is the two seconds between photos.
        val pace = Pace()
        pace.landed(30_000)
        pace.landed(32_000)
        assertEquals(2_000, pace.passMs)
        // Twin: counted, that first wait would have slowed the pass.
        assertNotEquals(30_000, pace.passMs)
    }

    @Test
    fun eachIntervalTakesItsShareOfTheMean() {
        val pace = Pace()
        pace.landed(0)
        pace.landed(3_000)
        pace.landed(8_000)
        assertEquals((3_000 + Pace.ALPHA * 2_000).toInt(), pace.passMs)
        assertEquals(3_700, pace.passMs)
    }

    @Test
    fun aBurstSharesItsIntervalAmongItsPhotos() {
        val pace = Pace()
        pace.landed(0)
        pace.landed(8_000, 4)
        assertEquals(2_000, pace.passMs)
        // Twin: the same eight seconds for one photo is a pass four times as long.
        val one = Pace()
        one.landed(0)
        one.landed(8_000)
        assertEquals(8_000, one.passMs)
    }

    @Test
    fun thePassIsHeldBetweenItsBounds() {
        val fast = Pace()
        fast.landed(0)
        fast.landed(300)
        assertEquals(Pace.MIN_MS, fast.passMs)
        val slow = Pace()
        slow.landed(0)
        slow.landed(60_000)
        assertEquals(Pace.MAX_MS, slow.passMs)
    }

    @Test
    fun aNewPrepareForgetsTheLast() {
        val pace = Pace()
        pace.landed(0)
        pace.landed(2_000)
        pace.reset()
        assertEquals(Pace.UNKNOWN_MS, pace.passMs)
        pace.landed(50_000)
        assertEquals(Pace.UNKNOWN_MS, pace.passMs)
    }
}

package fr.courtillon.onimobile.ds

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The waits' own durations, whatever the number of photos. */
class PaceTest {
    @Test
    fun manyPhotosAllStartWithinTheTimeGiven() {
        for (n in listOf(24, 36, 72)) assertEquals(1f, Pace.turn(n, 1f, 9f) * (n - 1), 0.001f)
    }

    @Test
    fun fewPhotosAreNotDrawnOutToFillIt() {
        assertEquals(0.09f, Pace.turn(3, 2f, 0.09f), 0f)
        assertEquals(0.09f, Pace.turn(1, 2f, 0.09f), 0f)
    }

    @Test
    fun noTimeLeftSendsThemTogether() {
        assertEquals(0f, Pace.turn(36, -1f, 0.09f), 0f)
    }

    /** The flights fit in the waits that hold them, or their photos would all leave at once. */
    @Test
    fun theWaitsHoldTheirOwnFlights() {
        val flight = TripStyle.slide + TripStyle.fly
        assertTrue(Pace.opening - ArrivalStyle.firstLeaves > flight)
        assertTrue(Pace.exporting - GatherStyle.shuts(flapped = true) > flight)
        assertTrue(Pace.converting > ConversionStyle.turns)
    }
}

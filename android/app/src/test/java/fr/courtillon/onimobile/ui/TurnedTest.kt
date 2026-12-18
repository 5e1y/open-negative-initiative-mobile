package fr.courtillon.onimobile.ui

import org.junit.Assert.assertEquals
import org.junit.Test

/** Rotate's frame goes to the photo's turn by the shortest way, never back round through the scan. */
class TurnedTest {
    @Test
    fun theFrameTurnsTheShortestWay() {
        assertEquals(90f, turned(0f, 1), 0f)
        // A fourth quarter goes on round, an undo comes back.
        assertEquals(360f, turned(270f, 0), 0f)
        assertEquals(0f, turned(90f, 0), 0f)
        assertEquals(-90f, turned(0f, 3), 0f)
        // Already there, it stays, however many times round it lies.
        assertEquals(450f, turned(450f, 1), 0f)
        // Twin: a quarter is not a half.
        assertEquals(540f, turned(450f, 2), 0f)
    }
}

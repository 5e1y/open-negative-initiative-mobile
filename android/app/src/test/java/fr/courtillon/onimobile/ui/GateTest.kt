package fr.courtillon.onimobile.ui

import org.junit.Assert.assertEquals
import org.junit.Test

/** How far the strip glides an item into its gate, the viewport's middle. */
class GateTest {
    @Test
    fun anItemOffTheMiddleIsBroughtToIt() {
        // A 100 px item starting at 400 in a 1000 px viewport: its middle at 450, 50 short of 500.
        assertEquals(-50f, gateDelta(400, 100, 1000), 0f)
        assertEquals(250f, gateDelta(700, 100, 1000), 0f)
    }

    @Test
    fun anItemInTheMiddleWithinAPixelStays() {
        assertEquals(0f, gateDelta(450, 100, 1000), 0f)
        // An odd item half a pixel off is in its place.
        assertEquals(0f, gateDelta(450, 101, 1000), 0f)
        // Twin: a whole pixel off moves.
        assertEquals(1f, gateDelta(451, 100, 1000), 0f)
    }
}

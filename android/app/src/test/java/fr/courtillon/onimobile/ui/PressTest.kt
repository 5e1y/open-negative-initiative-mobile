package fr.courtillon.onimobile.ui

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Test

/** Before's recogniser on a clock moved by hand, at one pixel to the dp. */
class PressTest {
    private var now = 0L
    private val press = Press(380, 8f, 24f) { now }

    private fun engaged() {
        press.down(Offset.Zero)
        now = 380
        assertEquals(Held.Engage, press.still())
    }

    @Test
    fun heldShortOfItsTimeWaits() {
        press.down(Offset.Zero)
        now = 379
        assertEquals(Held.Wait, press.still())
        now = 380
        assertEquals(Held.Engage, press.still())
    }

    @Test
    fun leavingTheSlopEarlyIsGone() {
        press.down(Offset.Zero)
        now = 200
        assertEquals(Held.Gone, press.move(Offset(10f, 0f), 1))
        now = 400
        assertEquals(Held.Gone, press.still())
    }

    @Test
    fun aDragDownHandsOnToTheCarousel() {
        engaged()
        assertEquals(Held.Wait, press.move(Offset(0f, 20f), 1))
        assertEquals(Held.Handoff(vertical = true), press.move(Offset(0f, 25f), 1))
        assertEquals(Offset(0f, 25f), press.origin)
    }

    @Test
    fun aDragSidewaysHandsOnToTheTurn() {
        engaged()
        assertEquals(Held.Handoff(vertical = false), press.move(Offset(25f, 0f), 1))
    }

    @Test
    fun aSecondFingerIsGone() {
        press.down(Offset.Zero)
        now = 100
        assertEquals(Held.Gone, press.move(Offset.Zero, 2))
    }
}

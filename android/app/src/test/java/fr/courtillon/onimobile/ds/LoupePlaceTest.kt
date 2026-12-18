package fr.courtillon.onimobile.ds

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.Density
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Where the loupe lies by the finger: above it, beside it under the layer's top, never below, never on the thumb. */
class LoupePlaceTest {
    // One pixel a dp, so the lengths below read as the tokens do.
    private val gauge = LoupeGauge(Density(1f))
    private val bounds = Rect(0f, 0f, 412f, 800f)
    private val picture = Rect(16f, 200f, 396f, 460f)
    private val d = 96f

    private fun place(x: Float, y: Float, bounds: Rect = this.bounds, d: Float = this.d) = loupePlace(Offset(x, y), picture, bounds, d, gauge)

    @Test
    fun aboveTheFingerItLeansTowardThePicturesCentre() {
        // The right corners lean left, the left ones right, each by the nudge, the lift above.
        assertEquals(Offset(348f, 336f), place(380f, 440f))
        assertEquals(Offset(62f, 336f), place(30f, 440f))
        // Near the centre line the lean is what is left to it, so the disc never jumps across a finger passing it.
        assertEquals(Offset(206f, 336f), place(196f, 440f))
        assertEquals(Offset(206f, 336f), place(216f, 440f))
        // Twin: the lean reads the picture, so a finger left of its centre does not get the right corner's place.
        assertNotEquals(place(380f, 440f).x - 380f, place(30f, 440f).x - 30f)
    }

    @Test
    fun withNoRoomAboveItGoesBesideTowardTheCentre() {
        // 100 dp under the top the lift and the radius do not fit: beside, at the finger's height, on the centre's side.
        assertEquals(Offset(276f, 100f), place(380f, 100f))
        assertEquals(Offset(134f, 100f), place(30f, 100f))
        // The last height it fits above: the margin, the diameter's half and the lift.
        assertEquals(Offset(348f, 56f), place(380f, 160f))
        assertEquals(Offset(276f, 159f), place(380f, 159f))
    }

    @Test
    fun itStaysInsideTheLayerAndNeverUnderTheThumb() {
        val r = d / 2
        val edge = r + 8f
        for (x in 0..412 step 4) for (y in 0..800 step 4) {
            val finger = Offset(x.toFloat(), y.toFloat())
            val c = place(finger.x, finger.y)
            assertTrue("$finger gives $c", c.x in edge..412f - edge && c.y in edge..800f - edge)
            // Its edge keeps 24 dp from the finger, and it lies no lower than the finger unless the top pushed it down.
            assertTrue("$finger gives $c", (c - finger).getDistance() >= r + 24f)
            assertTrue("$finger gives $c", c.y <= maxOf(finger.y, edge))
        }
        // Under the layer's very top it is pushed down to its margin, still beside.
        assertEquals(Offset(276f, 56f), place(380f, 20f))
    }

    @Test
    fun aLayerTooNarrowOnTheCentresSideTakesTheOther() {
        // Beside and toward the centre the layer's edge pushes it back onto the finger: the outer side clears it.
        val narrow = Rect(0f, 0f, 260f, 800f)
        val film = Rect(16f, 60f, 200f, 400f)
        assertEquals(Offset(204f, 100f), loupePlace(Offset(120f, 100f), film, narrow, d, gauge))
        // Twin: a finger with room on the centre's side keeps that side.
        assertEquals(Offset(66f, 100f), loupePlace(Offset(170f, 100f), film, narrow, d, gauge))
    }

    @Test
    fun aShortSlotTakesTheSmallLoupe() {
        assertEquals(80f, gauge.diameter(239f))
        assertEquals(96f, gauge.diameter(240f))
        assertTrue(gauge.small(200f) && !gauge.small(600f))
        // The lengths are the tokens' at the density given: at 2 px a dp, twice.
        assertEquals(192f, LoupeGauge(Density(2f)).diameter(1000f))
    }
}

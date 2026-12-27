package fr.courtillon.onimobile.roll

import fr.courtillon.onimobile.ds.Grip
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** The crop's geometry on a 6000 by 4000 photo: a frame never holds what the photo has not. */
class CropGeometryTest {
    private val straight = Leaning(6000.0, 4000.0, 0.0)
    private val leaning = Leaning(6000.0, 4000.0, 7.0)

    private fun inside(c: Cut, on: Leaning): Boolean = listOf(-1, 1).all { i ->
        listOf(-1, 1).all { j ->
            val (u, v) = on.along(c.x + i * c.w / 2, c.y + j * c.h / 2)
            abs(u) <= on.w / 2 + 0.01 && abs(v) <= on.h / 2 + 0.01
        }
    }

    private fun near(a: Cut, b: Cut) = assertTrue("$a is not $b", CropGeometry.same(a, b))

    @Test
    fun aLeaningPhotoShrinksItsFrameWithinItself() {
        val held = CropGeometry.within(leaning.whole, leaning)
        assertTrue(inside(held, leaning))
        assertEquals("its shape is kept", 1.5, held.w / held.h, 1e-9)
        // As large as it may be: a hair more leaves the photo.
        assertFalse(inside(held.copy(w = held.w * 1.001, h = held.h * 1.001), leaning))
        // Twin: left as it was, it holds black corners.
        assertFalse(inside(leaning.whole, leaning))
        near(straight.whole, CropGeometry.within(straight.whole, straight))
    }

    @Test
    fun aHandleDrawsItsSideAloneAndStopsAtThePhotosEdge() {
        val from = Cut(0.0, 0.0, 3000.0, 2000.0)
        near(Cut(250.0, 0.0, 3500.0, 2000.0), CropGeometry.drawn(from, Grip.R, 500.0, 300.0, null, straight))
        near(Cut(750.0, 0.0, 4500.0, 2000.0), CropGeometry.drawn(from, Grip.R, 9000.0, 0.0, null, straight))
        near(Cut(-500.0, -250.0, 4000.0, 2500.0), CropGeometry.drawn(from, Grip.TL, -1000.0, -500.0, null, straight))
        // Drawn past its other side it stops at the least, which stays where it was.
        val least = CropGeometry.drawn(from, Grip.R, -9000.0, 0.0, null, straight)
        assertEquals(6000 * CropGeometry.LEAST, least.w, 1e-9)
        assertEquals(-1500.0, least.x - least.w / 2, 1e-9)
        for (grip in Grip.entries.filter { it != Grip.MOVE }) for (ratio in listOf(null, 1.5, 0.8)) {
            val start = CropGeometry.within(if (ratio == null) from else CropGeometry.shaped(from, ratio, leaning), leaning)
            assertTrue("$grip $ratio", inside(CropGeometry.drawn(start, grip, grip.across * 9000.0, grip.down * 9000.0, ratio, leaning), leaning))
        }
    }

    @Test
    fun aFormatHoldsWhateverHandleIsDrawn() {
        val from = CropGeometry.shaped(straight.whole, 1.0, straight)
        assertEquals(from.w, from.h, 1e-9)
        for (grip in Grip.entries.filter { it != Grip.MOVE }) {
            val to = CropGeometry.drawn(from, grip, grip.across * -700.0, grip.down * -400.0, 1.0, straight)
            assertEquals("$grip", to.w, to.h, 1e-6)
            assertTrue(to.w < from.w)
        }
        // Twin: free, the same corner leaves the square.
        assertFalse(CropGeometry.drawn(from, Grip.BR, -700.0, -400.0, null, straight).let { abs(it.w - it.h) < 1 })
    }

    @Test
    fun theFrameSlidesAlongTheEdgeItMeets() {
        val from = Cut(0.0, 0.0, 3000.0, 2000.0)
        near(Cut(1500.0, 200.0, 3000.0, 2000.0), CropGeometry.slid(from, 9000.0, 200.0, straight))
        assertTrue(inside(CropGeometry.slid(from, 9000.0, 9000.0, leaning), leaning))
    }

    @Test
    fun twoFingersKeepThePointUnderThem() {
        val from = Cut(200.0, -100.0, 3000.0, 2000.0)
        val at = Pair(400.0, 300.0)
        val to = CropGeometry.pinched(from, 2.0, at, Pair(0.0, 0.0), straight)
        assertEquals(1500.0, to.w, 1e-9)
        assertEquals("the same point of the photo", from.x + at.first, to.x + at.first / 2, 1e-9)
        assertEquals(from.y + at.second, to.y + at.second / 2, 1e-9)
        assertEquals("never past the least side", 6000 * CropGeometry.LEAST, CropGeometry.pinched(from, 1000.0, at, at, straight).w, 1e-9)
        near(straight.whole, CropGeometry.pinched(from.copy(x = 0.0, y = 0.0), 0.1, at, Pair(0.0, 0.0), straight))
    }

    @Test
    fun aQuarterTurnKeepsWhatItFrames() {
        val c = Cut(500.0, -300.0, 2000.0, 1000.0)
        near(Cut(300.0, 500.0, 1000.0, 2000.0), CropGeometry.turned(c))
        near(c, (1..4).fold(c) { it, _ -> CropGeometry.turned(it) })
        // What the engine is told is the same part of the photo, read on its turned sides.
        val w = CropGeometry.window(c, straight)
        val t = CropGeometry.window(CropGeometry.turned(c), Leaning(4000.0, 6000.0, 0.0))
        assertEquals(w.x, t.y, 1e-9)
        assertEquals(1 - w.y - w.height, t.x, 1e-9)
        near(c, CropGeometry.cut(w, straight))
    }
}

package fr.courtillon.onimobile.ds

import fr.courtillon.onimobile.roll.DevelopPhase
import fr.courtillon.onimobile.roll.leavesMs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The darkroom's waits, each a function of its share: what they show at both ends, and that nothing goes back between. */
class DarkroomTest {
    private val shares = (0..100).map { it / 100f }
    private val downs = (0..28).map { it / 28f }

    @Test
    fun theBathIsAllOutAtTheStartAndAllInAtTheEnd() {
        assertTrue(downs.all { bathFront(0f, it, 1000f) <= 0f })
        assertTrue(downs.all { bathFront(1f, it, 1000f) >= 1000f })
        // Twin: halfway the front stands on the picture, so the ends are the pass's own.
        assertFalse(downs.any { bathFront(0.5f, it, 1000f) !in 1f..999f })
    }

    @Test
    fun aPrintComesUpToThePhotoItself() {
        assertEquals(1f to 0f, developing(1f).let { it.first to it.second + 0f })
        // Its lights come first: at the start a black is held under what the screen can show.
        val (gain, lift) = developing(0f)
        assertTrue(gain * 0f + lift < 0f)
        val grey = shares.map { s -> developing(s).let { (g, l) -> g * 128f + l } }
        assertTrue(grey.zipWithNext().all { (a, b) -> b >= a })
        // Twin: a flat fade would hold a grey at one value.
        assertNotEquals(grey.first(), grey.last(), 1f)
    }

    @Test
    fun theBandIsEndToEndWithTheFirstPhotoLeading() {
        val g = FilmGauge(100f)
        assertEquals(g.left(0, 3f), g.left(1, 3f) + g.pitch, 0.001f)
        // The last out has just come in whole.
        assertEquals(0f, g.left(2, 3f), 0.001f)
        assertEquals(0..2, g.seen(3f, 10_000f, 20))
        // Twin: a narrow room leaves the leading ones out.
        assertNotEquals(0..2, g.seen(3f, g.pitch * 1.5f, 20))
    }

    @Test
    fun theMarksDashesLightInTurn() {
        val n = DS.SpinnerStyle.dashes
        assertTrue((0 until n).all { dashLit(it, 0f) == 0f } && (0 until n).all { dashLit(it, 1f) == 1f })
        assertEquals(1f, dashLit(5, 0.5f), 0.001f)
        // Twin: the next one still waits.
        assertEquals(0f, dashLit(6, 0.5f), 0.001f)
    }

    @Test
    fun theMarkWindsWholeNotchesAndRestsBetweenThem() {
        val notch = 360f / DS.SpinnerStyle.notches
        assertEquals(DS.SpinnerStyle.notches - 1 + 1f, wound(359.99f), 0.01f)
        assertEquals(wound(notch * 0.7f), wound(notch * 0.95f), 0.001f)
        // Twin: it does move at the notch's start.
        assertNotEquals(wound(0f), wound(notch * 0.3f), 0.1f)
    }

    @Test
    fun aDropsRingsRunOutAndFade() {
        assertEquals(null, ringAt(0f, 0))
        assertEquals(null, ringAt(1f, 0))
        val lives = (1..9).map { ringAt(it / 10f, 0)!! }
        assertTrue(lives.zipWithNext().all { (a, b) -> b.reach > a.reach })
        assertTrue(lives.drop(1).zipWithNext().all { (a, b) -> b.light < a.light })
        // Twin: the second ring comes after the first, and dimmer.
        assertEquals(null, ringAt(0.1f, 1))
        assertTrue(ringAt(0.5f, 1)!!.light < ringAt(0.5f, 0)!!.light)
    }

    @Test
    fun aPrintHangsStraightAtRestAndNeverTurnsOver() {
        assertEquals(0f, hangs(3, 5f, 5f), 0f)
        assertEquals(DarkroomStyle.swingMost, hangs(3, 50f, 0f), 0f)
        // Twin: two neighbours never swing as one.
        assertNotEquals(hangs(1, 5.2f, 5f), hangs(2, 5.2f, 5f), 0.01f)
    }

    @Test
    fun theBareCanvasLeavesAtTheBathsPace() {
        assertEquals(DevelopStyle.bathMs, leavesMs(DevelopPhase.PLATE))
        assertEquals(DevelopStyle.surfaceMs, leavesMs(DevelopPhase.PREVIEW))
    }
}

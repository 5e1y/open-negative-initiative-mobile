package fr.courtillon.onimobile.ui

import fr.courtillon.onimobile.ds.FilmStepStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** A roll just chosen coming into Prepare: its photos fall in one after the other, each once it is read. */
class FilmSceneTest {
    private fun Landing.until(t: Float, from: Float = 0f, ready: (Int) -> Boolean = { true }): Landing = apply {
        var now = from
        while (now < t) {
            now += 1 / 60f
            step(now, ready)
        }
    }

    @Test
    fun thePrintsFallFromTheBackToTheTopThenThePocketRests() {
        val l = Landing(5).until(FilmStepStyle.falls + FilmStepStyle.fallsFor / 2)
        assertTrue("the back one is ahead of the next", l.left(4) < l.left(3) && l.left(3) < 1f)
        assertEquals("the top one still waits", 1f, l.left(0), 0f)
        assertFalse(l.over)
        l.until(3f, from = l.t)
        assertTrue(l.over)
        for (k in 0..4) assertEquals(0f, l.left(k), 0f)
        assertEquals(1f, l.risen, 0f)
        assertEquals(1f, l.open, 0f)
        assertEquals(0f, l.knock, 0f)
    }

    @Test
    fun aPrintWaitsForItsPhotoThenGoesWithout() {
        val l = Landing(3).until(2f) { it != 1 }
        assertEquals("the one behind it is in", 0f, l.left(2), 0f)
        assertEquals("unread, it waits", 1f, l.left(1), 0f)
        assertEquals("and holds the one over it", 1f, l.left(0), 0f)
        assertFalse(l.over)
        // Never read, it falls blank rather than hold the step for good.
        l.until(FilmStepStyle.falls + FilmStepStyle.fallsWait + 2f, from = l.t) { it != 1 }
        assertTrue(l.over)
    }

    @Test
    fun aRollWithNoPhotoIsNotWaitedFor() = assertTrue(Landing(0).until(2f).over)
}

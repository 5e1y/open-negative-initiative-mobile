package fr.courtillon.onimobile.ds

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The pocket in the hand changed for another: what it shows, what it asks for, and that it always comes to rest. */
class PocketReelTest {
    private val string = PocketLook(PocketShape.STRING, PocketPaper.KRAFT)
    private val case = PocketLook(PocketShape.CASE, PocketPaper.CANVAS)
    private val made = HashSet<PocketLook>()
    private fun reel(first: PocketLook = string) = PocketReel(first) { it in made }

    /** `seconds` of frames, whatever is asked made at once unless `making` is off; how many times its prints landed. */
    private fun PocketReel.play(seconds: Float, making: Boolean = true, each: () -> Unit = {}): Int {
        var landings = 0
        repeat((seconds * 120).toInt()) {
            if (making) made += asked
            if (step(1f / 120, 0f, flown = false)) landings++
            each()
        }
        return landings
    }

    @Test
    fun aDrawPassesEveryPocketInItsOrderAndStopsOnTheLast() {
        val run = PocketLook.drawn(from = string)
        val reel = reel()
        val seen = mutableListOf<PocketLook>()
        reel.go(run, 1, reduced = false)
        assertEquals(1, reel.play(4f) { if (seen.lastOrNull() != reel.facing) seen += reel.facing })
        assertEquals(listOf(string) + run, seen)
        assertEquals(run.last(), reel.worn)
        assertTrue(reel.still)
    }

    @Test
    fun aPocketNotMadeYetIsWaitedForWithThePrintsOut() {
        val reel = reel()
        made += string
        reel.go(listOf(case), 1, reduced = false)
        assertEquals(0, reel.play(2f, making = false))
        assertEquals(string, reel.facing)
        assertTrue(case in reel.asked)
        // Twin: made, it comes.
        assertEquals(1, reel.play(2f))
        assertEquals(case, reel.worn)
    }

    @Test
    fun anotherPaperIsTheSamePocketTurnedOver() {
        val reel = reel()
        val laid = string.copy(paper = PocketPaper.LAID)
        reel.go(listOf(laid), 1, reduced = false)
        // Its prints never leave it, so none lands.
        assertEquals(0, reel.play(3f) { assertFalse(reel.passes) })
        assertEquals(laid, reel.worn)
        assertTrue(reel.still)
    }

    @Test
    fun aChoiceMadeOnTheWayLeadsElsewhereAtOnce() {
        val reel = reel()
        reel.go(PocketLook.drawn(from = string), 1, reduced = false)
        for (wait in listOf(0.1f, 0.35f, 0.7f, 0.05f)) {
            reel.play(wait)
            reel.go(listOf(case), 1, reduced = false)
            reel.play(wait)
            reel.go(listOf(string.copy(paper = PocketPaper.LAID)), -1, reduced = false)
        }
        reel.play(4f)
        assertEquals(string.copy(paper = PocketPaper.LAID), reel.worn)
        assertTrue(reel.still)
    }

    @Test
    fun withoutMotionTheNewPocketTakesThePlaceOfTheOther() {
        val reel = reel()
        reel.go(listOf(case), 1, reduced = true)
        assertEquals(0, reel.play(0.5f))
        assertEquals(case, reel.facing)
        assertFalse(reel.passes)
        assertEquals(case, reel.worn)
        assertTrue(reel.still)
    }
}

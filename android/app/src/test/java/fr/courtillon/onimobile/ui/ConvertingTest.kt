package fr.courtillon.onimobile.ui

import fr.courtillon.onimobile.ds.ConversionStyle
import fr.courtillon.onimobile.ds.Pace
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The photos in sight turned positive, read frame by frame. */
class ConvertingTest {
    private val frame = 1 / 60f
    private val seen = (10 until 34).toList()

    /** Runs until over, `each` read after every frame with the seconds gone; the seconds it took. */
    private fun run(c: Converting, landed: (Int, Float) -> Boolean = { _, _ -> true }, ready: (Int, Float) -> Boolean = { _, _ -> true }, each: (Float) -> Unit = {}): Float {
        var t = 0f
        while (!c.over && t < 60f) {
            t += frame
            c.step(frame, seen, { landed(it, t) }, { ready(it, t) })
            each(t)
        }
        return t
    }

    @Test
    fun aRollReadyAtOnceTakesThePaceItIsGiven() {
        val took = run(Converting(false))
        assertEquals(Pace.converting + ConversionStyle.rests, took, 0.1f)
    }

    @Test
    fun theyTurnOneAfterTheOtherInTheGridsOrder() {
        val c = Converting(false)
        run(c) { seen.zipWithNext { a, b -> assertTrue(c.share(a) >= c.share(b)) } }
        assertTrue(seen.all { c.share(it) == 1f })
        assertEquals(1f, c.turned(seen), 0f)
    }

    @Test
    fun noneTurnsBeforeItsPositiveNorBeforeItHasLanded() {
        val c = Converting(false)
        run(c, landed = { i, t -> t > (i - 10) * 0.1f }, ready = { i, t -> i != 12 || t > 3f }) { t ->
            if (t <= 3f) assertEquals(0f, c.share(12), 0f)
            for (i in seen) if (t <= (i - 10) * 0.1f) assertEquals(0f, c.share(i), 0f)
        }
        assertEquals(1f, c.share(12), 0f)
    }

    @Test
    fun aPositiveThatNeverComesHoldsTheGridNoLongerThanItsWait() {
        val c = Converting(false)
        val took = run(c, ready = { i, _ -> i != 12 })
        assertTrue(took < Pace.converting + ConversionStyle.loadMost + 0.2f)
        assertEquals(0f, c.share(12), 0f)
    }

    @Test
    fun withAnimationsOffTheyComeInTogether() {
        val c = Converting(true)
        run(c) { assertEquals(1, seen.map(c::share).distinct().size) }
        assertFalse(c.share(10) < 1f)
    }
}

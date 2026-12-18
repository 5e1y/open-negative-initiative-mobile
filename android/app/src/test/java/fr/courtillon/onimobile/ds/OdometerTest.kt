package fr.courtillon.onimobile.ds

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The readout's rolling figures: when a change rolls and which way, and the slots its characters keep. */
class OdometerTest {
    @Test
    fun aSlowChangeRollsAndAFastSweepSwitchesPlainly() {
        val pace = OdometerPace(rate = 12f)
        // The first figures shown come as they are.
        assertEquals(Roll.CUT, pace.change("0.10", 0))
        assertEquals(Roll.UP, pace.change("0.11", 200))
        // A twelfth of a second is 83.3 ms: a change sooner than that after the last is a sweep.
        assertEquals(Roll.CUT, pace.change("0.12", 283))
        assertEquals(Roll.DOWN, pace.change("0.11", 367))
        // The same figures drawn again keep their answer, whenever they are asked.
        assertEquals(Roll.DOWN, pace.change("0.11", 368))
        assertEquals(Roll.DOWN, pace.change("0.11", 5000))
    }

    @Test
    fun aMinusInEitherFormIsTheValuesSign() {
        assertEquals(-0.35, figure("\u22120.35")!!, 1e-9)
        assertEquals(-0.35, figure("-0.35")!!, 1e-9)
        // From −0.35 to −0.30 the value grew: read without its sign, it would have rolled down.
        val pace = OdometerPace(rate = 12f)
        pace.change("\u22120.35", 0)
        assertEquals(Roll.UP, pace.change("\u22120.30", 500))
        assertEquals(Roll.DOWN, pace.change("\u22120.40", 1000))
    }

    @Test
    fun aFigureIsReadAsTheAppsLanguageWritesIt() {
        assertEquals(0.35, figure("0,35")!!, 1e-9)
        assertEquals(5600.0, figure("5\u202F600\u202FK")!!, 1e-9)
        assertEquals(12.0, figure("M 12")!!, 1e-9)
        assertNull(figure("Auto"))
        // Words with no figure still turn one way or the other.
        val pace = OdometerPace(rate = 12f)
        pace.change("A", 0)
        assertEquals(Roll.UP, pace.change("B", 500))
    }

    @Test
    fun charactersKeepTheirSlotFromTheEndWhenTheLengthChanges() {
        val slots = { text: String -> text.indices.associate { text[it] to slot(text, it) } }
        // A sign more at the head: the figures keep their slots.
        assertEquals(mapOf('1' to 2, '2' to 1), slots("12"))
        assertEquals(mapOf('\u2212' to 3, '1' to 2, '2' to 1), slots("\u221212"))
        // A figure more: the last one is the same slot in 9.9 and in 10.0.
        assertEquals(slot("9.9", 2), slot("10.0", 3))
        assertEquals(slot("9.9", 1), slot("10.0", 2))
    }
}

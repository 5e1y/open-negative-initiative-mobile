package fr.courtillon.onimobile.ds

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/** A rolling count's figures: how many, which are leading zeros, and which wait as it turns. */
class RollingDigitsTest {
    private fun said(value: Int, total: Int) = figures(value, digitsOf(total)).joinToString("") { if (it.pad) "_" else "${it.digit}" }

    @Test
    fun aCountIsWrittenOnItsTotalsFigures() {
        assertEquals(1, digitsOf(9))
        assertEquals(2, digitsOf(24))
        assertEquals(3, digitsOf(136))
        assertEquals(1, digitsOf(0))
    }

    @Test
    fun leadingZerosOnlyHoldTheWidth() {
        assertEquals(listOf("0", "9"), listOf(said(0, 9), said(9, 9)))
        assertEquals(listOf("_0", "_9", "10"), listOf(said(0, 24), said(9, 24), said(10, 24)))
        assertEquals(listOf("__0", "__9", "_10"), listOf(said(0, 136), said(9, 136), said(10, 136)))
        // A leading zero is drawn as a zero.
        assertEquals(listOf(Figure(0, true), Figure(9, false)), figures(9, 2))
        // Twin: a zero inside the count is a figure, not a pad.
        assertEquals(listOf(Figure(1, false), Figure(0, false), Figure(0, false)), figures(100, 3))
    }

    @Test
    fun aCountPastItsTotalStillShowsWhole() {
        assertEquals("10", said(10, 9))
    }

    @Test
    fun aHigherFigureWaitsForTheLowerOnesTurningWithIt() {
        // 8 to 9: the units alone. 9 to 10: the tens a beat after the units. 99 to 100: three in a row.
        assertEquals(listOf(0, 0), cascade(figures(8, 2), figures(9, 2)))
        assertEquals(listOf(1, 0), cascade(figures(9, 2), figures(10, 2)))
        assertEquals(listOf(2, 1, 0), cascade(figures(99, 3), figures(100, 3)))
        // A figure that stays between two that turn does not count: 109 to 200 skips the tens.
        assertEquals(listOf(1, 0, 0), cascade(figures(109, 3), figures(200, 3)))
        // A count gaining a figure lines up from the units.
        assertEquals(listOf(1, 0), cascade(figures(9, 1), figures(10, 2)))
        // Twin: nothing waits when nothing turns.
        assertEquals(listOf(0, 0), cascade(figures(12, 2), figures(12, 2)))
        assertNotEquals(cascade(figures(9, 2), figures(10, 2)), cascade(figures(12, 2), figures(12, 2)))
    }
}

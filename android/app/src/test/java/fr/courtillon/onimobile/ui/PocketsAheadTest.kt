package fr.courtillon.onimobile.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class PocketsAheadTest {
    private val sight = Sight(first = 3, last = 5, wide = 1000)

    /** The next rolls of the scroll come before those behind it, nearest first, each once and none in sight. */
    @Test
    fun theNearestRollsAreMadeFirstTheWayTheScrollGoes() {
        assertEquals(listOf(6, 2, 7, 1, 8, 0), ahead(sight, 9, back = false))
        assertEquals(listOf(2, 6, 1, 7, 0, 8), ahead(sight, 9, back = true))
        // Twin: the rolls' own order would make the first of the list before the next in sight.
        assertNotEquals((0 until 9).filter { it !in 3..5 }, ahead(sight, 9, back = false))
    }

    @Test
    fun aListEndingInSightIsMadeOnItsOtherSide() {
        assertEquals(listOf(2, 1, 0), ahead(sight, 6, back = false))
        assertEquals(emptyList<Int>(), ahead(Sight(0, 1, 1000), 2, back = false))
    }
}

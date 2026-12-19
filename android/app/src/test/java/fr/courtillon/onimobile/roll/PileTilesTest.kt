package fr.courtillon.onimobile.roll

import org.junit.Assert.assertEquals
import org.junit.Test

class PileTilesTest {
    private fun all(n: Int) = List(n) { true }
    private fun none(n: Int) = List(n) { false }

    @Test
    fun theRollsFirstPhotosInItsOrder() {
        assertEquals(listOf(0, 1, 2, 3), pileTiles(24, null, all(24), 4))
    }

    @Test
    fun neverTheFlatField() {
        assertEquals(listOf(1, 2, 3, 4), pileTiles(13, 0, all(13), 4))
    }

    @Test
    fun unpreparedRollInOrder() {
        assertEquals(listOf(1, 2, 3, 4), pileTiles(36, 0, none(36), 4))
    }

    @Test
    fun preparedFirstThenNegativesInOrder() {
        val prepared = List(36) { it == 5 || it == 9 }
        assertEquals(listOf(5, 9, 0, 1), pileTiles(36, null, prepared, 4))
    }

    @Test
    fun smallRolls() {
        assertEquals(listOf(0), pileTiles(1, null, all(1), pileDepth(1)))
        assertEquals(listOf(0, 1), pileTiles(2, null, all(2), pileDepth(2)))
        assertEquals(emptyList<Int>(), pileTiles(1, 0, all(1), 4))
    }
}

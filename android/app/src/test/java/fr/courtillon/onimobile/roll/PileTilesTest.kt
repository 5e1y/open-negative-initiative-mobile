package fr.courtillon.onimobile.roll

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PileTilesTest {
    private fun all(n: Int) = List(n) { true }
    private fun none(n: Int) = List(n) { false }
    private fun edited(n: Int, vararg i: Int) = List(n) { it in i }

    private fun check(tiles: List<Int>, n: Int, flat: Int?) {
        assertEquals(tiles.size, tiles.toSet().size)
        assertTrue(tiles.all { it in 0 until n })
        if (flat != null) assertFalse(flat in tiles)
    }

    @Test
    fun noEditedFramesSpaceTheRoll() {
        val t = pileTiles(24, 5, null, all(24), none(24), 4)
        assertEquals(listOf(5, 6, 12, 18), t)
        check(t, 24, null)
    }

    @Test
    fun oneEditedFrameComesSecond() {
        assertEquals(listOf(5, 20, 6, 12), pileTiles(24, 5, null, all(24), edited(24, 20), 4))
    }

    @Test
    fun fiveEditedFramesNearestFirstLaterOnTies() {
        val t = pileTiles(24, 10, null, all(24), edited(24, 1, 8, 12, 13, 23), 4)
        assertEquals(listOf(10, 12, 8, 13), t)
    }

    @Test
    fun neverTheFlatField() {
        val t = pileTiles(13, 1, 0, all(13), none(13), 4)
        check(t, 13, 0)
        assertEquals(1, t.first())
        assertEquals(4, t.size)
    }

    @Test
    fun unpreparedRollSpacedFromZero() {
        val t = pileTiles(36, null, 0, none(36), none(36), 4)
        assertEquals(listOf(1, 9, 18, 27), t)
        check(t, 36, 0)
    }

    @Test
    fun partlyPreparedFillsWithNegativesLast() {
        val prepared = List(36) { it < 2 }
        val t = pileTiles(36, 0, null, prepared, none(36), 4)
        assertEquals(listOf(0, 1), t.take(2))
        assertTrue(t.drop(2).none { prepared[it] })
        assertEquals(4, t.size)
        check(t, 36, null)
    }

    @Test
    fun noOpenTakesTheFirstDeveloped() {
        assertEquals(3, pileTiles(12, null, null, List(12) { it >= 3 }, none(12), 4).first())
    }

    @Test
    fun smallRolls() {
        assertEquals(listOf(0), pileTiles(1, 0, null, all(1), none(1), pileDepth(1)))
        assertEquals(listOf(1, 0), pileTiles(2, 1, null, all(2), none(2), pileDepth(2)))
        val t = pileTiles(12, 0, null, all(12), none(12), pileDepth(12))
        assertEquals(listOf(0, 3, 6, 9), t)
        check(t, 12, null)
    }
}

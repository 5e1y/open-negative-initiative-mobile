package fr.courtillon.onimobile.roll

import org.junit.Assert.assertEquals
import org.junit.Test

/** The photos a paste reaches, whose tiles are drawn again and whose files are told changed. */
class PasteTest {
    @Test
    fun aPasteOnNoneNamedReachesTheWholeRollTheFlatFieldToo() {
        assertEquals(listOf(0, 1, 2, 3), pastedOn(null, 4))
        // Twin: a roll of none reaches nothing.
        assertEquals(emptyList<Int>(), pastedOn(null, 0))
    }

    @Test
    fun aPasteOnNamedPhotosSkipsThosePastTheRollAndNamesEachOnce() {
        assertEquals(listOf(1, 2), pastedOn(listOf(2u, 1u, 9u, 2u), 4))
        // Twin: the last photo is in the roll, the next is past it.
        assertEquals(listOf(3), pastedOn(listOf(3u, 4u), 4))
        assertEquals(emptyList<Int>(), pastedOn(emptyList(), 4))
    }
}

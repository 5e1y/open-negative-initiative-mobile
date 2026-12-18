package fr.courtillon.onimobile.ui

import fr.courtillon.onimobile.roll.numbered
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** A photo's number in its roll as Back says it and the strip's edge print reads it: the flat-field never counted. */
class NumberedTest {
    @Test
    fun aRollWithoutAFlatFieldCountsEveryPhoto() {
        assertEquals(1 to 36, numbered(0, 36, null))
        assertEquals(12 to 36, numbered(11, 36, null))
        assertEquals(36 to 36, numbered(35, 36, null))
    }

    @Test
    fun theFlatFieldIsLeftOutWhereverItLies() {
        // First: every photo after it steps back one.
        assertEquals(1 to 36, numbered(1, 37, 0))
        assertEquals(36 to 36, numbered(36, 37, 0))
        // In the middle: only the photos after it.
        assertEquals(10 to 36, numbered(9, 37, 10))
        assertEquals(11 to 36, numbered(11, 37, 10))
        // Last: no photo moves.
        assertEquals(12 to 36, numbered(11, 37, 36))
        // Twin: a flat-field index outside the roll counts nothing out.
        assertEquals(12 to 36, numbered(11, 36, 40))
    }

    @Test
    fun theFlatFieldItselfAndALonePhotoHaveNoNumber() {
        assertNull(numbered(36, 37, 36))
        assertNull(numbered(0, 1, null))
        assertNull(numbered(0, 2, 1))
        assertNull(numbered(1, 2, 1))
        // Twin: two photos and no flat-field are numbered.
        assertEquals(2 to 2, numbered(1, 2, null))
        // Outside the roll, nothing.
        assertNull(numbered(5, 5, null))
    }
}

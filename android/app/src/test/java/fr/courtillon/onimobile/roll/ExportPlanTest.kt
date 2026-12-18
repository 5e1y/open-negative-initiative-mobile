package fr.courtillon.onimobile.roll

import fr.courtillon.onimobile.ds.Work
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import uniffi.oni_mobile_ffi.FrameMark
import uniffi.oni_mobile_ffi.Mark

/** What the export sheet offers, read from each photo's mark: only what changed once the roll holds its files. */
class ExportPlanTest {
    private val none = FrameMark(false, Mark.NONE, null)
    private val jpeg = FrameMark(false, Mark.CURRENT, true)
    private val tiff = FrameMark(false, Mark.CURRENT, false)
    private val stale = FrameMark(true, Mark.STALE, true)

    /** A roll of 23 photos and its flat-field last. */
    private fun roll(vararg at: Pair<Int, FrameMark>, base: FrameMark = jpeg): List<FrameMark> {
        val marks = MutableList(24) { base }
        for ((i, m) in at) marks[i] = m
        marks[23] = none
        return marks
    }

    @Test
    fun aRollNeverExportedOffersEveryPhotoButTheFlat() {
        val p = plan(roll(base = none), 23, 3, scopeRoll = true, jpeg = true)
        assertEquals((0 until 23).toList(), p.which)
        assertEquals(23, p.changed)
        assertEquals(23, p.all)
        assertFalse(p.replaces)
        assertFalse(p.current)
        assertFalse(p.partial)
    }

    @Test
    fun threeChangedAreTheOnlyOnesOffered() {
        val p = plan(roll(2 to stale, 5 to stale, 9 to stale), 23, 3, scopeRoll = true, jpeg = true)
        assertEquals(listOf(2, 5, 9), p.which)
        assertEquals(3, p.changed)
        assertEquals(23, p.all)
        assertTrue(p.replaces)
        assertTrue(p.partial)
        assertFalse(p.current)
    }

    @Test
    fun aStoppedExportOffersTheRestWithoutReplacingAFile() {
        val marks = roll(*(12 until 23).map { it to none }.toTypedArray())
        val p = plan(marks, 23, 0, scopeRoll = true, jpeg = true)
        assertEquals((12 until 23).toList(), p.which)
        assertEquals(11, p.changed)
        assertFalse(p.replaces)
    }

    @Test
    fun everyPhotoCurrentIsTheWrittenState() {
        val p = plan(roll(), 23, 3, scopeRoll = true, jpeg = true)
        assertTrue(p.current)
        assertEquals(0, p.changed)
        // Twin: nothing left behind, so the key would write the whole roll again.
        assertEquals(23, p.which.size)
        assertFalse(p.partial)
    }

    @Test
    fun anotherFormatMakesNoPhotoCurrent() {
        val p = plan(roll(), 23, 3, scopeRoll = true, jpeg = false)
        assertEquals(23, p.changed)
        assertEquals(23, p.which.size)
        assertFalse(p.current)
        assertFalse(p.replaces)
        // Twin: a roll in TIFF is current in TIFF alone.
        assertTrue(plan(roll(base = tiff), 23, 3, scopeRoll = true, jpeg = false).current)
    }

    @Test
    fun theFlatFieldIsNeverInTheScope() {
        val marks = roll(23 to stale)
        assertTrue(plan(marks, 23, 3, scopeRoll = true, jpeg = true).current)
        assertEquals((0 until 23).toList(), scope(marks, 23, 3, scopeRoll = true))
    }

    @Test
    fun thePhotoScopeIsTheOpenPhoto() {
        val p = plan(roll(3 to stale), 23, 3, scopeRoll = false, jpeg = true)
        assertEquals(listOf(3), p.which)
        assertEquals(1, p.all)
        assertTrue(p.replaces)
        assertTrue(plan(roll(), 23, 3, scopeRoll = false, jpeg = true).current)
        // Twin: marks not read yet still export the open photo.
        assertEquals(listOf(3), plan(emptyList(), null, 3, scopeRoll = false, jpeg = true).which)
    }

    @Test
    fun theSheetOpensOnTheRollOnceItHoldsFiles() {
        assertTrue(rollExported(roll(), 23))
        assertFalse(rollExported(roll(base = none), 23))
        // Twin: one photo exported alone keeps the photo's scope.
        assertFalse(rollExported(roll(4 to jpeg, base = none), 23))
    }

    @Test
    fun theStripMarksTheExportFirst() {
        assertEquals(Work.CURRENT, FrameMark(true, Mark.CURRENT, true).work())
        assertEquals(Work.STALE, stale.work())
        assertEquals(Work.EDITED, FrameMark(true, Mark.NONE, null).work())
        assertEquals(Work.NONE, none.work())
    }
}

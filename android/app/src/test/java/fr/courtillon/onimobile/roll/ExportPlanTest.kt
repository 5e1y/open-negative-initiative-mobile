package fr.courtillon.onimobile.roll

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import uniffi.oni_mobile_ffi.FrameMark
import uniffi.oni_mobile_ffi.Mark

/** What the export sheet offers, read from each photo's mark: only what changed once the roll holds its files. */
class ExportPlanTest {
    private val none = FrameMark(false, Mark.NONE, null, 1uL)
    private val jpeg = FrameMark(false, Mark.CURRENT, true, 1uL)
    private val tiff = FrameMark(false, Mark.CURRENT, false, 1uL)
    private val stale = FrameMark(true, Mark.STALE, true, 1uL)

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
        // They were never exported, which the key says; twin: retouched since, they are changed.
        assertTrue(p.fresh)
        assertFalse(plan(roll(2 to stale), 23, 3, scopeRoll = true, jpeg = true).fresh)
        assertTrue(plan(roll(2 to stale, 5 to none), 23, 3, scopeRoll = true, jpeg = true).fresh)
    }

    @Test
    fun aPhotoNeverMeasuredIsInNoRollExport() {
        val unmeasured = setOf(4, 7)
        val p = plan(roll(base = none), 23, 3, scopeRoll = true, jpeg = true) { it !in unmeasured }
        assertEquals((0 until 23) - unmeasured, p.which)
        assertEquals(21, p.all)
        // The rest exported, nothing is left to offer: they would come back after every export.
        assertTrue(plan(roll(4 to none, 7 to none), 23, 3, scopeRoll = true, jpeg = true) { it !in unmeasured }.current)
    }

    @Test
    fun aPartOfTheRollWeighsItsShare() {
        val whole = 2_300L
        assertEquals(100L, plan(roll(2 to stale), 23, 3, scopeRoll = true, jpeg = true).share(whole))
        assertEquals(whole, plan(roll(base = none), 23, 3, scopeRoll = true, jpeg = true).share(whole))
        assertEquals(whole, plan(roll(), 23, 3, scopeRoll = false, jpeg = true).share(whole))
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
    fun aStepOnTheRollNamesThePhotosItGaveAnotherLook() {
        val was = listOf(none, jpeg, UNMARKED)
        val now = listOf(none, jpeg.copy(look = 2uL), none)
        assertEquals("a photo read for the first time moved from nothing", listOf(1), relooked(was, now))
        assertEquals(emptyList<Int>(), relooked(now, now))
        assertEquals(emptyList<Int>(), relooked(emptyList(), now))
    }
}
